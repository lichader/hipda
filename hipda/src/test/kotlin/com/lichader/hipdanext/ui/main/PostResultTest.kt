package com.lichader.hipdanext.ui.main

import com.lichader.hipdanext.async.PostHelper
import com.lichader.hipdanext.bean.PostBean
import com.lichader.hipdanext.db.Draft
import com.lichader.hipdanext.job.PostEvent
import com.lichader.hipdanext.ui.main.PostResult.Own
import com.lichader.hipdanext.ui.thread.ThreadRequest
import com.lichader.hipdanext.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the main screen does with each post's result. */
class PostResultTest {

    private val mode = PostHelper.MODE_NEW_THREAD

    private fun of(event: PostEvent) = PostResult.of(event, SESSION, forumId = 2)

    private fun deletion(fid: Int = 2, floor: Int = 1) = PostBean().apply {
        tid = "3000001"
        this.fid = fid
        this.floor = floor
        isDelete = true
    }

    @Test
    fun anotherScreensPostIsLeftToIt() {
        assertEquals(PostResult(), of(PostEvent(mode, "other", Constants.STATUS_SUCCESS, "发表成功!")))
        assertEquals(PostResult(), of(PostEvent(mode, null, Constants.STATUS_IN_PROGRESS)))
    }

    @Test
    fun aThreadOfTheForumShownDeletedAnywhereReloadsTheList() {
        assertEquals(PostResult(take = true, threadDeleted = true), of(PostEvent(mode, "other", Constants.STATUS_SUCCESS, postResult = deletion())))
        assertEquals("another forum's", PostResult(), of(PostEvent(mode, "other", Constants.STATUS_SUCCESS, postResult = deletion(fid = 6))))
        assertEquals("a reply's", PostResult(), of(PostEvent(mode, "other", Constants.STATUS_SUCCESS, postResult = deletion(floor = 2))))
        assertEquals("not deleted", PostResult(), of(PostEvent(mode, "other", Constants.STATUS_FAIL, postResult = deletion())))
    }

    @Test
    fun thisScreensPostsSayHowTheyWent() {
        assertEquals(PostResult(take = true, own = Own.Sending), of(PostEvent(mode, SESSION, Constants.STATUS_IN_PROGRESS)))
        val post = PostBean().apply {
            tid = "3000002"
            fid = 7
            subject = "新帖"
        }
        assertEquals(
            PostResult(take = true, own = Own.Posted("发表成功!", ThreadRequest("3000002", "新帖", 7))),
            of(PostEvent(mode, SESSION, Constants.STATUS_SUCCESS, "发表成功!", postResult = post)),
        )
        assertEquals(PostResult(take = true, own = Own.Posted("发表成功!", null)), of(PostEvent(mode, SESSION, Constants.STATUS_SUCCESS, "发表成功!")))
        assertEquals(PostResult(take = true, own = Own.Failed("标题过长")), of(PostEvent(mode, SESSION, Constants.STATUS_FAIL, "标题过长")))
    }

    @Test
    fun anExpiredSessionGoesBackToTheEditorAndAMaybeSentPostToTheCard() {
        val draft = Draft(mode, 6, null, null, 1, 0, null, null, "新帖", "内容", null, emptyList())
        assertEquals(
            PostResult(take = true, own = Own.SessionExpired(6)),
            of(PostEvent(mode, SESSION, Constants.STATUS_FAIL, "登录已过期", sessionExpired = true, draft = draft)),
        )
        assertEquals(
            "without its draft, it says why",
            PostResult(take = true, own = Own.Failed("登录已过期")),
            of(PostEvent(mode, SESSION, Constants.STATUS_FAIL, "登录已过期", sessionExpired = true)),
        )
        assertEquals(
            PostResult(take = true, own = Own.MaybeSent(9, mode, "论坛返回 502")),
            of(PostEvent(mode, SESSION, Constants.STATUS_FAIL, "论坛返回 502", maybeSentId = 9, maybeSentCause = "论坛返回 502")),
        )
    }

    private companion object {
        const val SESSION = "main-session"
    }
}
