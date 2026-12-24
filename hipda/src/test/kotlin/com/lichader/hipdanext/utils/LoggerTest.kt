package com.lichader.hipdanext.utils

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog

/** Every log line is tagged HiLogger and starts with the calling file and method. */
@RunWith(AndroidJUnit4::class)
class LoggerTest {

    @Before
    fun setUp() = ShadowLog.clear()

    private fun logged() = ShadowLog.getLogsForTag("HiLogger")

    @Test
    fun aMessageStartsWithTheCallersFileAndMethod() {
        Logger.e("boom")

        assertEquals("LoggerTest.kt.aMessageStartsWithTheCallersFileAndMethod(): boom", logged().single().msg)
    }

    @Test
    fun eachLevelLogsWithItsPriority() {
        assertTrue(Logger.isDebug())

        Logger.v("v")
        Logger.e("e")

        val prefix = "LoggerTest.kt.eachLevelLogsWithItsPriority(): "
        assertEquals(listOf(Log.VERBOSE to prefix + "v", Log.ERROR to prefix + "e"), logged().map { it.type to it.msg })
        assertEquals(listOf(null, null), logged().map { it.throwable })
    }

    @Test
    fun aThrowableAloneIsLoggedWithAFixedMessage() {
        val thr = RuntimeException("cause")

        Logger.e(thr)

        val prefix = "LoggerTest.kt.aThrowableAloneIsLoggedWithAFixedMessage(): "
        assertEquals(listOf(Log.ERROR to prefix + "error"), logged().map { it.type to it.msg })
        assertSame(thr, logged().single().throwable)
    }

    @Test
    fun aNullMessageIsLogged() {
        Logger.v(null as String?)
        Logger.e(null as String?)

        val prefix = "LoggerTest.kt.aNullMessageIsLogged(): "
        assertEquals(List(2) { prefix + "null" }, logged().map { it.msg })
    }
}
