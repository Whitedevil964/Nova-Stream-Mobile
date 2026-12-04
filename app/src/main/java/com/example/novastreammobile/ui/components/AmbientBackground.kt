package com.example.novastreammobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.novastreammobile.theme.NovaTheme

/**
 * Clean Stitch tonal canvas with a subtle stationary radial primary tint at the top.
 */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = NovaTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = if (colors.isLight) 0.06f else 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.06f),
                    radius = size.width * 0.75f
                ),
                radius = size.width * 0.75f,
                center = Offset(size.width * 0.85f, size.height * 0.06f)
            )
        }
        content()
    }
}
