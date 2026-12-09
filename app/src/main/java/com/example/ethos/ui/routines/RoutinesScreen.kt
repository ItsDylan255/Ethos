package com.example.ethos.ui.routines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ethos.R
import com.example.ethos.data.Routine
import com.example.ethos.ui.AppViewModelProvider
import com.example.ethos.ui.components.EmptyState
import com.example.ethos.ui.components.EthosCard
import com.example.ethos.ui.components.EthosTopBar

@Composable
fun RoutinesScreen(
    onAddRoutine: () -> Unit,
    onEditRoutine: (Long) -> Unit,
    vm: RoutinesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var deleteTarget by remember { mutableStateOf<Routine?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            EthosTopBar(
                title = stringResource(R.string.tab_routines),
                actions = {
                    IconButton(onClick = onAddRoutine) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_routine))
                    }
                },
            )
        },
    ) { padding ->
        if (state.routines.isEmpty()) {
            EmptyState(stringResource(R.string.routines_empty), Modifier.padding(padding))
        } else {
            LazyColumn(
                Modifier.padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.routines, key = { it.id }) { routine ->
                    RoutineCard(
                        routine = routine,
                        isCrossed = { index -> "${routine.id}:$index" in state.crossed },
                        anyCrossed = state.crossed.any { it.startsWith("${routine.id}:") },
                        onToggle = { index -> vm.toggle(routine.id, index) },
                        onEdit = { onEditRoutine(routine.id) },
                        onReset = { vm.reset(routine.id) },
                        onMove = { delta -> vm.move(routine.id, delta) },
                        onDelete = { deleteTarget = routine },
                    )
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete_routine_title, target.title)) },
            confirmButton = {
                TextButton(onClick = { vm.delete(target.id); deleteTarget = null }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun RoutineCard(
    routine: Routine,
    isCrossed: (Int) -> Boolean,
    anyCrossed: Boolean,
    onToggle: (Int) -> Unit,
    onEdit: () -> Unit,
    onReset: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    EthosCard(contentPadding = PaddingValues(start = 16.dp, top = 4.dp, bottom = 12.dp, end = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(routine.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.more)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.edit)) }, onClick = { menu = false; onEdit() })
                    if (anyCrossed) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.routine_reset)) }, onClick = { menu = false; onReset() })
                    }
                    DropdownMenuItem(text = { Text(stringResource(R.string.move_up)) }, onClick = { menu = false; onMove(-1) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.move_down)) }, onClick = { menu = false; onMove(1) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = { menu = false; onDelete() })
                }
            }
        }
        val steps = routine.stepList
        if (steps.isEmpty()) {
            Text(
                stringResource(R.string.routine_no_steps),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.clickable(onClick = onEdit).padding(vertical = 6.dp),
            )
        } else {
            steps.forEachIndexed { index, step ->
                val crossed = isCrossed(index)
                Text(
                    step,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (crossed) cs.onSurfaceVariant.copy(alpha = 0.6f) else cs.onSurface,
                    textDecoration = if (crossed) TextDecoration.LineThrough else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(index) }
                        .padding(end = 12.dp, top = 7.dp, bottom = 7.dp),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}
