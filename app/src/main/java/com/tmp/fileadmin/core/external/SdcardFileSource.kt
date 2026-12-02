package com.tmp.fileadmin.core.external

import com.tmp.fileadmin.core.filesystem.FileSource
import com.tmp.fileadmin.core.model.FileEntry
import com.tmp.fileadmin.core.model.FileSourceId
import java.io.File

class SdcardFileSource : FileSource {

    override val sourceId: FileSourceId = FileSourceId.SDCARD

    private val trashDir = File("/sdcard/.trash")

    override suspend fun listFiles(path: String): List<FileEntry> {
        val children = File(path).listFiles() ?: return emptyList()
        return children.map { it.toFileEntry() }
    }

    override suspend fun exists(path: String): Boolean = File(path).exists()

    override suspend fun mkdir(path: String): Boolean = File(path).mkdirs()

    override suspend fun rename(path: String, newName: String): Boolean {
        val src = File(path)
        val dst = File(src.parentFile, newName)
        return src.renameTo(dst)
    }

    override suspend fun delete(path: String, permanent: Boolean): Boolean {
        val target = File(path)

        if (permanent) {
            return if (target.isDirectory) target.deleteRecursively() else target.delete()
        }

        // Soft delete: va a la papelera oculta de /sdcard,
        // dejando una "notita" al lado con la ruta original
        if (!trashDir.exists()) trashDir.mkdirs()
        val destination = File(trashDir, target.name)
        val metaFile = File(trashDir, "${target.name}.trashmeta")

        val moved = moveRecursive(target, destination)
        if (moved) {
            metaFile.writeBytes(target.absolutePath.toByteArray(Charsets.UTF_8))
        }
        return moved
    }

    override suspend fun copy(srcPath: String, dstPath: String): Boolean {
        return try {
            copyRecursive(File(srcPath), File(dstPath))
            true
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun move(srcPath: String, dstPath: String): Boolean {
        return moveRecursive(File(srcPath), File(dstPath))
    }

    override suspend fun readBytes(path: String): ByteArray? {
        val f = File(path)
        return if (f.exists() && f.isFile) f.readBytes() else null
    }

    override suspend fun writeBytes(path: String, bytes: ByteArray): Boolean {
        return try {
            File(path).writeBytes(bytes)
            true
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun getEntry(path: String): FileEntry? {
        val f = File(path)
        return if (f.exists()) f.toFileEntry() else null
    }

    // --- Helpers internos ---

    private fun copyRecursive(src: File, dst: File) {
        if (src.isDirectory) {
            if (!dst.exists()) dst.mkdirs()
            src.listFiles()?.forEach { child ->
                copyRecursive(child, File(dst, child.name))
            }
        } else {
            src.copyTo(dst, overwrite = true)
        }
    }

    private fun moveRecursive(src: File, dst: File): Boolean {
        // Primero probamos el camino rápido (cambiar de nombre/ubicación directo)
        if (src.renameTo(dst)) return true

        // Si falla (por ejemplo, cruza de partición), plan B: copiar y luego borrar
        return try {
            copyRecursive(src, dst)
            if (src.isDirectory) src.deleteRecursively() else src.delete()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun File.toFileEntry(): FileEntry = FileEntry(
        name = name,
        path = absolutePath,
        isDirectory = isDirectory,
        sizeBytes = if (isFile) length() else 0L,
        lastModified = lastModified(),
        source = FileSourceId.SDCARD,
        isHidden = name.startsWith(".")
    )
}