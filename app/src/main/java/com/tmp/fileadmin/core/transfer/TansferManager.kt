package com.tmp.fileadmin.core.transfer

import android.os.ParcelFileDescriptor
import com.tmp.fileadmin.core.model.FileSourceId
import com.tmp.fileadmin.core.model.TransferMeta
import com.tmp.fileadmin.core.model.TransferStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Capataz de transferencias: maneja trabajos de streaming entre fuentes,
 * con soporte de pausa real, reanudar desde byte guardado y detección de abandonados.
 */
class TransferManager(
    private val scope: CoroutineScope
) {
    companion object {
        private const val BUFFER_SIZE = 64 * 1024
        private const val PART_SUFFIX = ".part"
        private const val META_SUFFIX = ".part.meta"
    }

    private val _transfers = MutableStateFlow<List<TransferMeta>>(emptyList())
    val transfers: StateFlow<List<TransferMeta>> = _transfers.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()

    // Para abrir los pipes de Shizuku se necesita la fuente real
    private var shizukuSource: com.tmp.fileadmin.core.shizuku.ShizukuFileSource? = null

    fun setShizukuSource(source: com.tmp.fileadmin.core.shizuku.ShizukuFileSource) {
        shizukuSource = source
    }

    private suspend fun openRead(sourceId: FileSourceId, path: String): ParcelFileDescriptor? =
        when (sourceId) {
            FileSourceId.TMP -> shizukuSource?.openReadDescriptor(path)
            FileSourceId.SDCARD -> ParcelFileDescriptor.open(
                File(path), ParcelFileDescriptor.MODE_READ_ONLY
            )
        }

    private suspend fun openWrite(
        sourceId: FileSourceId,
        path: String,
        append: Boolean
    ): ParcelFileDescriptor? =
        when (sourceId) {
            FileSourceId.TMP -> shizukuSource?.openWriteDescriptor(path, append)
            FileSourceId.SDCARD -> ParcelFileDescriptor.open(
                File(path),
                ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE or
                    (if (append) ParcelFileDescriptor.MODE_APPEND else ParcelFileDescriptor.MODE_TRUNCATE)
            )
        }

    fun startTransfer(
        sourcePath: String,
        sourceSourceId: FileSourceId,
        destPath: String,
        destSourceId: FileSourceId,
        totalBytes: Long,
        originalLastModified: Long
    ): String {
        val transferId = UUID.randomUUID().toString()
        val meta = TransferMeta(
            sourcePath = sourcePath,
            sourceSourceId = sourceSourceId,
            destPath = destPath,
            destSourceId = destSourceId,
            bytesCopied = 0L,
            totalBytes = totalBytes,
            originalSourceSize = totalBytes,
            originalSourceLastModified = originalLastModified,
            status = TransferStatus.IN_PROGRESS,
            lastHeartbeat = System.currentTimeMillis()
        )
        registerAndRun(transferId, meta, append = false)
        return transferId
    }

    fun pauseTransfer(transferId: String) {
        activeJobs.remove(transferId)?.cancel()
        val meta = _transfers.value.find { it.id == transferId } ?: return
        val paused = meta.copy(
            status = TransferStatus.PAUSED,
            lastHeartbeat = System.currentTimeMillis()
        )
        writeMeta(transferId, paused)
        _transfers.update { list -> list.map { if (it.id == transferId) paused else it } }
    }

    suspend fun resumeTransfer(transferId: String): Boolean {
        val meta = readMeta(transferId) ?: return false
        if (meta.status != TransferStatus.PAUSED) return false

        val sourceFile = File(meta.sourcePath)
        val sourceChanged = !sourceFile.exists() ||
            sourceFile.length() != meta.originalSourceSize ||
            sourceFile.lastModified() != meta.originalSourceLastModified

        if (sourceChanged) {
            val abandoned = meta.copy(status = TransferStatus.ABANDONED)
            writeMeta(transferId, abandoned)
            _transfers.update { list -> list.map { if (it.id == transferId) abandoned else it } }
            return false
        }

        val resumed = meta.copy(
            status = TransferStatus.IN_PROGRESS,
            lastHeartbeat = System.currentTimeMillis()
        )
        registerAndRun(transferId, resumed, append = true)
        return true
    }

    suspend fun deleteAbandoned(transferId: String): Boolean {
        val meta = _transfers.value.find { it.id == transferId } ?: return false
        if (meta.status != TransferStatus.ABANDONED) return false

        activeJobs.remove(transferId)?.cancel()
        val partPath = "${meta.destPath}$PART_SUFFIX"
        val metaPath = "${meta.destPath}$META_SUFFIX"
        val deleted = deleteSide(meta.destSourceId, partPath)
        deleteSide(meta.destSourceId, metaPath)
        _transfers.update { list -> list.filterNot { it.id == transferId } }
        return deleted
    }

    suspend fun cancelTransfer(transferId: String): Boolean {
        activeJobs.remove(transferId)?.cancel()
        val meta = _transfers.value.find { it.id == transferId } ?: return false
        val partPath = "${meta.destPath}$PART_SUFFIX"
        val metaPath = "${meta.destPath}$META_SUFFIX"
        val deleted = deleteSide(meta.destSourceId, partPath)
        deleteSide(meta.destSourceId, metaPath)
        _transfers.update { list -> list.filterNot { it.id == transferId } }
        return deleted
    }

    suspend fun scanForOrphanedTransfers(vararg folders: Pair<String, FileSourceId>) {
        for ((folder, sourceId) in folders) {
            val dir = File(folder)
            if (!dir.exists()) continue
            dir.listFiles()
                ?.filter { it.name.endsWith(META_SUFFIX) }
                ?.forEach { metaFile ->
                    val meta = parseMetaFile(metaFile) ?: return@forEach
                    if (meta.status == TransferStatus.IN_PROGRESS ||
                        meta.status == TransferStatus.PAUSED
                    ) {
                        val abandoned = meta.copy(status = TransferStatus.ABANDONED)
                        writeMetaFile(metaFile, abandoned)
                        if (_transfers.value.none { it.id == abandoned.id }) {
                            _transfers.update { it + abandoned }
                        }
                    }
                }
        }
    }

    // ----------------- Internos -----------------

    private fun registerAndRun(transferId: String, meta: TransferMeta, append: Boolean) {
        val metaWithId = meta.copy(id = transferId)
        _transfers.update { list -> list.filterNot { it.id == transferId } + metaWithId }
        writeMeta(transferId, metaWithId)

        val job = scope.launch(Dispatchers.IO) {
            runTransfer(transferId, metaWithId, append)
        }
        activeJobs[transferId] = job
    }

    private suspend fun runTransfer(transferId: String, meta: TransferMeta, append: Boolean) {
        val partPath = "${meta.destPath}$PART_SUFFIX"
        try {
            val readFd = openRead(meta.sourceSourceId, meta.sourcePath)
            val writeFd = openWrite(meta.destSourceId, partPath, append)
            if (readFd == null || writeFd == null) throw Exception("No se pudo abrir el pipe")

            readFd.use { r ->
                writeFd.use { w ->
                    FileInputStream(r.fileDescriptor).use { input ->
                        FileOutputStream(w.fileDescriptor).use { output ->
                            if (append && meta.bytesCopied > 0) {
                                input.skip(meta.bytesCopied)
                            }

                            val buffer = ByteArray(BUFFER_SIZE)
                            var copied = if (append) meta.bytesCopied else 0L
                            var bytesRead: Int

                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                copied += bytesRead
                                val updated = _transfers.value
                                    .find { it.id == transferId }
                                    ?.copy(
                                        bytesCopied = copied,
                                        lastHeartbeat = System.currentTimeMillis()
                                    )
                                if (updated != null) {
                                    _transfers.update { list ->
                                        list.map { if (it.id == transferId) updated else it }
                                    }
                                    writeMeta(transferId, updated)
                                }
                            }

                            val finalOk = moveSide(
                                meta.destSourceId,
                                partPath,
                                meta.destPath
                            )
                            val finalStatus = TransferMeta(
                                id = transferId,
                                sourcePath = meta.sourcePath,
                                sourceSourceId = meta.sourceSourceId,
                                destPath = meta.destPath,
                                destSourceId = meta.destSourceId,
                                bytesCopied = copied,
                                totalBytes = meta.totalBytes,
                                originalSourceSize = meta.originalSourceSize,
                                originalSourceLastModified = meta.originalSourceLastModified,
                                status = if (finalOk) TransferStatus.COMPLETED else TransferStatus.FAILED,
                                lastHeartbeat = System.currentTimeMillis()
                            )
                            writeMeta(transferId, finalStatus)
                            if (finalOk) deleteSide(meta.destSourceId, "${meta.destPath}$META_SUFFIX")
                            _transfers.update { list ->
                                list.map { if (it.id == transferId) finalStatus else it }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            val current = _transfers.value.find { it.id == transferId } ?: return
            if (current.status == TransferStatus.IN_PROGRESS) {
                val failed = current.copy(status = TransferStatus.ABANDONED)
                writeMeta(transferId, failed)
                _transfers.update { list -> list.map { if (it.id == transferId) failed else it } }
            }
        } finally {
            activeJobs.remove(transferId)
        }
    }

    private suspend fun deleteSide(sourceId: FileSourceId, path: String): Boolean =
        when (sourceId) {
            FileSourceId.TMP -> shizukuSource?.delete(path, permanent = true) ?: false
            FileSourceId.SDCARD -> {
                val f = File(path)
                if (f.isDirectory) f.deleteRecursively() else f.delete()
            }
        }

    private suspend fun moveSide(sourceId: FileSourceId, from: String, to: String): Boolean =
        when (sourceId) {
            FileSourceId.TMP -> shizukuSource?.move(from, to) ?: false
            FileSourceId.SDCARD -> {
                val src = File(from)
                val dst = File(to)
                if (src.renameTo(dst)) true
                else try {
                    src.copyTo(dst, overwrite = true); src.delete(); true
                } catch (e: Exception) {
                    false
                }
            }
        }

    private fun writeMeta(transferId: String, meta: TransferMeta) {
        val metaPath = "${meta.destPath}$META_SUFFIX"
        val text = buildString {
            appendLine(meta.id.ifEmpty { transferId })
            appendLine(meta.sourcePath)
            appendLine(meta.sourceSourceId.name)
            appendLine(meta.destPath)
            appendLine(meta.destSourceId.name)
            appendLine(meta.bytesCopied)
            appendLine(meta.totalBytes)
            appendLine(meta.originalSourceSize)
            appendLine(meta.originalSourceLastModified)
            appendLine(meta.status.name)
            appendLine(meta.lastHeartbeat)
        }
        val bytes = text.toByteArray(Charsets.UTF_8)
        when (meta.destSourceId) {
            FileSourceId.TMP -> shizukuSource?.writeBytes(metaPath, bytes)
            FileSourceId.SDCARD -> File(metaPath).writeBytes(bytes)
        }
    }

    private fun readMeta(transferId: String): TransferMeta? =
        _transfers.value.find { it.id == transferId }

    private fun parseMetaFile(file: File): TransferMeta? {
        return try {
            val lines = file.readLines(Charsets.UTF_8)
            if (lines.size < 11) return null
            TransferMeta(
                id = lines[0],
                sourcePath = lines[1],
                sourceSourceId = FileSourceId.valueOf(lines[2]),
                destPath = lines[3],
                destSourceId = FileSourceId.valueOf(lines[4]),
                bytesCopied = lines[5].toLong(),
                totalBytes = lines[6].toLong(),
                originalSourceSize = lines[7].toLong(),
                originalSourceLastModified = lines[8].toLong(),
                status = TransferStatus.valueOf(lines[9]),
                lastHeartbeat = lines[10].toLong()
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun writeMetaFile(file: File, meta: TransferMeta) {
        val text = buildString {
            appendLine(meta.id)
            appendLine(meta.sourcePath)
            appendLine(meta.sourceSourceId.name)
            appendLine(meta.destPath)
            appendLine(meta.destSourceId.name)
            appendLine(meta.bytesCopied)
            appendLine(meta.totalBytes)
            appendLine(meta.originalSourceSize)
            appendLine(meta.originalSourceLastModified)
            appendLine(meta.status.name)
            appendLine(meta.lastHeartbeat)
        }
        file.writeText(text, Charsets.UTF_8)
    }
}