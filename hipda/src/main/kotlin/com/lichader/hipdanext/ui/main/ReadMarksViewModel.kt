package com.lichader.hipdanext.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lichader.hipdanext.data.history.HistoryRepository
import com.lichader.hipdanext.data.history.ReadProgress
import com.lichader.hipdanext.forum.threads.ThreadSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the main screen's lists show of the threads the user has read, from 浏览记录: the threads opened ([visited]),
 * the replies seen in each ([seenReplies]), and how far each is read ([progress]).
 */
data class ReadMarks(
    val visited: Set<String> = emptySet(),
    val seenReplies: Map<String, Int> = emptyMap(),
    val progress: Map<String, ReadProgress> = emptyMap(),
)

/** The main screen's [ReadMarks], read from the device's history; nothing here asks the forum. */
@HiltViewModel
class ReadMarksViewModel @Inject constructor(private val history: HistoryRepository) : ViewModel() {

    private val _marks = MutableStateFlow(ReadMarks())
    val marks: StateFlow<ReadMarks> = _marks.asStateFlow()

    /** Reads the marks again: threads opened anywhere, such as from search or a notification, count too. */
    fun load() {
        viewModelScope.launch {
            val seen = history.seenReplies()
            _marks.update { marks ->
                marks.copy(visited = seen.keys, seenReplies = seen.mapNotNull { (tid, replies) -> replies?.let { tid to it } }.toMap())
            }
        }
        loadProgress()
    }

    /** Reads again how far the threads are read, which reading one beside the list or 浏览记录 changed. */
    fun loadProgress() {
        viewModelScope.launch {
            val progress = history.readProgress()
            _marks.update { it.copy(progress = progress) }
        }
    }

    /** The user opened [thread] from forum [fid]'s list: it is marked read, and recorded in 浏览记录. */
    fun opened(thread: ThreadSummary, fid: Int) {
        _marks.update { it.copy(visited = it.visited + thread.tid) }
        val replies = thread.replyCount.toIntOrNull()
        replies?.let { sawReplies(thread.tid, it) }
        history.saveVisit(thread.tid, fid.toString(), thread.title, thread.authorId, thread.author, thread.timeCreate, replies)
    }

    /** The user has seen thread [tid] with [replies] replies; a thread's count only grows. */
    fun sawReplies(tid: String, replies: Int) {
        _marks.update { marks ->
            if (replies > (marks.seenReplies[tid] ?: -1)) marks.copy(seenReplies = marks.seenReplies + (tid to replies)) else marks
        }
    }
}
