package com.lichader.hipdanext.ui

import android.content.Intent
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lichader.hipdanext.R
import com.lichader.hipdanext.async.PostHelper
import com.lichader.hipdanext.ui.main.MainScreenActivity
import com.lichader.hipdanext.ui.thread.ThreadScreenActivity
import com.lichader.hipdanext.utils.Constants
import com.lichader.hipdanext.utils.HiUtils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/** Forum links and the app's own intents become the screen to open, and that screen opens with its arguments. */
@RunWith(AndroidJUnit4::class)
class FragmentUtilsTest {

    private val forum = "https://www.4d4y.com/forum/"

    private val controller = Robolectric.buildActivity(FragmentActivity::class.java).setup()
    private val activity: FragmentActivity get() = controller.get()

    @After
    fun tearDown() {
        controller.pause().stop().destroy()
    }

    private fun link(url: String) = FragmentUtils.parseUrl(url)

    @Test
    fun aForumLinkOpensAForumTheAppKnows() {
        assertEquals(FragmentArgs.Forum(2), link(forum + "forumdisplay.php?fid=2"))
        assertEquals(FragmentArgs.Forum(6), link(forum + "forumdisplay.php?fid=6&page=3"))
        assertNull(link(forum + "forumdisplay.php?fid=999"))
        assertNull(link(forum + "forumdisplay.php?fid=0"))
        assertNull(link(forum + "forumdisplay.php?fid=abc"))
        assertNull(link(forum + "forumdisplay.php?page=2"))
    }

    @Test
    fun aThreadLinkOpensTheThreadAtItsPage() {
        assertEquals(FragmentArgs.Thread("3000001"), link(forum + "viewthread.php?tid=3000001"))
        assertEquals(FragmentArgs.Thread("3000001", page = 4), link(forum + "viewthread.php?tid=3000001&extra=&page=4"))
        assertEquals(FragmentArgs.Thread("3000001"), link(forum + "viewthread.php?tid=3000001&page=0"))
        assertEquals(FragmentArgs.Thread("3000001"), link(forum + "viewthread.php?tid=3000001&page=x"))
        assertNull(link(forum + "viewthread.php?tid=0"))
        assertNull(link(forum + "viewthread.php?tid=x"))
        assertNull(link(forum + "viewthread.php?page=2"))
    }

    @Test
    fun aRedirectOpensTheLastPostOrAPost() {
        assertEquals(
            FragmentArgs.Thread("3000001", ThreadScreenActivity.LAST_PAGE, ThreadScreenActivity.LAST_FLOOR_OF_PAGE),
            link(forum + "redirect.php?tid=3000001&goto=lastpost"),
        )
        assertEquals(
            FragmentArgs.Thread("3000001", postId = "5000001"),
            link(forum + "redirect.php?goto=findpost&ptid=3000001&pid=5000001"),
        )
        assertNull(link(forum + "redirect.php?tid=0&goto=lastpost"))
        assertNull(link(forum + "redirect.php?goto=findpost&ptid=3000001"))
        assertNull(link(forum + "redirect.php?goto=findpost&pid=5000001"))
        assertNull(link(forum + "redirect.php?goto=nextnewset&tid=3000001"))
        assertNull(link(forum + "redirect.php?tid=3000001"))
        assertNull(link(forum + "redirect.php?tid=3000001&goto="))
    }

    @Test
    fun aPostLinkOpensThePost() {
        assertEquals(FragmentArgs.Thread(null, postId = "5000001"), link(forum + "gotopost.php?pid=5000001"))
        assertNull(link(forum + "gotopost.php?pid=0"))
        assertNull(link(forum + "gotopost.php"))
    }

    @Test
    fun aSpaceLinkOpensTheUser() {
        assertEquals(FragmentArgs.UserInfo("200001"), link(forum + "space.php?uid=200001"))
        assertEquals(FragmentArgs.UserInfo("200001"), link(forum + "space.php?action=viewpro&uid=200001"))
        assertNull(link(forum + "space.php?uid=x"))
        assertNull(link(forum + "space.php?username=someone"))
    }

