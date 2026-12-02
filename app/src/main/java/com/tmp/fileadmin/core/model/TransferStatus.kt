package com.tmp.fileadmin.core.model

/**
 * Los 3 (bueno, 5) estados posibles de una transferencia larga.
 * COMPLETED y FAILED los agrego porque son los "finales naturales"
 * que faltaban adivinar: toda transferencia termina siendo una de estas 5 cosas.
 */
enum class TransferStatus {
    IN_PROGRESS,   // la manguera está activa ahora mismo
    PAUSED,        // el usuario la detuvo a propósito, hay "libreta" guardada
    ABANDONED,     // se cortó sola, o el origen cambió, no se puede reanudar
    COMPLETED,     // terminó bien, el .part ya se renombró al nombre final
    FAILED         // error real (sin espacio en disco, permiso denegado, etc.)
}