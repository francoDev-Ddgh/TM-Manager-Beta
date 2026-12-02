package com.tmp.fileadmin.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tmp.fileadmin.core.model.FileSourceId
import com.tmp.fileadmin.core.trash.TrashEntry
import com.tmp.fileadmin.core.trash.TrashManager
import com.tmp.fileadmin.di.AppModule
import com.tmp.fileadmin.util.DateFormatter
import com.tmp.fileadmin.util.FileSizeFormatter
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun TrashScreen(
    modifier: Modifier = Modifier,
    trashManager: TrashManager = AppModule.trashManager
) {
    var trashEntries by remember { mutableStateOf<List<TrashEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Cargar la lista combinada apenas se abre la pantalla
    LaunchedEffect(Unit) {
        isLoading = true
        trashEntries = trashManager.listAll()
        isLoading = false
    }

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = "Papelera",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Box(modifier = Modifier.weight(1f)) {
            when {
                isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                trashEntries.isEmpty() -> {
                    Text(
                        text = "La papelera está vacía",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.Center)
                    )
                }
                else -> {
                    LazyColumn {
                        items(trashEntries, key = { it.trashPath }) { entry ->
                            TrashItemRow(
                                entry = entry,
                                onRestore = {
                                    trashManager.restore(entry)
                                    trashEntries = trashEntries.filterNot { it.trashPath == entry.trashPath }
                                },
                                onDelete = {
                                    trashManager.deletePermanently(entry)
                                    trashEntries = trashEntries.filterNot { it.trashPath == entry.trashPath }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrashItemRow(
    entry: TrashEntry,
    onRestore: suspend () -> Unit,
    onDelete: suspend () -> Unit
) {
    val scope = remember { kotlinx.coroutines.MainScope() }
    var isWorking by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(text = entry.name, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = "Desde: ${entry.originalPath}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
        Text(
            text = "${FileSizeFormatter.format(entry.sizeBytes)} · ${DateFormatter.format(entry.deletedAt)} · ${if (entry.source == FileSourceId.TMP) "tmp" else "sdcard"}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )

        Row(modifier = Modifier.padding(top = 4.dp)) {
            Button(
                onClick = {
                    isWorking = true
                    scope.launch {
                        onRestore()
                        isWorking = false
                    }
                },
                enabled = !isWorking
            ) {
                Text("Restaurar")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    isWorking = true
                    scope.launch {
                        onDelete()
                        isWorking = false
                    }
                },
                enabled = !isWorking
            ) {
                Text("Eliminar")
            }
        }
    }
}