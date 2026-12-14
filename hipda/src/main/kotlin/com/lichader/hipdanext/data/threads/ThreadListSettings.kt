package com.lichader.hipdanext.data.threads

import com.lichader.hipdanext.bean.HiSettingsHelper
import javax.inject.Inject

/**
 * What the app remembers of the thread list: the forum shown last, each forum's thread type and order, and whether
 * sticky threads show.
 */
interface ThreadListSettings {

    /** The forums the user lists, in order. */
    val forums: List<Int>

    var lastForumId: Int

    /** Forum [fid]'s thread type, "" for all types. */
    fun threadType(fid: Int): String

    /** Remembers [typeId] as forum [fid]'s thread type; "" forgets it. */
    fun setThreadType(fid: Int, typeId: String)

    fun sortByPostTime(fid: Int): Boolean

    fun setSortByPostTime(fid: Int, byPostTime: Boolean)

    var showSticky: Boolean
}

class DefaultThreadListSettings @Inject constructor(private val settings: HiSettingsHelper) : ThreadListSettings {

    override val forums: List<Int> get() = settings.forums

    override var lastForumId: Int
        get() = settings.lastForumId
        set(value) {
            settings.lastForumId = value
        }

    override fun threadType(fid: Int) = settings.getThreadTypeId(fid)

    override fun setThreadType(fid: Int, typeId: String) = settings.setThreadTypeId(fid, typeId)

    override fun sortByPostTime(fid: Int) = settings.isSortByPostTime(fid)

    override fun setSortByPostTime(fid: Int, byPostTime: Boolean) = settings.setSortByPostTime(fid, byPostTime)

    override var showSticky: Boolean
        get() = settings.isShowStickThreads
        set(value) {
            settings.isShowStickThreads = value
        }
}
