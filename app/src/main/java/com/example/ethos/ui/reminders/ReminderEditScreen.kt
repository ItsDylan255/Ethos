package com.example.ethos.ui.reminders

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ethos.R
import com.example.ethos.data.Habit
import com.example.ethos.data.ReminderMode
import com.example.ethos.reminders.ReminderVibration
import com.example.ethos.ui.AppViewModelProvider
import com.example.ethos.ui.TIME_FMT
import com.example.ethos.ui.components.CardTitle
import com.example.ethos.ui.components.EthosCard
import com.example.ethos.ui.components.EthosTopBar
import com.example.ethos.ui.components.HairlineDivider
import com.example.ethos.ui.components.IntStepper
import com.example.ethos.ui.components.TimePickerDialog
import com.example.ethos.ui.components.WeekdayPicker
import com.example.ethos.ui.displayTitle
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderEditScreen(
    onBack: () -> Unit,
    vm: ReminderEditViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val form = vm.form
    val habits by vm.habits.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Save regardless of the answer; without permission the reminder just stays silent.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.save(onBack)
    }
    fun onSave() {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.save(onBack)
    }

    // null = closed, -1 = add new time, >= 0 = edit time at index
    var timeDialog by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            EthosTopBar(
                title = stringResource(if (vm.isEditing) R.string.reminder_edit_title else R.string.reminder_new_title),
                onBack = onBack,
                actions = { TextButton(enabled = form.canSave, onClick = ::onSave) { Text(stringResource(R.string.save)) } },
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
            // What
            EthosCard(spacing = 8.dp) {
                OutlinedTextField(
                    value = form.title,
                    onValueChange = { v -> vm.update { it.copy(title = v) } },
                    label = { Text(stringResource(if (form.habitId == null) R.string.field_title else R.string.field_title_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                HabitPicker(
                    habits = habits,
                    selectedId = form.habitId,
                    onSelect = { id -> vm.update { it.copy(habitId = id) } },
                )
            }

            // When
            EthosCard(spacing = 14.dp) {
                CardTitle(stringResource(R.string.reminder_when))
                ModeTiles(form.mode) { mode -> vm.update { it.copy(mode = mode) } }

                when (form.mode) {
                    ReminderMode.FIXED_TIMES ->
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            form.fixedTimes.forEachIndexed { index, time ->
                                TimeChip(
                                    time = time,
                                    onClick = { timeDialog = index },
                                    onRemove = { vm.update { it.copy(fixedTimes = it.fixedTimes.filterIndexed { i, _ -> i != index }) } },
                                )
                            }
                            AddTimeChip(onClick = { timeDialog = -1 })
                        }

                    ReminderMode.FIXED_INTERVAL -> {
                        WindowFields(form.windowStart, form.windowEnd) { s, e -> vm.update { it.copy(windowStart = s, windowEnd = e) } }
                        Column {
                            IntStepper(
                                label = stringResource(R.string.every),
                                value = form.intervalMin,
                                onChange = { v -> vm.update { it.copy(intervalMin = v) } },
                                step = 15, min = 5, max = 720, suffix = stringResource(R.string.suffix_min),
                            )
                            DailyLimitFields(form.maxPerDay) { v -> vm.update { it.copy(maxPerDay = v) } }
                        }
                    }

                    ReminderMode.RANDOM_INTERVAL -> {
                        WindowFields(form.windowStart, form.windowEnd) { s, e -> vm.update { it.copy(windowStart = s, windowEnd = e) } }
                        Column {
                            IntStepper(
                                label = stringResource(R.string.earliest_after),
                                value = form.intervalMin,
                                onChange = { v -> vm.update { it.copy(intervalMin = v, intervalMax = it.intervalMax.coerceAtLeast(v)) } },
                                step = 15, min = 5, max = 720, suffix = stringResource(R.string.suffix_min),
                            )
                            IntStepper(
                                label = stringResource(R.string.latest_after),
                                value = form.intervalMax,
                                onChange = { v -> vm.update { it.copy(intervalMax = v.coerceAtLeast(it.intervalMin)) } },
                                step = 15, min = 5, max = 1440, suffix = stringResource(R.string.suffix_min),
                            )
                            DailyLimitFields(form.maxPerDay) { v -> vm.update { it.copy(maxPerDay = v) } }
                        }
                    }

                    ReminderMode.PERSISTENT -> {
                        WindowFields(form.windowStart, form.windowEnd) { s, e -> vm.update { it.copy(windowStart = s, windowEnd = e) } }
                        Text(
                            stringResource(R.string.persistent_help),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HairlineDivider()
                WeekdayPicker(form.weekdays, onChange = { v -> vm.update { it.copy(weekdays = v) } })
            }

            // How it gets your attention
            EthosCard(spacing = 10.dp) {
                CardTitle(stringResource(R.string.reminder_alert))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(R.string.vibrate), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.vibrate_help),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = form.vibrate,
                        onCheckedChange = { on ->
                            vm.update { it.copy(vibrate = on) }
                            if (on) ReminderVibration.play(context) // lets the user feel what they chose
                        },
                    )
                }
                if (form.mode != ReminderMode.PERSISTENT) {
                    IntStepper(
                        label = stringResource(R.string.snooze_after),
                        value = form.snoozeMinutes,
                        onChange = { v -> vm.update { it.copy(snoozeMinutes = v) } },
                        step = 5, min = 5, max = 120, suffix = stringResource(R.string.suffix_min),
                    )
                }
            }
        }
    }

    timeDialog?.let { index ->
        TimePickerDialog(
            initial = form.fixedTimes.getOrNull(index) ?: LocalTime.of(9, 0),
            onConfirm = { picked ->
                vm.update {
                    val list = if (index < 0) it.fixedTimes + picked
                    else it.fixedTimes.mapIndexed { i, t -> if (i == index) picked else t }
                    it.copy(fixedTimes = list.distinct().sorted())
                }
                timeDialog = null
            },
            onDismiss = { timeDialog = null },
        )
    }
}

/** One line with the linked habit; tapping it opens the list. */
@Composable
private fun HabitPicker(habits: List<Habit>, selectedId: Long?, onSelect: (Long?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { open = true }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.link), style = MaterialTheme.typography.bodyLarge)
        Text(
            habits.firstOrNull { it.id == selectedId }?.displayTitle() ?: stringResource(R.string.link_free),
            modifier = Modifier.weight(1f).padding(start = 16.dp),
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selectedId == null) cs.onSurfaceVariant else cs.primary,
        )
        // The menu opens at the arrow, below the current choice.
        Box {
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = cs.onSurfaceVariant)
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                DropdownMenuItem(text = { Text(stringResource(R.string.link_free)) }, onClick = { open = false; onSelect(null) })
                habits.forEach { h ->
                    DropdownMenuItem(text = { Text(h.displayTitle()) }, onClick = { open = false; onSelect(h.id) })
                }
            }
        }
    }
}

