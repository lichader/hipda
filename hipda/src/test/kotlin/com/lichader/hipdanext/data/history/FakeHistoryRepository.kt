package com.lichader.hipdanext.data.history

/**
 * A history in memory: [entries] is what it reads, [seen] the replies seen in each thread, and it keeps the reply
 * counts and the visits saved to it.
 */
class FakeHistoryRepository(var entries: List<HistoryEntry> = emptyList()) : HistoryRepository {

    var seen: Map<String, Int?> = emptyMap()

    /** The visits saved, each as the thread's ID and the replies seen. */
    val visits = mutableListOf<Pair<String, Int?>>()

    /** The reply counts saved, each call's in turn. */
    val savedReplies = mutableListOf<Map<String, Int>>()

    override suspend fun entries() = entries

    override suspend fun readProgress() = entries.mapNotNull { entry -> entry.progress?.let { entry.tid to it } }.toMap()

    override suspend fun seenReplies() = seen

    override fun saveVisit(tid: String, fid: String, title: String, uid: String, author: String, postTime: String, replies: Int?) {
        visits += tid to replies
    }

    override fun saveReplies(replies: Map<String, Int>) {
        savedReplies += replies
    }

    override suspend fun delete(tid: String) {
        entries = entries.filterNot { it.tid == tid }
    }

    override suspend fun clear() {
        entries = emptyList()
    }
}