    @Test
    fun aSearchLinkOpensAUsersThreads() {
        assertEquals(FragmentArgs.UserThreads("200001"), link(forum + "search.php?srchuid=200001"))
        // The address the app itself and the forum's profile page use.
        assertEquals(FragmentArgs.UserThreads("200001"), link(forum + "search.php?srchfid=all&srchfrom=0&searchsubmit=yes&srchuid=200001"))
        assertNull(link(forum + "search.php?srchuid="))
        assertNull(link(forum + "search.php?srchuid=0"))
        assertNull(link(forum + "search.php?srchuid=x"))
        assertNull(link(forum + "search.php?srchuid=-1"))
        assertNull(link(forum + "search.php?srchuid=%20200001"))
        assertNull(link(forum + "search.php?srchuid=99999999999"))
    }

    @Test
    fun aSearchLinkSendsItsWordsAsIfTyped() {
        // GBK, as the forum writes its links.
        assertEquals(FragmentArgs.SearchFor("你好", false), link(forum + "search.php?srchtxt=%C4%E3%BA%C3&searchsubmit=yes"))
        // UTF-8, as a browser may.
        assertEquals(FragmentArgs.SearchFor("你好", false), link(forum + "search.php?srchtxt=%E4%BD%A0%E5%A5%BD"))
        // Written out.
        assertEquals(FragmentArgs.SearchFor("你好", false), link(forum + "search.php?srchtxt=你好"))
        assertEquals(FragmentArgs.SearchFor("iPhone 16", true), link(forum + "search.php?srchtype=fulltext&srchtxt=iPhone+16&searchsubmit=true"))
        assertEquals(FragmentArgs.SearchFor("a b", false), link(forum + "search.php?srchtype=title&srchtxt=+a%20b+"))
        // The address the app's own search sends.
        assertEquals(
            FragmentArgs.SearchFor("手机", false),
            link(
                forum + "search.php?srchtype=title&srchtxt=%CA%D6%BB%FA&searchsubmit=true&st=on&srchuname=&srchfilter=all" +
                    "&srchfrom=0&before=&orderby=lastpost&ascdesc=desc&srchfid%5B0%5D=2",
            ),
        )
        assertEquals(FragmentArgs.SearchFor("x", false), link(forum + "search.php?srchtxt=x#top"))
    }

    @Test
    fun otherSearchLinksStayInTheBrowser() {
        // Results by their ID are only the searcher's.
        assertNull(link(forum + "search.php?searchid=1234&orderby=lastpost&ascdesc=desc&searchsubmit=yes"))
        assertNull(link(forum + "search.php?searchid=1234&srchuid=200001"))
        assertNull(link(forum + "search.php?srchtxt=x&searchid=1234"))
        // By an author's name, which the app doesn't search.
        assertNull(link(forum + "search.php?srchtxt=x&srchuname=someone"))
        // 今日新帖's address, and no words.
        assertNull(link(forum + "search.php?srchfrom=86400&searchsubmit=yes"))
        assertNull(link(forum + "search.php"))
        assertNull(link(forum + "search.php?srchtxt="))
        assertNull(link(forum + "search.php?srchtxt=+%20+"))
        // Broken, or neither UTF-8 nor GBK.
        assertNull(link(forum + "search.php?srchtxt=%zz"))
        assertNull(link(forum + "search.php?srchtxt=%C4"))
        assertNull(link(forum + "search.php?srchtxt=%FF%FF"))
    }

    @Test
    fun aMessagesLinkOpensMessagesOrAConversation() {
        assertEquals(FragmentArgs.Sms, link(forum + "pm.php"))
        assertEquals(FragmentArgs.Sms, link(forum + "pm.php?filter=privatepm"))
        assertEquals(FragmentArgs.SmsDetail("200001", null), link(forum + "pm.php?uid=200001"))
        assertEquals(FragmentArgs.SmsDetail("200001", null), link(forum + "pm.php?daterange=5&uid=200001#new"))
        assertNull(link(forum + "pm.php?uid="))
        assertNull(link(forum + "pm.php?uid=0"))
        assertNull(link(forum + "pm.php?uid=x"))
        assertNull(link(forum + "pm.php?uid=99999999999"))
    }

    @Test
    fun aMessagesActionStaysInTheBrowser() {
        for (action in listOf("send", "new", "addblack", "delblack", "viewblack", "del")) {
            assertNull(action, link(forum + "pm.php?action=$action"))
            assertNull(action, link(forum + "pm.php?action=$action&uid=200001"))
            assertNull(action, link(forum + "pm.php?uid=200001&action=$action"))
        }
        assertNull(link(forum + "pm.php?action="))
    }

