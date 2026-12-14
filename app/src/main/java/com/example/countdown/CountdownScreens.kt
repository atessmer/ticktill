package com.example.countdown.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.countdown.data.CountdownEntity
import com.example.countdown.data.SkipDateRange
import com.example.countdown.domain.CountdownCalculator
import java.time.*
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountdownListScreen(
    viewModel: CountdownViewModel,
    onEdit: (CountdownEntity?) -> Unit
) {
    val countdowns by viewModel.countdowns.collectAsState()
    val now by viewModel.currentTime.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Countdowns") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { onEdit(null) }) {
                Icon(Icons.Default.Add, contentDescription = "New Countdown")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(countdowns, key = { it.id }) { item ->
                val status = remember(item, now) { CountdownCalculator.calculate(item, now) }
                CountdownCard(
                    entity = item,
                    status = status,
                    onEdit = { onEdit(item) },
                    onDuplicate = { viewModel.duplicateCountdown(item) },
                    onDelete = { viewModel.deleteCountdown(item) }
                )
            }
        }
    }
}

@Composable
fun CountdownCard(
    entity: CountdownEntity,
    status: com.example.countdown.domain.CountdownStatus,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entity.name,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            onClick = { menuExpanded = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate") },
                            onClick = { menuExpanded = false; onDuplicate() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }

            // Wall Clock Time
            Text(
                text = "Wall Clock: ${status.wallClockRemaining.formatFull()}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )

            // Active Time (Excluding Skipped Days)
            Text(
                text = "Active (Excl. Skipped): ${status.workingRemaining.formatFull()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            // Progress Bar
            LinearProgressIndicator(
                progress = { status.workingProgress },
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )
            Text(
                text = "${(status.workingProgress * 100).toInt()}% complete",
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CountdownEditorScreen(
    existing: CountdownEntity?,
    onSave: (CountdownEntity) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var startDateTime by remember { mutableStateOf(existing?.startDateTime ?: LocalDateTime.now()) }
    var endDateTime by remember {
        mutableStateOf(existing?.endDateTime ?: LocalDateTime.now().plusDays(14))
    }
    var skippedDays by remember { mutableStateOf(existing?.skippedDaysOfWeek ?: emptySet()) }
    var skipRanges by remember { mutableStateOf(existing?.skippedDateRanges ?: emptyList()) }

    val isDateValid = endDateTime.isAfter(startDateTime)
    val areRangesValid = skipRanges.all { !it.endDate.isBefore(it.startDate) }
    val canSave = name.isNotBlank() && isDateValid && areRangesValid

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "New Countdown" else "Edit Countdown") },
                navigationIcon = {
                    IconButton(onClick = onCancel) { Icon(Icons.Default.Close, "Cancel") }
                },
                actions = {
                    TextButton(
                        enabled = canSave,
                        onClick = {
                            onSave(
                                CountdownEntity(
                                    id = existing?.id ?: 0,
                                    name = name.trim(),
                                    startDateTime = startDateTime,
                                    endDateTime = endDateTime,
                                    skippedDaysOfWeek = skippedDays,
                                    skippedDateRanges = skipRanges
                                )
                            )
                        }
                    ) { Text("Save") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Countdown Name") },
                modifier = Modifier.fillMaxWidth()
            )

            // Start & End Date/Time Pickers (Simplified buttons opening Material DatePicker/TimePicker)
            DateTimePickerRow(
                label = "Start",
                dateTime = startDateTime,
                onDateTimeChanged = { startDateTime = it }
            )
            DateTimePickerRow(
                label = "End",
                dateTime = endDateTime,
                onDateTimeChanged = { endDateTime = it }
            )

            if (!isDateValid) {
                Text(
                    "End date/time must be after start date/time.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            HorizontalDivider()

            // Days of Week Checkboxes
            Text("Skip Days of the Week", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayOfWeek.entries.forEach { day ->
                    val checked = day in skippedDays
                    FilterChip(
                        selected = checked,
                        onClick = {
                            skippedDays = if (checked) skippedDays - day else skippedDays + day
                        },
                        label = { Text(day.name.take(3)) }
                    )
                }
            }

            HorizontalDivider()

            // Variable Date Ranges to Skip
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Skip Date Ranges",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(onClick = {
                    val today = LocalDate.now().toString()
                    skipRanges = skipRanges + SkipDateRange(name = "Holiday", startDateIso = today, endDateIso = today)
                }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Range")
                }
            }

            skipRanges.forEachIndexed { index, range ->
                SkipRangeEditorItem(
                    range = range,
                    onUpdate = { updated ->
                        skipRanges = skipRanges.toMutableList().apply { set(index, updated) }
                    },
                    onRemove = {
                        skipRanges = skipRanges.toMutableList().apply { removeAt(index) }
                    }
                )
            }
        }
    }
}

@Composable
private fun SkipRangeEditorItem(
    range: SkipDateRange,
    onUpdate: (SkipDateRange) -> Unit,
    onRemove: () -> Unit
) {
    val isRangeValid = !range.endDate.isBefore(range.startDate)
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = range.name,
                    onValueChange = { onUpdate(range.copy(name = it)) },
                    label = { Text("Range Name") },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove range")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DatePickerButton(
                    label = "Start: ${range.startDateIso}",
                    initialDate = range.startDate,
                    onDateSelected = { onUpdate(range.copy(startDateIso = it.toString())) },
                    modifier = Modifier.weight(1f)
                )
                DatePickerButton(
                    label = "End: ${range.endDateIso}",
                    initialDate = range.endDate,
                    onDateSelected = { onUpdate(range.copy(endDateIso = it.toString())) },
                    modifier = Modifier.weight(1f)
                )
            }
            if (!isRangeValid) {
                Text(
                    "Range end date must be on or after start date.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimePickerRow(
    label: String,
    dateTime: LocalDateTime,
    onDateTimeChanged: (LocalDateTime) -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val formatter = remember { DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm") }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$label: ${dateTime.format(formatter)}", modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { showDatePicker = true }) { Text("Date") }
        OutlinedButton(onClick = { showTimePicker = true }) { Text("Time") }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = dateTime.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val newDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onDateTimeChanged(LocalDateTime.of(newDate, dateTime.toLocalTime()))
                    }
                    showDatePicker = false
                }) { Text("OK") }
            }
        ) { DatePicker(state = state) }
    }

    if (showTimePicker) {
        val state = rememberTimePickerState(initialHour = dateTime.hour, initialMinute = dateTime.minute)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onDateTimeChanged(LocalDateTime.of(dateTime.toLocalDate(), LocalTime.of(state.hour, state.minute)))
                    showTimePicker = false
                }) { Text("OK") }
            },
            text = { TimePicker(state = state) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerButton(
    label: String,
    initialDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = modifier) { Text(label) }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onDateSelected(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    open = false
                }) { Text("OK") }
            }
        ) { DatePicker(state = state) }
    }
}
