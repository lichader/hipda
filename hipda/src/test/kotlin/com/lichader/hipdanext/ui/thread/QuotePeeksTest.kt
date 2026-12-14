package com.lichader.hipdanext.ui.thread

import com.lichader.hipdanext.data.ForumErrorFormatter
import com.lichader.hipdanext.data.thread.SavedThreadPage
import com.lichader.hipdanext.data.thread.ThreadPageSource
import com.lichader.hipdanext.data.thread.ThreadRepository
import com.lichader.hipdanext.forum.parser.PageHeader
import com.lichader.hipdanext.forum.thread.Post
import com.lichader.hipdanext.forum.thread.ThreadPage
import com.lichader.hipdanext.forum.thread.Warnings
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuotePeeksTest {

    private val repository = FakeRepository()
    private val state = MutableStateFlow(UiState(tid = "100"))

    private fun TestScope.peeks() = QuotePeeks(this, state, ThreadPageSource(repository, ForumErrorFormatter { true })) { "失败" }

    @Test
    fun aPostOnAPageLoadedForAnEarlierQuoteShowsWithoutAsking() = runTest {
        val peeks = peeks()
        peeks.show("7-1", "100", from = "1-1")
        advanceUntilIdle()
        assertEquals("7-1", state.value.peek?.post?.pid)

        peeks.close()
        peeks.show("7-2", "100", from = "1-1")
        assertEquals("7-2", state.value.peek?.post?.pid)
        assertEquals(7, state.value.peek?.page)
        assertEquals("one request for both posts", listOf("post 7-1"), repository.calls)
    }

    @Test
    fun theFiveNewestPagesAreKept() = runTest {
        val peeks = peeks()
        for (page in 1..6) {
            peeks.show("$page-1", "100", from = "0-1")
            advanceUntilIdle()
        }
        assertNull("the oldest page is gone", peeks.pageHolding("1-1"))
        for (page in 2..6) assertNotNull(peeks.pageHolding("$page-2"))

        peeks.reset()
        assertNull("another thread keeps none", peeks.pageHolding("6-1"))
    }

    @Test
    fun aPostItsPageDoesNotHoldIsMissing() = runTest {
        val peeks = peeks()
        peeks.show("2-9", "100", from = "1-1")
        advanceUntilIdle()

        val peek = state.value.peek!!
        assertTrue(peek.missing)
        assertEquals("找不到这一楼，可能已被删除", peek.error)

        peeks.retry()
        advanceUntilIdle()
        assertEquals("asking again won't help", listOf("post 2-9"), repository.calls)
    }

    @Test
    fun aFailureIsTheMessageAndRetryAsksAgain() = runTest {
        val peeks = peeks()
        repository.failing = true
        peeks.show("2-1", "100", from = "1-1")
        advanceUntilIdle()
        assertEquals("失败", state.value.peek?.error)

        repository.failing = false
        peeks.retry()
        advanceUntilIdle()
        assertEquals("2-1", state.value.peek?.post?.pid)
        assertEquals(listOf("post 2-1", "post 2-1"), repository.calls)
    }

    /** Page n holds posts `n-1` and `n-2`. */
    private class FakeRepository : ThreadRepository {
        val calls = mutableListOf<String>()
        var failing = false

        private fun post(pid: String, floor: Int) = Post(
            pid = pid, floor = floor, time = "", uid = "1", author = "user",
            warned = false, status = null, signature = null, poll = null, parts = emptyList(),
        )

        override suspend fun pageOfPost(pid: String, tid: String?): ThreadPage {
            calls += "post $pid"
            if (failing) throw IllegalStateException("failed")
            val n = pid.substringBefore('-').toInt()
            return ThreadPage(
                tid = "100", fid = 2, title = "主题", page = n, lastPage = 9, posts = listOf(post("$n-1", 2 * n - 1), post("$n-2", 2 * n)),
                postsPerPage = 2, header = PageHeader(null, null, 0),
            )
        }

        override suspend fun page(tid: String, page: Int, authorId: String?): ThreadPage = throw UnsupportedOperationException()

        override suspend fun lastPage(tid: String): ThreadPage = throw UnsupportedOperationException()

        override suspend fun authorId(tid: String): String = throw UnsupportedOperationException()

        override suspend fun read(html: String, tid: String?): ThreadPage = throw UnsupportedOperationException()

        override suspend fun warnings(tid: String, uid: String): Warnings = throw UnsupportedOperationException()

        override suspend fun savedPage(tid: String, page: Int, authorId: String?): SavedThreadPage? = null

        override suspend fun savedLastPage(tid: String): SavedThreadPage? = null

        override suspend fun savedPageOfPost(pid: String, tid: String?): SavedThreadPage? = null
    }
}
