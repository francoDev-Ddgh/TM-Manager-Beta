package com.tmp.fileadmin.core.archive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ZipHandler {

    /**
     * Comprime una lista de archivos y/o carpetas en un único .zip.
     * Si algo de la lista es una carpeta, entra y comprime todo lo de adentro
     * respetando su estructura (subcarpetas incluidas).
     */
    suspend fun compress(sourcePaths: List<String>, destZipPath: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                ZipOutputStream(File(destZipPath).outputStream().buffered()).use { zipOut ->
                    for (sourcePath in sourcePaths) {
                        val sourceFile = File(sourcePath)
                        addToZip(sourceFile, sourceFile.name, zipOut)
                    }
                }
                true
            } catch (e: Exception) {
                File(destZipPath).delete()
                false
            }
        }

    private fun addToZip(file: File, entryName: String, zipOut: ZipOutputStream) {
        if (file.isDirectory) {
            val children = file.listFiles()
            if (children.isNullOrEmpty()) {
                // Carpeta vacía: igual la registramos como entrada, con "/" al final
                zipOut.putNextEntry(ZipEntry("$entryName/"))
                zipOut.closeEntry()
            } else {
                children.forEach { child ->
                    addToZip(child, "$entryName/${child.name}", zipOut)
                }
            }
        } else {
            zipOut.putNextEntry(ZipEntry(entryName))
            file.inputStream().buffered().use { it.copyTo(zipOut) }
            zipOut.closeEntry()
        }
    }

    /**
     * Extrae un .zip completo dentro de destDir.
     * Recrea la estructura de carpetas tal cual estaba guardada.
     */
    suspend fun extract(zipPath: String, destDir: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val destRoot = File(destDir).canonicalFile
                ZipInputStream(File(zipPath).inputStream().buffered()).use { zipIn ->
                    var entry = zipIn.nextEntry
                    while (entry != null) {
                        val outFile = File(destRoot, entry.name).canonicalFile

                        // Protección: evitar que una entrada maliciosa intente
                        // escaparse de la carpeta de destino (ej: "../../../etc/algo")
                        if (!outFile.path.startsWith(destRoot.path + File.separator) &&
                            outFile.path != destRoot.path
                        ) {
                            zipIn.closeEntry()
                            entry = zipIn.nextEntry
                            continue
                        }

                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            outFile.outputStream().buffered().use { zipIn.copyTo(it) }
                        }

                        zipIn.closeEntry()
                        entry = zipIn.nextEntry
                    }
                }
                true
            } catch (e: Exception) {
                false
            }
        }
}