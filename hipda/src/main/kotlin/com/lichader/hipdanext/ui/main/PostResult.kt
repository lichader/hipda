package com.lichader.hipdanext.ui.main

import com.lichader.hipdanext.job.PostEvent
import com.lichader.hipdanext.ui.thread.ThreadRequest
import com.lichader.hipdanext.utils.Constants

/** What the main screen does with a post's result. */
internal data class PostResult(
    /** The screen takes the event, so screens that start listening later don't hear it. */
    val take: Boolean = false,
    /** A thread of the forum shown was deleted from its page, beside the list or on its own screen. */
    val threadDeleted: Boolean = false,
    /** What a post sent from this screen came to; null for other screens' posts. */
    val own: Own? = null,
) {

    sealed interface Own {
        /** 正在发表... */
        data object Sending : Own

        /** The forum took it: [message] says so, the new thread opens, and the list loads again. */
        data class Posted(val message: String?, val thread: ThreadRequest?) : Own

        /** The session had expired: the new thread goes on in the editor, in forum [fid], with the login sheet over it. */
        data class SessionExpired(val fid: Int) : Own

        /** It may have gone out: the card asks before anything is sent again. */
        data class MaybeSent(val id: Long, val mode: Int, val cause: String) : Own

        data class Failed(val message: String?) : Own
    }

    companion object {

        /** [event]'s result for the main screen of session [sessionId] while it shows forum [forumId]. */
        fun of(event: PostEvent, sessionId: String, forumId: Int): PostResult {
            val post = event.postResult
            // Once, and only if the forum deleted it.
            val deleted = post != null && post.isDelete && post.fid == forumId && post.floor == 1 && event.status == Constants.STATUS_SUCCESS
            if (event.sessionId != sessionId) return PostResult(take = deleted, threadDeleted = deleted)
            val draft = event.draft
            val unsentId = event.maybeSentId
            val own = when {
                event.status == Constants.STATUS_IN_PROGRESS -> Own.Sending
                event.status == Constants.STATUS_SUCCESS ->
                    Own.Posted(event.message, post?.let { ThreadRequest(it.tid.orEmpty(), it.subject.orEmpty(), it.fid) })
                event.sessionExpired && draft != null -> Own.SessionExpired(draft.fid)
                unsentId != null -> Own.MaybeSent(unsentId, event.mode, event.maybeSentCause.orEmpty())
                else -> Own.Failed(event.message)
            }
            return PostResult(take = true, threadDeleted = deleted, own = own)
        }
    }
}
