package com.lichader.hipdanext.ui.main

import android.content.Context
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.lichader.hipdanext.R
import com.lichader.hipdanext.async.NetworkReady
import com.lichader.hipdanext.async.PostHelper
import com.lichader.hipdanext.async.PostSender
import com.lichader.hipdanext.bean.HiSettingsHelper
import com.lichader.hipdanext.bean.SearchBean
import com.lichader.hipdanext.data.account.LoginEvent
import com.lichader.hipdanext.data.account.LoginOutcome
import com.lichader.hipdanext.data.history.HistoryEntry
import com.lichader.hipdanext.data.lists.SimpleListType
import com.lichader.hipdanext.data.messages.ConversationsChanged
import com.lichader.hipdanext.data.thread.ThreadUpdates
import com.lichader.hipdanext.db.Draft
import com.lichader.hipdanext.forum.HiPdaEndpoints
import com.lichader.hipdanext.forum.lists.ListItem as Message
import com.lichader.hipdanext.forum.lists.ListItem as SavedThread
import com.lichader.hipdanext.forum.lists.SavedThreads
import com.lichader.hipdanext.forum.threads.ThreadSummary
import com.lichader.hipdanext.job.PostEvent
import com.lichader.hipdanext.service.NotiHelper
import com.lichader.hipdanext.ui.FavoritesViewModel
import com.lichader.hipdanext.ui.FragmentArgs
import com.lichader.hipdanext.ui.FragmentUtils
import com.lichader.hipdanext.ui.HiApplication
import com.lichader.hipdanext.ui.MainScreenStartup
import com.lichader.hipdanext.ui.SettingActivity
import com.lichader.hipdanext.ui.SimpleListViewModel
import com.lichader.hipdanext.ui.SmsOutcome
import com.lichader.hipdanext.ui.ThreadListViewModel
import com.lichader.hipdanext.ui.drafts.DraftsAction
import com.lichader.hipdanext.ui.drafts.DraftsViewModel
import com.lichader.hipdanext.ui.feedback.CrashQuestionDialog
import com.lichader.hipdanext.ui.feedback.FeedbackViewModel
import com.lichader.hipdanext.ui.theme.HiPdaTheme
import com.lichader.hipdanext.ui.theme.TextScale
import com.lichader.hipdanext.ui.theme.WindowLayout
import com.lichader.hipdanext.ui.theme.currentWindowLayout
import com.lichader.hipdanext.ui.setting.BlacklistActivity
import com.lichader.hipdanext.ui.setting.ImportSheet
import com.lichader.hipdanext.ui.setting.SettingsTransferViewModel
import com.lichader.hipdanext.ui.setting.TransferEvent
import com.lichader.hipdanext.ui.post.UnsentPostCard
import com.lichader.hipdanext.ui.post.UnsentPostViewModel
import com.lichader.hipdanext.ui.post.alreadyPostedMessage
import com.lichader.hipdanext.ui.thread.ThreadRequest
import com.lichader.hipdanext.ui.thread.ThreadScreenActivity
import com.lichader.hipdanext.ui.thread.ThreadServices
import com.lichader.hipdanext.utils.Constants
import com.lichader.hipdanext.utils.HiUtils
import com.lichader.hipdanext.utils.UIUtils
import dagger.hilt.android.AndroidEntryPoint
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The main screen. It gets every launch, from the launcher's icon and shortcuts (through the old main screen's name,
 * an alias), and every link and notification. Screens without a new design open as they are.
 */
@AndroidEntryPoint
class MainScreenActivity : AppCompatActivity() {

    // 字体大小 takes the place of the system's text size.
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(TextScale.wrap(this, newBase))

    @Inject lateinit var settings: HiSettingsHelper
    @Inject lateinit var postSender: PostSender
    @Inject lateinit var threadUpdates: ThreadUpdates
    @Inject lateinit var networkReady: NetworkReady
    @Inject lateinit var notiHelper: NotiHelper
    @Inject lateinit var endpoints: HiPdaEndpoints
    @Inject lateinit var startup: MainScreenStartup
    @Inject lateinit var threadServices: ThreadServices
    @Inject lateinit var conversationsChanged: ConversationsChanged

    private val threadList: ThreadListViewModel by viewModels()
    private val historyPage: HistoryViewModel by viewModels()
    private val readMarks: ReadMarksViewModel by viewModels()
    /** 收藏's lists, apart from the other simple lists this screen may show later. */
    private val savedThreads by lazy { ViewModelProvider(this)["saved", SimpleListViewModel::class.java] }
    /** 消息's lists. */
    private val messages by lazy { ViewModelProvider(this)["messages", SimpleListViewModel::class.java] }
    /** 论坛's search results. */
    private val searchList by lazy { ViewModelProvider(this)["search", SimpleListViewModel::class.java] }
    /** 今日新帖. */
    private val newPosts by lazy { ViewModelProvider(this)["newposts", SimpleListViewModel::class.java] }
    /** 我的帖子 and 我的回复, each its own list. */
    private val myThreads by lazy { ViewModelProvider(this)["mythreads", SimpleListViewModel::class.java] }
    private val myReplies by lazy { ViewModelProvider(this)["myreplies", SimpleListViewModel::class.java] }
    private val snackbar = SnackbarHostState()
    private lateinit var sessionId: String
    private val login: LoginViewModel by viewModels()
    private val feedback: FeedbackViewModel by viewModels()
    private val smsSending: SmsDialogViewModel by viewModels()
    private val favorites: FavoritesViewModel by viewModels()
    private val chores: ChoresViewModel by viewModels()
    private val outbox: OutboxViewModel by viewModels()
    private val draftsPage: DraftsViewModel by viewModels()
    private val unsent: UnsentPostViewModel by viewModels()
    /** 导入设置文件, from the login sheet. */
    private val transfer: SettingsTransferViewModel by viewModels()
    private val settingsFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { transfer.read(it) }

