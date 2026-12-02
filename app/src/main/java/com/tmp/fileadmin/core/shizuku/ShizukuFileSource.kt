package com.tmp.fileadmin.core.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import com.tmp.fileadmin.core.filesystem.FileSource
import com.tmp.fileadmin.core.model.FileEntry
import com.tmp.fileadmin.core.model.FileSourceId
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import rikka.shizuku.Shizuku
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class ShizukuFileSource(context: Context) : FileSource {

    override val sourceId: FileSourceId = FileSourceId.TMP

    @Volatile
    private var service: ITmpFileService? = null
    private val connectionMutex = Mutex()

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName(context.packageName, TmpFileUserService::class.java.name)
    )
        .daemon(false)
        .processNameSuffix("tmpfileservice")
        .debuggable(true)
        .version(1)

    /**
     * Devuelve el mensajero ya contratado, o lo contrata si hace falta.
     * Si el contrato murió (binder died), lo vuelve a hacer.
     */
    private suspend fun getService(): ITmpFileService? {
        service?.let { if (it.asBinder().pingBinder()) return it }

        connectionMutex.withLock {
            service?.let { if (it.asBinder().pingBinder()) return it }

            return suspendCancellableCoroutine { cont ->
                val connection = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                        val result = if (binder != null && binder.pingBinder()) {
                            ITmpFileService.Stub.asInterface(binder)
                        } else {
                            null
                        }
                        service = result
                        if (cont.isActive) cont.resume(result) {}
                    }

                    override fun onServiceDisconnected(name: ComponentName?) {
                        service = null
                    }
                }

                try {
                    Shizuku.bindUserService(userServiceArgs, connection)
                } catch (e: Exception) {
                    if (cont.isActive) cont.resume(null) {}
                }
            }
        }
    }

    override suspend fun listFiles(path: String): List<FileEntry> {
        val svc = getService() ?: return emptyList()
        return svc.listFiles(path).map { it.toFileEntry() }
    }

    override suspend fun exists(path: String): Boolean {
        return getService()?.exists(path) ?: false
    }

    override suspend fun mkdir(path: String): Boolean {
        return getService()?.mkdir(path) ?: false
    }

    override suspend fun rename(path: String, newName: String): Boolean {
        val svc = getService() ?: return false
        val parent = File(path).parent ?: return false
        val newPath = File(parent, newName).absolutePath
        return svc.rename(path, newPath)
    }

    override suspend fun delete(path: String, permanent: Boolean): Boolean {
        val svc = getService() ?: return false
        if (permanent) return svc.delete(path)

        // Soft delete: lo movemos a la papelera oculta de este mismo origen,
        // y dejamos una "notita" al lado con la ruta original (para poder restaurar después)
        val trashDir = "/data/local/tmp/.trash"
        svc.mkdir(trashDir)
        val name = File(path).name
        val trashPath = "$trashDir/$name"
        val metaPath = "$trashPath.trashmeta"

        val moved = svc.moveSameSource(path, trashPath)
        if (moved) {
            writeBytes(metaPath, path.toByteArray(Charsets.UTF_8))
        }
        return moved
    }

    override suspend fun copy(srcPath: String, dstPath: String): Boolean {
        return getService()?.copySameSource(srcPath, dstPath) ?: false
    }

    override suspend fun move(srcPath: String, dstPath: String): Boolean {
        return getService()?.moveSameSource(srcPath, dstPath) ?: false
    }

    override suspend fun readBytes(path: String): ByteArray? {
        val svc = getService() ?: return null
        val pfd = svc.openRead(path) ?: return null
        return pfd.use {
            FileInputStream(it.fileDescriptor).use { stream -> stream.readBytes() }
        }
    }

    override suspend fun writeBytes(path: String, bytes: ByteArray): Boolean {
        val svc = getService() ?: return false
        val pfd = svc.openWrite(path, false) ?: return false
        return try {
            pfd.use {
                FileOutputStream(it.fileDescriptor).use { stream -> stream.write(bytes) }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun getEntry(path: String): FileEntry? {
        val svc = getService() ?: return null
        val parent = File(path).parent ?: return null
        val name = File(path).name
        return svc.listFiles(parent).find { it.name == name }?.toFileEntry()
    }

    /**
     * Usado solo por el sistema de transferencias grandes (streaming con pausa/reanudación).
     * No forma parte de la interfaz genérica FileSource porque /sdcard no lo necesita.
     */
    suspend fun openReadDescriptor(path: String) = getService()?.openRead(path)

    suspend fun openWriteDescriptor(path: String, append: Boolean) =
        getService()?.openWrite(path, append)

    private fun TmpFileEntry.toFileEntry(): FileEntry = FileEntry(
        name = name,
        path = path,
        isDirectory = isDirectory,
        sizeBytes = sizeBytes,
        lastModified = lastModified,
        source = FileSourceId.TMP,
        isHidden = name.startsWith(".")
    )
}