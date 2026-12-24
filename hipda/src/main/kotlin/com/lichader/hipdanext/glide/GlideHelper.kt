package com.lichader.hipdanext.glide

import android.content.Context
import androidx.annotation.WorkerThread
import com.bumptech.glide.Glide
import com.lichader.hipdanext.ui.HiApplication
import com.lichader.hipdanext.utils.HiUtils
import com.lichader.hipdanext.utils.Logger
import com.lichader.hipdanext.utils.UIUtils
import com.lichader.hipdanext.utils.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object GlideHelper {

    // Glide's own folder for it, which is there before Glide starts.
    private val AVATAR_CACHE_DIR: File?
        get() = Glide.getPhotoCacheDir(HiApplication.getAppContext(), "avatar")

    internal const val AVATAR_CACHE_MILLS = 3L * 24 * 60 * 60 * 1000
    internal const val AVATAR_404_CACHE_MILLS = 24L * 60 * 60 * 1000

    fun getAvatarFile(ctx: Context, avatarUrl: String?): File? {
        var f: File? = null
        try {
            f = Glide.with(ctx)
                .download(avatarUrl)
                .submit()
                .get()
        } catch (e: Exception) {
            Logger.e(e)
        }
        return f
    }

    fun getAvatarFile(url: String): File? {
        if (url.contains(HiUtils.AvatarPath)) {
            val pathIndex = url.indexOf(HiUtils.AvatarPath)
            val markIndex = url.indexOf("?", pathIndex)
            val fn: String = if (markIndex > pathIndex) {
                url.substring(pathIndex + HiUtils.AvatarPath.length, markIndex)
            } else {
                url.substring(pathIndex + HiUtils.AvatarPath.length)
            }
            return File(AVATAR_CACHE_DIR, fn.replace("/", "_"))
        }
        return null
    }

    /** Deletes the avatar's cached file off the main thread, then makes the next load fetch it again. */
    suspend fun clearAvatarCache(url: String) {
        withContext(Dispatchers.IO) {
            val f = getAvatarFile(url)
            if (f != null && f.exists()) {
                f.delete()
            }
        }
        AvatarModel.markClearCache(url)
    }

    /** Deletes the downloaded avatars. */
    @WorkerThread
    fun clearAvatarFiles() {
        AVATAR_CACHE_DIR?.listFiles()?.forEach { it.deleteRecursively() }
    }

    fun isOkToLoad(context: Context?): Boolean {
        val activity = UIUtils.findActivity(context)
        if (activity != null) {
            return !Utils.isDestroyed(activity)
        }
        return true
    }
}
