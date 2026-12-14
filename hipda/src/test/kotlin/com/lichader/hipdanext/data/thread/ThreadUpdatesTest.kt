package com.lichader.hipdanext.data.thread

import com.lichader.hipdanext.forum.parser.PageHeader
import com.lichader.hipdanext.forum.thread.Post
import com.lichader.hipdanext.forum.thread.ThreadPage
import com.lichader.hipdanext.job.ThreadUpdatedEvent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThreadUpdatesTest {

    private val updates = ThreadUpdates()

    private fun page(page: Int = 3, lastPage: Int = 3, fid: Int = 2, tid: String? = "100", floors: List<Int> = listOf(5, 6)) = ThreadPage(
        tid = tid, fid = fid, title = "主题", page = page, lastPage = lastPage,
        posts = floors.map { Post("p$it", it, "", "1", "user", false, null, null, null, emptyList()) },
        postsPerPage = 2, header = PageHeader(null, null, 0),
    )

    @Test
    fun theLastPageTellsTheTitleAndReplyCount() = runTest {
        updates.lastPageRead(page())
        assertEquals(ThreadUpdatedEvent(2, "100", "主题", 5), updates.events.first())
    }

    @Test
    fun otherPagesTellNothing() = runTest {
        updates.lastPageRead(page(page = 2))
        updates.lastPageRead(page(fid = 0))
        updates.lastPageRead(page(tid = null))
        updates.lastPageRead(page(floors = emptyList()))
        assertNull(withTimeoutOrNull(1_000) { updates.events.first() })
    }
}
