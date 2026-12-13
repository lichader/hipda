package com.lichader.hipdanext.ui

/** Where a link, a notification or a shortcut goes: [FragmentUtils.parse] reads it, [FragmentUtils.show] opens it. */
sealed interface FragmentArgs {

    /** Forum [fid]'s thread list, on the main screen. */
    data class Forum(val fid: Int) : FragmentArgs

    /** Thread [tid] at [page] and [floor] (0 for the defaults), or the post [postId], in thread [tid] if it is known. */
    data class Thread(val tid: String?, val page: Int = 0, val floor: Int = 0, val postId: String? = null) : FragmentArgs

    /** User [uid]'s profile. */
    data class UserInfo(val uid: String) : FragmentArgs

    /** User [uid]'s profile, showing their threads. */
    data class UserThreads(val uid: String) : FragmentArgs

    /** The conversation with user [uid], [username]. */
    data class SmsDetail(val uid: String?, val username: String?) : FragmentArgs

    /** The editor for a new thread in forum [fid], from the screen of session [parentId]. */
    data class NewThread(val fid: Int = 0, val parentId: String? = null) : FragmentArgs

    /** 消息's list of messages. */
    data object Sms : FragmentArgs

    /** 消息's list of notices. */
    data object ThreadNotify : FragmentArgs

    data object Search : FragmentArgs

    data object Favorite : FragmentArgs

    data object NewPosts : FragmentArgs

    /** 论坛's search for [query] in all forums, in the posts' text if [fullText] or else in the titles. */
    data class SearchFor(val query: String, val fullText: Boolean) : FragmentArgs

    /** 收藏 on 有提醒. */
    data object Attention : FragmentArgs

    /** 我的帖子. */
    data object MyThreads : FragmentArgs

    /** 我的回复. */
    data object MyReplies : FragmentArgs

    /** Whether this is a page of the main screen: 消息 on either list, 收藏 on either, 今日新帖, the search, 我的帖子 or 我的回复. */
    val isMainScreenPage: Boolean
        get() = this == Sms || this == ThreadNotify || this == Favorite || this == NewPosts || this == Search ||
            this is SearchFor || this == Attention || this == MyThreads || this == MyReplies
}