/** The four modes as a 2 x 2 grid, each with a short explanation. */
@Composable
private fun ModeTiles(selected: ReminderMode, onSelect: (ReminderMode) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val tiles = listOf(
        Triple(ReminderMode.FIXED_TIMES, R.string.mode_fixed, R.string.mode_fixed_sub),
        Triple(ReminderMode.PERSISTENT, R.string.mode_persistent, R.string.mode_persistent_sub),
        Triple(ReminderMode.FIXED_INTERVAL, R.string.mode_interval, R.string.mode_interval_sub),
        Triple(ReminderMode.RANDOM_INTERVAL, R.string.mode_random, R.string.mode_random_sub),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (mode, title, sub) ->
                    val on = mode == selected
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(shape)
                            .background(if (on) cs.primaryContainer else cs.surfaceContainerLow)
                            .border(if (on) 2.dp else 1.dp, if (on) cs.primary else cs.outlineVariant, shape)
                            .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(mode) })
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            stringResource(title),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (on) cs.onPrimaryContainer else cs.onSurface,
                        )
                        Text(
                            stringResource(sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (on) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeChip(time: LocalTime, onClick: () -> Unit, onRemove: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(cs.surfaceVariant).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(time.format(TIME_FMT), Modifier.padding(start = 14.dp), style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = onRemove, modifier = Modifier.size(width = 40.dp, height = 48.dp)) {
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(R.string.remove),
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun AddTimeChip(onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(stringResource(R.string.add_time), style = MaterialTheme.typography.labelLarge, color = cs.primary) }
}

/** Start and end of the time window as two large tiles next to each other. */
@Composable
private fun WindowFields(start: LocalTime, end: LocalTime, onChange: (LocalTime, LocalTime) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeTile(stringResource(R.string.from), start, Modifier.weight(1f)) { onChange(it, end) }
        TimeTile(stringResource(R.string.until), end, Modifier.weight(1f)) { onChange(start, it) }
    }
}

@Composable
private fun TimeTile(label: String, time: LocalTime, modifier: Modifier, onChange: (LocalTime) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(cs.surfaceVariant)
            .clickable { open = true }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Text(time.format(TIME_FMT), style = MaterialTheme.typography.headlineSmall)
    }
    if (open) {
        TimePickerDialog(initial = time, onConfirm = { onChange(it); open = false }, onDismiss = { open = false })
    }
}

/** Optional cap on how often an interval reminder may appear per day. */
@Composable
private fun DailyLimitFields(maxPerDay: Int?, onChange: (Int?) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.limit_per_day), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(checked = maxPerDay != null, onCheckedChange = { onChange(if (it) 3 else null) })
        }
        if (maxPerDay != null) {
            IntStepper(
                label = stringResource(R.string.at_most),
                value = maxPerDay,
                onChange = { onChange(it) },
                min = 1,
                max = 48,
                suffix = "×",
            )
        }
    }
}
