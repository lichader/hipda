package com.lichader.hipdanext.bean

/**
 * A saved account, for switching accounts. It holds no password or security answer (#4), nor the last login time,
 * which nothing read: Gson ignores the ones that older versions saved, and saving the accounts again leaves them out.
 *
 * Gson stores it by its field names (`username`, `uid`, `secQuestion`) and makes it without calling the
 * constructor, so a field the saved JSON lacks is null: every field is nullable.
 */
class Profile(
    val username: String?,
    val uid: String?,
    val secQuestion: String?,
)
