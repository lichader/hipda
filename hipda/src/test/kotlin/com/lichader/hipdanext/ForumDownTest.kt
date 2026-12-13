package com.lichader.hipdanext

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lichader.hipdanext.data.thread.FileSavedThreadPages
import com.lichader.hipdanext.data.threads.FileThreadListCache
import com.lichader.hipdanext.di.SingletonEntryPoint
import com.lichader.hipdanext.forum.parser.PageHeader
import com.lichader.hipdanext.forum.thread.ThreadPage
import com.lichader.hipdanext.forum.threads.ThreadSummary
import com.lichader.hipdanext.ui.main.MainScreenActivity
import com.lichader.hipdanext.ui.thread.ThreadScreenActivity
import com.lichader.hipdanext.utils.HiUtils
import java.io.File
import java.nio.charset.Charset
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * A forum that answers 502: the thread list and the thread show what is saved on the device under a banner that says
 * so, or say so in place of their content when nothing is, and ask again only when the user taps, once a tap.
 */
@RunWith(AndroidJUnit4::class)
class ForumDownTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settings = SingletonEntryPoint.get().settings()
    private val server = MockWebServer()
    private val requested = java.util.Collections.synchronizedList(mutableListOf<String>())
    private lateinit var forumServer: String
    private lateinit var uid: String

    /** Whether the forum answers with its pages; until then, 502. */
    @Volatile
    private var up = false

    @Before
    fun setUp() {
        TestSetup.initWorkManager()
        server.start()
        val list = page("threads/forumdisplay-real.html")
        val thread = page("thread/thread-real.html")
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                requested += path
                return when {
                    !up -> MockResponse().setResponseCode(502)
                    "forumdisplay.php" in path -> list
                    "viewthread.php" in path -> thread
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        forumServer = settings.forumServer
        uid = settings.uid.orEmpty()
        settings.uid = "200001"
        settings.lastForumId = HiUtils.FID_DISCOVERY
        settings.setThreadTypeId(HiUtils.FID_DISCOVERY, "")
        TestSetup.useForum(server.url("/").toString().trimEnd('/'), TestSetup.NOWHERE)
    }

    @After
    fun tearDown() {
        settings.forumServer = forumServer
        settings.uid = uid
        File(context.cacheDir, "thread-lists").deleteRecursively()
        File(context.cacheDir, "thread-pages").deleteRecursively()
        server.shutdown()
    }

    private fun page(fixture: String): MockResponse {
        val text = File("../forum/src/test/resources/fixtures/$fixture").readText().replace(HiUtils.ImageHost, TestSetup.NOWHERE)
        return MockResponse().setHeader("Content-Type", "text/html; charset=gbk").setBody(Buffer().write(text.toByteArray(Charset.forName("GBK"))))
    }

    private fun waitFor(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun requests(part: String) = requested.count { part in it }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun theThreadListSaysTheForumIsDownAndRetriesOnlyWhenTapped() {
        ActivityScenario.launch(MainScreenActivity::class.java).use {
            waitFor("论坛暂时打不开")
            compose.onNodeWithText("论坛服务器返回 502，通常过一会儿就好。").assertExists()
            compose.waitForIdle()
            assertEquals(1, requests("forumdisplay.php"))

            // Waiting asks nothing more.
            Thread.sleep(500)
            compose.waitForIdle()
            assertEquals(1, requests("forumdisplay.php"))

            up = true
            compose.onNodeWithText("重试").assertIsDisplayed().performClick()
            waitFor("主题 3")
            assertEquals("one tap, one request", 2, requests("forumdisplay.php"))
            compose.onNodeWithText("论坛暂时打不开").assertDoesNotExist()
        }
    }

    @Test
    fun theThreadSaysTheForumIsDownAndRetriesOnlyWhenTapped() {
        val intent = ThreadScreenActivity.intent(ApplicationProvider.getApplicationContext(), "100", "标题", 2, "", false)
        ActivityScenario.launch<ThreadScreenActivity>(intent).use {
            waitFor("论坛暂时打不开")
            compose.onNodeWithText("清除网络缓存后重试").assertExists()
            compose.waitForIdle()
            assertEquals(1, requests("viewthread.php"))

            up = true
            compose.onNodeWithText("重试").performClick()
            waitFor("内容")
            assertEquals("one tap, one request", 2, requests("viewthread.php"))
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun theSavedListShowsUnderTheBannerAndOnlyATapAsksAgain() {
        runBlocking { FileThreadListCache(context, settings).save(HiUtils.FID_DISCOVERY, "", listOf(thread()), emptyList()) }

        ActivityScenario.launch(MainScreenActivity::class.java).use {
            waitFor("加载的内容")
            compose.onNodeWithText("论坛暂时打不开").assertIsDisplayed()
            compose.onNodeWithText("保存的帖子").assertExists()
            compose.onNodeWithText("清除网络缓存后重试").assertDoesNotExist()
            compose.waitForIdle()
            assertEquals(1, requests("forumdisplay.php"))

            up = true
            compose.onNodeWithText("重试").performClick()
            waitFor("主题 3")
            assertEquals("one tap, one request", 2, requests("forumdisplay.php"))
            compose.onNodeWithText("论坛暂时打不开").assertDoesNotExist()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun aSavedThreadPageShowsUnderTheBannerAndOnlyATapAsksAgain() {
        val html = File("../forum/src/test/resources/fixtures/thread/thread-real.html").readText().replace(HiUtils.ImageHost, TestSetup.NOWHERE)
        val page = ThreadPage("3478387", 6, "主题 1", 1, 1, emptyList(), null, PageHeader("200001", "test_user", 0), html)
        runBlocking { FileSavedThreadPages(context, settings).save(page, null) }

        ActivityScenario.launch<ThreadScreenActivity>(ThreadScreenActivity.intent(context, "3478387", "主题", 6, "", false)).use {
            waitFor("加载的内容")
            waitFor("内容 1")
            compose.onNodeWithText("论坛暂时打不开").assertIsDisplayed()
            compose.onNodeWithText("清除网络缓存后重试").assertDoesNotExist()
            compose.waitForIdle()
            assertEquals(1, requests("viewthread.php"))

            compose.onNodeWithText("重试").performClick()
            compose.waitForIdle()
            assertEquals("one tap, one request", 2, requests("viewthread.php"))
            compose.onNodeWithText("论坛暂时打不开").assertIsDisplayed()
        }
    }

    private fun thread() = ThreadSummary(
        tid = "3000001", title = "保存的帖子", titleColor = null, type = null, isNew = false, sticky = false, poll = false,
        author = "user_1", authorId = "200002", timeCreate = "2026-12-5", timeUpdate = null, replyCount = "1",
        viewCount = "2", lastPost = "user_1", withPictures = false, maxPage = 1,
    )
}
