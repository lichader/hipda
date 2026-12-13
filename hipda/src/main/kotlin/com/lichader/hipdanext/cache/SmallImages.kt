package com.lichader.hipdanext.cache

import com.lichader.hipdanext.R
import com.lichader.hipdanext.forum.HiPdaEndpoints

/**
 * Pictures on the forum that the app has its own copy of, found by their address on the image server or the forum
 * server, as the site adapter's [HiPdaEndpoints] gives it.
 */
class SmallImages(private val endpoints: HiPdaEndpoints) {

    /** The app's picture for [url]; 0 if it has none. */
    fun drawable(url: String): Int =
        PICTURES.entries.firstOrNull { (path, _) -> url in endpoints.forumFile(path) }?.value ?: 0

    private companion object {
        /** Each picture's path in the forum's folder. */
        val PICTURES = mapOf("attachments/day_140621/1406211752793e731a4fec8f7b.png" to R.drawable.win)
    }
}