    @Test
    fun aNoticesLinkOpensTheNotices() {
        assertEquals(FragmentArgs.ThreadNotify, link(forum + "notice.php"))
        assertEquals(FragmentArgs.ThreadNotify, link(forum + "notice.php?filter=threads"))
        assertNull(link(forum + "notice.php?action=x"))
    }

    @Test
    fun aMyLinkOpensTheUsersListsAndSavedThreads() {
        assertEquals(FragmentArgs.MyThreads, link(forum + "my.php?item=threads"))
        assertEquals(FragmentArgs.MyThreads, link(forum + "my.php?item=threads&page=2"))
        assertEquals(FragmentArgs.MyReplies, link(forum + "my.php?item=posts"))
        assertEquals(FragmentArgs.Favorite, link(forum + "my.php?item=favorites"))
        assertEquals(FragmentArgs.Favorite, link(forum + "my.php?item=favorites&type=thread"))
        assertEquals(FragmentArgs.Attention, link(forum + "my.php?item=attention"))
        assertEquals(FragmentArgs.Attention, link(forum + "my.php?item=attention&type=thread"))
    }

    @Test
    fun otherMyLinksStayInTheBrowser() {
        // Adding or removing a favorite.
        assertNull(link(forum + "my.php?item=favorites&action=add&tid=3000001"))
        assertNull(link(forum + "my.php?item=attention&action=remove&tid=3000001"))
        assertNull(link(forum + "my.php?action=add&item=threads"))
        // Favorite forums, and lists the app doesn't have.
        assertNull(link(forum + "my.php?item=favorites&type=forum"))
        assertNull(link(forum + "my.php?item=buddylist"))
        assertNull(link(forum + "my.php?item="))
        assertNull(link(forum + "my.php"))
    }

    @Test
    fun theListLinksAreTheForumsOnly() {
        for (page in listOf("search.php?srchuid=200001", "search.php?srchtxt=x", "pm.php", "pm.php?uid=200001", "notice.php", "my.php?item=threads")) {
            assertNull(page, link("https://example.invalid/forum/$page"))
            assertNull(page, link("https://4d4y.com/forum/$page"))
            assertNull(page, link("https://www.4d4y.com/$page"))
            assertNull(page, link("https://www.4d4y.com/forum/x$page"))
        }
    }

    @Test
    fun aLinkIsTheForumsWhenItHasTheDomainAfterADot() {
        assertEquals(FragmentArgs.Thread("1"), link("http://img02.4d4y.com/forum/viewthread.php?tid=1"))
        // Only ".4d4y.com/forum/" counts, so the bare domain is not taken for the forum.
        assertNull(link("https://4d4y.com/forum/viewthread.php?tid=1"))
        assertNull(link("https://example.invalid/forum/viewthread.php?tid=1"))
        assertNull(link("https://www.4d4y.com/viewthread.php?tid=1"))
        assertNull(link(forum + "index.php"))
        assertNull(link(""))
    }

    @Test
    fun aForumIdWithSpacesFailsAsBefore() {
        // isValidId reads " 2" as 2, but the forum id itself is read without trimming.
        assertThrows(NumberFormatException::class.java) { FragmentUtils.parseUrl(forum + "forumdisplay.php?fid= 2") }
    }

    private fun intent(action: String?) = Intent(action)

    @Test
    fun theAppsOwnIntentsOpenTheirPages() {
        for ((action, place) in listOf(
            Constants.INTENT_SMS to FragmentArgs.Sms,
            Constants.INTENT_SEARCH to FragmentArgs.Search,
            Constants.INTENT_FAVORITE to FragmentArgs.Favorite,
            Constants.INTENT_NEW_THREAD to FragmentArgs.NewThread(),
            Constants.INTENT_NEW_POSTS to FragmentArgs.NewPosts,
        )) {
            assertEquals(action, place, FragmentUtils.parse(intent(action)))
        }
        assertNull(FragmentUtils.parse(null))
        assertNull(FragmentUtils.parse(intent(null)))
        assertNull(FragmentUtils.parse(intent(Intent.ACTION_VIEW)))
    }

