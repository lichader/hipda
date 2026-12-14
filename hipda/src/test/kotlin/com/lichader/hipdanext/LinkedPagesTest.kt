package com.lichader.hipdanext

import android.content.Intent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lichader.hipdanext.di.SingletonEntryPoint
import com.lichader.hipdanext.ui.FragmentUtils
import com.lichader.hipdanext.ui.main.MainScreenActivity
import com.lichader.hipdanext.utils.HiUtils
import java.io.File
import java.nio.charset.Charset
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * A link on another screen, such as in a post, to a page of the main screen opens a main screen over that screen on
 * the page. It reads that page only, once, and Back returns to the screen the link was on.
 */
@RunWith(AndroidJUnit4::class)
// A phone's size, on which the rows show above the navigation bar that floats over the list.
@Config(qualifiers = "w411dp-h891dp")
class LinkedPagesTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val settings = SingletonEntryPoint.get().settings()
    private val server = MockWebServer()
    /** The paths the screen asked the forum for, in order. */
    private val requested = java.util.Collections.synchronizedList(mutableListOf<String>())
    private lateinit var forumServer: String

    @Before
    fun setUp() {
        TestSetup.initWorkManager()
        server.start()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                requested += path
                return when {
                    "forumdisplay.php" in path -> page("threads/forumdisplay-real.html")
                    "my.php?item=favorites" in path -> page("lists/favorites-real.html")
                    "my.php?item=attention" in path -> page("lists/attention-real.html")
                    "my.php?item=threads" in path -> page("lists/my-threads-real.html")
                    "my.php?item=posts" in path -> page("lists/my-replies-real.html")
                    "pm.php?filter=privatepm" in path -> page("lists/messages-real.html")
                    "notice.php" in path -> page("lists/notices-synthetic.html")
                    "search.php?srchtype=title" in path -> page("lists/search-title-p1-real.html")
                    "search.php?srchtype=fulltext" in path -> page("lists/search-fulltext-real.html")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        forumServer = settings.forumServer
        // Pictures and avatars load from nowhere: the tests count only the forum's pages.
        TestSetup.useForum(server.url("/").toString().trimEnd('/'), TestSetup.NOWHERE)
        settings.username = "someone"
        settings.uid = "100001"
        SingletonEntryPoint.get().okHttpHelper().cookieStore
            .add(java.net.URI.create(server.url("/").toString()), java.net.HttpCookie("cdb_auth", "test").apply { path = "/" })
    }

    @After
    fun tearDown() {
        settings.forumServer = forumServer
        server.shutdown()
    }

    /** A fixture as the forum sends it: the files are UTF-8, the forum's pages GBK. Its pictures load from nowhere. */
    private fun page(fixture: String): MockResponse {
        val text = File("../forum/src/test/resources/fixtures/$fixture").readText().replace(HiUtils.ImageHost, TestSetup.NOWHERE)
        return MockResponse().setHeader("Content-Type", "text/html; charset=gbk").setBody(Buffer().write(text.toByteArray(Charset.forName("GBK"))))
    }

    private fun waitFor(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    /**
     * The pages asked for, apart from the new-messages check that follows any page the app reads, at most every 30
     * seconds.
     */
    private val pages get() = requested.filterNot { "pm.php?filter=newpm" in it }

    private fun requests(part: String) = pages.count { part in it }

    private fun tab(label: String) = compose.onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    private fun toggle(label: String) = compose.onNode(hasText(label, substring = true) and isToggleable())

    /** What following [url] on another screen starts. */
    private fun followed(url: String): Intent = Robolectric.buildActivity(FragmentActivity::class.java).setup().use { controller ->
        val screen = controller.get()
        FragmentUtils.show(screen, FragmentUtils.parseUrl(url))
        shadowOf(screen).nextStartedActivity.also { assertEquals(MainScreenActivity::class.java.name, it.component?.className) }
    }

    /**
     * Opens [url] as a link on another screen does, waits for [shown], and checks that the page asked the forum for
     * [asked] once and for nothing else, and that Back leaves the screen.
     */
    private fun open(url: String, shown: String, asked: String, check: () -> Unit = {}) {
        ActivityScenario.launch<MainScreenActivity>(followed(HiUtils.ForumServer + "/forum/" + url)).use { scenario ->
            waitFor(shown)
            compose.waitForIdle()
            check()
            assertEquals("one request for the page", 1, requests(asked))
            assertEquals("nothing else: $pages", 1, pages.size)

            scenario.onActivity {
                it.onBackPressedDispatcher.onBackPressed()
                assertTrue("Back returns to the screen the link was on", it.isFinishing)
            }
        }
    }

    @Test
    fun aMyThreadsLinkOpensMyThreads() = open("my.php?item=threads", "历史遗迹", "my.php?item=threads") {
        compose.onNodeWithText("在我的帖子中搜索").assertIsDisplayed()
        tab("我的").assertIsSelected()
    }

    @Test
    fun aMyRepliesLinkOpensMyReplies() = open("my.php?item=posts", "回复 1", "my.php?item=posts") {
        compose.onNodeWithText("在我的回复中搜索").assertIsDisplayed()
        tab("我的").assertIsSelected()
    }

    @Test
    fun aMessagesLinkOpensMessagesOnItsMessages() = open("pm.php", "user_1", "pm.php?filter=privatepm") {
        tab("消息").assertIsSelected()
        toggle("短消息").assertIsOn()
    }

    @Test
    fun aNoticesLinkOpensMessagesOnItsNotices() = open("notice.php", "回复了您的帖子", "notice.php") {
        tab("消息").assertIsSelected()
        toggle("信息提醒").assertIsOn()
    }

    @Test
    fun aFavoritesLinkOpensSavedOnItsFavorites() = open("my.php?item=favorites&type=thread", "全部 · 71", "my.php?item=favorites") {
        tab("收藏").assertIsSelected()
        toggle("全部").assertIsOn()
    }

    @Test
    fun anAttentionLinkOpensSavedOnItsReminders() = open("my.php?item=attention", "有提醒 · 5", "my.php?item=attention") {
        tab("收藏").assertIsSelected()
        toggle("有提醒").assertIsOn()
    }

    @Test
    fun aSearchLinkSearchesAllForumsInGbkAsIfTyped() = open("search.php?srchtxt=%CA%D6%BB%FA&searchsubmit=yes", "主题 1", "srchtype=title") {
        val search = pages.single { "search.php" in it }
        assertTrue("the words in GBK, in all forums: $search", "srchtxt=%CA%D6%BB%FA" in search && "srchfid%5B0%5D=0" in search)
        compose.onNodeWithText("手机").assertIsDisplayed()
        compose.onNodeWithContentDescription("关闭搜索").assertIsDisplayed()
    }

    @Test
    fun aFullTextSearchLinkSearchesTheFullText() =
        open("search.php?srchtype=fulltext&srchtxt=%E6%89%8B%E6%9C%BA", "主题 1", "srchtype=fulltext") {
            assertTrue("in GBK", "srchtxt=%CA%D6%BB%FA" in pages.single())
            toggle("全文").assertIsOn()
            compose.onNode(hasText("只搜", substring = true) and isSelectable()).assertIsNotSelected()
        }

    /** 论坛's threads load only if the user goes there, and the page lasts through recreation without loading again. */
    @Test
    fun theForumsThreadsLoadOnlyWhenTheyShow() {
        ActivityScenario.launch<MainScreenActivity>(followed(HiUtils.ForumServer + "/forum/pm.php")).use { scenario ->
            waitFor("user_1")
            scenario.recreate()
            waitFor("user_1")
            compose.waitForIdle()
            assertEquals(listOf(1, 0), listOf(requests("pm.php"), requests("forumdisplay.php")))

            tab("论坛").performClick()
            waitFor("主题 3")
            assertEquals(1, requests("forumdisplay.php"))
            // Back still returns to the screen the link was on.
            scenario.onActivity {
                it.onBackPressedDispatcher.onBackPressed()
                assertTrue(it.isFinishing)
            }
        }
    }
}
