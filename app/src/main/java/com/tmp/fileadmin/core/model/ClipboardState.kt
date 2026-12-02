package com.tmp.fileadmin.core.model

/**
 * Representa una operación de "cortar/copiar" pendiente de pegar.
 * Vive a nivel de app (no por pantalla), porque justamente necesitamos
 * que sobreviva al swipe entre pestañas: el usuario copia en /sdcard,
 * desliza a /data/local/tmp, y pega ahí.
 */
data class ClipboardState(
    val operation: ClipboardOperation,
    val entries: List<FileEntry>,
    val originSource: FileSourceId
) {
    companion object {
        val EMPTY = ClipboardState(
            operation = ClipboardOperation.NONE,
            entries = emptyList(),
            originSource = FileSourceId.TMP
        )
    }

    val isEmpty: Boolean get() = entries.isEmpty()
}

enum class ClipboardOperation {
    NONE,
    MOVE,
    COPY
}