package com.lichader.hipdanext.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lichader.hipdanext.R
import com.lichader.hipdanext.cache.SmallImages
import com.lichader.hipdanext.di.SingletonEntryPoint
import com.lichader.hipdanext.forum.HiPdaEndpoints
import com.lichader.hipdanext.utils.HiUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.net.CookieManager

/**
 * The picture addresses the site adapter builds are the ones `HiUtils` built before them, byte for byte, so Glide's
 * caches, keyed by address, still hit after the update. [Old] is a copy of the code they replaced.
 */
@RunWith(AndroidJUnit4::class)
class AvatarAddressTest {

    private val settings = SingletonEntryPoint.get().settings()
    private val endpoints = HiPdaEndpoints(SettingsForumConfig(settings, CookieManager().cookieStore))

    /** The hosts the app has had: the defaults, a site's own image host, and no image host saved. */
    private val hosts = listOf(
        HiUtils.ForumServer to HiUtils.ImageHost,
        HiUtils.ForumServer to "https://img01.4d4y.com",
        "https://forum.invalid" to "https://img.invalid",
        HiUtils.ForumServer to null,
    )

    private val uids = listOf("0", "1", "7", "42", "641239", "1000000", "123456789")

    private val paths = listOf(
        "attachments/day_140621/1406211752793e731a4fec8f7b.png",
        "attachments/day_261128/a.jpg",
        "images/smilies/default/smile.gif",
    )

    @Test
    fun anAvatarHasTheSameAddressAsBefore() {
        for ((server, imageHost) in hosts) {
            val old = useHosts(server, imageHost)
            for (uid in uids) assertEquals("$imageHost $uid", old.avatar(uid), endpoints.avatar(uid))
        }
    }

    @Test
    fun whatHadNoAvatarStillHasNone() {
        val old = useHosts(HiUtils.ForumServer, HiUtils.ImageHost)
        for (uid in listOf("", "1234567890", "12a", "-1", " 1")) {
            assertEquals(uid, "", old.avatar(uid))
            assertNull(uid, endpoints.avatar(uid))
        }
    }

    @Test
    fun theSameAddressesAreAvatars() {
        for ((server, imageHost) in hosts) {
            val old = useHosts(server, imageHost)
            val urls = uids.map { endpoints.avatar(it)!! } + paths.flatMap { endpoints.forumFile(it) } +
                listOf(server + "/forum/uc_server/data/avatar/000/00/00/01_avatar_middle.jpg", "https://example.invalid/a.jpg")
            for (url in urls) assertEquals(url, old.isAvatar(url), endpoints.isAvatar(url))
        }
    }

    @Test
    fun theAppsOwnPicturesAreFoundAtTheSameAddresses() {
        for ((server, imageHost) in hosts) {
            val old = useHosts(server, imageHost)
            val smallImages = SmallImages(endpoints)
            for (path in paths) {
                assertEquals(path, old.forumFile(path), endpoints.forumFile(path))
                for (url in old.forumFile(path)) assertEquals(url, old.smallImage(url), smallImages.drawable(url))
            }
        }
    }

    private fun useHosts(server: String, imageHost: String?): Old {
        settings.forumServer = server
        settings.imageHost = imageHost
        return Old(server, imageHost)
    }

    /** `HiUtils.updateBaseUrls`, `getAvatarUrlByUid` and `SmallImages` as they were. */
    private class Old(forumServer: String, imageHost: String?) {
        val baseUrl = "$forumServer/forum/"
        val imageBaseUrl = "${imageHost ?: HiUtils.ImageHost}/forum/"
        val avatarBaseUrl = imageBaseUrl + "uc_server/data/avatar/"

        fun avatar(uid: String): String {
            if (uid.isEmpty() || uid.length > AVATAR_BASE.length || !uid.all { it.isDigit() }) return ""
            val fullUid = AVATAR_BASE.substring(0, AVATAR_BASE.length - uid.length) + uid
            return avatarBaseUrl +
                fullUid.substring(0, 3) + "/" +
                fullUid.substring(3, 5) + "/" +
                fullUid.substring(5, 7) + "/" +
                fullUid.substring(7, 9) + "_avatar_middle.jpg"
        }

        fun isAvatar(url: String) = url.startsWith(avatarBaseUrl)

        fun forumFile(path: String) = listOf(imageBaseUrl + path, baseUrl + path)

        private val smallImages = mapOf(
            imageBaseUrl + "attachments/day_140621/1406211752793e731a4fec8f7b.png" to R.drawable.win,
            baseUrl + "attachments/day_140621/1406211752793e731a4fec8f7b.png" to R.drawable.win,
        )

        fun smallImage(url: String) = smallImages[url] ?: 0

        private companion object {
            const val AVATAR_BASE = "000000000"
        }
    }
}
