package com.lichader.hipdanext.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a link goes: which places are pages of the main screen. */
class FragmentArgsTest {

    @Test
    fun onlyTheMainScreenKindsArePagesOfIt() {
        val all = listOf(
            FragmentArgs.Forum(2), FragmentArgs.Thread("3000001"), FragmentArgs.UserInfo("200001"), FragmentArgs.Sms,
            FragmentArgs.ThreadNotify, FragmentArgs.SmsDetail("200001", "someone"), FragmentArgs.Search,
            FragmentArgs.Favorite, FragmentArgs.NewThread(), FragmentArgs.NewPosts, FragmentArgs.UserThreads("200001"),
            FragmentArgs.SearchFor("x", false), FragmentArgs.Attention, FragmentArgs.MyThreads, FragmentArgs.MyReplies,
        )

        assertEquals(
            listOf(
                FragmentArgs.Sms, FragmentArgs.ThreadNotify, FragmentArgs.Search, FragmentArgs.Favorite, FragmentArgs.NewPosts,
                FragmentArgs.SearchFor("x", false), FragmentArgs.Attention, FragmentArgs.MyThreads, FragmentArgs.MyReplies,
            ),
            all.filter { it.isMainScreenPage },
        )
    }
}
