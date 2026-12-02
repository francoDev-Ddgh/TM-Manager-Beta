package com.tmp.fileadmin.core.shizuku

import android.os.Parcel
import android.os.Parcelable

data class TmpFileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long
) : Parcelable {

    constructor(parcel: Parcel) : this(
        name = parcel.readString() ?: "",
        path = parcel.readString() ?: "",
        isDirectory = parcel.readByte() != 0.toByte(),
        sizeBytes = parcel.readLong(),
        lastModified = parcel.readLong()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(name)
        parcel.writeString(path)
        parcel.writeByte(if (isDirectory) 1 else 0)
        parcel.writeLong(sizeBytes)
        parcel.writeLong(lastModified)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<TmpFileEntry> {
        override fun createFromParcel(parcel: Parcel): TmpFileEntry = TmpFileEntry(parcel)
        override fun newArray(size: Int): Array<TmpFileEntry?> = arrayOfNulls(size)
    }
}