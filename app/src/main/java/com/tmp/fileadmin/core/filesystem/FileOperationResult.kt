package com.tmp.fileadmin.core.filesystem

/**
 * Resultado uniforme para CUALQUIER operación, sin importar si el
 * FileSource por debajo es Shizuku (Binder, puede morir a mitad de
 * camino) o acceso directo (java.io.File, puede lanzar IOException).
 *
 * La UI solo necesita saber "funcionó" o "no funcionó y por qué",
 * nunca debe enterarse de si la causa fue un RemoteException de
 * Binder o una IOException de disco.
 */
sealed class FileOperationResult {
    data object Success : FileOperationResult()

    data class Error(
        val type: FileOperationError,
        val message: String? = null
    ) : FileOperationResult()
}

enum class FileOperationError {
    NOT_FOUND,              // el archivo/carpeta no existe
    PERMISSION_DENIED,      // SELinux o permiso de Android lo bloqueó
    ALREADY_EXISTS,         // conflicto de nombre al crear/mover/renombrar
    SHIZUKU_UNAVAILABLE,    // Binder murió, servicio no conectado, etc.
    IO_ERROR,               // fallo genérico de lectura/escritura
    UNKNOWN
}