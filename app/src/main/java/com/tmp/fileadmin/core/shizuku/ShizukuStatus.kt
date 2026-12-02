package com.tmp.fileadmin.core.shizuku

/**
 * Los posibles "colores del semáforo" de la conexión con Shizuku.
 * La UI (onboarding, explorador) observa este estado y decide qué
 * mostrar, sin tener que entender los detalles de Binder por debajo.
 */
enum class ShizukuStatus {

    /** Estado inicial, mientras todavía no terminamos de chequear nada. */
    CHECKING,

    /** La app Shizuku (moe.shizuku.privileged.api) ni siquiera está
     *  instalada en el dispositivo. */
    NOT_INSTALLED,

    /** Está instalada, pero el servicio no está corriendo
     *  (el usuario no activó el pairing ADB ni el modo root). */
    NOT_RUNNING,

    /** El servicio está corriendo, pero nuestra app todavía no
     *  tiene el permiso concedido para usarlo. */
    RUNNING_NO_PERMISSION,

    /** Todo listo: servicio corriendo + permiso concedido.
     *  Acá es cuando podemos bindear el UserService y entrar
     *  de verdad a /data/local/tmp. */
    READY,

    /** Estaba READY, pero el servicio murió a mitad de camino
     *  (el usuario cerró Shizuku, mató el proceso, etc.). */
    BINDER_DIED
}