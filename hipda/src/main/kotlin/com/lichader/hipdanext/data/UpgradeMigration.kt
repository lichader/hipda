package com.lichader.hipdanext.data

import android.content.Context
import android.preference.PreferenceManager
import androidx.core.content.edit
import com.lichader.hipdanext.bean.HiSettingsHelper
import com.lichader.hipdanext.ui.HiApplication
import com.lichader.hipdanext.utils.HiUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Brings stored settings up to date when the app starts after being installed or upgraded.
 * Moved unchanged from the removed `UpdateHelper.updateApp()`, then extended.
 */
@Singleton
class UpgradeMigration @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: HiSettingsHelper,
) {

    /**
     * Migrates the settings and records [currentVersion] as installed.
     *
     * @return true if this is the first start after an upgrade, so the release notes are shown
     */
    fun migrate(currentVersion: String = HiApplication.getAppVersion()): Boolean {
        settings.migrateEncrytSettings()

        // Buy & Sell's saved type became one of the forums' remembered types; it moves once, then is deleted.
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.getString(OLD_BS_TYPE_ID, null)?.let { old ->
            if (old.isNotEmpty() && settings.getThreadTypeId(HiUtils.FID_BS).isEmpty()) settings.setThreadTypeId(HiUtils.FID_BS, old)
            prefs.edit { remove(OLD_BS_TYPE_ID) }
        }

        val installedVersion: String? = settings.installedVersion
        if (currentVersion != installedVersion) {
            // Only for the old numbering (5.0.05 and before), which had no "+commit"; 0.1 started the new one.
            if (installedVersion != null && '+' !in installedVersion && isNewer("5.0.03", installedVersion)) {
                // 5.0.03 moved the forum to the 4d4y domain.
                settings.forumServer = HiUtils.ForumServer
                settings.imageHost = HiUtils.ImageHost
                settings.tailUrl = HiUtils.replaceOldDomain(settings.tailUrl)
            }
            // The old search screen kept its last queries in this file; nothing has read it since that screen went.
            context.deleteSharedPreferences(OLD_SEARCH_QUERIES)
            // The values of settings that went; nothing reads them.
            prefs.edit { REMOVED_SETTINGS.forEach { remove(it) } }
            // The old smiley keyboard kept its height beside the recent smileys.
            context.getSharedPreferences(SMILEYS_FILE, Context.MODE_PRIVATE).edit { remove(OLD_KEYBOARD_HEIGHT) }
            settings.installedVersion = currentVersion
        }
        // The commit after "+" doesn't make a version newer.
        return isNewer(currentVersion.substringBefore('+'), installedVersion?.substringBefore('+'))
    }

    companion object {
        private const val OLD_SEARCH_QUERIES = "saved_historty"
        private const val OLD_BS_TYPE_ID = "PERF_BS_TYPE_ID"
        private const val SMILEYS_FILE = "emoji-recent-manager"
        private const val OLD_KEYBOARD_HEIGHT = "PREF_KEYBOARD_HEIGHT"

        /** The keys of settings the app no longer has, whose values older versions saved. */
        private val REMOVED_SETTINGS = listOf(
            // 头像显示 and 屏幕方向: avatars always show and the screen follows the system's rotation.
            "PERF_AVATAR_LOAD_TYPE", "PERF_SCREEN_ORIENTATION",
            // 使用UTF8编码: each page's charset is worked out from the page.
            "PERF_ENCODEUTF8",
            // The old screens' settings: round avatars, hiding the app bar and the floating button, the button on the
            // left, the lists' touch feedback, the frequent menus, the navigation bar colour, swipe-back, the switches
            // to the redesigned main screen and thread page, and the old light theme.
            "PERF_CIRCLE_AVATAR", "PERF_APP_BAR_COLLAPSIBLE", "PERF_FAB_AUTO_HIDE", "PERF_FAB_LEFT_SIDE", "PERF_CLICK_EFFECT",
            "PERF_FREQ_MENUS", "PERF_NAVBAR_COLORED", "PERF_GESTURE_BACK", "PERF_NEW_MAIN_SCREEN", "PERF_NEW_THREAD_SCREEN",
            "PERF_DAY_THEME",
            // Image loading on Wi-Fi and on mobile data; the removed update check's switch and last check.
            "PERF_WIFI_IMAGE_POLICY", "PERF_MOBILE_IMAGE_POLICY", "PERF_AUTO_UPDATE_CHECK", "PERF_LAST_UPDATE_CHECK",
            // 排错调试模式: it changed nothing the user could see.
            "PERF_ERROR_REPORT_MODE",
        )


        /**
         * Whether [version] is newer than [than], comparing their dot-separated numbers in order,
         * so that `5.1.0` is newer than `5.0.05` (TD-46). A missing number counts as 0. False if
         * [than] is empty, or either version isn't numbers and dots.
         */
        fun isNewer(version: String, than: String?): Boolean {
            if (than.isNullOrEmpty()) return false
            val a = numbers(version) ?: return false
            val b = numbers(than) ?: return false
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }

        private fun numbers(version: String): List<Int>? = version.split(".").map { it.toIntOrNull() ?: return null }
    }
}
