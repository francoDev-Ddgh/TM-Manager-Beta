package com.tmp.fileadmin.core.model

/**
 * Formatos de archivo comprimido soportados.
 * canCreate = false en RAR es intencional: no es una limitación técnica
 * nuestra, es la licencia de RARLAB la que prohíbe crear un encoder RAR
 * sin su SDK propietario. Extraer sí está permitido.
 */
enum class ArchiveFormat(val extension: String, val canCreate: Boolean, val canExtract: Boolean) {
    ZIP(extension = "zip", canCreate = true, canExtract = true),
    RAR(extension = "rar", canCreate = false, canExtract = true);

    companion object {
        fun fromExtension(ext: String): ArchiveFormat? =
            entries.firstOrNull { it.extension == ext.lowercase() }
    }
}