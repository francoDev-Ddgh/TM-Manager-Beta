package com.tmp.fileadmin.core.model

data class FileEntry(
    val name: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val source: FileSourceId,
    val isHidden: Boolean = false
) {
    /** Alias para que TrashManager y otros puedan usar .path directamente */
    val path: String get() = absolutePath

    val extension: String
        get() = name.substringAfterLast('.', "")

    val isArchive: Boolean
        get() = extension.lowercase() in listOf("zip", "rar")
}