package com.tmp.fileadmin.core.shizuku

import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class TmpFileUserService : ITmpFileService.Stub() {

    override fun listFiles(path: String): MutableList<TmpFileEntry> {
        val result = mutableListOf<TmpFileEntry>()
        val children = File(path).listFiles() ?: return result
        for (child in children) {
            result.add(
                TmpFileEntry(
                    name = child.name,
                    path = child.absolutePath,
                    isDirectory = child.isDirectory,
                    sizeBytes = if (child.isFile) child.length() else 0L,
                    lastModified = child.lastModified()
                )
            )
        }
        return result
    }

    override fun exists(path: String): Boolean = File(path).exists()

    override fun mkdir(path: String): Boolean = File(path).mkdirs()

    override fun rename(oldPath: String, newPath: String): Boolean =
        File(oldPath).renameTo(File(newPath))

    override fun delete(path: String): Boolean {
        val f = File(path)
        return if (f.isDirectory) f.deleteRecursively() else f.delete()
    }

    override fun copySameSource(srcPath: String, dstPath: String): Boolean {
        return try {
            copyRecursive(File(srcPath), File(dstPath))
            true
        } catch (e: Exception) {
            false
        }
    }

    override fun moveSameSource(srcPath: String, dstPath: String): Boolean {
        val src = File(srcPath)
        val dst = File(dstPath)
        return if (src.renameTo(dst)) {
            true
        } else {
            try {
                copyRecursive(src, dst)
                if (src.isDirectory) src.deleteRecursively() else src.delete()
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    override fun getFileSize(path: String): Long {
        val f = File(path)
        return if (f.exists()) f.length() else -1L
    }

    override fun openRead(path: String): ParcelFileDescriptor? {
        return try {
            ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
        } catch (e: Exception) {
            null
        }
    }

    override fun openWrite(path: String, append: Boolean): ParcelFileDescriptor? {
        return try {
            val mode = if (append) {
                ParcelFileDescriptor.MODE_READ_WRITE or
                    ParcelFileDescriptor.MODE_CREATE or
                    ParcelFileDescriptor.MODE_APPEND
            } else {
                ParcelFileDescriptor.MODE_READ_WRITE or
                    ParcelFileDescriptor.MODE_CREATE or
                    ParcelFileDescriptor.MODE_TRUNCATE
            }
            ParcelFileDescriptor.open(File(path), mode)
        } catch (e: Exception) {
            null
        }
    }

    override fun readBytes(path: String): ByteArray? {
        return try {
            val f = File(path)
            if (f.exists() && f.isFile) f.readBytes() else null
        } catch (e: Exception) {
            null
        }
    }

    override fun writeBytes(path: String, bytes: ByteArray): Boolean {
        return try {
            File(path).writeBytes(bytes)
            true
        } catch (e: Exception) {
            false
        }
    }

    override fun destroy() {
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    // --- Helper interno: copiar carpetas completas, no solo archivos sueltos ---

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
}