    @Test
    fun aLinkIntentOpensWhatTheLinkNames() {
        val args = FragmentUtils.parse(Intent(Intent.ACTION_VIEW, Uri.parse(forum + "viewthread.php?tid=3000001&page=2")))
        assertEquals(FragmentArgs.Thread("3000001", page = 2), args)
        // The app's own action wins over a link.
        assertEquals(FragmentArgs.Sms, FragmentUtils.parse(Intent(Constants.INTENT_SMS, Uri.parse(forum + "viewthread.php?tid=1"))))
    }

    private fun notification(sms: Int?, threads: Int?, uid: String?, username: String?) = Intent(Constants.INTENT_NOTIFICATION).apply {
        sms?.let { putExtra(Constants.EXTRA_SMS_COUNT, it) }
        threads?.let { putExtra(Constants.EXTRA_THREAD_COUNT, it) }
        uid?.let { putExtra(Constants.EXTRA_UID, it) }
        username?.let { putExtra(Constants.EXTRA_USERNAME, it) }
    }

    @Test
    fun aNotificationOpensTheConversationTheMessagesOrTheNotices() {
        assertEquals(FragmentArgs.SmsDetail("200001", "someone"), FragmentUtils.parse(notification(1, 0, "200001", "someone")))

        assertEquals(FragmentArgs.Sms, FragmentUtils.parse(notification(1, 0, "200001", "")))
        assertEquals(FragmentArgs.Sms, FragmentUtils.parse(notification(1, 0, "x", "someone")))
        assertEquals(FragmentArgs.Sms, FragmentUtils.parse(notification(2, 3, "200001", "someone")))
        assertEquals(FragmentArgs.ThreadNotify, FragmentUtils.parse(notification(0, 3, null, null)))
        assertEquals(FragmentArgs.ThreadNotify, FragmentUtils.parse(notification(null, 1, null, null)))
        assertNull(FragmentUtils.parse(notification(0, 0, null, null)))
        assertNull(FragmentUtils.parse(notification(null, null, null, null)))
    }

    @Test
    fun aThreadOpensWithItsPageFloorAndPost() {
        FragmentUtils.showThreadActivity(activity, false, "3000001", "标题", 3, 0, "5000001")

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(ThreadScreenActivity::class.java.name, started.component?.className)
        assertEquals("3000001", started.getStringExtra("tid"))
        assertEquals("标题", started.getStringExtra("title"))
        assertEquals(3, started.getIntExtra("page", 0))
        assertEquals("5000001", started.getStringExtra("pid"))
        assertFalse(started.getBooleanExtra("last_post", true))
    }

    @Test
    fun aUserOpensWithTheirUidAndName() {
        FragmentUtils.showUserInfoActivity(activity, true, "200001", "someone")

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(UserInfoActivity::class.java.name, started.component?.className)
        assertEquals("200001", started.getStringExtra(UserInfoActivity.ARG_UID))
        assertEquals("someone", started.getStringExtra(UserInfoActivity.ARG_USERNAME))
    }

    @Test
    fun aConversationOpensWithItsUidAndAuthor() {
        FragmentUtils.showSmsActivity(activity, false, "200001", "someone")

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(SmsActivity::class.java.name, started.component?.className)
        assertEquals("200001", started.getStringExtra(SmsActivity.ARG_UID))
        assertEquals("someone", started.getStringExtra(SmsActivity.ARG_AUTHOR))
    }

    @Test
    fun aNewThreadOpensTheEditorForTheForum() {
        FragmentUtils.showNewPostActivity(activity, 6, "session")

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(PostActivity::class.java.name, started.component?.className)
        assertEquals(PostHelper.MODE_NEW_THREAD, started.getIntExtra(PostActivity.ARG_MODE_KEY, -1))
        assertEquals(6, started.getIntExtra(PostActivity.ARG_FID_KEY, -1))
        assertEquals("session", started.getStringExtra(PostActivity.ARG_PARENT_ID))
    }

    @Test
    fun aReplyOpensTheEditorWithItsArguments() {
        val expected = PostActivity.args(PostHelper.MODE_QUOTE_POST, "session", 2, "3000001", 4, "5000001", 7, "someone", "text", "quote")
        FragmentUtils.showPostActivity(activity, expected)

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(PostActivity::class.java.name, started.component?.className)
        assertEquals(expected.keySet(), started.extras!!.keySet())
        for (key in expected.keySet()) {
            @Suppress("DEPRECATION")
            assertEquals(key, expected.get(key), started.extras!!.get(key))
        }
    }

