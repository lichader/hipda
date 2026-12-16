package com.lichader.hipdanext.ui.main

import android.os.Bundle
import com.lichader.hipdanext.forum.lists.SavedThreads
import com.lichader.hipdanext.ui.thread.ThreadRequest
import java.util.UUID

/**
 * What the main screen keeps in its saved instance state, through a configuration change and the process going while
 * it is in the background: where the user is, and what they typed.
 */
internal data class MainScreenSaved(
    /** Tells this screen's posts' results from other screens'. */
    val sessionId: String,
    val loggedOut: Boolean,
    val forumId: Int,
    /** The forum's thread type; null if none was kept. */
    val typeId: String?,
    val page: Destination,
    val savedList: SavedThreads,
    val messageList: MessageList,
    val searching: Boolean,
    val myPosts: MyPosts?,
    val allHistory: Boolean,
    /** 草稿 is open from 我的. */
    val draftsOpen: Boolean,
    /** The last search sent: its words, and whether in the full text and all forums; its results are not kept. */
    val searchQuery: SearchResults,
    val overScreen: Boolean,
    /** What was typed into 写短消息, while it is open; a message being sent is not sent again by itself. */
    val smsDialog: SmsDialog?,
    /** The thread open beside the list. */
    val openThread: ThreadRequest?,
) {

    fun writeTo(out: Bundle) {
        out.putString(SESSION, sessionId)
        out.putBoolean(LOGGED_OUT, loggedOut)
        out.putInt(FORUM, forumId)
        out.putString(TYPE, typeId)
        out.putString(PAGE, page.name)
        out.putString(SAVED, savedList.name)
        out.putString(MESSAGES, messageList.name)
        out.putBoolean(SEARCHING, searching)
        myPosts?.let { out.putString(MY_POSTS, it.name) }
        out.putBoolean(ALL_HISTORY, allHistory)
        out.putBoolean(DRAFTS, draftsOpen)
        out.putString(SEARCH_QUERY, searchQuery.query)
        out.putBoolean(SEARCH_FULLTEXT, searchQuery.fullText)
        out.putBoolean(SEARCH_ALL_FORUMS, searchQuery.allForums)
        out.putBoolean(SEARCH_FROM_LINK, searchQuery.fromLink)
        out.putBoolean(OVER_SCREEN, overScreen)
        smsDialog?.let {
            out.putString(SMS_TO, it.recipient)
            out.putString(SMS_TEXT, it.content)
        }
        openThread?.let {
            out.putString(THREAD, it.tid)
            out.putString(THREAD_TITLE, it.title)
            out.putInt(THREAD_FORUM, it.fid)
            out.putString(THREAD_STARTER, it.starterUid)
        }
    }

    companion object {

        fun from(state: Bundle) = MainScreenSaved(
            sessionId = state.getString(SESSION) ?: UUID.randomUUID().toString(),
            loggedOut = state.getBoolean(LOGGED_OUT),
            forumId = state.getInt(FORUM),
            typeId = state.getString(TYPE),
            page = state.getString(PAGE)?.let(Destination::valueOf) ?: Destination.Forums,
            savedList = state.getString(SAVED)?.let(SavedThreads::valueOf) ?: SavedThreads.FAVORITES,
            messageList = state.getString(MESSAGES)?.let(MessageList::valueOf) ?: MessageList.Sms,
            searching = state.getBoolean(SEARCHING),
            myPosts = state.getString(MY_POSTS)?.let(MyPosts::valueOf),
            allHistory = state.getBoolean(ALL_HISTORY),
            draftsOpen = state.getBoolean(DRAFTS),
            searchQuery = SearchResults(
                state.getString(SEARCH_QUERY).orEmpty(),
                state.getBoolean(SEARCH_FULLTEXT),
                state.getBoolean(SEARCH_ALL_FORUMS),
                fromLink = state.getBoolean(SEARCH_FROM_LINK),
            ),
            overScreen = state.getBoolean(OVER_SCREEN),
            smsDialog = state.getString(SMS_TEXT)?.let { SmsDialog(state.getString(SMS_TO).orEmpty(), it) },
            openThread = state.getString(THREAD)?.let { tid ->
                ThreadRequest(
                    tid,
                    state.getString(THREAD_TITLE).orEmpty(),
                    state.getInt(THREAD_FORUM),
                    state.getString(THREAD_STARTER).orEmpty(),
                )
            },
        )

        private const val SESSION = "session"
        private const val LOGGED_OUT = "logged_out"
        private const val FORUM = "forum"
        private const val TYPE = "type"
        private const val PAGE = "page"
        private const val SAVED = "saved"
        private const val MESSAGES = "messages"
        private const val SMS_TO = "sms_to"
        private const val SMS_TEXT = "sms_text"
        private const val SEARCHING = "searching"
        private const val MY_POSTS = "my_posts"
        private const val ALL_HISTORY = "all_history"
        private const val DRAFTS = "drafts"
        private const val SEARCH_QUERY = "search_query"
        private const val SEARCH_FULLTEXT = "search_fulltext"
        private const val SEARCH_ALL_FORUMS = "search_all_forums"
        private const val SEARCH_FROM_LINK = "search_from_link"
        private const val OVER_SCREEN = "over_screen"
        private const val THREAD = "thread"
        private const val THREAD_TITLE = "thread_title"
        private const val THREAD_FORUM = "thread_forum"
        private const val THREAD_STARTER = "thread_starter"
    }
}
