package com.example.countdown.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.example.countdown.data.AppDatabase
import com.example.countdown.domain.CountdownCalculator
import com.example.countdown.R
import com.example.countdown.ui.CountdownTheme
import com.example.countdown.ui.CountdownCard
import com.example.countdown.ui.CountdownEditorScreen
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
            var editingCountdown by remember { mutableStateOf<com.example.countdown.data.CountdownEntity?>(null) }
            var excludeSkipped by remember { mutableStateOf(existingConfig?.excludeSkippedDays ?: true) }
            var selectedColor by remember {
                mutableStateOf(existingConfig?.colorArgb?.let(::Color) ?: Color(0xFF264653))
            }
            var colorPickerOpen by remember { mutableStateOf(false) }
            var selectedBackgroundColor by remember {
                mutableStateOf(
                    existingConfig?.backgroundColorArgb?.let(::Color)
                        ?: Color(getColor(R.color.countdown_surface)).copy(alpha = 0.5f)
                )
            }
            var backgroundColorPickerOpen by remember { mutableStateOf(false) }
            var selectedTextColor by remember {
                mutableStateOf(existingConfig?.textColorArgb?.let(::Color) ?: Color(0xFF264653))
            }
            var textColorPickerOpen by remember { mutableStateOf(false) }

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
                                            id,
                                            excludeSkipped,
                                            selectedColor.toArgb(),
                                            selectedBackgroundColor.toArgb(),
                                            selectedTextColor.toArgb()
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

                        FilterChip(
                            selected = excludeSkipped,
                            onClick = { excludeSkipped = !excludeSkipped },
                            label = { Text("Exclude Skipped Days") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.primary,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            ),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Accent",
                                    modifier = Modifier.height(40.dp),
                                    style = MaterialTheme.typography.titleSmall,
                                    textAlign = TextAlign.Center
                                )
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(selectedColor)
                                        .border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                ) {
                                    IconButton(
                                        onClick = { colorPickerOpen = true },
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Choose accent color",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Background",
                                    modifier = Modifier.height(40.dp),
                                    style = MaterialTheme.typography.titleSmall,
                                    textAlign = TextAlign.Center
                                )
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(selectedBackgroundColor)
                                        .border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                ) {
                                    IconButton(
                                        onClick = { backgroundColorPickerOpen = true },
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Choose background color",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Label Text",
                                    modifier = Modifier.height(40.dp),
                                    style = MaterialTheme.typography.titleSmall,
                                    textAlign = TextAlign.Center
                                )
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(selectedTextColor)
                                        .border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                ) {
                                    IconButton(
                                        onClick = { textColorPickerOpen = true },
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Choose label text color",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        if (colorPickerOpen) {
                            val pickerController = rememberColorPickerController()
                            var pickerColor by remember(colorPickerOpen) {
                                mutableStateOf(selectedColor)
                            }
                            AlertDialog(
                                onDismissRequest = { colorPickerOpen = false },
                                title = { Text("Choose Accent Color") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            Modifier.fillMaxWidth().height(36.dp)
                                                .clip(CircleShape).background(pickerColor)
                                        )
                                        HsvColorPicker(
                                            modifier = Modifier.fillMaxWidth().height(240.dp),
                                            controller = pickerController,
                                            initialColor = selectedColor,
                                            onColorChanged = { pickerColor = it.color }
                                        )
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
                                    TextButton(onClick = {
                                        selectedColor = pickerColor
                                        colorPickerOpen = false
                                    }) { Text("Choose") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { colorPickerOpen = false }) { Text("Cancel") }
                                }
                            )
                        }

                        if (backgroundColorPickerOpen) {
                            val pickerController = rememberColorPickerController()
                            var pickerColor by remember(backgroundColorPickerOpen) {
                                mutableStateOf(selectedBackgroundColor)
                            }
                            AlertDialog(
                                onDismissRequest = { backgroundColorPickerOpen = false },
                                title = { Text("Choose Background Color") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            Modifier.fillMaxWidth().height(36.dp)
                                                .clip(CircleShape).background(pickerColor)
                                        )
                                        HsvColorPicker(
                                            modifier = Modifier.fillMaxWidth().height(240.dp),
                                            controller = pickerController,
                                            initialColor = selectedBackgroundColor,
                                            onColorChanged = { pickerColor = it.color }
                                        )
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
                                    TextButton(onClick = {
                                        selectedBackgroundColor = pickerColor
                                        backgroundColorPickerOpen = false
                                    }) { Text("Choose") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { backgroundColorPickerOpen = false }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }

                        if (textColorPickerOpen) {
                            val pickerController = rememberColorPickerController()
                            var pickerColor by remember(textColorPickerOpen) {
                                mutableStateOf(selectedTextColor)
                            }
                            AlertDialog(
                                onDismissRequest = { textColorPickerOpen = false },
                                title = { Text("Choose Label Text Color") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            Modifier.fillMaxWidth().height(36.dp)
                                                .clip(CircleShape).background(pickerColor)
                                        )
                                        HsvColorPicker(
                                            modifier = Modifier.fillMaxWidth().height(240.dp),
                                            controller = pickerController,
                                            initialColor = selectedTextColor,
                                            onColorChanged = { pickerColor = it.color }
                                        )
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
                                    TextButton(onClick = {
                                        selectedTextColor = pickerColor
                                        textColorPickerOpen = false
                                    }) { Text("Choose") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { textColorPickerOpen = false }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }

                    }
                }
            }
        }
    }
}
