package com.lichader.hipdanext.ui.thread

import com.lichader.hipdanext.data.ForumErrorFormatter
import com.lichader.hipdanext.data.blacklist.BlacklistRepository
import com.lichader.hipdanext.data.thread.ThreadRepository
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.Notice
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.UiState
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.WarningsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the reader does about a post's author on the thread screen, for its [state]: the blacklist, which the screen
 * reads from the device ([UiState.blocked]), and the author's warnings in the thread ([UiState.warnings]). What the
 * reader is told once goes to [notices].
 */
internal class AuthorActions(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<UiState>,
    private val notices: SendChannel<Notice>,
    private val blacklist: BlacklistRepository,
    private val repository: ThreadRepository,
    private val errors: ForumErrorFormatter,
) {

    /** Loads a user's warnings in the thread; see [showWarnings]. */
    private var warningsJob: Job? = null

    /** Another thread opens: the warnings on their way belong to the thread shown before. */
    fun reset() {
        warningsJob?.cancel()
    }

    /** Puts [username] on the blacklist, one request, and tells the reader, who can take it back with [unblock]. */
    fun block(username: String) = changeBlacklist(username, add = true)

    /** Takes [username] off the blacklist, one request. */
    fun unblock(username: String) = changeBlacklist(username, add = false)

    private fun changeBlacklist(username: String, add: Boolean) {
        scope.launch {
            val notice = try {
                if (add) blacklist.add(username) else blacklist.remove(username)
                if (add) Notice.Blocked(username) else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Notice.Message(errors.format(e))
            }
            readBlacklist()
            notice?.let { notices.send(it) }
        }
    }

    /** Reads the blacklist, and whether its users' posts fold, from the device; this asks the forum nothing. */
    fun readBlacklist() {
        val usernames = blacklist.usernames()
        val fold = blacklist.foldPosts
        val current = state.value
        if (usernames != current.blocked || fold != current.foldBlocked) state.update { it.copy(blocked = usernames, foldBlocked = fold) }
    }

    /** Reads the warnings user [uid] got in this thread, to show them; a failure is a message. */
    fun showWarnings(uid: String) {
        val tid = state.value.tid
        warningsJob?.cancel()
        warningsJob = scope.launch {
            val shown = try {
                val warnings = repository.warnings(tid, uid)
                WarningsText(warnings.title, warnings.rows.joinToString("") { it + "\n" } + "\n\n" + warnings.notes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update { if (it.tid == tid) it.copy(error = errors.format(e)) else it }
                return@launch
            }
            state.update { if (it.tid == tid) it.copy(warnings = shown) else it }
        }
    }

    fun closeWarnings() {
        state.update { it.copy(warnings = null) }
    }
}
