package com.breno2840.velmora.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun VelmoraExpressiveTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dynamicEnabled = context.getSharedPreferences("velmora_ui", android.content.Context.MODE_PRIVATE)
        .getBoolean("dynamic_colors", true)
    val colors = if (dynamicEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        darkColorScheme(
            primary = Color(0xFFCDBEFF),
            onPrimary = Color(0xFF231C3A),
            primaryContainer = Color(0xFF40365E),
            onPrimaryContainer = Color(0xFFE9DDFF),
            secondary = Color(0xFFBEC4EB),
            tertiary = Color(0xFFF0B5D2),
            background = Color(0xFF121218),
            surface = Color(0xFF1B1A22),
            surfaceVariant = Color(0xFF282632),
            outline = Color(0xFF777286)
        )
    }
    MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = MotionScheme.expressive(),
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp),
            extraLarge = RoundedCornerShape(36.dp)
        ),
        content = content
    )
}
