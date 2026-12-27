package com.atessmer.ticktill.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import com.atessmer.ticktill.R
import com.atessmer.ticktill.ui.theme.AppTypography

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
            surface = colorResource(R.color.countdown_surface),
            onSurface = Color(0xFF264653)
        ),
        content = content,
        typography = AppTypography,
    )
}
