package com.lichader.hipdanext.ui.main

import com.lichader.hipdanext.data.history.FakeHistoryRepository
import com.lichader.hipdanext.data.history.HistoryEntry
import com.lichader.hipdanext.data.history.ReadProgress
import com.lichader.hipdanext.forum.threads.ThreadSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The main screen's marks of the threads the user has read, against a history in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReadMarksViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val history = FakeHistoryRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun thread(tid: String, replies: String) = ThreadSummary(
        tid = tid, title = "帖子 $tid", titleColor = null, type = null, isNew = false, sticky = false, poll = false,
        author = "user_1", authorId = "200002", timeCreate = "2026-12-5", timeUpdate = null, replyCount = replies,
        viewCount = "2", lastPost = "user_1", withPictures = false, maxPage = 1,
    )

    @Test
    fun theMarksComeFromTheHistory() = runTest(dispatcher) {
        history.seen = mapOf("1" to 5, "2" to null)
        history.entries = listOf(HistoryEntry("1", 2, "", "帖子 1", "", "", "", 0, ReadProgress(3, 5, 5)))
        val viewModel = ReadMarksViewModel(history)
        assertEquals("nothing until read", ReadMarks(), viewModel.marks.value)

        viewModel.load()
        advanceUntilIdle()

        assertEquals(ReadMarks(setOf("1", "2"), mapOf("1" to 5), mapOf("1" to ReadProgress(3, 5, 5))), viewModel.marks.value)
    }

    @Test
    fun aThreadOpenedFromTheListIsMarkedAndRecorded() = runTest(dispatcher) {
        val viewModel = ReadMarksViewModel(history)

        viewModel.opened(thread("1", "7"), fid = 2)
        viewModel.opened(thread("2", ""), fid = 2)

        assertEquals(setOf("1", "2"), viewModel.marks.value.visited)
        assertEquals("a thread without a count has none", mapOf("1" to 7), viewModel.marks.value.seenReplies)
        assertEquals(listOf("1" to 7, "2" to null), history.visits)
    }

    @Test
    fun theRepliesSeenOnlyGrow() = runTest(dispatcher) {
        val viewModel = ReadMarksViewModel(history)

        viewModel.sawReplies("1", 7)
        viewModel.sawReplies("1", 3)
        assertEquals(mapOf("1" to 7), viewModel.marks.value.seenReplies)
        viewModel.sawReplies("1", 9)
        assertEquals(mapOf("1" to 9), viewModel.marks.value.seenReplies)
    }
}
