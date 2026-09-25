package com.example.novastreammobile.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer

fun Modifier.glassmorphismBlur(radius: Float = 20f): Modifier = composed {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.graphicsLayer {
            renderEffect = RenderEffect.createBlurEffect(
                radius,
                radius,
                Shader.TileMode.DECAL
            ).asComposeRenderEffect()
            clip = true
        }
    } else {
        // Fallback for older Android versions
        this.drawWithContent {
            drawContent()
            drawRect(color = com.example.novastreammobile.theme.CinemaBaseBlack.copy(alpha = 0.85f))
        }
    }
}

