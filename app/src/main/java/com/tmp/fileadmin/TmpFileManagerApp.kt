package com.tmp.fileadmin

import android.app.Application
import com.tmp.fileadmin.core.model.FileSourceId
import com.tmp.fileadmin.core.shizuku.ShizukuStateManager
import com.tmp.fileadmin.di.AppModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TmpFileManagerApp : Application() {

    lateinit var shizukuStateManager: ShizukuStateManager
        private set

    override fun onCreate() {
        super.onCreate()
        // Inicializar la "central telefónica" con el contexto de la app
        AppModule.init(this)
        shizukuStateManager = ShizukuStateManager(this)
        shizukuStateManager.start()

        // Escanear transferencias huérfanas (si la app se cerró de golpe antes)
        CoroutineScope(Dispatchers.IO).launch {
            AppModule.transferManager.scanForOrphanedTransfers(
                "/data/local/tmp" to FileSourceId.TMP,
                "/sdcard" to FileSourceId.SDCARD
            )
        }
    }
}