package com.lichader.hipdanext.data.thread

import com.lichader.hipdanext.data.ForumErrorFormatter
import com.lichader.hipdanext.forum.ForumException
import com.lichader.hipdanext.forum.thread.Post
import com.lichader.hipdanext.forum.thread.ThreadPage
import kotlinx.coroutines.CancellationException
import java.io.IOException

/**
 * A thread page, and when it was saved if it came from the device for want of a network, or because the forum can't
 * be opened ([down]); [savedAt] is null if it came from the forum.
 */
class SourcedPage(val page: ThreadPage, val savedAt: Long? = null, val down: Boolean = false)

/**
 * The thread screen's pages: from the forum or, without a network, as kept on the device, asking nothing. When the
 * forum can't be opened, the page kept on the device, once the request failed. Each call asks the forum once at most.
 */
class ThreadPageSource(private val repository: ThreadRepository, private val errors: ForumErrorFormatter) {

    /** Page [page] of thread [tid]; see [saved] and [orSaved]. */
    suspend fun page(tid: String, page: Int, authorId: String?): SourcedPage =
        if (errors.offline) saved(repository.savedPage(tid, page, authorId))
        else orSaved({ repository.savedPage(tid, page, authorId) }) { repository.page(tid, page, authorId) }

    /** The thread's last page, as [page] gives a page. */
    suspend fun lastPage(tid: String): SourcedPage =
        if (errors.offline) saved(repository.savedLastPage(tid)) else orSaved({ repository.savedLastPage(tid) }) { repository.lastPage(tid) }

    /** The page holding post [pid], as [page] gives a page. */
    suspend fun pageOfPost(pid: String, tid: String?): SourcedPage =
        if (errors.offline) saved(repository.savedPageOfPost(pid, tid))
        else orSaved({ repository.savedPageOfPost(pid, tid) }) { repository.pageOfPost(pid, tid) }

    /**
     * The uid of thread [tid]'s author, for 只看楼主: from the forum, or without a network from the thread's first post,
     * among the [loaded] posts or kept on the device, asking nothing; the failure that no network is if neither has it.
     */
    suspend fun authorId(tid: String, loaded: List<Post>): String =
        if (errors.offline) starterUid(tid, loaded) ?: throw noNetwork() else repository.authorId(tid)

    /** The uid of the author of the thread's first post, loaded or kept on the device; null if neither is. Asks nothing. */
    private suspend fun starterUid(tid: String, loaded: List<Post>): String? {
        fun first(posts: List<Post>) = posts.firstOrNull { it.floor == 1 }?.uid?.takeIf { it.isNotEmpty() }
        return first(loaded) ?: repository.savedPage(tid, 1, null)?.page?.posts?.let(::first)
    }

    /**
     * The page [request] asks the forum for; when the forum can't be opened, the same page as kept on the device,
     * which [saved] reads without asking, or the failure if none is.
     */
    private suspend fun orSaved(saved: suspend () -> SavedThreadPage?, request: suspend () -> ThreadPage): SourcedPage = try {
        SourcedPage(request())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (errors.forumDown(e) == null) throw e
        saved()?.let { SourcedPage(it.page, it.savedAt, down = !errors.offline) } ?: throw e
    }

    /** A page kept on the device; when none is, the failure that no network is, without asking. */
    private fun saved(page: SavedThreadPage?): SourcedPage = page?.let { SourcedPage(it.page, it.savedAt) } ?: throw noNetwork()

    private fun noNetwork() = ForumException.Network(IOException("No network"))
}
