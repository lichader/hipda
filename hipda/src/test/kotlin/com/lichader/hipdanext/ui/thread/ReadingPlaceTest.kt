package com.lichader.hipdanext.ui.thread

import com.lichader.hipdanext.data.thread.ReadingPosition
import com.lichader.hipdanext.data.thread.ReadingPositions
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.ScrollTarget
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingPlaceTest {

    private val positions = FakePositions()
    private val place = ReadingPlace(positions)

    @Test
    fun nothingIsSavedUntilTheReaderMoves() {
        place.save("100")
        assertEquals(emptyList<String>(), positions.saved)
    }

    @Test
    fun theTopFloorIsSavedOnceWithTheFurthestFloorSeen() {
        place.read(5, lastInView = 9)
        place.read(3, lastInView = 6)
        place.save("100")
        place.save("100")
        assertEquals("the top floor now, the furthest seen in the visit", listOf("100 3 9"), positions.saved)
    }

    @Test
    fun theFurthestFloorIsNeverBelowTheTopFloor() {
        place.read(7, lastInView = 4)
        place.save("100")
        assertEquals(listOf("100 7 7"), positions.saved)
    }

    @Test
    fun aNewVisitForgetsTheFurthestFloor() {
        place.read(20, lastInView = 25)
        place.save("100")
        place.newVisit()
        place.read(2, lastInView = 4)
        place.save("200")
        assertEquals(listOf("100 20 25", "200 2 4"), positions.saved)
    }

    @Test
    fun aThreadNotReadBeforeOpensAtTheTop() = runTest {
        assertEquals(ScrollTarget.Top to 1, place.whereLeft("100"))
    }

    @Test
    fun aThreadOpensWhereTheReaderLeftIt() = runTest {
        positions.left = ReadingPosition(page = 2, floor = 3)
        positions.seen = 13
        assertEquals("the divider is near enough", ScrollTarget.Floor(3) to 2, place.whereLeft("100"))
    }

    @Test
    fun aThreadOpensAtTheDividerFarBelowWhereTheReaderLeft() = runTest {
        positions.left = ReadingPosition(page = 2, floor = 3)
        positions.seen = 14
        assertEquals(ScrollTarget.Floor(14) to 7, place.whereLeft("100"))
    }

    @Test
    fun withoutASavedFloorAThreadOpensAtTheDivider() = runTest {
        positions.seen = 5
        assertEquals(ScrollTarget.Floor(5) to 3, place.whereLeft("100"))

        positions.seen = 1
        assertEquals("the first floor is the top", ScrollTarget.Top to 1, place.whereLeft("100"))
    }

    /** Two posts a page. */
    private class FakePositions : ReadingPositions {
        var left: ReadingPosition? = null
        var seen: Int? = null
        val saved = mutableListOf<String>()

        override suspend fun lastRead(tid: String) = left

        override suspend fun furthestSeen(tid: String) = seen

        override fun save(tid: String, floor: Int, seenFloor: Int) {
            saved += "$tid $floor $seenFloor"
        }

        override fun pageOf(floor: Int) = (floor - 1) / 2 + 1
    }
}
