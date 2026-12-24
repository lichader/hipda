package com.lichader.hipda.di

import com.lichader.hipda.bean.HiSettingsHelper
import com.lichader.hipda.data.account.AccountRepository
import com.lichader.hipda.data.favorites.FavoritesCache
import com.lichader.hipda.db.HistoryDao
import com.lichader.hipda.okhttp.CachedDns
import com.lichader.hipda.okhttp.OkHttpHelper
import com.lichader.hipda.service.NotiHelper
import com.lichader.hipda.ui.HiApplication
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Access to app-wide Hilt bindings for the unit tests, which Hilt does not inject. Nothing in the app calls it: app
 * code injects its services. It is in the main sources because Hilt's processor runs only there.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SingletonEntryPoint {

    fun okHttpHelper(): OkHttpHelper

    fun cachedDns(): CachedDns

    fun settings(): HiSettingsHelper

    fun favoritesCache(): FavoritesCache

    fun historyDao(): HistoryDao

    fun accountRepository(): AccountRepository

    fun notiHelper(): NotiHelper

    companion object {
        fun get(): SingletonEntryPoint {
            return EntryPointAccessors.fromApplication(HiApplication.getAppContext(), SingletonEntryPoint::class.java)
        }
    }
}
