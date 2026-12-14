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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.example.countdown.data.AppDatabase
import com.example.countdown.ui.CountdownTheme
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

        val existingConfig = WidgetPrefs.getConfig(this, appWidgetId)
        val isInitialConfiguration = intent?.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE

        val palette = listOf(
            Color(0xFF264653), // Teal
            Color(0xFFE9C46A), // Gold
            Color(0xFFF4A261), // Orange
            Color(0xFFDC3545), // Red
            Color(0xFFDAD7CD)  // Sage
        )

        setContent {
            val dao = remember { AppDatabase.getInstance(this).countdownDao() }
            val countdowns by dao.getAllCountdowns().collectAsState(initial = emptyList())

            var selectedId by remember { mutableStateOf(existingConfig?.countdownId) }
            var excludeSkipped by remember { mutableStateOf(existingConfig?.excludeSkippedDays ?: true) }
            var selectedColor by remember {
                mutableStateOf(palette.firstOrNull { it.toArgb() == existingConfig?.colorArgb } ?: palette.first())
            }

            LaunchedEffect(countdowns) {
                if (countdowns.isNotEmpty() && countdowns.none { it.id == selectedId }) {
                    selectedId = countdowns.firstOrNull()?.id
                }
            }

            CountdownTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(20.dp),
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            enabled = selectedId != null && countdowns.any { it.id == selectedId },
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val id = selectedId ?: return@Button
                                WidgetPrefs.saveConfig(
                                    this@WidgetConfigActivity,
                                    appWidgetId,
                                    WidgetConfig(id, excludeSkipped, selectedColor.toArgb())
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
                }
            }
        }
    }
}
