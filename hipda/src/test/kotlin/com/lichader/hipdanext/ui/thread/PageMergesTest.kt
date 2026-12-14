package com.lichader.hipdanext.ui.thread

import com.lichader.hipdanext.data.thread.SourcedPage
import com.lichader.hipdanext.forum.parser.PageHeader
import com.lichader.hipdanext.forum.thread.Post
import com.lichader.hipdanext.forum.thread.ThreadPage
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.Author
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.Check
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.LoadedPage
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.PageLoad
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.ScrollTarget
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageMergesTest {

    private fun post(pid: String) = Post(
        pid = pid, floor = 0, time = "", uid = "1", author = "user",
        warned = false, status = null, signature = null, poll = null, parts = emptyList(),
    )

    private fun threadPage(page: Int, lastPage: Int, vararg pids: String, tid: String? = "100", title: String? = "主题", fid: Int = 2) =
        ThreadPage(
            tid = tid, fid = fid, title = title, page = page, lastPage = lastPage, posts = pids.map(::post),
            postsPerPage = null, header = PageHeader(null, null, 0),
        )

    private fun loaded(page: Int, vararg pids: String) = LoadedPage(page, pids.map(::post))

    private val UiState.pids get() = pages.map { page -> page.page to page.posts.map(Post::pid) }

    // withPageAlone

    @Test
    fun aPageAloneTakesThePlaceOfTheLoadedOnes() {
        val state = UiState(tid = "100", title = "旧", pages = listOf(loaded(1, "a"), loaded(2, "b")), loading = true, loggedOut = true)
        val got = SourcedPage(threadPage(4, 9, "x", "y", tid = null, title = null, fid = 0))

        val new = state.withPageAlone(got, ScrollTarget.Top, whose = null, now = 5_000)

        assertEquals(listOf(4 to listOf("x", "y")), new.pids)
        assertEquals("a page without them keeps the thread and title", "100" to "旧", new.tid to new.title)
        assertEquals(0, new.fid)
        assertEquals(4 to 9, new.page to new.lastPage)
        assertEquals(false to false, new.loading to new.loggedOut)
        assertEquals(ScrollTarget.Top, new.scrollTo)
        assertNull("not the last page", new.checked)
        assertNull(new.offline)
    }

    @Test
    fun aPageAloneSetsTheAuthorOnlyWhenTold() {
        val state = UiState(authorOnly = "7", authorOnlyName = "名")
        val got = SourcedPage(threadPage(1, 1, "a"))

        val kept = state.withPageAlone(got, ScrollTarget.Top, whose = null, now = 0)
        assertEquals("7" to "名", kept.authorOnly to kept.authorOnlyName)

        val everyone = state.withPageAlone(got, ScrollTarget.Top, whose = Author(null), now = 0)
        assertEquals(null to null, everyone.authorOnly to everyone.authorOnlyName)
    }

    @Test
    fun theLastPageAloneIsCheckedNowOrWhenItWasSaved() {
        val page = threadPage(3, 3, "a")
        assertEquals(Check(5_000, 0), UiState().withPageAlone(SourcedPage(page), ScrollTarget.LastPost, null, now = 5_000).checked)

        val saved = UiState().withPageAlone(SourcedPage(page, savedAt = 1_000, down = true), ScrollTarget.LastPost, null, now = 5_000)
        assertEquals(Check(1_000, 0), saved.checked)
        assertEquals(1_000L, saved.offline)
        assertEquals(true, saved.unreachable)
    }

    // withPageReloaded

    @Test
    fun aReloadedPageTakesItsPlaceLessWhatAnotherPageShows() {
        val state = UiState(pages = listOf(loaded(1, "a", "b"), loaded(2, "c")), loading = true, checking = true)

        // Post b was deleted, so c moved to page 1.
        val new = state.withPageReloaded(1, threadPage(1, 2, "a", "c"), now = 5_000)

        assertEquals(listOf(1 to listOf("a"), 2 to listOf("c")), new.pids)
        assertEquals(false to false, new.loading to new.checking)
        assertNull("not the last page", new.checked)
    }

    @Test
    fun aReloadedLastPageCountsThePostsItAdds() {
        val state = UiState(pages = listOf(loaded(1, "a"), loaded(2, "b")))

        val new = state.withPageReloaded(2, threadPage(2, 2, "b", "c", "d"), now = 5_000)

        assertEquals(listOf(1 to listOf("a"), 2 to listOf("b", "c", "d")), new.pids)
        assertEquals(Check(5_000, 2), new.checked)
    }

    @Test
    fun anotherPageThanTheOneAskedForLeavesThePages() {
        val checked = Check(1_000, 1)
        val state = UiState(title = "旧", pages = listOf(loaded(3, "a")), lastPage = 3, checked = checked)

        val new = state.withPageReloaded(3, threadPage(2, 2, "x", title = "新"), now = 5_000)

        assertEquals(listOf(3 to listOf("a")), new.pids)
        assertEquals("新", new.title)
        assertEquals(2, new.lastPage)
        assertEquals("not the page asked for, but the last: a check", Check(5_000, 1), new.checked)
        assertEquals(checked, state.withPageReloaded(3, threadPage(2, 4, "x"), now = 5_000).checked)
    }

    // withPageBeside

    @Test
    fun aPageAfterIsAddedLessThePostsAlreadyShown() {
        val state = UiState(pages = listOf(loaded(1, "a", "b")), next = PageLoad.Loading)

        val new = state.withPageBeside(2, before = false, SourcedPage(threadPage(2, 5, "b", "c")), check = false, jump = null, loadedAt = 0, now = 5_000)

        assertEquals(listOf(1 to listOf("a", "b"), 2 to listOf("c")), new.pids)
        assertEquals(PageLoad.Idle, new.next)
        assertEquals(5, new.lastPage)
        assertNull(new.checked)
    }

    @Test
    fun aPageBeforeIsAddedInFront() {
        val state = UiState(pages = listOf(loaded(3, "c")), previous = PageLoad.Loading, next = PageLoad.Loading, checked = Check(1, 0))

        val new = state.withPageBeside(2, before = true, SourcedPage(threadPage(2, 3, "b")), check = false, jump = null, loadedAt = 0, now = 5_000)

        assertEquals(listOf(2 to listOf("b"), 3 to listOf("c")), new.pids)
        assertEquals(PageLoad.Idle, new.previous)
        assertEquals("the page after is left alone", PageLoad.Loading, new.next)
        assertEquals("a page before checks nothing", Check(1, 0), new.checked)
    }

    @Test
    fun aPagePastTheLastIsTheEndAfterButAFailureBefore() {
        val state = UiState(pages = listOf(loaded(3, "c")))
        // The forum gave its last page, 3, for page 4.
        val after = state.withPageBeside(4, before = false, SourcedPage(threadPage(3, 3, "c")), check = false, jump = null, loadedAt = 0, now = 5_000)
        assertEquals(listOf(3 to listOf("c")), after.pids)
        assertEquals(PageLoad.Idle, after.next)

        val before = state.withPageBeside(2, before = true, SourcedPage(threadPage(3, 3, "c")), check = false, jump = null, loadedAt = 0, now = 5_000)
        assertEquals(listOf(3 to listOf("c")), before.pids)
        assertEquals(PageLoad.Failed("页面加载失败"), before.previous)
    }

    @Test
    fun aJumpComesIntoViewOnlyWithThePage() {
        val state = UiState(pages = listOf(loaded(3, "c")))
        val target = ScrollTarget.Page(4)

        val added = state.withPageBeside(4, before = false, SourcedPage(threadPage(4, 4, "d")), check = false, jump = target, loadedAt = 0, now = 0)
        assertEquals(target, added.scrollTo)

        val notAdded = state.withPageBeside(4, before = false, SourcedPage(threadPage(3, 3, "c")), check = false, jump = target, loadedAt = 0, now = 0)
        assertNull(notAdded.scrollTo)
    }

    @Test
    fun aCheckCountsTheNewPostsOfTheLastPage() {
        val state = UiState(pages = listOf(loaded(1, "a")), checking = true)

        val new = state.withPageBeside(2, before = false, SourcedPage(threadPage(2, 2, "a", "b", "c")), check = true, jump = null, loadedAt = 0, now = 5_000)

        assertEquals(Check(5_000, 2), new.checked)
        assertEquals(false, new.checking)
        assertEquals(
            "without a check, nothing is new",
            Check(5_000, 0),
            state.withPageBeside(2, before = false, SourcedPage(threadPage(2, 2, "b")), check = false, jump = null, loadedAt = 0, now = 5_000).checked,
        )
    }

    @Test
    fun aPageFromTheDeviceShowsWhenThePagesWereLoaded() {
        val state = UiState(pages = listOf(loaded(1, "a")))

        val new = state.withPageBeside(
            2, before = false, SourcedPage(threadPage(2, 2, "b"), savedAt = 3_000, down = true), check = false, jump = null, loadedAt = 2_000, now = 5_000,
        )

        assertEquals(2_000L, new.offline)
        assertEquals(true, new.unreachable)
        assertEquals("checked when it was saved", Check(3_000, 0), new.checked)

        val fromForum = state.withPageBeside(2, before = false, SourcedPage(threadPage(2, 2, "b")), check = false, jump = null, loadedAt = 2_000, now = 5_000)
        assertNull(fromForum.offline)
    }
}
