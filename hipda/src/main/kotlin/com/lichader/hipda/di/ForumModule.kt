package com.lichader.hipda.di

import android.content.Context
import com.lichader.hipda.bean.HiSettingsHelper
import com.lichader.hipda.data.ForumErrorFormatter
import com.lichader.hipda.data.SettingsForumConfig
import com.lichader.hipda.data.account.AccountRepository
import com.lichader.hipda.data.account.LoginOutcome
import com.lichader.hipda.forum.ForumConfig
import com.lichader.hipda.forum.HiPdaEndpoints
import com.lichader.hipda.forum.auth.AuthApi
import com.lichader.hipda.forum.auth.HiPdaAuthApi
import com.lichader.hipda.forum.blacklist.BlacklistApi
import com.lichader.hipda.forum.blacklist.HiPdaBlacklistApi
import com.lichader.hipda.forum.http.ForumTransport
import com.lichader.hipda.forum.session.FormhashCache
import com.lichader.hipda.forum.post.HiPdaPostApi
import com.lichader.hipda.forum.post.PostApi
import com.lichader.hipda.forum.report.HiPdaReportApi
import com.lichader.hipda.forum.report.ReportApi
import com.lichader.hipda.forum.session.SessionGuard
import com.lichader.hipda.forum.favorites.FavoritesApi
import com.lichader.hipda.forum.favorites.HiPdaFavoritesApi
import com.lichader.hipda.forum.lists.HiPdaListsApi
import com.lichader.hipda.forum.lists.ListsApi
import com.lichader.hipda.forum.messages.HiPdaMessagesApi
import com.lichader.hipda.forum.messages.MessagesApi
import com.lichader.hipda.forum.session.SessionRenewer
import com.lichader.hipda.forum.site.HiPdaSiteApi
import com.lichader.hipda.forum.site.SiteApi
import com.lichader.hipda.forum.thread.HiPdaThreadApi
import com.lichader.hipda.forum.thread.ThreadApi
import com.lichader.hipda.forum.threads.HiPdaThreadListApi
import com.lichader.hipda.forum.threads.ThreadListApi
import com.lichader.hipda.forum.user.HiPdaUserApi
import com.lichader.hipda.forum.user.UserApi
import com.lichader.hipda.utils.Connectivity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.net.CookieStore
import javax.inject.Singleton

/**
 * Wires the `:forum` site adapter. The module has no DI framework of its own, so its
 * classes are built here.
 */
@Module
@InstallIn(SingletonComponent::class)
object ForumModule {

    @Provides
    @Singleton
    fun provideForumConfig(settings: HiSettingsHelper, cookieStore: CookieStore): ForumConfig =
        SettingsForumConfig(settings, cookieStore)

    @Provides
    @Singleton
    fun provideEndpoints(config: ForumConfig): HiPdaEndpoints = HiPdaEndpoints(config)

    @Provides
    @Singleton
    fun provideTransport(client: OkHttpClient, config: ForumConfig): ForumTransport =
        ForumTransport(client, config)

    @Provides
    @Singleton
    fun provideFormhashCache(config: ForumConfig): FormhashCache = FormhashCache(config)

    /**
     * Logs in again through [AccountRepository], whose `LoginEvent`s tell the main screen, as a login typed in does.
     */
    @Provides
    @Singleton
    fun provideSessionRenewer(account: dagger.Lazy<AccountRepository>): SessionRenewer =
        SessionRenewer { account.get().login(manual = false) == LoginOutcome.Success }

    @Provides
    @Singleton
    fun provideSessionGuard(transport: ForumTransport, renewer: SessionRenewer): SessionGuard =
        SessionGuard(transport, renewer)

    @Provides
    @Singleton
    fun provideBlacklistApi(
        transport: ForumTransport,
        endpoints: HiPdaEndpoints,
        formhash: FormhashCache,
        session: SessionGuard,
    ): BlacklistApi = HiPdaBlacklistApi(transport, endpoints, formhash, session)

    @Provides
    @Singleton
    fun provideReportApi(transport: ForumTransport, endpoints: HiPdaEndpoints, session: SessionGuard): ReportApi =
        HiPdaReportApi(transport, endpoints, session)

    @Provides
    @Singleton
    fun provideAuthApi(transport: ForumTransport, endpoints: HiPdaEndpoints): AuthApi =
        HiPdaAuthApi(transport, endpoints)

    @Provides
    @Singleton
    fun provideSiteApi(transport: ForumTransport, endpoints: HiPdaEndpoints): SiteApi = HiPdaSiteApi(transport, endpoints)

    @Provides
    @Singleton
    fun provideFavoritesApi(
        transport: ForumTransport,
        endpoints: HiPdaEndpoints,
        formhash: FormhashCache,
        session: SessionGuard,
    ): FavoritesApi = HiPdaFavoritesApi(transport, endpoints, formhash, session)

    @Provides
    @Singleton
    fun provideMessagesApi(
        transport: ForumTransport,
        endpoints: HiPdaEndpoints,
        formhash: FormhashCache,
        session: SessionGuard,
    ): MessagesApi = HiPdaMessagesApi(transport, endpoints, formhash, session)

    @Provides
    @Singleton
    fun provideListsApi(endpoints: HiPdaEndpoints, session: SessionGuard): ListsApi = HiPdaListsApi(endpoints, session)

    @Provides
    @Singleton
    fun providePostApi(endpoints: HiPdaEndpoints, transport: ForumTransport, session: SessionGuard): PostApi =
        HiPdaPostApi(endpoints, transport, session)

    @Provides
    @Singleton
    fun provideThreadApi(endpoints: HiPdaEndpoints, session: SessionGuard): ThreadApi = HiPdaThreadApi(endpoints, session)

    @Provides
    @Singleton
    fun provideThreadListApi(endpoints: HiPdaEndpoints, session: SessionGuard): ThreadListApi =
        HiPdaThreadListApi(endpoints, session)

    @Provides
    @Singleton
    fun provideUserApi(
        endpoints: HiPdaEndpoints,
        formhash: FormhashCache,
        session: SessionGuard,
    ): UserApi = HiPdaUserApi(endpoints, formhash, session)

    @Provides
    @Singleton
    fun provideErrorFormatter(@ApplicationContext context: Context): ForumErrorFormatter =
        ForumErrorFormatter { Connectivity.isConnected(context) }
}
