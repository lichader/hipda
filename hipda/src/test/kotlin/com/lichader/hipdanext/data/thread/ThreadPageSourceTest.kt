package com.lichader.hipdanext.data.thread

import com.lichader.hipdanext.data.ForumErrorFormatter
import com.lichader.hipdanext.forum.ForumException
import com.lichader.hipdanext.forum.parser.PageHeader
import com.lichader.hipdanext.forum.thread.Post
import com.lichader.hipdanext.forum.thread.ThreadPage
import com.lichader.hipdanext.forum.thread.Warnings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class ThreadPageSourceTest {

    private val repository = FakeRepository()

    /** Whether the phone has a network. */
    private var connected = true

    private val source = ThreadPageSource(repository, ForumErrorFormatter { connected })

    @Test
    fun withANetworkThePageComesFromTheForum() = runTest {
        repository.saved[2] = 1_000

        val got = source.page("100", 2, null)

        assertEquals(2, got.page.page)
        assertNull("not from the device", got.savedAt)
        assertFalse(got.down)
        assertEquals(listOf("page 100 2 null"), repository.calls)
    }

    @Test
    fun withoutANetworkThePageComesFromTheDeviceAskingNothing() = runTest {
        connected = false
        repository.saved[2] = 1_000

        val got = source.page("100", 2, null)

        assertEquals(2, got.page.page)
        assertEquals(1_000L, got.savedAt)
        assertFalse("no network isn't the forum being down", got.down)
        assertEquals(listOf("saved 100 2 null"), repository.calls)
    }

    @Test
    fun withoutANetworkAPageNeverSavedIsTheNoNetworkFailure() = runTest {
        connected = false
        try {
            source.lastPage("100")
            fail("no page")
        } catch (e: ForumException.Network) {
            assertEquals("No network", e.cause.message)
        }
        assertEquals("nothing asked of the forum", listOf("saved last 100"), repository.calls)
    }

    @Test
    fun whenTheForumIsDownTheSavedPageShowsOnceTheRequestFailed() = runTest {
        repository.error = ForumException.Timeout(IOException("timeout"))
        repository.saved[3] = 2_000

        val got = source.pageOfPost("3-1", "100")

        assertEquals(3, got.page.page)
        assertEquals(2_000L, got.savedAt)
        assertTrue(got.down)
        assertEquals("one request, then the device", listOf("post 3-1", "saved post 3-1"), repository.calls)
    }

    @Test
    fun whenTheForumIsDownWithNothingSavedTheFailureStays() = runTest {
        val error = ForumException.Http(502, "Bad Gateway")
        repository.error = error
        try {
            source.page("100", 1, null)
            fail("no page")
        } catch (e: ForumException) {
            assertSame(error, e)
        }
    }

    @Test
    fun otherFailuresDoNotReadTheDevice() = runTest {
        val error = ForumException.Parse("bad page")
        repository.error = error
        repository.saved[1] = 1_000
        try {
            source.page("100", 1, null)
            fail("no page")
        } catch (e: ForumException) {
            assertSame(error, e)
        }
        assertEquals(listOf("page 100 1 null"), repository.calls)
    }

    @Test
    fun theThreadAuthorComesFromTheForumWithANetwork() = runTest {
        assertEquals("300", source.authorId("100", listOf(post(1, uid = "200"))))
        assertEquals(listOf("author 100"), repository.calls)
    }

    @Test
    fun withoutANetworkTheThreadAuthorIsTheFirstPostsAuthor() = runTest {
        connected = false
        assertEquals("from the loaded first post", "200", source.authorId("100", listOf(post(1, uid = "200"), post(2, uid = "201"))))
        assertEquals(emptyList<String>(), repository.calls)

        repository.saved[1] = 1_000
        assertEquals("from the first page kept on the device", "1", source.authorId("100", listOf(post(3, uid = "203"))))
        assertEquals(listOf("saved 100 1 null"), repository.calls)
    }

    @Test
    fun withoutANetworkOrAFirstPostTheThreadAuthorIsTheNoNetworkFailure() = runTest {
        connected = false
        try {
            source.authorId("100", emptyList())
            fail("no author")
        } catch (_: ForumException.Network) {
        }
        assertEquals(listOf("saved 100 1 null"), repository.calls)
    }

    private fun post(floor: Int, uid: String = "$floor") = Post(
        pid = "p$floor", floor = floor, time = "", uid = uid, author = "user",
        warned = false, status = null, signature = null, poll = null, parts = emptyList(),
    )

    private inner class FakeRepository : ThreadRepository {
        val calls = mutableListOf<String>()
        var error: Exception? = null

        /** Pages kept on the device, and when they were saved. */
        val saved = mutableMapOf<Int, Long>()

        private fun page(n: Int) = ThreadPage(
            tid = "100", fid = 2, title = "主题", page = n, lastPage = 3, posts = listOf(post((n - 1) * 2 + 1), post((n - 1) * 2 + 2)),
            postsPerPage = 2, header = PageHeader(null, null, 0),
        )

        private fun request(call: String, n: Int): ThreadPage {
            calls += call
            error?.let { throw it }
            return page(n)
        }

        override suspend fun page(tid: String, page: Int, authorId: String?) = request("page $tid $page $authorId", page)

        override suspend fun lastPage(tid: String) = request("last $tid", 3)

        override suspend fun pageOfPost(pid: String, tid: String?) = request("post $pid", pid.substringBefore('-').toInt())

        override suspend fun authorId(tid: String): String {
            calls += "author $tid"
            return "300"
        }

        override suspend fun read(html: String, tid: String?): ThreadPage = throw UnsupportedOperationException()

        override suspend fun warnings(tid: String, uid: String): Warnings = throw UnsupportedOperationException()

        override suspend fun savedPage(tid: String, page: Int, authorId: String?): SavedThreadPage? {
            calls += "saved $tid $page $authorId"
            return saved[page]?.let { SavedThreadPage(page(page), it) }
        }

        override suspend fun savedLastPage(tid: String): SavedThreadPage? {
            calls += "saved last $tid"
            return saved.keys.maxOrNull()?.let { SavedThreadPage(page(it), saved.getValue(it)) }
        }

        override suspend fun savedPageOfPost(pid: String, tid: String?): SavedThreadPage? {
            calls += "saved post $pid"
            return pid.substringBefore('-').toInt().let { n -> saved[n]?.let { SavedThreadPage(page(n), it) } }
        }
    }
}
