package com.example.novastreammobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.theme.NovaTheme

@Composable
fun SubtitlePreviewBox(
    fontSizeSp: Float,
    textColorKey: String,
    bgStyleKey: String,
    edgeStyleKey: String,
    modifier: Modifier = Modifier
) {
    val textColor = when (textColorKey) {
        UserPreferences.SUBTITLE_COLOR_YELLOW -> Color(0xFFFFE600)
        UserPreferences.SUBTITLE_COLOR_CYAN -> Color(0xFF00E5FF)
        UserPreferences.SUBTITLE_COLOR_GREEN -> Color(0xFF10B981)
        else -> Color.White
    }

    val bgColor = when (bgStyleKey) {
        UserPreferences.SUBTITLE_BG_NONE -> Color.Transparent
        UserPreferences.SUBTITLE_BG_SOLID -> Color.Black
        else -> Color.Black.copy(alpha = 0.65f)
    }

    val shadow = when (edgeStyleKey) {
        UserPreferences.SUBTITLE_EDGE_SHADOW -> Shadow(
            color = Color.Black,
            offset = Offset(3f, 3f),
            blurRadius = 4f
        )
        UserPreferences.SUBTITLE_EDGE_OUTLINE -> Shadow(
            color = Color.Black,
            offset = Offset(1.5f, 1.5f),
            blurRadius = 2.5f
        )
        else -> null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(100.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF161926), Color(0xFF0B0C12))
                )
            )
            .border(1.dp, NovaTheme.colors.outlineVariant, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "If you don't take risks, you can't create a future.",
            style = TextStyle(
                color = textColor,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                shadow = shadow
            ),
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(bgColor)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
