package com.lichader.hipdanext.ui.thread

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lichader.hipdanext.async.PostHelper
import com.lichader.hipdanext.data.ForumErrorFormatter
import com.lichader.hipdanext.data.site.NetworkCache
import com.lichader.hipdanext.data.blacklist.BlacklistRepository
import com.lichader.hipdanext.data.thread.PollVotes
import com.lichader.hipdanext.data.thread.ReadingPositions
import com.lichader.hipdanext.data.thread.SourcedPage
import com.lichader.hipdanext.data.thread.ThreadDrafts
import com.lichader.hipdanext.data.thread.ThreadPageSource
import com.lichader.hipdanext.data.thread.ThreadRepository
import com.lichader.hipdanext.data.thread.ThreadUpdates
import com.lichader.hipdanext.db.Draft
import com.lichader.hipdanext.forum.ForumException
import com.lichader.hipdanext.forum.thread.Post
import com.lichader.hipdanext.forum.thread.ThreadPage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The redesigned thread screen: a thread as one list, drawn from the structured posts. It holds a run of pages one
 * after another. The page after them loads when the reader comes near their end, and the page before them when the
 * reader scrolls up to their start. Each page loads once, one at a time on each side and only while the screen
 * shows; a page that failed loads again only when the reader asks. Without a network it asks nothing: the pages loaded
 * before come from the device, and the screen says so. When the forum can't be opened, they come from the device too,
 * once the request failed.
 */
