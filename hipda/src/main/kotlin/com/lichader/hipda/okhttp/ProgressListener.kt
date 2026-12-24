package com.lichader.hipda.okhttp

fun interface ProgressListener {
    fun update(url: String?, bytesRead: Long, contentLength: Long, done: Boolean)
}
