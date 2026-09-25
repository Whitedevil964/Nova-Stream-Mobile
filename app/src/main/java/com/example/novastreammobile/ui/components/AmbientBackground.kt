package com.example.novastreammobile.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaDeepBlack
import com.example.novastreammobile.theme.CinemaElevated

@Composable
fun AmbientBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(CinemaElevated, CinemaDeepBlack)
                )
            )
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "ambient_blobs")
        
        val offsetX1 by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 300f,
            animationSpec = infiniteRepeatable(
                animation = tween(15000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "blob1_x"
        )
        
        val offsetY1 by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 200f,
            animationSpec = infiniteRepeatable(
                animation = tween(12000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "blob1_y"
        )

        val offsetX2 by infiniteTransition.animateFloat(
            initialValue = 300f,
            targetValue = -100f,
            animationSpec = infiniteRepeatable(
                animation = tween(18000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "blob2_x"
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Blob 1 (Top left moving right)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CinemaAccent.copy(alpha = 0.15f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.2f + offsetX1, size.height * 0.2f + offsetY1),
                    radius = size.width * 0.6f
                ),
                radius = size.width * 0.6f,
                center = Offset(size.width * 0.2f + offsetX1, size.height * 0.2f + offsetY1)
            )

            // Blob 2 (Bottom right moving left)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CinemaAccent.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.8f + offsetX2, size.height * 0.8f),
                    radius = size.width * 0.8f
                ),
                radius = size.width * 0.8f,
                center = Offset(size.width * 0.8f + offsetX2, size.height * 0.8f)
            )
        }
        
        // Content goes on top
        content()
    }
}

