package com.lichader.hipdanext.ui.thread

import com.lichader.hipdanext.data.thread.SourcedPage
import com.lichader.hipdanext.data.thread.ThreadPageSource
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.Peek
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The quoted floor shown over the thread ([UiState.peek]), for the thread screen's [state]. A post that is loaded, or
 * on a page loaded for an earlier quote, shows at once; any other loads its page, one request and no more, which is
 * kept, so going back to one of its posts asks nothing. A failure is [message]'s text.
 */
internal class QuotePeeks(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<UiState>,
    private val source: ThreadPageSource,
    private val message: (Exception) -> String,
) {

    /** Pages loaded only to show a quoted floor, the newest last. */
    private val pages = ArrayDeque<SourcedPage>()

    /** Loads the page of the quoted floor shown. */
    private var job: Job? = null

    /** Another thread opens: what was on its way, and the pages loaded, belong to the thread shown before. */
    fun reset() {
        job?.cancel()
        pages.clear()
    }

    /**
     * Shows post [pid] of thread [tid] over the thread without moving the reader; [from] is the post holding the
     * quote, or null for a quote in the quoted floor itself.
     */
    fun show(pid: String, tid: String, from: String?) {
        val shown = state.value.peek
        if (shown?.pid == pid && (shown.loading || shown.post != null)) return // Already showing, or on its way.
        job?.cancel()
        val origin = if (from != null) from to pid else shown?.from to shown?.fromQuote
        val current = state.value
        val loaded = current.pages.firstNotNullOfOrNull { page -> page.posts.firstOrNull { it.pid == pid }?.let { it to page.page } }
        // In 只看楼主 the loaded pages are the author's, whose numbers aren't the thread's.
        val found = loaded?.let { (post, page) -> post to if (current.authorOnly == null) page else 0 }
            ?: pageHolding(pid)?.page?.let { page -> page.posts.first { it.pid == pid } to page.page }
        state.update { it.copy(peek = Peek(pid, tid, origin.first, origin.second, found?.first, found?.second ?: 0)) }
        if (found == null) load()
    }

    /** Loads the quoted floor's page again, after it failed. */
    fun retry() {
        val peek = state.value.peek ?: return
        if (peek.error != null && !peek.missing) load()
    }

    /** Closes the quoted floor; the reader is where they were. */
    fun close() {
        job?.cancel()
        state.update { it.copy(peek = null) }
    }

    /** The newest page loaded for a quoted floor that holds post [pid]; null if none does. */
    fun pageHolding(pid: String): SourcedPage? = pages.lastOrNull { got -> got.page.posts.any { it.pid == pid } }

    private fun load() {
        val peek = state.value.peek ?: return
        state.update { it.copy(peek = peek.copy(error = null)) }
        job = scope.launch {
            val got = try {
                source.pageOfPost(peek.pid, peek.tid.ifEmpty { null })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update { if (it.peek?.pid == peek.pid) it.copy(peek = it.peek.copy(error = message(e))) else it }
                return@launch
            }
            val page = got.page
            pages.removeAll { it.page.tid == page.tid && it.page.page == page.page }
            pages.addLast(got)
            while (pages.size > PEEK_PAGES) pages.removeFirst()
            val post = page.posts.firstOrNull { it.pid == peek.pid }
            state.update {
                if (it.peek?.pid != peek.pid) it
                else it.copy(
                    peek = it.peek.copy(
                        post = post, page = page.page, error = if (post == null) "找不到这一楼，可能已被删除" else null, missing = post == null,
                    ),
                )
            }
        }
    }
}

/** How many pages loaded for quoted floors are kept. */
private const val PEEK_PAGES = 5