    /** The forum shown. */
    private val forumId get() = threadList.choice.value.forumId
    private var reloading by mutableStateOf(false)

    /** How many times the thread list found no network and asked nothing; see [MainScreenState.offlineTries]. */
    private var offlineTries by mutableIntStateOf(0)
    private var loggedOut by mutableStateOf(false)
    private var unreadMessages by mutableIntStateOf(0)
    private var newNotices by mutableIntStateOf(0)
    private var avatars by mutableStateOf<AvatarSource?>(null)
    private var appearance by mutableStateOf(Appearance())
    private var urlDialog by mutableStateOf<UrlDialog?>(null)
    /** The thread open beside the list, on a wide window. */
    private var openThread by mutableStateOf<ThreadRequest?>(null)
    /** The page in the list's place. */
    private var page by mutableStateOf(Destination.Forums)
    /** The list 收藏 shows: 全部 (favorites) or 有提醒 (attention). */
    private var savedList by mutableStateOf(SavedThreads.FAVORITES)
    /** The thread whose sheet is open in 收藏. */
    private var savedMenu by mutableStateOf<String?>(null)
    /** Each of 收藏's lists' count, as last loaded whole; a list's count goes when it changes while not shown. */
    private var savedCounts by mutableStateOf(emptyMap<SavedThreads, Int>())
    /** Grows with each change to 收藏 or 有提醒, so the bells follow it. */
    private var savedChanges by mutableIntStateOf(0)
    /** The list 消息 shows. */
    private var messageList by mutableStateOf(MessageList.Sms)
    /** 写短消息, while it is open. */
    private var smsDialog by mutableStateOf<SmsDialog?>(null)
    /** 我的帖子 or 我的回复 is open, in the page's place. */
    private var myPosts by mutableStateOf<MyPosts?>(null)
    /** 全部浏览记录 is open, in the page's place. */
    private var allHistory by mutableStateOf(false)
    /** 草稿 is open, in the page's place. */
    private var draftsOpen by mutableStateOf(false)
    /** 论坛's search is open. */
    private var searching by mutableStateOf(false)
    /** The last search sent: its words, and whether in the full text and all forums. */
    private var searchQuery by mutableStateOf(SearchResults())
    /** Whether the window is wide enough for the thread beside the list, as last laid out. */
    private var twoPanes = false
    /**
     * Opened over another screen, such as a thread, by a link to one of this screen's pages: Back returns to that
     * screen, and the forum's threads load only if they show.
     */
    private var overScreen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // The splash theme, which the launch shows, gives way to the screen's own before anything is drawn.
        setTheme(R.style.Theme_HiPda_Compose)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The launcher's icon, tapped after a link, notification or shortcut started the app: Android puts another main
        // screen over the open ones. The app comes back as it was instead.
        if (!isTaskRoot && intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            finish()
            return
        }
        val saved = savedInstanceState?.let(MainScreenSaved::from)
        sessionId = saved?.sessionId ?: UUID.randomUUID().toString()
        val link = if (savedInstanceState == null) FragmentUtils.parse(intent) else null
        threadList.open(saved?.forumId ?: (link as? FragmentArgs.Forum)?.fid, saved?.typeId)
        page = saved?.page ?: Destination.Forums
        savedList = saved?.savedList ?: SavedThreads.FAVORITES
        // Logged out, the screen made again, as after a rotation, asks the forum nothing: the user logs in first.
        loggedOut = saved?.loggedOut == true
        val load = !loggedOut
        // A page shown before the activity was recreated loads again, if its list was lost with the process.
        if (page == Destination.Favorites) showSaved(load)
        messageList = saved?.messageList ?: MessageList.Sms
        if (page == Destination.Messages) {
            messages.init(messageList.type)
            if (load) messages.start()
        }
        myPosts = saved?.myPosts
        myPosts?.let { showMyPosts(it, load) }
        allHistory = saved?.allHistory == true
        draftsOpen = saved?.draftsOpen == true
        if (draftsOpen) draftsPage.refresh()
        smsDialog = saved?.smsDialog
        searching = saved?.searching == true
        searchQuery = saved?.searchQuery ?: SearchResults()
        if (page == Destination.NewPosts) showNewPosts(load)
        openThread = saved?.openThread
        overScreen = saved?.overScreen
            ?: (intent.getBooleanExtra(Constants.EXTRA_OVER_SCREEN, false) && link?.isMainScreenPage == true)
        // Over another screen the forum's threads load only once they show; see setContent.
        if (load && !overScreen) threadList.start()
        // The main screen under this one did the app's start-up work.
        startup.onCreate(this, firstStart = savedInstanceState == null && !overScreen)
        // After a crash, the next launch offers to report it.
        if (savedInstanceState == null && !overScreen) feedback.askAboutCrash()
        if (savedInstanceState == null && !overScreen) chores.onStart()
        if (link != null && link !is FragmentArgs.Forum) open(link)

