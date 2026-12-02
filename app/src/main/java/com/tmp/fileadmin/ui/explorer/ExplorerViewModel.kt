package com.tmp.fileadmin.ui.explorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tmp.fileadmin.core.filesystem.FileSource
import com.tmp.fileadmin.core.model.ClipboardOperation
import com.tmp.fileadmin.core.model.ClipboardState
import com.tmp.fileadmin.core.model.FileEntry
import com.tmp.fileadmin.core.model.FileSourceId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExplorerViewModel(
    val sourceId: FileSourceId,
    private val fileSource: FileSource,
    private val clipboardState: MutableStateFlow<ClipboardState>
) : ViewModel() {

    private val _currentPath = MutableStateFlow(
        if (sourceId == FileSourceId.TMP) "/data/local/tmp" else "/sdcard"
    )
    val currentPath: StateFlow<String> = _currentPath.asStateFlow()

    private val _entries = MutableStateFlow<List<FileEntry>>(emptyList())
    val entries: StateFlow<List<FileEntry>> = _entries.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _selection = MutableStateFlow(SelectionState())
    val selection: StateFlow<SelectionState> = _selection.asStateFlow()

    val clipboard: StateFlow<ClipboardState> = clipboardState.asStateFlow()

    init {
        loadCurrentPath()
    }

    fun loadCurrentPath() {
        viewModelScope.launch {
            _isLoading.value = true
            _entries.value = fileSource.listFiles(_currentPath.value)
            _isLoading.value = false
        }
    }

    fun navigateTo(path: String) {
        _currentPath.value = path
        _selection.value = SelectionState()
        loadCurrentPath()
    }

    fun navigateUp() {
        val current = _currentPath.value
        val root = if (sourceId == FileSourceId.TMP) "/data/local/tmp" else "/sdcard"
        if (current == root) return
        val parent = java.io.File(current).parent ?: return
        navigateTo(parent)
    }

    fun toggleSelection(path: String) {
        _selection.update { it.toggle(path) }
    }

    fun clearSelection() {
        _selection.value = SelectionState()
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            val newPath = "${_currentPath.value}/$name"
            fileSource.mkdir(newPath)
            loadCurrentPath()
        }
    }

    fun renameEntry(path: String, newName: String) {
        viewModelScope.launch {
            fileSource.rename(path, newName)
            loadCurrentPath()
        }
    }

    fun deleteSelection(permanent: Boolean) {
        viewModelScope.launch {
            val selectedPaths = _selection.value.selected
            selectedPaths.forEach { fileSource.delete(it, permanent) }
            _selection.value = SelectionState()
            loadCurrentPath()
        }
    }

    fun copySelectionToClipboard() {
        val selectedEntries = _entries.value.filter { _selection.value.selected.contains(it.path) }
        clipboardState.value = ClipboardState(
            operation = ClipboardOperation.COPY,
            entries = selectedEntries,
            originSource = sourceId
        )
        _selection.value = SelectionState()
    }

    fun moveSelectionToClipboard() {
        val selectedEntries = _entries.value.filter { _selection.value.selected.contains(it.path) }
        clipboardState.value = ClipboardState(
            operation = ClipboardOperation.MOVE,
            entries = selectedEntries,
            originSource = sourceId
        )
        _selection.value = SelectionState()
    }

    fun pasteClipboardHere() {
        val clip = clipboardState.value
        if (clip.operation == ClipboardOperation.NONE || clip.entries.isEmpty()) return

        viewModelScope.launch {
            clip.entries.forEach { entry ->
                val destPath = "${_currentPath.value}/${entry.name}"
                when (clip.operation) {
                    ClipboardOperation.COPY -> fileSource.copy(entry.path, destPath)
                    ClipboardOperation.MOVE -> fileSource.move(entry.path, destPath)
                    ClipboardOperation.NONE -> { }
                }
            }
            clipboardState.value = ClipboardState()
            loadCurrentPath()
        }
    }
}