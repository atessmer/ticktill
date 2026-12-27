package com.atessmer.ticktill

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atessmer.ticktill.data.CountdownEntity
import com.atessmer.ticktill.ui.CountdownEditorScreen
import com.atessmer.ticktill.ui.CountdownListScreen
import com.atessmer.ticktill.ui.CountdownTheme
import com.atessmer.ticktill.ui.CountdownViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CountdownTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    CountdownApp()
                }
            }
        }
    }
}

@Composable
fun CountdownApp(viewModel: CountdownViewModel = viewModel()) {
    // Tracks whether the editor is open, and which entity (if any) is being edited.
    // Using a wrapper class distinguishes "closed" from "open for a brand-new countdown".
    var editorState by remember { mutableStateOf<EditorRoute?>(null) }

    // Intercept system back gesture while editing so it returns to the list instead of closing the app
    BackHandler(enabled = editorState != null) {
        editorState = null
    }

    when (val currentRoute = editorState) {
        null -> {
            CountdownListScreen(
                viewModel = viewModel,
                onEdit = { entityOrNull ->
                    editorState = EditorRoute(entityOrNull)
                }
            )
        }
        else -> {
            CountdownEditorScreen(
                existing = currentRoute.countdown,
                onSave = { savedEntity ->
                    viewModel.saveCountdown(savedEntity)
                    editorState = null
                },
                onCancel = {
                    editorState = null
                }
            )
        }
    }
}

private data class EditorRoute(val countdown: CountdownEntity?)
