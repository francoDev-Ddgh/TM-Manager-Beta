package com.tmp.fileadmin.core.shizuku

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

/**
 * El "guardia de seguridad" que vigila el estado de Shizuku en todo
 * momento y expone un único StateFlow para que cualquier pantalla
 * de la app sepa en qué semáforo estamos, sin tener que hablar
 * directamente con la librería de Shizuku.
 *
 * Se instancia una sola vez (singleton) desde TmpFileManagerApp,
 * porque los listeners de Shizuku deben vivir durante toda la vida
 * de la app, no solo mientras una pantalla está abierta.
 */
class ShizukuStateManager(private val appContext: Context) {

    companion object {
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val REQUEST_CODE_PERMISSION = 1001
    }

    private val _status = MutableStateFlow(ShizukuStatus.CHECKING)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    // --- Listeners de Shizuku: son las "campanitas" que la librería
    // toca cuando algo cambia, sin que nosotros tengamos que estar
    // preguntando todo el tiempo "¿ya está? ¿ya está?" ---

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        // El servicio de Shizuku se conectó (o se reconectó).
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        // El servicio murió: si estábamos READY, pasamos a BINDER_DIED
        // en vez de simplemente NOT_RUNNING, para que la UI pueda
        // mostrar un mensaje distinto ("se perdió la conexión" vs
        // "nunca estuvo activada").
        _status.value = ShizukuStatus.BINDER_DIED
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_PERMISSION) {
                refreshStatus()
            }
        }

    /** Hay que llamar esto una sola vez, apenas arranca la app
     *  (desde TmpFileManagerApp.onCreate). */
    fun start() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshStatus()
    }

    /** Por prolijidad, aunque en la práctica esto vive toda la vida
     *  de la app y rara vez se llama. */
    fun stop() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
    }

    /**
     * El corazón del "guardia": revisa, en orden, las 3 preguntas
     * que determinan en qué semáforo estamos.
     */
    fun refreshStatus() {
        if (!isShizukuAppInstalled()) {
            _status.value = ShizukuStatus.NOT_INSTALLED
            return
        }

        // pingBinder() es la forma de preguntar "¿el servicio está
        // vivo y respondiendo ahora mismo?"
        if (!Shizuku.pingBinder()) {
            _status.value = ShizukuStatus.NOT_RUNNING
            return
        }

        // Shizuku.isPreV11() cubre un caso viejo (versiones muy
        // antiguas de Shizuku); lo tratamos como "sin permiso"
        // para forzar el flujo normal de solicitud.
        val hasPermission = !Shizuku.isPreV11() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

        _status.value = if (hasPermission) {
            ShizukuStatus.READY
        } else {
            ShizukuStatus.RUNNING_NO_PERMISSION
        }
    }

    /** Dispara el diálogo nativo de Shizuku pidiendo permiso.
     *  El resultado llega solo, vía permissionResultListener de arriba. */
    fun requestPermission() {
        if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
            Shizuku.requestPermission(REQUEST_CODE_PERMISSION)
        }
    }

    private fun isShizukuAppInstalled(): Boolean {
        return try {
            appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }
}