@HiltViewModel
class ThreadScreenViewModel @Inject constructor(
    private val repository: ThreadRepository,
    private val errors: ForumErrorFormatter,
    private val threadUpdates: ThreadUpdates,
    private val positions: ReadingPositions,
    private val drafts: ThreadDrafts,
    private val blacklist: BlacklistRepository,
    private val networkCache: NetworkCache,
    private val pollVotes: PollVotes,
) : ViewModel() {

    data class UiState(
        val tid: String = "",
        val title: String = "",
        /** The thread's forum, once a page told it; 0 before. */
        val fid: Int = 0,
        /** The page of the post at the top of the screen, from 1; 0 before the first page loads. */
        val page: Int = 0,
        val lastPage: Int = 0,
        /** The pages loaded, one after another without a gap. */
        val pages: List<LoadedPage> = emptyList(),
        /** Pages are loading in place of the ones shown, or one of them is loading again. */
        val loading: Boolean = false,
        /** Why the last load failed, until the next one. */
        val error: String? = null,
        /** Why the forum can't be opened, when that is why the last load failed; until the next one. */
        val down: String? = null,
        val loggedOut: Boolean = false,
        /** Only one author's posts, whose uid this is: the thread author's (只看楼主) or another's; null for everyone's. */
        val authorOnly: String? = null,
        /** The name of the author [authorOnly] shows, when the reader chose them from a post; null for 只看楼主. */
        val authorOnlyName: String? = null,
        /** The usernames on the user's blacklist, as of when the screen last showed or the user changed it here. */
        val blocked: Set<String> = emptySet(),
        /** Their posts fold to one row that opens; false hides them, showing only their floor. */
        val foldBlocked: Boolean = true,
        /** What to bring into view, such as the last post or one a link points at; null once it is in view. */
        val scrollTo: ScrollTarget? = null,
        /**
         * The furthest floor the reader had seen when they opened the thread, fixed for this visit; null when that
         * isn't known, as for a thread not opened before. The unread divider goes after it.
         */
        val seenFloor: Int? = null,
        /** A user's warnings in the thread, while they are shown. */
        val warnings: WarningsText? = null,
        /** Loading the page before the loaded ones. */
        val previous: PageLoad = PageLoad.Idle,
        /** Loading the page after the loaded ones. */
        val next: PageLoad = PageLoad.Idle,
        /** The newest reply the user left unsent in the thread, which the reply button goes on with; null if none. */
        val draft: Draft? = null,
        /** When the thread's last page last came from the forum, and what it brought; null before it has. */
        val checked: Check? = null,
        /** The reader asked whether the thread has new replies, and the answer is on its way. */
        val checking: Boolean = false,
        /** The quoted floor shown over the thread, while it shows. */
        val peek: Peek? = null,
        /**
         * The phone has no network, so nothing was asked: the pages shown are the ones loaded at this time, in
         * milliseconds since the epoch, from the device or from the forum before the network went; null otherwise.
         */
        val offline: Long? = null,
        /**
         * [offline] is because the forum can't be opened, though the phone has a network: the pages shown are the ones
         * loaded before, from the device or from the forum, and the banner says so.
         */
        val unreachable: Boolean = false,
        /** The places, from 0, of the poll's options the account voted for in this app; empty if it didn't, or not here. */
        val pollVote: List<Int> = emptyList(),
    ) {
        /** The loaded posts, in order; put together when first asked for, not at each copy of the state. */
        val posts: List<Post> by lazy(LazyThreadSafetyMode.PUBLICATION) { pages.flatMap { it.posts } }

        /** The loaded pages end with the thread's last page, and nothing is loading after them. */
        val atEnd: Boolean get() = pages.isNotEmpty() && next == PageLoad.Idle && pages.last().page >= lastPage

        /** The post the [draft] replies to or quotes; null for a reply to the thread, or none. */
        val draftPid: String? get() = draft?.takeIf { it.mode != PostHelper.MODE_REPLY_THREAD }?.pid

        /** The loaded page that holds post [pid], or null. */
        fun pageOf(pid: String): Int? = pages.firstOrNull { page -> page.posts.any { it.pid == pid } }?.page
    }

    /** Page [page] of the thread, as it loaded. */
    data class LoadedPage(val page: Int, val posts: List<Post>)

    /** Loading a page beside the loaded ones. */
    sealed interface PageLoad {
        data object Idle : PageLoad
        data object Loading : PageLoad

        /** It failed, for this reason; it loads again only when the reader asks. */
        data class Failed(val message: String) : PageLoad
    }

    /** What the screen tells the reader once. */
    sealed interface Notice {
        /** [username] went on the blacklist; the reader can take it back. */
        data class Blocked(val username: String) : Notice

        data class Message(val text: String) : Notice
    }

    /**
     * The thread's last page came from the forum at [time], with [added] posts the screen didn't have before; or, when
     * [failed], the reader's check at [time] got no answer, or, when [offline], wasn't asked as there was no network.
     */
    data class Check(val time: Long, val added: Int, val failed: Boolean = false, val offline: Boolean = false)

    /**
     * A quoted floor, post [pid] of thread [tid], shown over the thread without moving the reader. [from] is the post
     * in the list whose quote the reader tapped first, and [fromQuote] the post that quote is of: it stays marked while
     * the reader goes further up from quote to quote.
     */
    data class Peek(
        val pid: String,
        val tid: String,
        val from: String?,
        val fromQuote: String?,
        /** The quoted post, once it is known. */
        val post: Post? = null,
        /** The page that holds it, among everyone's posts; 0 when that isn't known. */
        val page: Int = 0,
        /** Why it can't show. */
        val error: String? = null,
        /** Its page loaded but didn't hold it, as when it was deleted: asking again won't help. */
        val missing: Boolean = false,
    ) {
        val loading: Boolean get() = post == null && error == null
    }

    /** Warnings as the thread screen shows them: the box's title, then its lines and notes. */
    data class WarningsText(val title: String, val text: String)

    sealed interface ScrollTarget {
        /** The top of the loaded pages, with the title. */
        data object Top : ScrollTarget

        /** Where loaded page [page] starts. */
        data class Page(val page: Int) : ScrollTarget
        data object LastPost : ScrollTarget
        data class Post(val pid: String) : ScrollTarget

        /** Where the reader left the thread: this floor, or the last one before it. */
        data class Floor(val floor: Int) : ScrollTarget
    }

    /** The time now, for [UiState.checked]. */
    internal var clock: () -> Long = System::currentTimeMillis

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _notices = Channel<Notice>(Channel.BUFFERED)
    val notices: Flow<Notice> = _notices.receiveAsFlow()

    /** Where the pages come from: the forum, or the device. */
    private val source = ThreadPageSource(repository, errors)

    private val place = ReadingPlace(positions)

    private val peeks = QuotePeeks(viewModelScope, _state, source, ::message)

    private val authors = AuthorActions(viewModelScope, _state, _notices, blacklist, repository, errors)

    /** Loads pages in place of the ones shown: opening the thread, jumping in it, 只看楼主. */
    private var loadJob: Job? = null

    /** What [open] was last asked for. */
    private var opened: List<Any?>? = null

    /** The page [loadJob] jumps to, if it is a jump to a page, and what comes into view on it. */
    private var jumping: Pair<Int, ScrollTarget>? = null

    /** Loads a loaded page again, in place. */
    private var reloadJob: Job? = null

    /** Clears the network cache before loading again. */
    private var clearJob: Job? = null

    /** Asks again for the pages [loadAt] last asked for. */
    private var retry: (() -> Unit)? = null
    private var previousJob: Job? = null
    private var nextJob: Job? = null

    /** A page the reader jumped to while it was loading beside the loaded ones, and what comes into view once it is in. */
    private var jumpTo: Pair<Int, ScrollTarget>? = null

    /** The floors of the posts at the top and at the bottom of the screen. */
    private var topFloor = 0
    private var lastInView = 0

    /** Whether the screen is in front of the reader; no page loads beside the loaded ones while it isn't. */
    private var showing = false

    /** The thread whose furthest floor was read for this visit, so it is read once. */
    private var seenFloorOf: String? = null

    /** When the pages shown were loaded, from the forum or, as it was saved, from the device; for [UiState.offline]. */
    private var loadedAt = 0L

    /** Reads how far the reader got in the thread last time; see [loadSeenFloor]. */
    private var seenFloorJob: Job? = null

    /** Whose posts pages loaded in place of the loaded ones show: [uid]'s, or everyone's for null. */
    private data class Author(val uid: String?, val name: String? = null)

    /** Pages of everyone's posts, for [load]. */
    private val everyone = { Author(null) }

    /**
     * Opens thread [tid] at [page], at its last post if [atLastPost], or at post [pid] when one is given, as a link
     * or a notification can ask; [title] shows until the page tells it. Asked for its first page, the thread opens
     * where the reader left it last time, which costs no more requests than its first page.
     */
    fun open(tid: String, title: String, page: Int, atLastPost: Boolean, pid: String? = null) {
        // Already open, as after a rotation. Compared by the whole request: a link to a post may come without its
        // thread, whose id the page tells.
        val request = listOf(tid, page, atLastPost, pid)
        if (request == opened) return
        opened = request
        saveReadingPosition() // Of the thread shown before, beside the thread list.
        place.newVisit()
        seenFloorOf = null
        // What was on its way belongs to the thread shown before.
        peeks.reset()
        seenFloorJob?.cancel()
        authors.reset()
        _state.value = UiState(tid = tid, title = title)
        authors.readBlacklist()
        loadSeenFloor(tid)
        loadDraft()
        loadPollVote(tid)
        when {
            pid != null -> load(ScrollTarget.Post(pid)) { source.pageOfPost(pid, tid) }
            atLastPost || page < 1 -> load(if (atLastPost) ScrollTarget.LastPost else ScrollTarget.Top) {
                if (page < 1) source.lastPage(tid) else source.page(tid, page, null)
            }
            page > 1 -> load(ScrollTarget.Top) { source.page(tid, page, null) }
            else -> loadAt {
                val (target, at) = place.whereLeft(tid)
                target to source.page(tid, at, null)
            }
        }
    }

    /**
     * The reader has [floor] at the top of the screen and sees down to [lastInView]. The top post's page is the page
     * shown, and its floor is saved when they leave the thread. Two-thirds of the way through the last loaded page,
     * the page after it loads.
     */
    fun reading(floor: Int, lastInView: Int = floor) {
        val state = _state.value
        val page = state.pages.firstOrNull { page -> page.posts.any { it.floor == floor } }?.page ?: return
        // In 只看楼主 the pages hold other posts, so the place isn't kept.
        if (state.authorOnly == null) place.read(floor, lastInView)
        if (page != state.page) _state.update { it.copy(page = page) }
        topFloor = floor
        this.lastInView = lastInView
        loadNextIfNear()
    }

    /** Keeps where the reader is in the thread, for the next time it opens. */
    fun saveReadingPosition() = place.save(_state.value.tid)

    /** Reads once how far the reader got in thread [tid] last time, for the unread divider. */
    private fun loadSeenFloor(tid: String) {
        if (tid.isEmpty() || seenFloorOf == tid) return
        seenFloorOf = tid
        seenFloorJob = viewModelScope.launch {
            val seen = positions.furthestSeen(tid)
            _state.update { if (it.tid == tid || it.tid.isEmpty()) it.copy(seenFloor = seen) else it }
        }
    }

    /**
     * Reads again the newest reply the user left unsent in the thread, as when it opens and after the user wrote or
     * sent one; it is on the device, so this asks the forum nothing.
     */
    fun loadDraft() {
        val tid = _state.value.tid
        if (tid.isEmpty()) return
        viewModelScope.launch {
            val draft = drafts.latestReply(tid)
            _state.update { if (it.tid == tid) it.copy(draft = draft) else it }
        }
    }

    /** Reads which options of thread [tid]'s poll the account voted for in this app; on the device, so no request. */
    private fun loadPollVote(tid: String) {
        if (tid.isEmpty()) return
        viewModelScope.launch {
            val ids = pollVotes.choices(tid)
            _state.update { if (it.tid == tid) it.copy(pollVote = ids) else it }
        }
    }

    /**
     * The forum took the account's vote for the options with [ids] in thread [tid]'s poll, which is loaded: the choice
     * is kept, to be marked.
     */
    fun voted(tid: String, ids: List<String>) {
        val state = _state.value
        if (tid.isEmpty() || state.tid != tid) return
        val options = state.posts.firstNotNullOfOrNull { it.poll }?.options ?: return
        val positions = options.indices.filter { options[it].id in ids }
        if (positions.isEmpty()) return
        _state.update { it.copy(pollVote = positions) }
        viewModelScope.launch { pollVotes.save(tid, positions) }
    }

    /** The draft of [key], which the drafts' page opened the thread to go on with; null if it is gone. */
    suspend fun draft(key: String): Draft? = drafts.draft(key)

    override fun onCleared() = saveReadingPosition()

    /** The screen is in front of the reader, or no longer is; pages load beside the loaded ones only while it is. */
    fun showing(showing: Boolean) {
        this.showing = showing
        if (!showing) return
        // The blacklist can change on other screens meanwhile.
        authors.readBlacklist()
        loadNextIfNear()
    }

    /** The reader scrolled up to the top of the loaded pages: the page before them loads. */
    fun loadPrevious() {
        val state = _state.value
        val first = state.pages.firstOrNull() ?: return
        // Only for a reader on the first loaded page, so never more than one page behind them.
        if (!showing || loadJob?.isActive == true || state.previous != PageLoad.Idle || first.page <= 1 || state.page != first.page) return
        loadBeside(first.page - 1, before = true)
    }

    /** Loads the page before the loaded ones again, after it failed. */
    fun retryPrevious() {
        val first = _state.value.pages.firstOrNull() ?: return
        if (_state.value.previous is PageLoad.Failed) loadBeside(first.page - 1, before = true)
    }

    /** Loads the page after the loaded ones again, after it failed. */
    fun retryNext() {
        val last = _state.value.pages.lastOrNull() ?: return
        if (_state.value.next is PageLoad.Failed) loadBeside(last.page + 1, before = false)
    }

    /** Opens the page holding post [pid], with that post in view; a loaded post only comes into view. */
    fun openPost(pid: String, tid: String?) {
        if (_state.value.posts.any { it.pid == pid }) {
            _state.update { it.copy(scrollTo = ScrollTarget.Post(pid)) }
            return
        }
        // Its page is everyone's posts.
        load(ScrollTarget.Post(pid), everyone) { source.pageOfPost(pid, tid) }
    }

    /**
     * Shows post [pid] of thread [tid] over the thread, as a tapped quote asks, without moving the reader; [from] is the
     * post holding the quote, or null for a quote in the quoted floor itself. A post that is loaded, or on a page loaded
     * for an earlier quote, shows at once; any other loads its page, one request and no more.
     */
    fun peek(pid: String, tid: String, from: String? = null) = peeks.show(pid, tid, from)

    /** Loads the quoted floor's page again, after it failed. */
    fun retryPeek() = peeks.retry()

    /** Closes the quoted floor; the reader is where they were. */
    fun closePeek() = peeks.close()

    /**
     * Closes the quoted floor and shows it in the thread: a loaded post only comes into view, a page loaded to show it
     * takes the place of the loaded pages without asking again.
     */
    fun jumpToPeek() {
        val peek = _state.value.peek ?: return
        closePeek()
        if (_state.value.posts.any { it.pid == peek.pid }) {
            jumpTo = null
            _state.update { it.copy(scrollTo = ScrollTarget.Post(peek.pid)) }
            return
        }
        val page = peeks.pageHolding(peek.pid) ?: return openPost(peek.pid, peek.tid)
        // The page is everyone's posts.
        load(ScrollTarget.Post(peek.pid), everyone) { page }
    }

    /**
     * Shows page [page]. A loaded page, or one loading beside them, only comes into view; any other loads in place of
     * the loaded pages.
     */
    fun goTo(page: Int) = jump(page, ScrollTarget.Page(page))

    /** Shows the thread's last post, as [goTo] shows its page. */
    fun goToLatest() = jump(_state.value.lastPage, ScrollTarget.LastPost)

    /**
     * Shows floor [floor], or the last one before it, as [goTo] shows its page, which follows from the forum's page
     * size. In 只看楼主 the pages are the author's, so a floor not loaded shows among everyone's posts.
     */
    fun goToFloor(floor: Int) {
        val state = _state.value
        if (floor < 1 || state.tid.isEmpty()) return
        val target = ScrollTarget.Floor(floor)
        when {
            state.posts.any { it.floor == floor } -> {
                jumpTo = null
                _state.update { it.copy(scrollTo = target) }
            }
            state.authorOnly != null -> load(target, everyone) { source.page(state.tid, positions.pageOf(floor), null) }
            else -> jump(positions.pageOf(floor).coerceAtMost(state.lastPage), target)
        }
    }

    /** Shows [target] on page [page]. */
    private fun jump(page: Int, target: ScrollTarget) {
        val state = _state.value
        if (page < 1 || page > state.lastPage || state.tid.isEmpty()) return
        val jumpingAway = loadJob?.isActive == true
        when {
            // Already on its way: what comes into view is the latest asked for.
            jumpingAway && jumping?.first == page -> jumping = page to target
            !jumpingAway && state.pages.any { it.page == page } -> {
                jumpTo = null
                _state.update { it.copy(scrollTo = target) }
            }
            !jumpingAway && (
                (state.next == PageLoad.Loading && page == state.pages.last().page + 1) ||
                    (state.previous == PageLoad.Loading && page == state.pages.first().page - 1)
                ) -> jumpTo = page to target
            else -> loadAt(jump = page to target) {
                val got = source.page(state.tid, page, state.authorOnly)
                val shown = jumping?.takeIf { it.first == page }?.second ?: target
                // Alone, the page starts at the top.
                (if (shown is ScrollTarget.Page) ScrollTarget.Top else shown) to got
            }
        }
    }

    /** Opens the thread's last page at its last post, as after the user replied. */
    fun openLatest() {
        val state = _state.value
        if (state.tid.isEmpty()) return
        load(ScrollTarget.LastPost, everyone) { source.lastPage(state.tid) }
    }

    /**
     * Loads the last loaded page again in place, so new replies show at the end; with none loaded, asks again for what
     * failed to load. Pages shown for want of a network, with the network back, give way to the page the reader is
     * on, from the forum, at the floor they are at: one request.
     */
    fun refresh() {
        val state = _state.value
        val last = state.pages.lastOrNull()
        val again = retry
        when {
            last == null && again != null && loadJob?.isActive != true -> again()
            state.tid.isEmpty() -> Unit
            last == null -> load(ScrollTarget.Top) { source.page(state.tid, state.page.coerceAtLeast(1), state.authorOnly) }
            state.offline != null && !errors.offline -> {
                val floor = topFloor.takeIf { floor -> state.posts.any { it.floor == floor } }
                load(floor?.let { ScrollTarget.Floor(it) } ?: ScrollTarget.Top) { source.page(state.tid, state.page, state.authorOnly) }
            }
            else -> reload(last.page)
        }
    }

    /**
     * 清除网络缓存后重试: clears the network cache, keeping the login, then loads as [refresh] does, with one request.
     * Without a network it only does what [refresh] does.
     */
    fun clearCacheAndRetry() {
        if (clearJob?.isActive == true || loadJob?.isActive == true) return
        // Without a network, clearing wouldn't help: nothing could be asked.
        if (errors.offline) return refresh()
        _state.update { it.copy(loading = true, error = null, down = null) }
        clearJob = viewModelScope.launch {
            try {
                networkCache.clear()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // What it cleared stays cleared; the request goes anyway.
            }
            refresh()
        }
    }

    /**
     * The reader, at the end of the thread, asked whether it has new replies: one request, for its last page. That is
     * the last loaded page again, in place; or, when that page is full, the page after it, which the forum answers
     * with its last page if there is none yet.
     */
    fun checkNew() {
        val state = _state.value
        val last = state.pages.lastOrNull() ?: return
        if (!state.atEnd || state.checking || state.loading || loadJob?.isActive == true || reloadJob?.isActive == true) return
        if (errors.offline) {
            _state.update { it.copy(checked = Check(clock(), 0, failed = true, offline = true), offline = loadedAt, unreachable = false) }
            return
        }
        val lastFloor = last.posts.lastOrNull()?.floor
        // In 只看楼主 the floors don't tell the page.
        val full = state.authorOnly == null && lastFloor != null && positions.pageOf(lastFloor + 1) > last.page
        if (full) loadBeside(last.page + 1, before = false, check = true) else reload(last.page, check = true)
    }

    /**
     * Loads [page] again, as after a vote or an edit on it: in place and without moving the reader if it is loaded,
     * or else in place of the loaded pages. A [check] for new replies shows as [UiState.checking].
     */
    fun reload(page: Int, check: Boolean = false) {
        val state = _state.value
        if (state.tid.isEmpty()) return
        if (state.pages.none { it.page == page }) {
            load(ScrollTarget.Top) { source.page(state.tid, page, state.authorOnly) }
            return
        }
        // One at a time, and not for pages on their way out.
        if (reloadJob?.isActive == true || loadJob?.isActive == true) return
        // Without a network the pages stay as they are, and say when they were loaded.
        if (errors.offline) {
            _state.update { it.copy(offline = loadedAt, unreachable = false) }
            return
        }
        _state.update { if (check) it.copy(checking = true, error = null, down = null) else it.copy(loading = true, error = null, down = null) }
        reloadJob = viewModelScope.launch {
            val loaded = try {
                repository.page(state.tid, page, state.authorOnly)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (check && e !is ForumException.NotLoggedIn) {
                    checkFailed()
                    _state.update { banner(it, e) }
                } else {
                    _state.update { it.copy(checking = false) }
                    failed(e)
                }
                return@launch
            }
            _state.update {
                // Its posts in its place, less any another loaded page shows.
                val others = it.pages.filter { p -> p.page != page }.flatMapTo(HashSet()) { p -> p.posts.map(Post::pid) }
                val shown = it.posts.mapTo(HashSet(), Post::pid)
                it.copy(
                    title = loaded.title ?: it.title,
                    fid = if (loaded.fid > 0) loaded.fid else it.fid,
                    lastPage = loaded.lastPage,
                    pages = if (loaded.page != page) it.pages else it.pages.map { p ->
                        if (p.page == page) LoadedPage(page, loaded.posts.filter { post -> post.pid !in others }) else p
                    },
                    loading = false,
                    loggedOut = false,
                    checking = false,
                    checked = checked(loaded, loaded.posts.count { post -> post.pid !in shown }) ?: it.checked,
                )
            }
            if (state.authorOnly == null) threadUpdates.lastPageRead(loaded)
        }
    }

    /** The reader's check for new replies got no answer: the end of the thread says so, with 重试. */
    private fun checkFailed() {
        _state.update { it.copy(checking = false, checked = Check(clock(), 0, failed = true)) }
    }

    /** A [Check] now, or when [page] was saved if it came from the device, if it is the thread's last page. */
    private fun checked(page: ThreadPage, added: Int, savedAt: Long? = null): Check? =
        if (page.page >= page.lastPage) Check(savedAt ?: clock(), added) else null

    /**
     * Shows only the thread author's posts, from their first page, or everyone's again while one author's show.
     * Without a network, the author's uid comes from the device, from the thread's first post loaded or kept there.
     */
    fun toggleAuthorOnly() {
        val state = _state.value
        if (state.tid.isEmpty()) return
        if (state.authorOnly != null) {
            load(ScrollTarget.Top, everyone) { source.page(state.tid, 1, null) }
        } else {
            var author: String? = null
            load(ScrollTarget.Top, { Author(author) }) {
                author = source.authorId(state.tid, state.posts)
                source.page(state.tid, 1, author)
            }
        }
    }

    /**
     * Shows only the posts of the author with [uid] and [name], from their first page, as 只看楼主 does for the
     * thread's author: one request, as the post tells their uid.
     */
    fun showOnly(uid: String, name: String) {
        val state = _state.value
        if (state.tid.isEmpty() || uid.isEmpty() || state.authorOnly == uid) return
        load(ScrollTarget.Top, { Author(uid, name) }) { source.page(state.tid, 1, uid) }
    }

    /** Puts [username] on the blacklist, one request, and tells the reader, who can take it back with [unblock]. */
    fun block(username: String) = authors.block(username)

    /** Takes [username] off the blacklist, one request. */
    fun unblock(username: String) = authors.unblock(username)

    /** Reads the warnings user [uid] got in this thread, to show them; a failure is a message. */
    fun showWarnings(uid: String) = authors.showWarnings(uid)

    fun closeWarnings() = authors.closeWarnings()

    /** The screen brought [UiState.scrollTo] into view. */
    fun scrolled() {
        _state.update { it.copy(scrollTo = null) }
    }

    /**
     * Loads the page after the loaded ones once the reader sees two-thirds of the way through the last of them, and
     * only while that page is the one shown, so never more than one page ahead of them.
     */
    private fun loadNextIfNear() {
        val state = _state.value
        val last = state.pages.lastOrNull() ?: return
        if (!showing || loadJob?.isActive == true || state.next != PageLoad.Idle || last.page >= state.lastPage || state.page != last.page) return
        val seen = last.posts.indexOfFirst { it.floor == lastInView }
        if (seen < 0 || seen < last.posts.size * 2 / 3) return
        loadBeside(last.page + 1, before = false)
    }

    /**
     * Loads page [number], just [before] the loaded pages or just after them, and adds it to them. A [check] for new
     * replies shows as [UiState.checking], and a failed one at the end of the thread.
     */
    private fun loadBeside(number: Int, before: Boolean, check: Boolean = false) {
        val state = _state.value
        if (check) _state.update { it.copy(checking = true) } else setLoad(before, PageLoad.Loading)
        val job = viewModelScope.launch {
            val got = try {
                source.page(state.tid, number, state.authorOnly)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (jumpTo?.first == number) jumpTo = null
                if (check) checkFailed() else setLoad(before, PageLoad.Failed(message(e)))
                _state.update { banner(it, e) }
                return@launch
            }
            val loaded = got.page
            got.savedAt?.let { loadedAt = minOf(loadedAt, it) }
            val jump = jumpTo?.takeIf { it.first == number }?.second
            if (jump != null) jumpTo = null
            _state.update {
                // For a page past its last, as when posts were deleted meanwhile, the forum gives its last page.
                val added = loaded.page == number
                val pages = if (!added) it.pages else {
                    // Deleted posts move the others to an earlier page, so the loaded pages can show some already.
                    val shown = it.posts.mapTo(HashSet(), Post::pid)
                    val page = LoadedPage(number, loaded.posts.filter { post -> post.pid !in shown })
                    if (before) listOf(page) + it.pages else it.pages + page
                }
                // A page after them that isn't there is the end; a page before them always is there, so it failed.
                val done = if (added || (!before && pages.last().page >= loaded.lastPage)) PageLoad.Idle else PageLoad.Failed("页面加载失败")
                val new = if (added) pages.first { p -> p.page == number }.posts.size else 0
                it.copy(
                    title = loaded.title ?: it.title,
                    fid = if (loaded.fid > 0) loaded.fid else it.fid,
                    lastPage = loaded.lastPage,
                    pages = pages,
                    previous = if (before) done else it.previous,
                    next = if (before) it.next else done,
                    scrollTo = if (jump != null && added) jump else it.scrollTo,
                    checked = if (before) it.checked else checked(loaded, if (check) new else 0, got.savedAt) ?: it.checked,
                    checking = if (check) false else it.checking,
                    offline = if (got.savedAt != null) loadedAt else it.offline,
                    unreachable = if (got.savedAt != null) got.down else it.unreachable,
                )
            }
            if (state.authorOnly == null && got.savedAt == null) threadUpdates.lastPageRead(loaded)
        }
        if (before) previousJob = job else nextJob = job
    }

    private fun setLoad(before: Boolean, load: PageLoad) {
        _state.update { if (before) it.copy(previous = load) else it.copy(next = load) }
    }

    private fun load(target: ScrollTarget, author: (() -> Author)? = null, fetch: suspend () -> SourcedPage) = loadAt(author = author) { target to fetch() }

    /**
     * Loads the page [fetch] gives, with what to bring into view on it, in place of the loaded pages. Pages of another
     * [author] than the loaded ones' show theirs only once they are in, so a failure leaves the loaded pages as they were.
     */
    private fun loadAt(jump: Pair<Int, ScrollTarget>? = null, author: (() -> Author)? = null, fetch: suspend () -> Pair<ScrollTarget, SourcedPage>) {
        // What was loading belongs to the pages this replaces.
        loadJob?.cancel()
        reloadJob?.cancel()
        previousJob?.cancel()
        nextJob?.cancel()
        jumping = jump
        jumpTo = null
        retry = { loadAt(jump, author, fetch) }
        _state.update { it.copy(loading = true, error = null, down = null, previous = PageLoad.Idle, next = PageLoad.Idle, checking = false) }
        loadJob = viewModelScope.launch {
            try {
                val (target, got) = fetch()
                val whose = author?.invoke()
                val page = got.page
                loadedAt = got.savedAt ?: clock()
                lastInView = 0
                page.tid?.let { loadSeenFloor(it) } // A link to a post comes without its thread.
                _state.update {
                    it.copy(
                        tid = page.tid ?: it.tid,
                        title = page.title ?: it.title,
                        fid = if (page.fid > 0) page.fid else it.fid,
                        page = page.page,
                        lastPage = page.lastPage,
                        pages = listOf(LoadedPage(page.page, page.posts)),
                        loading = false,
                        loggedOut = false,
                        scrollTo = target,
                        checked = checked(page, 0, got.savedAt),
                        offline = got.savedAt,
                        unreachable = got.down,
                        authorOnly = if (whose != null) whose.uid else it.authorOnly,
                        authorOnlyName = if (whose != null) whose.name else it.authorOnlyName,
                    )
                }
                if (_state.value.authorOnly == null && got.savedAt == null) threadUpdates.lastPageRead(page)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed(e)
            }
        }
    }

    private fun failed(e: Exception) {
        if (e is ForumException.NotLoggedIn) _state.update { it.copy(loading = false, loggedOut = true) }
        else _state.update { banner(it, e).copy(loading = false, error = message(e), down = errors.forumDown(e)) }
    }

    /**
     * Without a network, or when the forum can't be opened, for [e], the pages shown stay, and the banner says when
     * they were loaded; [state] as it is otherwise.
     */
    private fun banner(state: UiState, e: Exception): UiState = when {
        state.posts.isEmpty() -> state
        errors.offline -> state.copy(offline = loadedAt, unreachable = false)
        errors.forumDown(e) != null -> state.copy(offline = loadedAt, unreachable = true)
        else -> state
    }

    private fun message(e: Exception) = when {
        e is ForumException.Parse -> "页面加载失败"
        errors.offline -> "没有网络"
        else -> errors.format(e)
    }
}