        setContent {
            val list by threadList.state.collectAsStateWithLifecycle()
            val choice by threadList.choice.collectAsStateWithLifecycle()
            val loginForm by login.form.collectAsStateWithLifecycle()
            val history by historyPage.entries.collectAsStateWithLifecycle()
            val saved by savedThreads.state.collectAsStateWithLifecycle()
            val messageItems by messages.state.collectAsStateWithLifecycle()
            val results by searchList.state.collectAsStateWithLifecycle()
            val newPostItems by newPosts.state.collectAsStateWithLifecycle()
            val myThreadItems by myThreads.state.collectAsStateWithLifecycle()
            val myReplyItems by myReplies.state.collectAsStateWithLifecycle()
            val draftCounts by outbox.counts.collectAsStateWithLifecycle()
            val draftItems by draftsPage.state.collectAsStateWithLifecycle()
            val transferState by transfer.state.collectAsStateWithLifecycle()
            val smsInFlight by smsSending.sending.collectAsStateWithLifecycle()
            val marks by readMarks.marks.collectAsStateWithLifecycle()
            val accounts by login.accounts.collectAsStateWithLifecycle()
            val forums = forums()
            val state = MainScreenState(
                forums = forums,
                forum = forums.firstOrNull { it.fid == choice.forumId } ?: ForumEntry(choice.forumId, forumName(choice.forumId)),
                threads = list.threads,
                loading = list.loading,
                types = list.types,
                typeId = choice.typeId,
                reloading = reloading,
                refreshingSaved = list.refreshingSaved,
                down = list.down,
                offline = list.offline,
                unreachable = list.unreachable,
                offlineTries = offlineTries,
                loggedOut = loggedOut,
                account = accounts.current,
                savedAccounts = accounts.saved,
                unreadMessages = unreadMessages,
                avatars = avatars,
                appearance = appearance,
                sortByPostTime = choice.sortByPostTime,
                showSticky = choice.showSticky,
                visited = marks.visited,
                seenReplies = marks.seenReplies,
                readProgress = marks.progress,
                urlDialog = urlDialog,
                page = page,
                history = history,
                allHistory = allHistory,
                saved = SavedPage(
                    savedList,
                    saved.items,
                    saved.loading,
                    saved.complete,
                    menu = savedMenu,
                    reminders = remember(saved.items, savedChanges) {
                        saved.items.mapNotNullTo(HashSet()) { item -> item.tid?.takeIf { favorites.isSaved(SavedThreads.ATTENTION, it) } }
                    },
                    counts = savedCounts,
                ),
                messages = MessagesPage(messageList, messageItems.items, messageItems.loading, messageItems.complete, newNotices),
                smsDialog = smsDialog?.copy(sending = smsInFlight),
                login = loginForm,
                importError = transferState.error,
                searching = searching,
                // Both are read each time, so a search sent or answered shows. After the process went, its results went
                // too: the search shows as not sent.
                search = searchQuery.copy(list = PostsList(results.items, results.loading, results.complete), wait = results.searchWait)
                    .takeIf { searchList.search != null } ?: SearchResults(),
                newPosts = PostsList(newPostItems.items, newPostItems.loading, newPostItems.complete),
                myPosts = myPosts,
                myThreads = PostsList(myThreadItems.items, myThreadItems.loading, myThreadItems.complete),
                myReplies = PostsList(myReplyItems.items, myReplyItems.loading, myReplyItems.complete),
                drafts = draftCounts,
                draftsOpen = draftsOpen,
                draftsPage = draftItems,
            )
            HiPdaTheme(black = appearance.black, wallpaperColors = appearance.wallpaperColors) {
                val layout = currentWindowLayout()
                val wide = layout == WindowLayout.Expanded || layout == WindowLayout.Large
                SideEffect { twoPanes = wide }
                // Back from another page goes to 论坛, as Material's navigation does; a thread beside the list, the
                // drawer and the sheets, composed later, close first.
                BackHandler(enabled = page != Destination.Forums) { page = Destination.Forums }
                BackHandler(enabled = searching) { searching = false }
                BackHandler(enabled = myPosts != null) { myPosts = null }
                BackHandler(enabled = allHistory) { allHistory = false }
                BackHandler(enabled = draftsOpen) { draftsOpen = false }
                if (overScreen) {
                    // Back returns to the screen the link was on, from any page.
                    BackHandler { finish() }
                    LaunchedEffect(page, searching, loggedOut) {
                        if (page == Destination.Forums && !searching && !loggedOut) threadList.start()
                    }
                }
                // Kept here, so a list dragged or collapsed beside the thread stays so while the window is narrow.
                val listPane = rememberListPaneState()
                // Whether the list collapsed itself to make way for an editor beside the thread.
                val listMadeWay = rememberSaveable { mutableStateOf(false) }
                Box(Modifier.fillMaxSize()) {
                    if (wide) {
                        ListAndThread(
                            state.copy(selected = openThread?.tid), snackbar, layout, listPane, listMadeWay,
                            openThread, onCloseThread = { openThread = null },
                            threadServices, appearance, onAppearance = ::changeAppearance, onAction = ::onAction,
                        )
                    } else {
                        // Narrowed, as when a foldable folds, with a thread beside the list: the thread goes on alone.
                        LaunchedEffect(Unit) {
                            openThread?.let { startActivity(ThreadScreenActivity.intent(this@MainScreenActivity, it)) }
                            openThread = null
                        }
                        MainScreen(state, snackbar, onAction = ::onAction)
                    }
                    // A new thread written from here that may not have gone out.
                    val unsentCard by unsent.card.collectAsStateWithLifecycle()
                    unsentCard?.let {
                        UnsentPostCard(
                            it, unsent::retry,
                            Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(start = 12.dp, end = 12.dp, bottom = 24.dp),
                        )
                    }
                }
                transferState.preview?.let { ImportSheet(it, onImport = transfer::confirm, onCancel = transfer::cancel) }
                val crash by feedback.crashQuestion.collectAsStateWithLifecycle()
                crash?.let { CrashQuestionDialog(it, feedback::closeCrashQuestion) }
            }
        }

