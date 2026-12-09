package com.example.ethos.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ethos.data.EthosRepository
import com.example.ethos.data.Routine
import com.example.ethos.domain.todayTicker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RoutinesUiState(
    val routines: List<Routine> = emptyList(),
    /** Crossed-out steps as "routineId:stepIndex"; only for today and never stored. */
    val crossed: Set<String> = emptySet(),
)

class RoutinesViewModel(private val repo: EthosRepository) : ViewModel() {

    private data class Crossed(val date: LocalDate, val keys: Set<String>)

    private val crossed = MutableStateFlow(Crossed(LocalDate.now(), emptySet()))

    val uiState: StateFlow<RoutinesUiState> = combine(
        repo.observeRoutines(),
        crossed,
        todayTicker(),
    ) { routines, c, today ->
        RoutinesUiState(routines, if (c.date == today) c.keys else emptySet())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutinesUiState())

    fun toggle(routineId: Long, stepIndex: Int) {
        val key = "$routineId:$stepIndex"
        val today = LocalDate.now()
        crossed.update { c ->
            val keys = if (c.date == today) c.keys else emptySet()
            Crossed(today, if (key in keys) keys - key else keys + key)
        }
    }

    /** Un-crosses all steps of one routine. */
    fun reset(routineId: Long) {
        crossed.update { c -> c.copy(keys = c.keys.filterNot { it.startsWith("$routineId:") }.toSet()) }
    }

    fun move(routineId: Long, delta: Int) {
        val list = uiState.value.routines
        val index = list.indexOfFirst { it.id == routineId }
        val other = list.getOrNull(index + delta) ?: return
        viewModelScope.launch { repo.swapRoutineOrder(list[index], other) }
    }

    fun delete(routineId: Long) {
        reset(routineId)
        viewModelScope.launch { repo.deleteRoutine(routineId) }
    }
}