    @Test
    fun aScreenSlidesInUnlessItSkipsThatForTheOpeningAnimation() {
        // ActivityOptions' own key for the enter animation.
        val enter = "android:activity.animEnterRes"
        assertEquals(R.anim.activity_open_enter, FragmentUtils.getAnimBundle(activity, true)!!.getInt(enter))
        assertEquals(R.anim.slide_in_right, FragmentUtils.getAnimBundle(activity, false)!!.getInt(enter))
    }

    @Test
    fun showOpensTheScreenTheArgumentsName() {
        FragmentUtils.show(activity, FragmentUtils.parseUrl(forum + "viewthread.php?tid=3000001"))
        assertEquals(ThreadScreenActivity::class.java.name, shadowOf(activity).nextStartedActivity.component?.className)

        FragmentUtils.show(activity, FragmentUtils.parseUrl(forum + "space.php?uid=200001"))
        assertEquals(UserInfoActivity::class.java.name, shadowOf(activity).nextStartedActivity.component?.className)

        FragmentUtils.show(activity, FragmentUtils.parse(notification(1, 0, "200001", "someone")))
        assertEquals(SmsActivity::class.java.name, shadowOf(activity).nextStartedActivity.component?.className)

        FragmentUtils.show(activity, FragmentArgs.NewThread(2, "p"))
        val post = shadowOf(activity).nextStartedActivity
        assertEquals(PostActivity::class.java.name, post.component?.className)
        assertEquals(2, post.getIntExtra(PostActivity.ARG_FID_KEY, -1))

        FragmentUtils.show(activity, FragmentUtils.parseUrl(forum + "forumdisplay.php?fid=7"))
        val main = shadowOf(activity).nextStartedActivity
        assertEquals(MainScreenActivity::class.java.name, main.component?.className)
        assertEquals(Uri.parse(HiUtils.ForumServer + "/forum/forumdisplay.php?fid=7"), main.data)
        assertEquals(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP, main.flags)

        // The shortcuts' pages, or nothing, open no screen here.
        FragmentUtils.show(activity, FragmentArgs.Search)
        FragmentUtils.show(activity, FragmentArgs.NewPosts)
        FragmentUtils.show(activity, null)
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun aUsersThreadsOpenTheirProfileShowingThem() {
        FragmentUtils.show(activity, link(forum + "search.php?srchuid=200001"))

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(UserInfoActivity::class.java.name, started.component?.className)
        assertEquals("200001", started.getStringExtra(UserInfoActivity.ARG_UID))
        assertTrue(started.getBooleanExtra(UserInfoActivity.ARG_THREADS, false))
        // A user's own address shows the profile.
        FragmentUtils.show(activity, link(forum + "space.php?uid=200001"))
        assertFalse(shadowOf(activity).nextStartedActivity.getBooleanExtra(UserInfoActivity.ARG_THREADS, false))
    }

    @Test
    fun aConversationLinkOpensTheConversationByTheUsersId() {
        FragmentUtils.show(activity, link(forum + "pm.php?uid=200001"))

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(SmsActivity::class.java.name, started.component?.className)
        assertEquals("200001", started.getStringExtra(SmsActivity.ARG_UID))
        assertNull(started.getStringExtra(SmsActivity.ARG_AUTHOR))
    }

    /**
     * A page of the main screen opens in a main screen over this one, which Back leaves: not the main screen under it,
     * which would close this one. The main screen reads the page from the address it is given.
     */
    @Test
    fun aMainScreenPageOpensInAMainScreenOverThisOne() {
        for (page in listOf(
            FragmentArgs.Sms, FragmentArgs.ThreadNotify, FragmentArgs.Favorite, FragmentArgs.Attention, FragmentArgs.MyThreads,
            FragmentArgs.MyReplies, FragmentArgs.SearchFor("你好 & a+b", false), FragmentArgs.SearchFor("手机", true),
        )) {
            FragmentUtils.show(activity, page)

            val started = shadowOf(activity).nextStartedActivity
            assertEquals("$page", MainScreenActivity::class.java.name, started.component?.className)
            assertTrue("$page", started.getBooleanExtra(Constants.EXTRA_OVER_SCREEN, false))
            assertEquals("$page: no screen closes", 0, started.flags and (Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK))
            assertEquals(page, FragmentUtils.parse(started))
        }
    }
}
