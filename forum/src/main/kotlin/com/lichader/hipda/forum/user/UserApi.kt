package com.lichader.hipda.forum.user

import com.lichader.hipda.forum.ForumException
import com.lichader.hipda.forum.HiPdaEndpoints
import com.lichader.hipda.forum.parser.Pages
import com.lichader.hipda.forum.session.FormhashCache
import com.lichader.hipda.forum.session.SessionGuard
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Users' public profiles. All functions are main-safe and throw [ForumException] on failure. */
interface UserApi {

    suspend fun profile(uid: String): UserProfile
}

class HiPdaUserApi(
    private val endpoints: HiPdaEndpoints,
    private val formhash: FormhashCache,
    private val session: SessionGuard,
    private val parseDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : UserApi {

    override suspend fun profile(uid: String): UserProfile {
        val key = formhash.sessionKey()
        val doc = session.page(endpoints.userProfile(uid))
        return withContext(parseDispatcher) {
            // The page carries the session's form token, which later form submissions can reuse.
            formhash.put(key, Pages.formhash(doc))
            UserProfileParser.parse(doc)
        }
    }
}
