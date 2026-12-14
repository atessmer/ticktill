package com.example.countdown.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.countdown.ui.theme.AppTypography

@Composable
fun CountdownTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF264653),
            onPrimary = Color.White,
            secondary = Color(0xFFDAD7CD),
            onSecondary = Color(0xFF264653),
            tertiary = Color(0xFFE9C46A),
            error = Color(0xFFB02A37),
            background = Color(0xFFFDEDE0),
            onBackground = Color(0xFF264653),
            surface = Color(0xFFFCE3D0),
            onSurface = Color(0xFF264653)
        ),
        content = content,
        typography = AppTypography,
    )
}
