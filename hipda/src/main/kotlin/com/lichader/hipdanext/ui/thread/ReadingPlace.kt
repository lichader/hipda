package com.lichader.hipdanext.ui.thread

import com.lichader.hipdanext.data.thread.ReadingPositions
import com.lichader.hipdanext.ui.thread.ThreadScreenViewModel.ScrollTarget

/**
 * Where the reader is in a thread, kept on the device for the next time it opens: the floor at the top of the screen
 * and the furthest floor on screen in this visit. Also where a thread asked for its first page opens.
 */
internal class ReadingPlace(private val positions: ReadingPositions) {

    /** The floor at the top of the screen, while it isn't saved yet. */
    private var readFloor: Int? = null

    /** The furthest floor that has been on screen in this visit. */
    private var furthest = 0

    /** Another thread opens: nothing of it has been on screen yet. */
    fun newVisit() {
        furthest = 0
    }

    /** The reader has [floor] at the top of the screen and sees down to [lastInView]. */
    fun read(floor: Int, lastInView: Int) {
        readFloor = floor
        furthest = maxOf(furthest, lastInView)
    }

    /** Keeps where the reader is in thread [tid], if they moved since it was last kept. */
    fun save(tid: String) {
        val floor = readFloor ?: return
        readFloor = null
        positions.save(tid, floor, maxOf(furthest, floor))
    }

    /**
     * Where thread [tid] opens when asked for its first page, and the page that holds it: where the reader left it
     * last time, or at the unread divider when that is far below. Reads the device only.
     */
    suspend fun whereLeft(tid: String): Pair<ScrollTarget, Int> {
        val left = positions.lastRead(tid)
        val seen = positions.furthestSeen(tid)
        // Threads read before the divider existed have a furthest floor estimated from their reply count, and often no
        // saved top floor: they open at the divider, so the jump and the divider agree.
        val atDivider = seen != null && seen > 1 && (left == null || seen - left.floor > DIVIDER_FAR)
        return when {
            atDivider -> ScrollTarget.Floor(seen) to positions.pageOf(seen)
            left == null -> ScrollTarget.Top to 1
            else -> ScrollTarget.Floor(left.floor) to left.page
        }
    }
}

/**
 * How many floors the divider may lie below the floor the reader left at, and the thread still opens at that floor: a
 * screen shows a handful of posts, so past this the divider would be out of sight and the thread opens at it instead.
 */
private const val DIVIDER_FAR = 10
