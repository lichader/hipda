package com.lichader.hipdanext.glide

import com.lichader.hipdanext.cache.ImageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** An image's progress or result, as the image views read it. */
class GlideImageEventTest {

    @Test
    fun anEventCarriesTheAddressProgressAndStatus() {
        val event = GlideImageEvent("https://example.invalid/a.jpg", 42, ImageInfo.IN_PROGRESS)

        assertEquals("https://example.invalid/a.jpg", event.imageUrl)
        assertEquals(42, event.progress)
        assertEquals(ImageInfo.IN_PROGRESS, event.status)
        assertNull(GlideImageEvent(null, 100, ImageInfo.IN_PROGRESS).imageUrl)
    }
}
