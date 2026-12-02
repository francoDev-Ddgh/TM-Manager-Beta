package com.tmp.fileadmin.ui.onboarding

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tmp.fileadmin.TmpFileManagerApp
import com.tmp.fileadmin.core.shizuku.ShizukuStatus

/**
 * El "cartel en la puerta del local" que cambia según lo que diga
 * el guardia de seguridad (ShizukuStateManager). El usuario SIEMPRE
 * ve esta pantalla mientras el semáforo no esté en READY; apenas
 * pasa a READY, la pantalla que llama a esta (MainActivity) decide
 * mostrar el explorador de verdad en su lugar.
 */
@Composable
fun ShizukuOnboardingScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as TmpFileManagerApp

    // "collectAsState()" es como decir "quedate mirando el semáforo
    // todo el tiempo, y si cambia de color, redibujame la pantalla
    // automáticamente sin que yo tenga que hacer nada manual".
    val status by app.shizukuStateManager.status.collectAsState()

    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {

            // El texto y los botones cambian según en qué color
            // de semáforo estemos. Esto es literalmente un "switch"
            // que revisa el estado y arma lo que corresponde mostrar.
            when (status) {

                ShizukuStatus.CHECKING -> {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text("Comprobando Shizuku...")
                }

                ShizukuStatus.NOT_INSTALLED -> {
                    Text(
                        "Shizuku no está instalado",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Esta app necesita Shizuku para acceder a /data/local/tmp sin pedir permisos de almacenamiento.",
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = {
                        // Lo mandamos a la página de Shizuku para que
                        // lo descargue (GitHub releases, ya que no
                        // asumimos que tenga Play Store).
                        val intent = Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/RikkaApps/Shizuku/releases"))
                        context.startActivity(intent)
                    }) {
                        Text("Descargar Shizuku")
                    }
                }

                ShizukuStatus.NOT_RUNNING -> {
                    Text(
                        "Shizuku está instalado, pero no está activo",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Abrí la app de Shizuku y activá el servicio (pairing ADB inalámbrico o root), luego volvé acá.",
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = {
                        // Intenta abrir directamente la app de Shizuku
                        // si ya está instalada.
                        context.packageManager
                            .getLaunchIntentForPackage("moe.shizuku.privileged.api")
                            ?.let { context.startActivity(it) }
                    }) {
                        Text("Abrir Shizuku")
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { app.shizukuStateManager.refreshStatus() }) {
                        Text("Ya lo activé, volver a comprobar")
                    }
                }

                ShizukuStatus.RUNNING_NO_PERMISSION -> {
                    Text(
                        "Falta dar permiso",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Shizuku está activo, pero esta app todavía no tiene permiso para usarlo.",
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = {
                        app.shizukuStateManager.requestPermission()
                    }) {
                        Text("Dar permiso")
                    }
                }

                ShizukuStatus.BINDER_DIED -> {
                    Text(
                        "Se perdió la conexión con Shizuku",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "El servicio se detuvo. Volvé a activarlo en la app de Shizuku.",
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                    TextButton(onClick = { app.shizukuStateManager.refreshStatus() }) {
                        Text("Volver a comprobar")
                    }
                }

                ShizukuStatus.READY -> {
                    // En teoría nunca se ve: en cuanto el estado pasa
                    // a READY, MainActivity cambia de pantalla. Lo
                    // dejamos como red de seguridad nomás.
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text("¡Listo! Entrando...")
                }
            }
        }
    }
}