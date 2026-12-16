package com.lichader.hipdanext.ui.main

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lichader.hipdanext.forum.lists.SavedThreads
import com.lichader.hipdanext.ui.thread.ThreadRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** What the main screen keeps in its saved instance state comes back as it was. */
// Robolectric, for Bundle.
@RunWith(AndroidJUnit4::class)
class MainScreenSavedTest {

    private fun roundTrip(saved: MainScreenSaved) = MainScreenSaved.from(Bundle().also(saved::writeTo))

    @Test
    fun everythingKeptComesBack() {
        val saved = MainScreenSaved(
            sessionId = "session-1",
            loggedOut = true,
            forumId = 2,
            typeId = "5",
            page = Destination.Messages,
            savedList = SavedThreads.ATTENTION,
            messageList = MessageList.Notices,
            searching = true,
            myPosts = MyPosts.Replies,
            allHistory = true,
            draftsOpen = true,
            searchQuery = SearchResults("路由器", fullText = true, allForums = true, fromLink = true),
            overScreen = true,
            smsDialog = SmsDialog("user_2", "你好"),
            openThread = ThreadRequest("3000001", "帖子", 2, "200002"),
        )

        assertEquals(saved, roundTrip(saved))
    }

    @Test
    fun whatIsNotOpenStaysClosed() {
        val saved = MainScreenSaved(
            "session-1", false, 2, "", Destination.Forums, SavedThreads.FAVORITES, MessageList.Sms, false, null, false, false,
            SearchResults(), false, null, null,
        )

        val back = roundTrip(saved)

        assertEquals(saved, back)
        assertNull(back.myPosts)
        assertNull(back.smsDialog)
        assertNull(back.openThread)
    }

    @Test
    fun onlyWhatWasTypedIsKeptOfAMessageAndAThread() {
        val saved = MainScreenSaved(
            "session-1", false, 2, "", Destination.Messages, SavedThreads.FAVORITES, MessageList.Sms, false, null, false, false,
            SearchResults(), false,
            smsDialog = SmsDialog("user_2", "你好", sending = true),
            openThread = ThreadRequest("3000001", "帖子", 2, "200002", page = 3, pid = "9"),
        )

        val back = roundTrip(saved)

        assertEquals("a message being sent is not sent again by itself", SmsDialog("user_2", "你好"), back.smsDialog)
        assertEquals(ThreadRequest("3000001", "帖子", 2, "200002"), back.openThread)
    }
}
