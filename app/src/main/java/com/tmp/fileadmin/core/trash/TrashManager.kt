package com.tmp.fileadmin.core.trash

import com.tmp.fileadmin.core.filesystem.FileSource
import com.tmp.fileadmin.core.model.FileSourceId

class TrashManager(
    private val tmpSource: FileSource,
    private val sdcardSource: FileSource
) {
    companion object {
        const val TMP_TRASH_DIR = "/data/local/tmp/.trash"
        const val SDCARD_TRASH_DIR = "/sdcard/.trash"
        private const val META_SUFFIX = ".trashmeta"
    }

    suspend fun listAll(): List<TrashEntry> {
        val tmpEntries = listTrashOf(tmpSource, FileSourceId.TMP, TMP_TRASH_DIR)
        val sdcardEntries = listTrashOf(sdcardSource, FileSourceId.SDCARD, SDCARD_TRASH_DIR)
        return (tmpEntries + sdcardEntries).sortedByDescending { it.deletedAt }
    }

    private suspend fun listTrashOf(
        source: FileSource,
        sourceId: FileSourceId,
        trashDir: String
    ): List<TrashEntry> {
        val children = source.listFiles(trashDir)
        val metaFiles = children.filter { it.name.endsWith(META_SUFFIX) }
        val realFiles = children.filter { !it.name.endsWith(META_SUFFIX) }

        return realFiles.mapNotNull { item ->
            val metaName = "${item.name}$META_SUFFIX"
            val meta = metaFiles.find { it.name == metaName } ?: return@mapNotNull null
            val originalPath = source.readBytes(meta.path)?.toString(Charsets.UTF_8)
                ?: return@mapNotNull null

            TrashEntry(
                name = item.name,
                originalPath = originalPath,
                trashPath = item.path,
                source = sourceId,
                isDirectory = item.isDirectory,
                sizeBytes = item.sizeBytes,
                deletedAt = meta.lastModified
            )
        }
    }

    suspend fun restore(entry: TrashEntry): Boolean {
        val source = sourceFor(entry.source)
        val metaPath = "${entry.trashPath}$META_SUFFIX"

        val restored = source.move(entry.trashPath, entry.originalPath)
        if (restored) {
            source.delete(metaPath, permanent = true)
        }
        return restored
    }

    suspend fun deletePermanently(entry: TrashEntry): Boolean {
        val source = sourceFor(entry.source)
        val metaPath = "${entry.trashPath}$META_SUFFIX"

        val deleted = source.delete(entry.trashPath, permanent = true)
        source.delete(metaPath, permanent = true)
        return deleted
    }

    private fun sourceFor(sourceId: FileSourceId): FileSource =
        when (sourceId) {
            FileSourceId.TMP -> tmpSource
            FileSourceId.SDCARD -> sdcardSource
        }
}