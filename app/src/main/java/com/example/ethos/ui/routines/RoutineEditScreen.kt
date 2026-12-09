package com.example.ethos.ui.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ethos.R
import com.example.ethos.ui.AppViewModelProvider
import com.example.ethos.ui.components.EthosCard
import com.example.ethos.ui.components.EthosTopBar

@Composable
fun RoutineEditScreen(
    onBack: () -> Unit,
    vm: RoutineEditViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val form = vm.form
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            EthosTopBar(
                title = stringResource(if (vm.isEditing) R.string.routine_edit_title else R.string.routine_new_title),
                onBack = onBack,
                actions = {
                    TextButton(enabled = form.canSave, onClick = { vm.save(onBack) }) { Text(stringResource(R.string.save)) }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EthosCard(spacing = 14.dp) {
                OutlinedTextField(
                    value = form.title,
                    onValueChange = { v -> vm.update { it.copy(title = v) } },
                    label = { Text(stringResource(R.string.field_title)) },
                    placeholder = { Text(stringResource(R.string.routine_title_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.steps,
                    onValueChange = { v -> vm.update { it.copy(steps = v) } },
                    label = { Text(stringResource(R.string.routine_steps)) },
                    placeholder = { Text(stringResource(R.string.routine_steps_hint)) },
                    supportingText = { Text(stringResource(R.string.routine_steps_help)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                )
            }
            if (vm.isEditing) {
                TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_routine_title, form.title)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.delete(onBack) }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
