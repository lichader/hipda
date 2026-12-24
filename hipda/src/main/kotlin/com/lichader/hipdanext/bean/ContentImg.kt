package com.lichader.hipdanext.bean

import android.os.Parcel
import android.os.Parcelable
import com.lichader.hipdanext.utils.Utils

class ContentImg : Parcelable {
    private val mUrl: String
    val thumbUrl: String
    var author: String? = null
    var floor = 0

    constructor(url: String, thumbUrl: String) {
        mUrl = url
        this.thumbUrl = thumbUrl
    }

    // Never null: writeToParcel writes empty text for a missing value.
    private constructor(parcel: Parcel) {
        mUrl = parcel.readString()!!
        thumbUrl = parcel.readString()!!
        author = parcel.readString()
        floor = parcel.readInt()
    }

    val content: String
        get() = mUrl

    override fun describeContents(): Int = 0

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(Utils.nullToText(mUrl))
        parcel.writeString(Utils.nullToText(thumbUrl))
        parcel.writeString(Utils.nullToText(author))
        parcel.writeInt(floor)
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<ContentImg> = object : Parcelable.Creator<ContentImg> {
            override fun createFromParcel(parcel: Parcel): ContentImg {
                return ContentImg(parcel)
            }

            override fun newArray(size: Int): Array<ContentImg?> {
                return arrayOfNulls(size)
            }
        }
    }
}
