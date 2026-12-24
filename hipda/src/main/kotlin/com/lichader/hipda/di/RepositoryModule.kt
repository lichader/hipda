package com.lichader.hipda.di

import com.lichader.hipda.async.EditorSender
import com.lichader.hipda.async.PostSender
import com.lichader.hipda.data.account.AccountRepository
import com.lichader.hipda.data.account.DefaultAccountRepository
import com.lichader.hipda.data.blacklist.BlacklistRepository
import com.lichader.hipda.data.blacklist.BlockedKeywords
import com.lichader.hipda.data.blacklist.DefaultBlockedKeywords
import com.lichader.hipda.data.blacklist.DefaultBlacklistRepository
import com.lichader.hipda.data.drafts.DefaultDraftsRepository
import com.lichader.hipda.data.drafts.DraftsRepository
import com.lichader.hipda.data.favorites.DefaultFavoritesRepository
import com.lichader.hipda.data.favorites.FavoritesRepository
import com.lichader.hipda.data.history.DefaultHistoryRepository
import com.lichader.hipda.data.history.HistoryRepository
import com.lichader.hipda.data.lists.DefaultSimpleListRepository
import com.lichader.hipda.data.lists.SimpleListRepository
import com.lichader.hipda.data.messages.DefaultMessageRepository
import com.lichader.hipda.data.messages.MessageRepository
import com.lichader.hipda.data.post.DefaultPostRepository
import com.lichader.hipda.data.post.PostRepository
import com.lichader.hipda.data.report.DefaultReportRepository
import com.lichader.hipda.data.report.ReportRepository
import com.lichader.hipda.data.site.DefaultForumServerRepository
import com.lichader.hipda.data.site.DefaultNetworkCache
import com.lichader.hipda.data.site.ForumServerRepository
import com.lichader.hipda.data.site.NetworkCache
import com.lichader.hipda.data.thread.DefaultThreadRepository
import com.lichader.hipda.data.thread.FileSavedThreadPages
import com.lichader.hipda.data.thread.SavedThreadPages
import com.lichader.hipda.data.thread.HistoryReadingPositions
import com.lichader.hipda.data.thread.PollVotes
import com.lichader.hipda.data.thread.ReadingPositions
import com.lichader.hipda.data.thread.SavedPollVotes
import com.lichader.hipda.data.thread.SavedThreadDrafts
import com.lichader.hipda.data.thread.ThreadDrafts
import com.lichader.hipda.data.thread.ThreadRepository
import com.lichader.hipda.data.threads.DefaultThreadListRepository
import com.lichader.hipda.data.threads.DefaultThreadListSettings
import com.lichader.hipda.data.threads.FileThreadListCache
import com.lichader.hipda.data.threads.ThreadListCache
import com.lichader.hipda.data.threads.ThreadListRepository
import com.lichader.hipda.data.threads.ThreadListSettings
import com.lichader.hipda.data.transfer.DefaultSettingsTransfer
import com.lichader.hipda.data.transfer.SettingsTransfer
import com.lichader.hipda.data.user.DefaultUserRepository
import com.lichader.hipda.data.user.UserRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindAccountRepository(impl: DefaultAccountRepository): AccountRepository

    @Binds
    abstract fun bindBlacklistRepository(impl: DefaultBlacklistRepository): BlacklistRepository

    @Binds
    abstract fun bindBlockedKeywords(impl: DefaultBlockedKeywords): BlockedKeywords

    @Binds
    abstract fun bindFavoritesRepository(impl: DefaultFavoritesRepository): FavoritesRepository

    @Binds
    abstract fun bindForumServerRepository(impl: DefaultForumServerRepository): ForumServerRepository

    @Binds
    abstract fun bindSettingsTransfer(impl: DefaultSettingsTransfer): SettingsTransfer

    @Binds
    abstract fun bindNetworkCache(impl: DefaultNetworkCache): NetworkCache

    @Binds
    abstract fun bindHistoryRepository(impl: DefaultHistoryRepository): HistoryRepository

    @Binds
    abstract fun bindMessageRepository(impl: DefaultMessageRepository): MessageRepository

    @Binds
    abstract fun bindReportRepository(impl: DefaultReportRepository): ReportRepository

    @Binds
    abstract fun bindSimpleListRepository(impl: DefaultSimpleListRepository): SimpleListRepository

    @Binds
    abstract fun bindPostRepository(impl: DefaultPostRepository): PostRepository

    @Binds
    abstract fun bindEditorSender(impl: PostSender): EditorSender

    @Binds
    abstract fun bindThreadRepository(impl: DefaultThreadRepository): ThreadRepository

    @Binds
    abstract fun bindSavedThreadPages(impl: FileSavedThreadPages): SavedThreadPages

    @Binds
    abstract fun bindReadingPositions(impl: HistoryReadingPositions): ReadingPositions

    @Binds
    abstract fun bindPollVotes(impl: SavedPollVotes): PollVotes

    @Binds
    abstract fun bindDraftsRepository(impl: DefaultDraftsRepository): DraftsRepository

    @Binds
    abstract fun bindThreadDrafts(impl: SavedThreadDrafts): ThreadDrafts

    @Binds
    abstract fun bindThreadListRepository(impl: DefaultThreadListRepository): ThreadListRepository

    @Binds
    abstract fun bindThreadListCache(impl: FileThreadListCache): ThreadListCache

    @Binds
    abstract fun bindThreadListSettings(impl: DefaultThreadListSettings): ThreadListSettings

    @Binds
    abstract fun bindUserRepository(impl: DefaultUserRepository): UserRepository
}
