package com.lichader.hipdanext.ui.thread

import com.lichader.hipdanext.data.thread.SourcedPage
import com.lichader.hipdanext.forum.thread.Post
import com.lichader.hipdanext.forum.thread.ThreadPage
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.Author
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.Check
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.LoadedPage
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.PageLoad
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.ScrollTarget
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.UiState

// How a page that came in goes into the thread screen's state: alone, in place of a loaded page, or beside them.

/** A [Check] at [time], with [added] posts the screen didn't have before, if [page] is the thread's last page. */
internal fun lastPageCheck(page: ThreadPage, added: Int, time: Long): Check? =
    if (page.page >= page.lastPage) Check(time, added) else null

/**
 * [got] in place of the loaded pages, with [target] to bring into view; [whose] posts it shows, if not the loaded
 * pages' author's. [now] is the time, for a page from the forum.
 */
internal fun UiState.withPageAlone(got: SourcedPage, target: ScrollTarget, whose: Author?, now: Long): UiState {
    val page = got.page
    return copy(
        tid = page.tid ?: tid,
        title = page.title ?: title,
        fid = if (page.fid > 0) page.fid else fid,
        page = page.page,
        lastPage = page.lastPage,
        pages = listOf(LoadedPage(page.page, page.posts)),
        loading = false,
        loggedOut = false,
        scrollTo = target,
        checked = lastPageCheck(page, 0, got.savedAt ?: now),
        offline = got.savedAt,
        unreachable = got.down,
        authorOnly = if (whose != null) whose.uid else authorOnly,
        authorOnlyName = if (whose != null) whose.name else authorOnlyName,
    )
}

/**
 * Loaded page [page] as [loaded] has it again, from the forum at [now]: its posts in its place, less any another
 * loaded page shows. A page other than the one asked for leaves the pages as they are.
 */
internal fun UiState.withPageReloaded(page: Int, loaded: ThreadPage, now: Long): UiState {
    val others = pages.filter { p -> p.page != page }.flatMapTo(HashSet()) { p -> p.posts.map(Post::pid) }
    val shown = posts.mapTo(HashSet(), Post::pid)
    return copy(
        title = loaded.title ?: title,
        fid = if (loaded.fid > 0) loaded.fid else fid,
        lastPage = loaded.lastPage,
        pages = if (loaded.page != page) pages else pages.map { p ->
            if (p.page == page) LoadedPage(page, loaded.posts.filter { post -> post.pid !in others }) else p
        },
        loading = false,
        loggedOut = false,
        checking = false,
        checked = lastPageCheck(loaded, loaded.posts.count { post -> post.pid !in shown }, now) ?: checked,
    )
}

/**
 * Page [number] as [got] brings it, just [before] the loaded pages or just after them. A [check] for new replies counts
 * the posts it adds; [jump] comes into view once it is in. [loadedAt] is when the oldest page shown was loaded, for a
 * page from the device, and [now] the time, for one from the forum.
 */
internal fun UiState.withPageBeside(
    number: Int,
    before: Boolean,
    got: SourcedPage,
    check: Boolean,
    jump: ScrollTarget?,
    loadedAt: Long,
    now: Long,
): UiState {
    val loaded = got.page
    // For a page past its last, as when posts were deleted meanwhile, the forum gives its last page.
    val added = loaded.page == number
    val merged = if (!added) pages else {
        // Deleted posts move the others to an earlier page, so the loaded pages can show some already.
        val shown = posts.mapTo(HashSet(), Post::pid)
        val page = LoadedPage(number, loaded.posts.filter { post -> post.pid !in shown })
        if (before) listOf(page) + pages else pages + page
    }
    // A page after them that isn't there is the end; a page before them always is there, so it failed.
    val done = if (added || (!before && merged.last().page >= loaded.lastPage)) PageLoad.Idle else PageLoad.Failed("页面加载失败")
    val new = if (added) merged.first { p -> p.page == number }.posts.size else 0
    return copy(
        title = loaded.title ?: title,
        fid = if (loaded.fid > 0) loaded.fid else fid,
        lastPage = loaded.lastPage,
        pages = merged,
        previous = if (before) done else previous,
        next = if (before) next else done,
        scrollTo = if (jump != null && added) jump else scrollTo,
        checked = if (before) checked else lastPageCheck(loaded, if (check) new else 0, got.savedAt ?: now) ?: checked,
        checking = if (check) false else checking,
        offline = if (got.savedAt != null) loadedAt else offline,
        unreachable = if (got.savedAt != null) got.down else unreachable,
    )
}
