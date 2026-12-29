package com.atessmer.ticktill.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.AlphaSlider
import com.github.skydoves.colorpicker.compose.BrightnessSlider
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import com.atessmer.ticktill.data.AppDatabase
import com.atessmer.ticktill.domain.CountdownCalculator
import com.atessmer.ticktill.R
import com.atessmer.ticktill.ui.CountdownTheme
import com.atessmer.ticktill.ui.CountdownCard
import com.atessmer.ticktill.ui.CountdownEditorScreen
import java.time.LocalDateTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val existingConfig = WidgetPrefs.getConfig(this, appWidgetId)
        val isInitialConfiguration = intent?.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE

        setContent {
            val dao = remember { AppDatabase.getInstance(this).countdownDao() }
            val countdowns by dao.getAllCountdowns().collectAsState(initial = emptyList())

            var selectedId by remember { mutableStateOf(existingConfig?.countdownId) }
            var editingCountdown by remember { mutableStateOf<com.atessmer.ticktill.data.CountdownEntity?>(null) }
            var excludeSkipped by remember { mutableStateOf(existingConfig?.excludeSkippedDays ?: true) }
            var timeRounding by remember {
                mutableStateOf(existingConfig?.timeRounding ?: WidgetTimeRounding.AT_MIDNIGHT)
            }
            var selectedAccentColor by remember {
                mutableStateOf(existingConfig?.colorArgb?.let(::Color) ?: Color(0xFF264653))
            }
            var selectedBackgroundColor by remember {
                mutableStateOf(
                    existingConfig?.backgroundColorArgb?.let(::Color)
                        ?: Color(getColor(R.color.countdown_surface)).copy(alpha = 0.5f)
                )
            }
            var selectedTextColor by remember {
                mutableStateOf(existingConfig?.textColorArgb?.let(::Color) ?: Color(0xFF264653))
            }

            LaunchedEffect(countdowns) {
                if (countdowns.isNotEmpty() && countdowns.none { it.id == selectedId }) {
                    selectedId = countdowns.firstOrNull()?.id
                }
            }

            CountdownTheme {
                if (editingCountdown != null) {
                    CountdownEditorScreen(
                        existing = editingCountdown,
                        onSave = { updated ->
                            lifecycleScope.launch {
                                dao.upsertCountdown(updated)
                                editingCountdown = null
                                CountdownWidget.update(this@WidgetConfigActivity, appWidgetId)
                            }
                        },
                        onCancel = { editingCountdown = null }
                    )
                } else Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(onClick = {
                                setResult(Activity.RESULT_CANCELED)
                                startActivity(
                                    Intent(Intent.ACTION_MAIN)
                                        .addCategory(Intent.CATEGORY_HOME)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                                finish()
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel")
                            }
                            Text(
                                "Configure Widget",
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )

                            Button(
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                enabled = selectedId != null && countdowns.any { it.id == selectedId },
                                onClick = {
                                    val id = selectedId ?: return@Button
                                    WidgetPrefs.saveConfig(
                                        this@WidgetConfigActivity,
                                        appWidgetId,
                                        WidgetConfig(
                                            countdownId = id,
                                            excludeSkippedDays = excludeSkipped,
                                            timeRounding = timeRounding,
                                            colorArgb = selectedAccentColor.toArgb(),
                                            backgroundColorArgb = selectedBackgroundColor.toArgb(),
                                            textColorArgb = selectedTextColor.toArgb()
                                        )
                                    )
                                    lifecycleScope.launch {
                                        CountdownWidget.update(this@WidgetConfigActivity, appWidgetId)

                                        if (isInitialConfiguration) {
                                            val resultValue = Intent().putExtra(
                                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                appWidgetId
                                            )
                                            setResult(Activity.RESULT_OK, resultValue)
                                            finish()
                                        } else {
                                            startActivity(
                                                Intent(Intent.ACTION_MAIN)
                                                    .addCategory(Intent.CATEGORY_HOME)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                            finish()
                                        }
                                    }
                                }
                            ) {
                                Text(if (isInitialConfiguration) "Add widget" else "Save")
                            }
                        }

                        var dropdownExpanded by remember { mutableStateOf(false) }
                        val selectedCountdown = countdowns.firstOrNull { it.id == selectedId }
                        selectedCountdown?.let { item ->
                            CountdownCard(
                                entity = item,
                                status = CountdownCalculator.calculate(item, LocalDateTime.now()),
                                onEdit = { editingCountdown = item },
                                onDuplicate = {},
                                onDelete = {},
                                showManagementActions = false
                            )
                        }

                        ExposedDropdownMenuBox(
                            expanded = dropdownExpanded,
                            onExpandedChange = { dropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedCountdown?.name.orEmpty(),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Countdown") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(dropdownExpanded) },
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { dropdownExpanded = false }
                            ) {
                                countdowns.forEach { item ->
                                    DropdownMenuItem(
                                        text = { Text(item.name) },
                                        onClick = { selectedId = item.id; dropdownExpanded = false }
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Skipped Days:",
                                style = MaterialTheme.typography.labelMedium
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                listOf("Exclude", "Include").forEachIndexed { index, title ->
                                    SegmentedButton(
                                        selected = excludeSkipped == (index == 0),
                                        onClick = { excludeSkipped = index == 0 },
                                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                                        icon = {},
                                        colors = SegmentedButtonDefaults.colors(
                                            activeContainerColor = MaterialTheme.colorScheme.primary,
                                            activeContentColor = MaterialTheme.colorScheme.secondary,
                                            activeBorderColor = MaterialTheme.colorScheme.primary,
                                            inactiveContainerColor = Color.Transparent,
                                            inactiveContentColor = MaterialTheme.colorScheme.primary,
                                            inactiveBorderColor = MaterialTheme.colorScheme.primary,
                                        ),
                                    ) {
                                        Text(title)
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Truncated Time:",
                                style = MaterialTheme.typography.labelMedium
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                listOf(
                                    Triple("Round Down", WidgetTimeRounding.ROUND_DOWN, Icons.Default.ArrowDownward),
                                    Triple("@ Midnight", WidgetTimeRounding.AT_MIDNIGHT, null),
                                    Triple("Round Up", WidgetTimeRounding.ROUND_UP, Icons.Default.ArrowUpward),
                                ).forEachIndexed { index, (title, rounding, icon) ->
                                    SegmentedButton(
                                        selected = timeRounding == rounding,
                                        onClick = { timeRounding = rounding },
                                        shape = SegmentedButtonDefaults.itemShape(index, 3),
                                        icon = {},
                                        colors = SegmentedButtonDefaults.colors(
                                            activeContainerColor = MaterialTheme.colorScheme.primary,
                                            activeContentColor = MaterialTheme.colorScheme.secondary,
                                            activeBorderColor = MaterialTheme.colorScheme.primary,
                                            inactiveContainerColor = Color.Transparent,
                                            inactiveContentColor = MaterialTheme.colorScheme.primary,
                                            inactiveBorderColor = MaterialTheme.colorScheme.primary,
                                        ),
                                    ) {
                                        if (icon == null) {
                                            Text(title)
                                        } else {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text("Round")
                                                Icon(icon, contentDescription = title)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Style:",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ColorPickerSetting(
                                    modifier = Modifier.weight(1f),
                                    title = "Accent",
                                    color = selectedAccentColor,
                                    onColorSelected = { selectedAccentColor = it }
                                )
                                ColorPickerSetting(
                                    modifier = Modifier.weight(1f),
                                    title = "Background",
                                    color = selectedBackgroundColor,
                                    onColorSelected = { selectedBackgroundColor = it }
                                )
                                ColorPickerSetting(
                                    modifier = Modifier.weight(1f),
                                    title = "Label Text",
                                    color = selectedTextColor,
                                    onColorSelected = { selectedTextColor = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorPickerSetting(
    modifier: Modifier = Modifier,
    title: String,
    color: Color,
    onColorSelected: (Color) -> Unit
) {
    var pickerOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            title,
            modifier = Modifier.height(40.dp),
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(color)
                .border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
        ) {
            IconButton(
                onClick = { pickerOpen = true },
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Choose $title color",
                    tint = Color.White
                )
            }
        }
    }

    if (pickerOpen) {
        ColorPickerDialog(
            title = "Choose $title Color",
            initialColor = color,
            onDismiss = { pickerOpen = false },
            onChoose = {
                onColorSelected(it)
                pickerOpen = false
            }
        )
    }
}

@Composable
private fun ColorPickerDialog(
    title: String,
    initialColor: Color,
    onDismiss: () -> Unit,
    onChoose: (Color) -> Unit
) {
    val pickerController = rememberColorPickerController()
    var pickerColor by remember { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(36.dp)
                        .clip(CircleShape).background(pickerColor)
                )
                HsvColorPicker(
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                    controller = pickerController,
                    initialColor = initialColor,
                    onColorChanged = { pickerColor = it.color }
                )
                ColorHexInput(pickerColor) { pickerColor = it }
                AlphaSlider(
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                    controller = pickerController
                )
                BrightnessSlider(
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                    controller = pickerController
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onChoose(pickerColor) }) { Text("Choose") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ColorHexInput(color: Color, onColorChange: (Color) -> Unit) {
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    var hexValue by remember { mutableStateOf(color.toRgbaHex()) }
    LaunchedEffect(color) { hexValue = color.toRgbaHex() }

    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = hexValue,
            onValueChange = { value ->
                hexValue = value
                parseRgbaHex(value)?.let(onColorChange)
            },
            label = { Text("RGBA hex") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = {
            coroutineScope.launch {
                clipboard.setClipEntry(
                    ClipEntry(ClipData.newPlainText("RGBA color", color.toRgbaHex()))
                )
            }
        }) {
            Text("Copy")
        }
    }
}

private fun Color.toRgbaHex(): String {
    val argb = toArgb()
    return "#%02X%02X%02X%02X".format(
        (argb shr 16) and 0xFF,
        (argb shr 8) and 0xFF,
        argb and 0xFF,
        (argb ushr 24) and 0xFF
    )
}

private fun parseRgbaHex(value: String): Color? {
    val hex = value.removePrefix("#")
    return try {
        when (hex.length) {
            6 -> Color((0xFF shl 24) or hex.toLong(16).toInt())
            8 -> {
                val rgba = hex.toLong(16)
                val red = ((rgba shr 24) and 0xFF).toInt()
                val green = ((rgba shr 16) and 0xFF).toInt()
                val blue = ((rgba shr 8) and 0xFF).toInt()
                val alpha = (rgba and 0xFF).toInt()
                Color((alpha shl 24) or (red shl 16) or (green shl 8) or blue)
            }
            else -> null
        }
    } catch (_: NumberFormatException) {
        null
    }
}
