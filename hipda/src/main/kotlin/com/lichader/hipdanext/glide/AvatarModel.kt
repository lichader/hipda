package com.lichader.hipdanext.glide

import java.util.concurrent.ConcurrentHashMap

/** A user's avatar. A user without one fails the load, so the screen can draw its own picture in its place. */
class AvatarModel(url: String) {

    val url: String

    init {
        val cacheKey = AVATAR_CACHE_KEYS[url]
        this.url = if (cacheKey != null) "$url?$cacheKey" else url
    }

    override fun toString(): String = url

    override fun hashCode(): Int = url.hashCode()

    override fun equals(other: Any?): Boolean = other is AvatarModel && url == other.url

    companion object {
        // Read where a screen asks for an avatar, written where a cache is cleared.
        private val AVATAR_CACHE_KEYS: MutableMap<String, String> = ConcurrentHashMap()

        internal fun markClearCache(url: String) {
            AVATAR_CACHE_KEYS[url] = System.currentTimeMillis().toString()
        }
    }
}
