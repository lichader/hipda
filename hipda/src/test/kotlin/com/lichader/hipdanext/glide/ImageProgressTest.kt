package com.lichader.hipdanext.glide

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lichader.hipdanext.cache.ImageInfo
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** A picture's download progress, as the image views show it. */
@RunWith(AndroidJUnit4::class)
class ImageProgressTest {

    /** The progress [send] reports for [url]. */
    private fun progress(url: String, send: () -> Unit): List<Int> = runBlocking {
        val got = mutableListOf<Int>()
        val job = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
            ImageEvents.events.filter { it.imageUrl == url }.collect {
                assertEquals(ImageInfo.IN_PROGRESS, it.status)
                got += it.progress
            }
        }
        send()
        job.cancel()
        got
    }

    @Test
    fun aDownloadOfKnownLengthReportsItsPercent() {
        val url = "https://img.invalid/known.jpg"
        assertEquals(listOf(25, 100), progress(url) {
            val listener = MyGlideModule.progress()
            listener.update(url, 25, 100, false)
            listener.update(url, 100, 100, true)
        })
    }

    @Test
    fun aDownloadInChunksReportsOnlyItsEnd() {
        val url = "https://img.invalid/chunked.jpg"
        assertEquals("no negative percent", listOf(100), progress(url) {
            val listener = MyGlideModule.progress()
            listener.update(url, 4096, -1, false)
            listener.update(url, 8192, -1, true)
        })
    }

    @Test
    fun aDownloadInManySmallReadsReportsEachPercentOnce() {
        val url = "https://img.invalid/large.jpg"
        val size = 1_000_000L
        val got = progress(url) {
            val listener = MyGlideModule.progress()
            // Reads of 2 KB, as a slow connection hands them over: about five to a percent.
            (2048L..size step 2048).forEach { listener.update(url, it, size, false) }
            listener.update(url, size, size, true)
        }
        assertEquals("each percent once, then the end", (0..100).toList() + 100, got)
    }

    @Test
    fun eachDownloadCountsItsOwnPercent() {
        val url = "https://img.invalid/again.jpg"
        assertEquals("a second download of the same picture reports its percent again", listOf(50, 50), progress(url) {
            MyGlideModule.progress().update(url, 50, 100, false)
            MyGlideModule.progress().update(url, 50, 100, false)
        })
    }
}
