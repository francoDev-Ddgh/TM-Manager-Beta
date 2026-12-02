package com.tmp.fileadmin.di

import android.content.Context
import com.tmp.fileadmin.core.external.SdcardFileSource
import com.tmp.fileadmin.core.filesystem.FileSource
import com.tmp.fileadmin.core.model.ClipboardState
import com.tmp.fileadmin.core.model.FileSourceId
import com.tmp.fileadmin.core.shizuku.ShizukuFileSource
import com.tmp.fileadmin.core.transfer.TransferManager
import com.tmp.fileadmin.core.trash.TrashManager
import com.tmp.fileadmin.ui.explorer.ExplorerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Central telefónica de la app: crea y guarda las instancias únicas
 * de todos los servicios para que cualquier pantalla los pueda pedir.
 */
object AppModule {

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    // Scope para operaciones que viven mientras viva la app (transferencias, etc)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Los dos "recepcionistas"
    val tmpFileSource: FileSource by lazy {
        ShizukuFileSource(appContext ?: throw IllegalStateException("AppModule no inicializado"))
    }

    val sdcardFileSource: FileSource by lazy { SdcardFileSource() }

    // El administrador de la papelera (usa los dos recepcionistas)
    val trashManager: TrashManager by lazy {
        TrashManager(tmpFileSource, sdcardFileSource)
    }

    // El capataz de transferencias
    val transferManager: TransferManager by lazy {
        TransferManager(appScope)
    }

    // Portapapeles compartido entre las dos pantallas
    val clipboardState: MutableStateFlow<ClipboardState> = MutableStateFlow(ClipboardState())

    /**
     * Fábrica de ViewModels para el explorador.
     */
    fun provideExplorerViewModel(sourceId: FileSourceId): ExplorerViewModel {
        val source = when (sourceId) {
            FileSourceId.TMP -> tmpFileSource
            FileSourceId.SDCARD -> sdcardFileSource
        }
        return ExplorerViewModel(
            sourceId = sourceId,
            fileSource = source,
            clipboardState = clipboardState
        )
    }
}