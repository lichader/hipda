package com.lichader.hipda.data.thread

import com.lichader.hipda.async.StickyEvents
import com.lichader.hipda.forum.thread.ThreadPage
import com.lichader.hipda.job.ThreadUpdatedEvent
import com.lichader.hipda.utils.HiUtils
import javax.inject.Inject
import javax.inject.Singleton

/** A thread's new title and reply count, read from its last page, for the thread lists. */
@Singleton
class ThreadUpdates @Inject constructor() : StickyEvents<ThreadUpdatedEvent>() {

    /** Tells the thread lists the thread's title and reply count, if [page] is its last page, of a known forum. */
    fun lastPageRead(page: ThreadPage) {
        val last = page.posts.lastOrNull() ?: return
        val tid = page.tid ?: return
        if (page.page != page.lastPage || !HiUtils.isForumValid(page.fid)) return
        send(ThreadUpdatedEvent(page.fid, tid, page.title, last.floor - 1))
    }
}
