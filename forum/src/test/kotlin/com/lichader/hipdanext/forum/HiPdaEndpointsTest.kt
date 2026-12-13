package com.lichader.hipdanext.forum

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HiPdaEndpointsTest {

    @Test
    fun anAvatarIsOnTheImageServerInFoldersOfTheUserId() {
        val endpoints = HiPdaEndpoints(object : ForumConfig by TestForumConfig() {
            override val imageHost = "https://img.invalid"
        })
        assertEquals("https://img.invalid/forum/uc_server/data/avatar/000/64/12/39_avatar_middle.jpg", endpoints.avatar("641239"))
        assertEquals("https://img.invalid/forum/uc_server/data/avatar/123/45/67/89_avatar_middle.jpg", endpoints.avatar("123456789"))
    }

    @Test
    fun withoutAnImageHostAvatarsAreOnTheForumServer() {
        assertEquals(
            "https://forum.invalid/forum/uc_server/data/avatar/000/00/00/07_avatar_middle.jpg",
            HiPdaEndpoints(TestForumConfig()).avatar("7"),
        )
    }

    @Test
    fun onlyAUserIdHasAnAvatar() {
        val endpoints = HiPdaEndpoints(TestForumConfig())
        listOf("", "abc", "12a", "1234567890").forEach { assertNull(it, endpoints.avatar(it)) }
    }

    @Test
    fun anAvatarIsToldApartFromOtherPictures() {
        val endpoints = HiPdaEndpoints(object : ForumConfig by TestForumConfig() {
            override val imageHost = "https://img.invalid"
        })
        assertTrue(endpoints.isAvatar(endpoints.avatar("641239")!!))
        assertTrue(endpoints.isAvatar("https://img.invalid/forum/uc_server/data/avatar/000/00/00/07_avatar_middle.jpg?1"))
        assertFalse(endpoints.isAvatar("https://img.invalid/forum/attachments/day_140621/a.png"))
        assertFalse(endpoints.isAvatar("https://forum.invalid/forum/uc_server/data/avatar/000/00/00/07_avatar_middle.jpg"))
        assertFalse(endpoints.isAvatar("https://example.invalid/forum/uc_server/data/avatar/000/00/00/07_avatar_middle.jpg"))
    }

    @Test
    fun aForumFileIsOnTheImageServerAndOnTheForumServer() {
        val endpoints = HiPdaEndpoints(object : ForumConfig by TestForumConfig() {
            override val imageHost = "https://img.invalid"
        })
        assertEquals(
            listOf("https://img.invalid/forum/attachments/day_1/a.png", "https://forum.invalid/forum/attachments/day_1/a.png"),
            endpoints.forumFile("attachments/day_1/a.png"),
        )
    }
}
