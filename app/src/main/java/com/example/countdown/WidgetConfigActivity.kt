package com.example.countdown.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.example.countdown.data.AppDatabase
import kotlinx.coroutines.launch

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

        val palette = listOf(
            Color(0xFFD0BCFF), // Purple
            Color(0xFF4FD8EB), // Cyan
            Color(0xFF7ADC77), // Green
            Color(0xFFFFB77C), // Orange
            Color(0xFFFFB4AB)  // Coral
        )

        setContent {
            val dao = remember { AppDatabase.getInstance(this).countdownDao() }
            val countdowns by dao.getAllCountdowns().collectAsState(initial = emptyList())

            var selectedId by remember { mutableStateOf<Long?>(null) }
            var excludeSkipped by remember { mutableStateOf(true) }
            var selectedColor by remember { mutableStateOf(palette.first()) }

            LaunchedEffect(countdowns) {
                if (selectedId == null && countdowns.isNotEmpty()) {
                    selectedId = countdowns.first().id
                }
            }

            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Configure Countdown Widget", style = MaterialTheme.typography.headlineSmall)

                        // 1. Select Countdown
                        Text("Select Countdown", style = MaterialTheme.typography.titleMedium)
                        countdowns.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable { selectedId = item.id }
                            ) {
                                RadioButton(selected = selectedId == item.id, onClick = { selectedId = item.id })
                                Text(item.name)
                            }
                        }

                        // 2. Wall Clock vs Active Time
                        Text("Time Mode", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = !excludeSkipped, onClick = { excludeSkipped = false })
                            Text("Total Wall Clock", modifier = Modifier.clickable { excludeSkipped = false })
                            Spacer(Modifier.width(16.dp))
                            RadioButton(selected = excludeSkipped, onClick = { excludeSkipped = true })
                            Text("Exclude Skipped Days", modifier = Modifier.clickable { excludeSkipped = true })
                        }

                        // 3. Color Picker
                        Text("Accent Color", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            palette.forEach { color ->
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (selectedColor == color) 3.dp else 0.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColor = color }
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        Button(
                            enabled = selectedId != null,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val id = selectedId ?: return@Button
                                WidgetPrefs.saveConfig(
                                    this@WidgetConfigActivity,
                                    appWidgetId,
                                    WidgetConfig(id, excludeSkipped, selectedColor.toArgb())
                                )
                                lifecycleScope.launch {
                                    val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity)
                                        .getGlanceIdBy(appWidgetId)
                                    CountdownWidget().update(this@WidgetConfigActivity, glanceId)

                                    val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                    setResult(Activity.RESULT_OK, resultValue)
                                    finish()
                                }
                            }
                        ) {
                            Text("Add Widget")
                        }
                    }
                }
            }
        }
    }
}
