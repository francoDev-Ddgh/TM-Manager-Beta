package com.tmp.fileadmin.core.filesystem

/**
 * Representa las operaciones que CUALQUIER FileSource debe saber
 * ejecutar. No es estrictamente necesaria como sealed class para la
 * interfaz (podríamos usar funciones sueltas), pero la modelamos así
 * pensando en el futuro: nos sirve para, por ejemplo, encolar
 * operaciones pendientes, mostrar un historial, o loggear qué se hizo,
 * sin acoplarnos a los parámetros sueltos de cada función.
 */
sealed class FileOperation {
    data class List(val path: String) : FileOperation()
    data class Mkdir(val path: String, val name: String) : FileOperation()
    data class Rename(val path: String, val newName: String) : FileOperation()
    data class Delete(val path: String, val permanent: Boolean) : FileOperation()
    data class Copy(val sourcePath: String, val destPath: String) : FileOperation()
    data class Move(val sourcePath: String, val destPath: String) : FileOperation()
}