        // A message's result is taken at once, even while the screen is stopped, as before.
        lifecycleScope.launch { smsSending.results.collect(::onSmsSent) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { threadList.events.collect(::onListEvent) }
                launch { savedThreads.events.collect(::onSavedEvent) }
                // A list loaded whole tells its count.
                launch {
                    savedThreads.state.collect { list ->
                        val shown = SavedThreads.entries.firstOrNull { it.type == savedThreads.type }
                        if (shown != null && list.complete) savedCounts = savedCounts + (shown to list.items.size)
                    }
                }
                // A list's count is no longer known once it changes where its rows don't show it; the bells follow the
                // changes.
                launch {
                    favorites.changes.collect { change ->
                        if (change.list != savedList || change.added) savedCounts = savedCounts - change.list
                        savedChanges++
                    }
                }
                // A favorite added elsewhere shows once the list is on screen: load page 1 then.
                launch { savedThreads.reloadNeeded.collect { if (it && page == Destination.Favorites) showSaved() } }
                launch { messages.events.collect(::onMessagesEvent) }
                launch { searchList.events.collect(::onSavedEvent) }
                launch { newPosts.events.collect(::onSavedEvent) }
                launch { myThreads.events.collect(::onSavedEvent) }
                launch { myReplies.events.collect(::onSavedEvent) }
                // A conversation cleared on its own screen goes from the list too, as the old list did.
                launch {
                    conversationsChanged.events.collect {
                        conversationsChanged.take(it)
                        if (messages.type == SimpleListType.SMS) messages.refresh()
                    }
                }
                launch { login.loginEvents.collect(::onLoginEvent) }
                launch { login.messages.collect(UIUtils::toast) }
                launch { transfer.events.collect(::onTransferEvent) }
                launch { postSender.events.events.collect(::onPostEvent) }
                launch { unsent.events.collect(::onUnsentEvent) }
                launch { draftsPage.events.collect(::onDraftsEvent) }
                launch {
                    threadUpdates.events.collect { event ->
                        val tid = event.tid
                        if (event.fid == forumId && tid != null) threadList.updateThread(tid, event.title, event.replyCount)
                        // The thread's last page showed, as beside the list: the user has seen its replies.
                        tid?.let { readMarks.sawReplies(it, event.replyCount) }
                    }
                }
                launch {
                    networkReady.events.collect {
                        // Not when the list says the forum can't be opened, or logged out: those wait for the user.
                        val list = threadList.state.value
                        if (list.threads.isEmpty() && !threadList.isLoading && list.down == null && !loggedOut) refreshThreads()
                    }
                }
                launch {
                    notiHelper.newNotifications.events.collect { event ->
                        notiHelper.newNotifications.take(event)
                        updateUnread()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        FragmentUtils.parse(intent)?.let { link ->
            notiHelper.holdFetchNotify()
            if (link is FragmentArgs.Forum) selectForum(link.fid) else open(link)
        }
    }

    /**
     * A link, notification or shortcut for a page of this screen opens it, as its tab or menu item does: 消息 on the
     * list named, 收藏 on the list named, 今日新帖, the search, or a search sent, or 我的帖子 or 我的回复. A link or
     * notification for another screen, such as a thread or a message, opens it over this one.
     */
    private fun open(link: FragmentArgs) {
        when (link) {
            FragmentArgs.Sms -> openMessages(MessageList.Sms)
            FragmentArgs.ThreadNotify -> openMessages(MessageList.Notices)
            FragmentArgs.Favorite, FragmentArgs.Attention -> {
                onAction(MainAction.SwitchSaved(if (link == FragmentArgs.Favorite) SavedThreads.FAVORITES else SavedThreads.ATTENTION))
                onAction(MainAction.Open(Destination.Favorites))
            }
            FragmentArgs.NewPosts -> onAction(MainAction.Open(Destination.NewPosts))
            FragmentArgs.Search -> {
                myPosts = null
                allHistory = false
                draftsOpen = false
                onAction(MainAction.Search)
            }
            // As if typed, in all forums.
            is FragmentArgs.SearchFor -> {
                myPosts = null
                allHistory = false
                draftsOpen = false
                onAction(MainAction.Search)
                search(link.query, link.fullText, allForums = true, fromLink = true)
            }
            FragmentArgs.MyThreads, FragmentArgs.MyReplies -> {
                onAction(MainAction.Open(Destination.Me))
                onAction(if (link == FragmentArgs.MyThreads) MainAction.MyThreads else MainAction.MyReplies)
            }
            is FragmentArgs.NewThread -> FragmentUtils.show(this, link.copy(fid = forumId, parentId = sessionId), skipEnterAnim = true)
            else -> FragmentUtils.show(this, link, skipEnterAnim = true)
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        // Settings that change how the app starts or looks ask for a restart or a new screen on the way back.
        when (HiApplication.getSettingStatus()) {
            HiApplication.RESTART -> {
                HiApplication.setSettingStatus(HiApplication.IDLE)
                // After a cache clear: the pictures still held in memory go too, as they went with the process, and
                // every screen starts afresh, without ending the process (TD-46).
                Glide.get(this).clearMemory()
                startActivity(Intent(this, MainScreenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            }
            HiApplication.RECREATE -> {
                HiApplication.setSettingStatus(HiApplication.IDLE)
                recreate()
            }
            HiApplication.RELOAD -> HiApplication.setSettingStatus(HiApplication.IDLE)
        }
    }

    override fun onResume() {
        super.onResume()
        login.refreshAccounts()
        updateUnread()
        appearance = readAppearance(settings)
        threadList.readSettings()
        // Threads opened anywhere, such as from search or a notification, count too.
        readMarks.load()
        avatars = AvatarSource(endpoints::avatar)
        outbox.refresh()
        // A thread read meanwhile moved up in 浏览记录, on 我的 too.
        if (page == Destination.Me) historyPage.load()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        MainScreenSaved(
            sessionId, loggedOut, forumId, threadList.choice.value.typeId, page, savedList, messageList, searching, myPosts, allHistory, draftsOpen,
            searchQuery, overScreen, smsDialog, openThread,
        ).writeTo(outState)
    }

    private fun onAction(action: MainAction) {
        when (action) {
            is MainAction.SelectForum -> selectForum(action.forum.fid)
            is MainAction.SelectType -> selectType(action.typeId)
            MainAction.Refresh -> threadList.refresh()
            MainAction.ClearCacheAndRetry -> threadList.clearCacheAndRetry()
            MainAction.LoadMore -> threadList.loadMore()
            is MainAction.OpenThread -> openThread(action.thread, action.atLastPage)
            is MainAction.OpenHistory -> openThread(action.entry, action.atLastPage)
            is MainAction.DeleteHistory -> historyPage.delete(action.tid)
            MainAction.ClearHistory -> historyPage.clear()
            is MainAction.SwitchSaved -> if (action.list != savedList) {
                savedMenu = null
                savedList = action.list
                savedThreads.switchType(action.list.type)
            }
            MainAction.RefreshSaved -> savedThreads.refresh()
            MainAction.LoadMoreSaved -> savedThreads.loadMore()
            is MainAction.ShowSavedMenu -> savedMenu = action.tid
            is MainAction.OpenSaved -> {
                savedMenu = null
                openThread(action.item, action.atLastPage)
            }
            // The sheet stays open, its switch flipped; the forum's answer follows as a message.
            is MainAction.SetReminder -> favorites.setReminder(action.tid, action.on)
            is MainAction.RemoveSaved -> {
                // The row leaves the list when the forum confirms, through the repository's changes.
                savedMenu = null
                favorites.unsave(action.tid, action.reminder)
            }
            is MainAction.SwitchMessages -> if (action.list != messageList) {
                messageList = action.list
                messages.switchType(action.list.type)
            }
            MainAction.RefreshMessages -> messages.refresh()
            MainAction.LoadMoreMessages -> messages.loadMore()
            // The forum marks every notice read when it shows their list, so the dots are what that list found new:
            // they go without a request, unless the forum counts new notices since, when the list loads again, once.
            MainAction.MarkNoticesRead -> if (messages.type == SimpleListType.THREAD_NOTIFY) {
                messages.markAllRead(reload = notiHelper.currentNotification.threadCount > 0)
            }
            is MainAction.OpenMessage -> openMessage(action.item, action.atLastPage)
            MainAction.NewMessage -> smsDialog = SmsDialog()
            is MainAction.EditSms -> smsDialog = smsDialog?.copy(recipient = action.recipient, content = action.content)
            MainAction.SendSms -> sendSms()
            MainAction.CloseSmsDialog -> smsDialog = null
            is MainAction.SubmitSearch -> search(action.query, action.fullText, action.allForums)
            MainAction.CloseSearch -> searching = false
            MainAction.LoadMoreSearch -> searchList.loadMore()
            MainAction.RetrySearch -> searchList.refresh()
            is MainAction.OpenPost -> openPost(action.item, action.atLastPage)
            MainAction.RefreshNewPosts -> newPosts.refresh()
            MainAction.LoadMoreNewPosts -> newPosts.loadMore()
            MainAction.RefreshMyPosts -> myPosts?.let { myList(it).refresh() }
            MainAction.LoadMoreMyPosts -> myPosts?.let { myList(it).loadMore() }
            is MainAction.SortByPostTime -> {
                threadList.sortByPostTime(action.byPostTime)
                reload()
            }
            is MainAction.ShowSticky -> {
                threadList.showSticky(action.show)
                reload()
            }
            MainAction.NewThread -> FragmentUtils.showNewPostActivity(this, forumId, sessionId)
            // The search opens in the forum's threads' place, its field ready to type into.
            MainAction.Search -> {
                page = Destination.Forums
                searching = true
                searchQuery = searchQuery.copy(fromLink = false)
            }
            is MainAction.Open -> {
                // Another page closes 论坛's search, and 我的's pages.
                searching = false
                myPosts = null
                allHistory = false
                draftsOpen = false
                savedMenu = null
                page = action.destination
                when (action.destination) {
                    Destination.Forums -> Unit
                    Destination.NewPosts -> showNewPosts()
                    Destination.Messages -> showMessages()
                    Destination.Favorites -> showSaved()
                    Destination.Me -> historyPage.load()
                }
            }
            MainAction.AllHistory -> {
                allHistory = true
                historyPage.load()
            }
            MainAction.MyThreads -> showMyPosts(MyPosts.Threads)
            MainAction.MyReplies -> showMyPosts(MyPosts.Replies)
            MainAction.Drafts -> {
                draftsOpen = true
                draftsPage.refresh()
            }
            is MainAction.InDrafts -> when (val drafts = action.action) {
                is DraftsAction.Open -> draftsPage.open(drafts.draft)
                is DraftsAction.Delete -> draftsPage.delete(drafts.draft.key)
                is DraftsAction.Check -> draftsPage.check(drafts.id)
                is DraftsAction.Resend -> draftsPage.resend(drafts.id)
                is DraftsAction.Edit -> draftsPage.edit(drafts.id)
                is DraftsAction.DeleteUnsent -> draftsPage.deleteUnsent(drafts.id)
            }
            MainAction.Blacklist -> startActivity(Intent(this, BlacklistActivity::class.java))
            MainAction.Settings -> startActivity(Intent(this, SettingActivity::class.java))
            MainAction.Login -> login.openLastAccount()
            is MainAction.EditLogin -> login.edit(action.username, action.password, action.question, action.answer)
            MainAction.SubmitLogin -> login.submit()
            MainAction.CloseLogin -> {
                transfer.clearError()
                login.close()
            }
            MainAction.ImportSettings -> {
                transfer.clearError()
                settingsFile.launch(arrayOf("*/*"))
            }
            is MainAction.ChangeAppearance -> changeAppearance(action.appearance)
            MainAction.AskForUrl -> urlDialog = urlDialogFor(suggestedUrl())
            is MainAction.EditUrl -> urlDialog = urlDialogFor(action.text)
            is MainAction.OpenUrl -> {
                urlDialog = null
                FragmentUtils.parseUrl(action.text.cleanUrl())?.let { link ->
                    if (link is FragmentArgs.Forum) selectForum(link.fid) else open(link)
                }
            }
            MainAction.CloseUrlDialog -> urlDialog = null
            is MainAction.Logout -> logout(action.forget)
            is MainAction.SwitchAccount -> switchAccount(action.username)
            MainAction.AddAccount -> login.open("", "")
            is MainAction.RemoveAccount -> {
                login.forget(action.username)
                login.refreshAccounts()
                showMessage("已移除账号 ${action.username}")
            }
        }
    }

    private fun urlDialogFor(text: String) = UrlDialog(text, FragmentUtils.parseUrl(text.cleanUrl()) != null)

    /** A forum address on the clipboard, or else the start of a forum's address. */
    private fun suggestedUrl(): String {
        val clipboard = getSystemService(ClipboardManager::class.java)
        val clip = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.cleanUrl()
        return clip?.takeIf { FragmentUtils.parseUrl(it) != null } ?: endpoints.forumPrefix()
    }

    private fun String.cleanUrl() = replace("\n", "").trim()

    private fun changeAppearance(new: Appearance) {
        saveAppearance(settings, appearance, new)
        appearance = new
    }

    /** Shows forum [fid]'s threads, from another page too, as its tab does. */
    private fun selectForum(fid: Int) {
        searching = false
        myPosts = null
        allHistory = false
        draftsOpen = false
        savedMenu = null
        page = Destination.Forums
        if (fid == forumId) return
        loggedOut = false
        threadList.selectForum(fid)
    }

    private fun selectType(id: String) {
        threadList.selectType(id)
        reload()
    }

    /**
     * Loads the forum's threads again from the first page; over another screen, while they don't show, they only go,
     * to load once they show.
     */
    private fun refreshThreads() {
        if (overScreen && (page != Destination.Forums || searching)) threadList.clear() else threadList.refresh()
    }

    /** Loads the list again from its first page, its rows giving way to a loading indicator meanwhile. */
    private fun reload() {
        reloading = true
        threadList.refresh()
    }

    /** Opens [thread], at its last reply if [atLastPage], and records it in 浏览记录. */
    private fun openThread(thread: ThreadSummary, atLastPage: Boolean) {
        showThread(ThreadRequest(thread.tid, thread.title, forumId, thread.authorId, if (atLastPage) -1 else 1, atLastPage))
        readMarks.opened(thread, forumId)
    }

    /**
     * Opens [entry]'s thread from 浏览记录, at its last reply if [atLastPage], as the old 浏览记录 screen does. The thread
     * records itself in the history as it loads.
     */
    private fun openThread(entry: HistoryEntry, atLastPage: Boolean) {
        showThread(ThreadRequest(entry.tid, entry.title, entry.fid, entry.uid, if (atLastPage) -1 else 1, atLastPage))
    }

    /** Opens [request] beside the list on a wide window, or on its own screen. */
    private fun showThread(request: ThreadRequest) {
        if (twoPanes) openThread = request else startActivity(ThreadScreenActivity.intent(this, request))
    }

    private fun myList(list: MyPosts) = if (list == MyPosts.Threads) myThreads else myReplies

    /**
     * Opens 我的帖子 on [list]; a list loads the first time it shows, and later shows what it loaded. Without [load] it
     * only shows what it has.
     */
    private fun showMyPosts(list: MyPosts, load: Boolean = true) {
        searching = false
        myPosts = list
        val viewModel = myList(list)
        viewModel.init(if (list == MyPosts.Threads) SimpleListType.MYPOST else SimpleListType.MYREPLY)
        if (load) viewModel.start()
    }

    /**
     * Loads 收藏's list the first time the page shows; later it shows what it loaded, until pulled to refresh. Without
     * [load] it only shows what it has.
     */
    private fun showSaved(load: Boolean = true) {
        savedThreads.init(savedList.type)
        if (load) savedThreads.start()
        // How far the threads are read, which reading one beside the list or 浏览记录 changed.
        readMarks.loadProgress()
    }

    private val SavedThreads.type get() = if (this == SavedThreads.FAVORITES) SimpleListType.FAVORITES else SimpleListType.ATTENTION

    /** Opens [item]'s thread from 收藏, at its last reply if [atLastPage]. */
    private fun openThread(item: SavedThread, atLastPage: Boolean) {
        val tid = item.tid ?: return
        showThread(ThreadRequest(tid, item.title.orEmpty(), page = if (atLastPage) -1 else 1, atLastPost = atLastPage))
    }

    private val MessageList.type get() = if (this == MessageList.Sms) SimpleListType.SMS else SimpleListType.THREAD_NOTIFY

    /**
     * Shows 消息: the list with something new, the notices if only they are new, as before, or else the one last shown.
     * It loads that list the first time and again when something new came; otherwise it shows what it loaded.
     */
    private fun showMessages() {
        val noti = notiHelper.currentNotification
        val list = when {
            noti.smsCount > 0 -> MessageList.Sms
            noti.threadCount > 0 -> MessageList.Notices
            else -> messageList
        }
        messageList = list
        messages.init(list.type)
        when {
            messages.type != list.type -> messages.switchType(list.type)
            noti.smsCount + noti.threadCount > 0 -> messages.refresh()
            else -> messages.start()
        }
    }

    /**
     * Opens 消息 on [list]. It loads that list the first time and again when something new came for it; otherwise it
     * shows what it loaded.
     */
    private fun openMessages(list: MessageList) {
        searching = false
        myPosts = null
        allHistory = false
        draftsOpen = false
        page = Destination.Messages
        messageList = list
        messages.init(list.type)
        val noti = notiHelper.currentNotification
        when {
            messages.type != list.type -> messages.switchType(list.type)
            (if (list == MessageList.Sms) noti.smsCount else noti.threadCount) > 0 -> messages.refresh()
            else -> messages.start()
        }
    }

    /**
     * Opens a conversation on its own screen, or what a notice is about, as the old list did: the post it names, or
     * with [atLastPage] the thread's last page, or the user of a friend request.
     */
    private fun openMessage(item: Message, atLastPage: Boolean) {
        val tid = item.tid
        val pid = item.pid
        val uid = item.uid
        when {
            messageList == MessageList.Sms -> if (uid != null) FragmentUtils.showSmsActivity(this, false, uid, item.author)
            HiUtils.isValidId(pid) -> showThread(ThreadRequest(tid.orEmpty(), item.title.orEmpty(), pid = pid))
            HiUtils.isValidId(tid) -> showThread(ThreadRequest(tid.orEmpty(), item.title.orEmpty(), page = if (atLastPage) -1 else 1, atLastPost = atLastPage))
            HiUtils.isValidId(uid) -> FragmentUtils.showUserInfoActivity(this, false, uid, item.author)
        }
    }

    /**
     * Sends 写短消息 as the old list did; it closes once sent, and the conversations load again. While it is on its way
     * the dialog says so, after a rotation too.
     */
    private fun sendSms() {
        val dialog = smsDialog ?: return
        smsSending.send(dialog.recipient.trim(), dialog.content.trim())
    }

    private fun onSmsSent(outcome: SmsOutcome) {
        if (outcome.sent) {
            smsDialog = null
            if (messages.type == SimpleListType.SMS) messages.refresh()
        }
        showMessage(outcome.message)
    }

    private fun onMessagesEvent(event: SimpleListViewModel.Event) {
        when (event) {
            // Loading a list clears its unread count.
            is SimpleListViewModel.Event.Loaded -> updateUnread()
            is SimpleListViewModel.Event.Failed -> showMessage(event.message)
            SimpleListViewModel.Event.NotLoggedIn -> {
                loggedOut = true
                login.openLastAccount()
            }
        }
    }

    /**
     * Loads 今日新帖 the first time the page shows; later it shows what it loaded, until pulled to refresh. Without
     * [load] it only shows what it has.
     */
    private fun showNewPosts(load: Boolean = true) {
        newPosts.init(SimpleListType.NEW_POSTS)
        if (load) newPosts.start()
    }

    /** Sends a search, as the old search screen did: one request now, and more pages as the user scrolls. */
    private fun search(query: String, fullText: Boolean, allForums: Boolean, fromLink: Boolean = false) {
        searchQuery = SearchResults(query, fullText, allForums, fromLink = fromLink)
        searchList.init(SimpleListType.SEARCH)
        searchList.setSearch(SearchBean(query = query, isFulltext = fullText, forum = if (allForums) "0" else forumId.toString()))
        searchList.refresh()
    }

    /**
     * Opens a search result, a new post or one of the user's own, as the old lists did: the post it names or the
     * thread, or with [atLastPage] the thread's last page. It opens beside the list on a wide window, a full-text
     * result's post too, though it comes without its thread's ID.
     */
    private fun openPost(item: Message, atLastPage: Boolean) {
        val tid = item.tid.takeIf { HiUtils.isValidId(it) }
        val pid = item.pid.takeIf { HiUtils.isValidId(it) }
        val title = item.title.orEmpty()
        when {
            tid == null && pid == null ->
                item.from?.takeIf { HiUtils.isValidId(it) }?.let { FragmentUtils.showUserInfoActivity(this, false, it, item.author) }
            pid != null -> showThread(ThreadRequest(tid.orEmpty(), title, pid = pid))
            else -> showThread(ThreadRequest(tid.orEmpty(), title, starterUid = item.from.orEmpty(), page = if (atLastPage) -1 else 1, atLastPost = atLastPage))
        }
    }

    private fun onSavedEvent(event: SimpleListViewModel.Event) {
        when (event) {
            is SimpleListViewModel.Event.Loaded -> Unit
            is SimpleListViewModel.Event.Failed -> showMessage(event.message)
            // As the forum's list does.
            SimpleListViewModel.Event.NotLoggedIn -> {
                loggedOut = true
                login.openLastAccount()
            }
        }
    }

    private fun onListEvent(event: ThreadListViewModel.Event) {
        when (event) {
            is ThreadListViewModel.Event.Loaded -> {
                loggedOut = false
                reloading = false
            }
            is ThreadListViewModel.Event.Failed -> {
                reloading = false
                showMessage(event.message)
            }
            ThreadListViewModel.Event.NotLoggedIn -> {
                reloading = false
                loggedOut = true
                login.openLastAccount()
            }
            ThreadListViewModel.Event.UidLearned -> login.refreshAccounts()
            ThreadListViewModel.Event.FirstPageEmpty -> showMessage("置顶贴较多，请在网页版论坛 个人中心 将 论坛个性化设定 - 每页主题 设为 默认")
            ThreadListViewModel.Event.Offline -> {
                reloading = false
                offlineTries++
            }
        }
    }

    /** Results of posts sent from this screen, and deletions that change this forum's list. */
    private fun onPostEvent(event: PostEvent) {
        val result = PostResult.of(event, sessionId, forumId)
        if (result.take) postSender.events.take(event)
        if (result.threadDeleted) refreshThreads()
        // A post sent from here, such as a new thread from 草稿, takes its draft or leaves it in the outbox.
        if (result.own != null && result.own != PostResult.Own.Sending) outbox.refresh()
        when (val own = result.own) {
            null -> Unit
            PostResult.Own.Sending -> showMessage("正在发表...")
            is PostResult.Own.Posted -> {
                showMessage(own.message)
                own.thread?.let(::showThread)
                threadList.refresh()
            }
            is PostResult.Own.SessionExpired -> FragmentUtils.showNewPostActivity(this, own.fid, sessionId, sessionExpired = true)
            is PostResult.Own.MaybeSent -> {
                // 正在发表... is over, and would cover the card's buttons.
                snackbar.currentSnackbarData?.dismiss()
                unsent.show(own.id, own.mode, own.cause)
            }
            is PostResult.Own.Failed -> showMessage(own.message)
        }
    }

    private fun onDraftsEvent(event: DraftsViewModel.Event) {
        when (event) {
            is DraftsViewModel.Event.Message -> showMessage(event.text)
            is DraftsViewModel.Event.Open -> openDraft(event.draft)
            is DraftsViewModel.Event.Deleted -> lifecycleScope.launch {
                if (snackbar.showSnackbar("已删除 1 条草稿", actionLabel = "撤销") == SnackbarResult.ActionPerformed) {
                    draftsPage.undo(event.draft)
                }
            }
        }
    }

    /**
     * Goes on with [draft] from 草稿: a new thread in the editor; a reply or an edit on its thread's screen, opened at
     * the post it is about or at the page it was written on, as opening the thread anywhere else would load it.
     */
    private fun openDraft(draft: Draft) {
        if (draft.mode == PostHelper.MODE_NEW_THREAD) return FragmentUtils.showNewPostActivity(this, draft.fid, sessionId)
        val pid = draft.pid?.takeIf { draft.mode != PostHelper.MODE_REPLY_THREAD && draft.mode != PostHelper.MODE_QUICK_REPLY }
        startActivity(
            ThreadScreenActivity.intent(
                this,
                ThreadRequest(
                    tid = draft.tid.orEmpty(),
                    title = draft.threadTitle.orEmpty(),
                    fid = draft.fid,
                    page = draft.page.coerceAtLeast(1),
                    pid = pid,
                    draft = draft.key,
                ),
            ),
        )
    }

    /** 重发 settled a new thread that may not have gone out: it says how, and the list shows it. */
    private fun onUnsentEvent(event: UnsentPostViewModel.Event) {
        showMessage(
            when (event) {
                is UnsentPostViewModel.Event.AlreadyPosted -> alreadyPostedMessage(event.mode)
                is UnsentPostViewModel.Event.Sent -> "发表成功!"
            },
        )
        outbox.refresh()
        threadList.refresh()
    }

    /**
     * A settings file imported from the login sheet shows at once: the appearance here, the forums as the screen is
     * drawn again with the sheet gone, and the text size and font as the screen is made again (TextScale).
     */
    private fun onTransferEvent(event: TransferEvent) {
        when (event) {
            // Only the settings page exports.
            is TransferEvent.Share -> Unit
            TransferEvent.Imported -> appearance = readAppearance(settings)
            TransferEvent.FontDownloaded -> Unit
            is TransferEvent.Message -> UIUtils.toast(event.text)
        }
    }

    /** What the main screen does with a login, typed in or automatic. */

    private fun onLoginEvent(event: LoginEvent) {
        login.take(event)
        when (event) {
            // The sheet shows the progress.
            is LoginEvent.Started -> Unit
            // The session ended and no password is kept (#4).
            is LoginEvent.SessionEnded -> {
                login.refreshAccounts()
                UIUtils.toast("登录已过期，请重新登录")
                login.openLastAccount()
            }
            is LoginEvent.Ended -> if (event.outcome == LoginOutcome.Success) {
                if (event.manual) {
                    UIUtils.toast("登录成功")
                    // A login typed in may be another account's.
                    onAccountChanged()
                } else {
                    login.refreshAccounts()
                    loggedOut = false
                    refreshThreads()
                    chores.afterLogin()
                }
            } else {
                // The forum refused them: the login details go. The saved account stays, as no password is kept
                // with it (#4): a mistyped password doesn't take it off the accounts to switch between.
                if (event.outcome is LoginOutcome.Refused) login.dropRefusedLogin()
                // A typed login left the account before it; what showed of that one goes.
                if (event.manual && !login.isLoggedIn()) onAccountChanged() else login.refreshAccounts()
                // A login typed into a sheet shows its error there, whether this screen's or the editor's.
                if (!event.manual) showMessage(login.failureMessage(event.outcome))
            }
        }
    }

    private fun logout(forget: Boolean) {
        login.logout(forget)
        onAccountChanged()
        showMessage(if (forget) "已退出登录并清除登录信息" else "已退出登录")
        login.openLastAccount()
    }

    /**
     * Switches to saved account [username] at once if its session was kept; otherwise the login sheet opens for it,
     * and the switch happens when the user logs in.
     */
    private fun switchAccount(username: String) {
        if (!login.switchTo(username)) return
        onAccountChanged()
        showMessage("已切换到 ${settings.username}")
    }

    /**
     * Another account is current, or none. What showed of the last one goes: its lists, the unread count, the picks in
     * 收藏. The forum's threads load again, once, and so does the page shown, for this account; the other pages load
     * when next shown. The repositories drop what a request of the last account brings back (TD-22).
     */
    private fun onAccountChanged() {
        login.refreshAccounts()
        updateUnread()
        savedMenu = null
        savedCounts = emptyMap()
        listOf(savedThreads, messages, searchList, newPosts, myThreads, myReplies).forEach { it.clear() }
        outbox.refresh()
        if (!login.isLoggedIn()) {
            threadList.clear()
            loggedOut = true
            return
        }
        loggedOut = false
        refreshThreads()
        chores.afterLogin()
        val mine = myPosts
        when {
            mine != null -> showMyPosts(mine)
            page == Destination.Favorites -> showSaved()
            page == Destination.Messages -> showMessages()
            page == Destination.NewPosts -> showNewPosts()
            else -> Unit
        }
    }

    private fun showMessage(message: String?) {
        if (message.isNullOrEmpty()) return
        lifecycleScope.launch { snackbar.showSnackbar(message) }
    }

    private fun updateUnread() {
        val noti = notiHelper.currentNotification
        unreadMessages = noti.smsCount + noti.threadCount
        newNotices = noti.threadCount
    }

    private fun forums(): List<ForumEntry> = settings.forums.map { ForumEntry(it, forumName(it)) }

    private fun forumName(fid: Int): String = HiUtils.getForumByFid(fid)?.name ?: "论坛 $fid"
}
