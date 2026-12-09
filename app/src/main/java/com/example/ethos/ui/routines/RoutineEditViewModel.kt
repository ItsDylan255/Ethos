package com.example.ethos.ui.routines

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ethos.data.EthosRepository
import com.example.ethos.data.Routine
import kotlinx.coroutines.launch

data class RoutineForm(
    val title: String = "",
    val steps: String = "",
    val sortOrder: Int = 0,
) {
    val canSave: Boolean get() = title.isNotBlank()
}

class RoutineEditViewModel(
    private val repo: EthosRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val routineId: Long = savedStateHandle["id"] ?: -1L

    val isEditing: Boolean = routineId > 0

    var form by mutableStateOf(RoutineForm())
        private set

    init {
        if (isEditing) {
            viewModelScope.launch {
                repo.getRoutine(routineId)?.let { form = RoutineForm(it.title, it.steps, it.sortOrder) }
            }
        }
    }

    fun update(transform: (RoutineForm) -> RoutineForm) {
        form = transform(form)
    }

    fun save(onDone: () -> Unit) {
        val f = form
        // Normalize: one trimmed step per line, no empty lines.
        val steps = f.steps.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        viewModelScope.launch {
            repo.saveRoutine(
                Routine(
                    id = if (isEditing) routineId else 0,
                    title = f.title.trim(),
                    steps = steps,
                    sortOrder = f.sortOrder,
                ),
            )
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.deleteRoutine(routineId)
            onDone()
        }
    }
}
