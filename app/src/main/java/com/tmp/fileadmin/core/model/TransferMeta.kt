package com.tmp.fileadmin.core.model

data class TransferMeta(
    var id: String = "",
    val sourcePath: String,
    val sourceSourceId: FileSourceId,
    val destPath: String,
    val destSourceId: FileSourceId,
    val bytesCopied: Long,
    val totalBytes: Long,
    val originalSourceSize: Long,
    val originalSourceLastModified: Long,
    val status: TransferStatus,
    val lastHeartbeat: Long
)