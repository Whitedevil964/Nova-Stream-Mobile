package com.example.novastreammobile.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.example.novastreammobile.data.local.UserPreferences

fun Modifier.glassmorphismBlur(radius: Float = 20f): Modifier = composed {
    val context = LocalContext.current
    val lowRamMode = UserPreferences.getLowRamMode(context)
    if (!lowRamMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
        val surfaceFallback = com.example.novastreammobile.theme.NovaThemeTokens
            .forPreset(com.example.novastreammobile.theme.NovaThemeState.preset, com.example.novastreammobile.theme.NovaThemeState.oledBlack)
            .surface
        this.drawWithContent {
            drawContent()
            drawRect(color = surfaceFallback.copy(alpha = 0.88f))
        }
    }
}

