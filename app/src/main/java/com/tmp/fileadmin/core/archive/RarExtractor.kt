package com.tmp.fileadmin.core.archive

import com.github.junrar.Junrar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object RarExtractor {

    /**
     * Extrae un .rar completo dentro de destDir.
     * Solo extracción: nunca se crea un .rar nuevo (licencia de RARLAB lo prohíbe).
     */
    suspend fun extract(rarPath: String, destDir: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val destFolder = File(destDir)
                if (!destFolder.exists()) destFolder.mkdirs()
                Junrar.extract(File(rarPath), destFolder)
                true
            } catch (e: Exception) {
                false
            }
        }
}