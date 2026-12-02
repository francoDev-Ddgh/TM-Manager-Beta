package com.tmp.fileadmin.ui.explorer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tmp.fileadmin.core.archive.RarExtractor
import com.tmp.fileadmin.core.archive.ZipHandler
import com.tmp.fileadmin.core.model.FileSourceId
import com.tmp.fileadmin.ui.common.ConfirmDialog
import com.tmp.fileadmin.ui.common.RenameDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExplorerScreen(
    sourceId: FileSourceId,
    viewModel: ExplorerViewModel,
    modifier: Modifier = Modifier
) {
    val entries by viewModel.entries.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val selection by viewModel.selection.collectAsState()
    val currentPath by viewModel.currentPath.collectAsState()
    val clipboard by viewModel.clipboard.collectAsState()

    var showContextMenu by remember { mutableStateOf(false) }

    // Diálogos
    var showRenameDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDeletePermanentConfirm by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }

    val scope = remember { CoroutineScope(Dispatchers.Main) }

    Column(modifier = modifier) {
        // Barra de ruta + acciones rápidas
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Text(
                text = currentPath,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            // Botones de acción según contexto
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                if (selection.isActive) {
                    TextButton(onClick = { viewModel.clearSelection() }) {
                        Text("Cancelar selección")
                    }
                    TextButton(onClick = { showContextMenu = true }) {
                        Text("Acciones (${selection.selected.size})")
                    }
                } else {
                    TextButton(onClick = { viewModel.navigateUp() }) {
                        Text("← Subir")
                    }
                    TextButton(onClick = { showNewFolderDialog = true }) {
                        Text("＋ Carpeta")
                    }
                    if (clipboard.entries.isNotEmpty()) {
                        TextButton(onClick = { viewModel.pasteClipboardHere() }) {
                            Text("Pegar (${clipboard.entries.size})")
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                entries.isEmpty() -> {
                    Text(
                        text = "Carpeta vacía",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.Center)
                    )
                }
                else -> {
                    LazyColumn {
                        items(entries, key = { it.path }) { entry ->
                            FileListItem(
                                entry = entry,
                                isSelected = selection.isSelected(entry.path),
                                selectionMode = selection.isActive,
                                onClick = {
                                    if (selection.isActive) {
                                        viewModel.toggleSelection(entry.path)
                                    } else if (entry.isDirectory) {
                                        viewModel.navigateTo(entry.path)
                                    }
                                },
                                onLongClick = {
                                    viewModel.toggleSelection(entry.path)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // -------- Diálogos --------

    if (showContextMenu) {
        ContextActionSheet(
            onDismiss = { showContextMenu = false },
            onCopy = {
                viewModel.copySelectionToClipboard()
                showContextMenu = false
            },
            onMove = {
                viewModel.moveSelectionToClipboard()
                showContextMenu = false
            },
            onCompress = {
                showContextMenu = false
                showCompressDialog = true
            },
            onExtract = {
                showContextMenu = false
                // Extraer cada archivo seleccionado que sea .zip o .rar
                val selectedPaths = selection.selected.toList()
                scope.launch {
                    withContext(Dispatchers.IO) {
                        selectedPaths.forEach { path ->
                            when {
                                path.endsWith(".zip", ignoreCase = true) ->
                                    ZipHandler.extract(path, currentPath)
                                path.endsWith(".rar", ignoreCase = true) ->
                                    RarExtractor.extract(path, currentPath)
                            }
                        }
                    }
                    viewModel.loadCurrentPath()
                    viewModel.clearSelection()
                }
            },
            onRename = {
                showContextMenu = false
                if (selection.selected.size == 1) {
                    showRenameDialog = true
                }
            },
            onDelete = {
                showContextMenu = false
                showDeleteConfirm = true
            },
            onDeletePermanent = {
                showContextMenu = false
                showDeletePermanentConfirm = true
            }
        )
    }

    if (showRenameDialog) {
        val selectedPath = selection.selected.firstOrNull()
        val entry = entries.find { it.path == selectedPath }
        if (entry != null) {
            RenameDialog(
                currentName = entry.name,
                onDismiss = { showRenameDialog = false },
                onRename = { newName ->
                    viewModel.renameEntry(entry.path, newName)
                }
            )
        } else {
            showRenameDialog = false
        }
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Nueva carpeta") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (folderName.isNotBlank()) {
                        viewModel.createFolder(folderName.trim())
                    }
                    showNewFolderDialog = false
                }) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Eliminar",
            message = "¿Mover ${selection.selected.size} elemento(s) a la papelera?",
            confirmText = "Eliminar",
            onConfirm = {
                viewModel.deleteSelection(permanent = false)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showDeletePermanentConfirm) {
        ConfirmDialog(
            title = "Eliminar permanentemente",
            message = "Esto NO se puede deshacer. ¿Eliminar ${selection.selected.size} elemento(s) para siempre?",
            confirmText = "Eliminar para siempre",
            onConfirm = {
                viewModel.deleteSelection(permanent = true)
            },
            onDismiss = { showDeletePermanentConfirm = false }
        )
    }

    if (showCompressDialog) {
        var zipName by remember { mutableStateOf("archivo.zip") }
        AlertDialog(
            onDismissRequest = { showCompressDialog = false },
            title = { Text("Comprimir como .zip") },
            text = {
                Column {
                    Text("Nombre del archivo .zip:")
                    OutlinedTextField(
                        value = zipName,
                        onValueChange = { zipName = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val selectedPaths = selection.selected.toList()
                    val destZip = "${currentPath}/${zipName.trim()}"
                    showCompressDialog = false
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            ZipHandler.compress(selectedPaths, destZip)
                        }
                        viewModel.loadCurrentPath()
                        viewModel.clearSelection()
                    }
                }) { Text("Comprimir") }
            },
            dismissButton = {
                TextButton(onClick = { showCompressDialog = false }) { Text("Cancelar") }
            }
        )
    }
}