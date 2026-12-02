package com.tmp.fileadmin.core.filesystem

import com.tmp.fileadmin.core.model.FileEntry
import com.tmp.fileadmin.core.model.FileSourceId

interface FileSource {
    val sourceId: FileSourceId

    suspend fun listFiles(path: String): List<FileEntry>
    suspend fun exists(path: String): Boolean
    suspend fun mkdir(path: String): Boolean
    suspend fun rename(path: String, newName: String): Boolean
    suspend fun delete(path: String, permanent: Boolean): Boolean
    suspend fun copy(srcPath: String, dstPath: String): Boolean
    suspend fun move(srcPath: String, dstPath: String): Boolean
    suspend fun readBytes(path: String): ByteArray?
    suspend fun writeBytes(path: String, bytes: ByteArray): Boolean
    suspend fun getEntry(path: String): FileEntry?
}