package com.atessmer.ticktill.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.atessmer.ticktill.R
import com.atessmer.ticktill.data.CountdownEntity
import com.atessmer.ticktill.data.SkipDateRange
import com.atessmer.ticktill.domain.CountdownCalculator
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
    val appName = stringResource(R.string.app_name)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = { TopAppBar(
            title = { Text("$appName: Countdowns") },
            colors = TopAppBarDefaults.topAppBarColors(
                titleContentColor = MaterialTheme.colorScheme.primary
            ),
        ) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onEdit(null) },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            ) {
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
                    onDuplicate = {
                        onEdit(item.copy(id = 0, name = "${item.name} (Copy)"))
                    },
                    onDelete = { viewModel.deleteCountdown(item) }
                )
            }
        }
        }
    }

@Composable
fun CountdownCard(
    entity: CountdownEntity,
    status: com.atessmer.ticktill.domain.CountdownStatus,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    showManagementActions: Boolean = true
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    val animatedProgress = remember { Animatable(0f) }

    LaunchedEffect(status.workingProgress) {
        animatedProgress.animateTo(
            targetValue = status.workingProgress,
            animationSpec = tween(durationMillis = 1000)
        )
    }

    val cardShape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, cardShape)
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.background)
    ) {
        ProgressBorder(
            progress = animatedProgress.value,
            modifier = Modifier.matchParentSize()
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entity.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    FilledIconButton(
                        onClick = { menuExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.primary,
                        )
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Options",
                        )
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = {
                                Icon(Icons.Default.Edit, contentDescription = null)
                            },
                            onClick = { menuExpanded = false; onEdit() }
                        )
                        if (showManagementActions) {
                            DropdownMenuItem(
                                text = { Text("Duplicate") },
                                leadingIcon = {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                                },
                                onClick = { menuExpanded = false; onDuplicate() }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    showDeleteConfirmation = true
                                }
                            )
                        }
                    }
                }
            }

            // Wall Clock Time
            Column(
               verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
               Text(
                   text = if (status.isFinished) "Expired" else "${status.wallClockRemaining.formatFull()}",
                   style = MaterialTheme.typography.headlineSmall,
                   color = MaterialTheme.colorScheme.error,
                   modifier = Modifier.fillMaxWidth(),
                   textAlign = TextAlign.Center
               )
               if (entity.countUp) {
                   Text(
                       text = "Elapsed",
                       style = MaterialTheme.typography.labelLarge,
                       modifier = Modifier.fillMaxWidth(),
                       textAlign = TextAlign.Center
                   )
               }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (entity.countUp) "Started:" else "Target Date:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (entity.countUp) entity.formatStartDateTime() else entity.formatEndDate(),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Working Days:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${status.workingRemaining.days}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete countdown?") },
            text = { Text("Are you sure you want to delete \"${entity.name}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ProgressBorder(progress: Float, modifier: Modifier = Modifier) {
    val progressColor = MaterialTheme.colorScheme.primary

    Canvas(modifier = modifier) {
        val strokeWidth = 4.dp.toPx()
        val inset = strokeWidth / 2f
        val left = inset
        val top = inset
        val right = size.width - inset
        val bottom = size.height - inset
        val radius = 16.dp.toPx() - inset
        val center = size.width / 2f

        val outline = Path().apply {
            moveTo(center, top)
            lineTo(right - radius, top)
            quadraticTo(right, top, right, top + radius)
            lineTo(right, bottom - radius)
            quadraticTo(right, bottom, right - radius, bottom)
            lineTo(left + radius, bottom)
            quadraticTo(left, bottom, left, bottom - radius)
            lineTo(left, top + radius)
            quadraticTo(left, top, left + radius, top)
            lineTo(center, top)
        }

        val measure = PathMeasure()
        measure.setPath(outline, forceClosed = false)
        val endDistance = measure.length * progress.coerceIn(0f, 1f)
        if (endDistance > 0f) {
            val progressPath = Path()
            measure.getSegment(0f, endDistance, progressPath, startWithMoveTo = true)
            drawPath(progressPath, color = progressColor, style = Stroke(width = strokeWidth))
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
    val isNewCountdown = existing == null || existing.id == 0L
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var startDateTime by remember { mutableStateOf(existing?.startDateTime ?: LocalDateTime.now()) }
    var countUp by remember { mutableStateOf(existing?.countUp ?: false) }
    var endDateTime by remember {
        mutableStateOf(existing?.endDateTime ?: LocalDateTime.now().plusDays(14))
    }
    var skippedDays by remember { mutableStateOf(existing?.skippedDaysOfWeek ?: emptySet()) }
    var skipRanges by remember { mutableStateOf(existing?.skippedDateRanges ?: emptyList()) }

    val isDateValid = countUp || endDateTime.isAfter(startDateTime)
    val areRangesValid = skipRanges.all { !it.endDate.isBefore(it.startDate) }
    val canSave = name.isNotBlank() && isDateValid && areRangesValid

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(if (isNewCountdown) "New Countdown" else "Edit Countdown")
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(
                            Icons.Default.Close,
                            "Cancel",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    Button(
                        modifier = Modifier.padding(end = 16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            disabledContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                            disabledContentColor = MaterialTheme.colorScheme.secondary
                        ),
                        border = if (canSave) null else BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.secondary
                        ),
                        enabled = canSave,
                        onClick = {
                            onSave(
                                CountdownEntity(
                                    id = existing?.id ?: 0,
                                    name = name.trim(),
                                    startDateTime = startDateTime,
                                    endDateTime = endDateTime,
                                    skippedDaysOfWeek = skippedDays,
                                    skippedDateRanges = skipRanges,
                                    countUp = countUp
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

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Count Down", "Count Up").forEachIndexed { index, title ->
                    SegmentedButton(
                        selected = countUp == (index == 1),
                        onClick = { countUp = index == 1 },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                        icon = {},
                        colors = SegmentedButtonDefaults.colors(
                           activeContainerColor = MaterialTheme.colorScheme.primary,
                           activeContentColor = MaterialTheme.colorScheme.secondary,
                           activeBorderColor = MaterialTheme.colorScheme.primary,
                           inactiveContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                           inactiveContentColor = MaterialTheme.colorScheme.primary,
                           inactiveBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Text(title)
                    }
                }
            }

            // Start & End Date/Time Pickers (Simplified buttons opening Material DatePicker/TimePicker)
            DateTimePickerRow(
                label = "Start",
                dateTime = startDateTime,
                onDateTimeChanged = { startDateTime = it }
            )
            if (!countUp) {
                DateTimePickerRow(
                    label = "End",
                    dateTime = endDateTime,
                    onDateTimeChanged = { endDateTime = it }
                )
            }

            if (!countUp && !isDateValid) {
                Text(
                    "End date/time must be after start date/time.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            HorizontalDivider()

            // Days of Week Checkboxes
            Text("Skip Days of the Week", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                DayOfWeek.entries.forEach { day ->
                    val checked = day in skippedDays
                    FilterChip(
                        selected = checked,
                        onClick = {
                            skippedDays = if (checked) skippedDays - day else skippedDays + day
                        },
                        label = { Text(day.name.take(3)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = androidx.compose.ui.graphics.Color.Transparent,
                            labelColor = MaterialTheme.colorScheme.primary,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.secondary
                        ),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary
                        )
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
                FilledTonalButton(
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    onClick = {
                        val today = LocalDate.now().toString()
                        skipRanges = skipRanges + SkipDateRange(
                            name = "Holiday",
                            startDateIso = today,
                            endDateIso = today
                        )
                    }
                ) {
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
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MM/dd/yyyy") }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DatePickerButton(
                    label = range.startDate.format(dateFormatter),
                    initialDate = range.startDate,
                    onDateSelected = { onUpdate(range.copy(startDateIso = it.toString())) },
                    modifier = Modifier.weight(1f)
                )
                Text(" - ", style = MaterialTheme.typography.labelMedium)
                DatePickerButton(
                    label = range.endDate.format(dateFormatter),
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
    var showTimePicker by remember { mutableStateOf(false) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MM/dd/yyyy") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a") }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "$label:",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium
        )
        DatePickerButton(
            label = dateTime.toLocalDate().format(dateFormatter),
            initialDate = dateTime.toLocalDate(),
            onDateSelected = { date ->
                onDateTimeChanged(LocalDateTime.of(date, dateTime.toLocalTime()))
            }
        )
        OutlinedButton(
            onClick = { showTimePicker = true },
            modifier = Modifier.width(125.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
        ) { Text(dateTime.toLocalTime().format(timeFormatter)) }
    }

    if (showTimePicker) {
        val state = rememberTimePickerState(initialHour = dateTime.hour, initialMinute = dateTime.minute)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    onClick = {
                        onDateTimeChanged(
                            LocalDateTime.of(
                                dateTime.toLocalDate(),
                                LocalTime.of(state.hour, state.minute)
                            )
                        )
                        showTimePicker = false
                    }
                ) { Text("OK") }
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
    OutlinedButton(
        onClick = { open = true },
        modifier = modifier,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.primary
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
    ) { Text(label) }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    onClick = {
                        state.selectedDateMillis?.let {
                            onDateSelected(
                                Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                            )
                        }
                        open = false
                    }
                ) { Text("OK") }
            }
        ) { DatePicker(state = state) }
    }
}
