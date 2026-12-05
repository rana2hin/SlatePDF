package com.slatepdf.reader.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val SlateLightColors = lightColorScheme(
    primary = Color(0xFF2855B8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF001945),
    secondary = Color(0xFF535E78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8E2FF),
    onSecondaryContainer = Color(0xFF101B32),
    tertiary = Color(0xFF6F5675),
    surface = Color(0xFFF8F9FC),
    surfaceVariant = Color(0xFFE3E7F0),
    background = Color(0xFFF3F5FA)
)

private val SlateDarkColors = darkColorScheme(
    primary = Color(0xFFB3C7FF),
    onPrimary = Color(0xFF002B73),
    primaryContainer = Color(0xFF0C3E9B),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFFBBC6E4),
    onSecondary = Color(0xFF253048),
    secondaryContainer = Color(0xFF3C4760),
    onSecondaryContainer = Color(0xFFD8E2FF),
    tertiary = Color(0xFFDDBCE1),
    surface = Color(0xFF111318),
    surfaceVariant = Color(0xFF232732),
    background = Color(0xFF0C0E12)
)

@Composable
fun SlatePdfTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> SlateDarkColors
        else -> SlateLightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
