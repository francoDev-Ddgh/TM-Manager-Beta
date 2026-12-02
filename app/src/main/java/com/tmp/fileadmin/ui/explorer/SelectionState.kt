package com.tmp.fileadmin.ui.explorer

import com.tmp.fileadmin.core.model.FileEntry

data class SelectionState(
    val selected: Set<String> = emptySet(), // paths seleccionados
    val isActive: Boolean = false           // si estamos en modo selección múltiple
) {
    fun toggle(path: String): SelectionState {
        val newSet = if (selected.contains(path)) selected - path else selected + path
        return copy(selected = newSet, isActive = newSet.isNotEmpty())
    }

    fun clear(): SelectionState = SelectionState()

    fun isSelected(path: String): Boolean = selected.contains(path)
}