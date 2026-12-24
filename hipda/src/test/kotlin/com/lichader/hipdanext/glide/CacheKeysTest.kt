package com.lichader.hipdanext.glide

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bumptech.glide.Glide
import com.bumptech.glide.load.Key
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.engine.cache.SafeKeyGenerator
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.ModelLoader
import com.bumptech.glide.load.model.MultiModelLoaderFactory
import com.bumptech.glide.signature.ObjectKey
import com.bumptech.glide.util.pool.FactoryPools
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * The avatar and image loaders keep their cache keys and avatar file names: a change would make every user download
 * their cached avatars and images again.
 */
@RunWith(AndroidJUnit4::class)
class CacheKeysTest {

    private val avatarUrl = "https://img02.4d4y.com/forum/uc_server/data/avatar/000/12/34/56_avatar_middle.jpg"
    private val imageUrl = "https://img02.4d4y.com/forum/attachments/day_201010/1010101010abcdef.jpg"
    private val factories = MultiModelLoaderFactory(FactoryPools.threadSafeList())

    /** The bytes [key] gives Glide's disk cache key, as they are. */
    private fun diskCacheBytes(key: Key): ByteArray {
        val bytes = ByteArrayOutputStream()
        key.updateDiskCacheKey(object : MessageDigest("record") {
            override fun engineUpdate(input: Byte) = bytes.write(input.toInt())
            override fun engineUpdate(input: ByteArray, offset: Int, len: Int) = bytes.write(input, offset, len)
            override fun engineDigest(): ByteArray = bytes.toByteArray()
            override fun engineReset() = bytes.reset()
        })
        return bytes.toByteArray()
    }

    private fun avatarLoadData(model: AvatarModel): ModelLoader.LoadData<InputStream> {
        val data: ModelLoader.LoadData<InputStream>? =
            AvatarLoader.Factory(OkHttpClient()).build(factories).buildLoadData(model, 100, 100, Options())
        return data!!
    }

    private fun imageLoadData(url: GlideUrl): ModelLoader.LoadData<InputStream> {
        val data: ModelLoader.LoadData<InputStream>? =
            OkHttpUrlLoader.Factory(OkHttpClient()).build(factories).buildLoadData(url, 100, 100, Options())
        return data!!
    }

    @Test
    fun anAvatarKeepsItsDiskCacheKey() {
        val key = avatarLoadData(AvatarModel(avatarUrl)).sourceKey

        assertEquals(ObjectKey(AvatarModel(avatarUrl)), key)
        assertArrayEquals(avatarUrl.toByteArray(Charsets.UTF_8), diskCacheBytes(key))
        // The name Glide gives the cached file.
        assertEquals("6bf214a7b15235da2059e2fe93a99ecb3dad629bbfcea221ce64abf9498cfc85", SafeKeyGenerator().getSafeKey(key))
    }

    @Test
    fun anImageKeepsItsDiskCacheKey() {
        val data = imageLoadData(GlideUrl(imageUrl))

        assertEquals(ObjectKey(GlideUrl(imageUrl)), data.sourceKey)
        assertArrayEquals(imageUrl.toByteArray(Charsets.UTF_8), diskCacheBytes(data.sourceKey))
        assertEquals("df5ab04a6b09c7e041482a19a2468862314e59036bceea3340c5442f1f82da86", SafeKeyGenerator().getSafeKey(data.sourceKey))
        assertTrue(data.fetcher is ImageStreamFetcher)
    }

    @Test
    fun theLoadersHandleEveryModelTheyAreGiven() {
        val avatars = AvatarLoader.Factory(OkHttpClient()).build(factories)
        val images = OkHttpUrlLoader.Factory(OkHttpClient()).build(factories)

        assertTrue(avatars.handles(AvatarModel("https://example.invalid/a.jpg")))
        assertTrue(images.handles(GlideUrl("https://example.invalid/a.jpg")))
        assertTrue(avatarLoadData(AvatarModel(avatarUrl)).fetcher is AvatarStreamFetcher)
    }

    @Test
    fun avatarModelsAreEqualByAddress() {
        val model = AvatarModel(avatarUrl)

        assertEquals(avatarUrl, model.url)
        assertEquals(AvatarModel(avatarUrl), model)
        assertEquals(avatarUrl.hashCode(), model.hashCode())
        assertEquals(avatarUrl, model.toString())
        assertNotEquals(AvatarModel("$avatarUrl?1"), model)
        assertFalse(model.equals(avatarUrl))
        assertFalse(model.equals(null))
    }

    @Test
    fun anAvatarIsCachedInAFileNamedAfterItsPath() {
        val dir = Glide.getPhotoCacheDir(ApplicationProvider.getApplicationContext(), "avatar")

        assertEquals(File(dir, "000_12_34_56_avatar_middle.jpg"), GlideHelper.getAvatarFile(avatarUrl))
        assertEquals(File(dir, "000_12_34_56_avatar_middle.jpg"), GlideHelper.getAvatarFile("$avatarUrl?1733400000000"))
        assertNull(GlideHelper.getAvatarFile(imageUrl))
    }

    @Test
    fun aRefreshedAvatarGetsANewAddressButKeepsItsFile() {
        val url = "https://img02.4d4y.com/forum/uc_server/data/avatar/000/12/34/57_avatar_middle.jpg"
        val file = GlideHelper.getAvatarFile(url)!!
        file.parentFile!!.mkdirs()
        file.writeText("avatar")

        runBlocking { GlideHelper.clearAvatarCache(url) }

        assertFalse(file.exists())
        val refreshed = AvatarModel(url)
        assertTrue(refreshed.url, Regex("""\Q$url\E\?\d+""").matches(refreshed.url))
        assertEquals(file, GlideHelper.getAvatarFile(refreshed.url))
    }

    @Test
    fun anImageMayLoadWithoutAScreen() {
        assertTrue(GlideHelper.isOkToLoad(null))
        assertTrue(GlideHelper.isOkToLoad(ApplicationProvider.getApplicationContext()))
    }
}
