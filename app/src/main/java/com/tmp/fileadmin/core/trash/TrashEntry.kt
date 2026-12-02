package com.tmp.fileadmin.core.trash

import com.tmp.fileadmin.core.model.FileSourceId

data class TrashEntry(
    val name: String,
    val originalPath: String,
    val trashPath: String,
    val source: FileSourceId,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val deletedAt: Long
)