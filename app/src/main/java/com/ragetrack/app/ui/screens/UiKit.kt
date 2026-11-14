package com.ragetrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ragetrack.app.ui.theme.RagetrackBlack

// Shared colors for the redesigned screens
val RtSurface   = Color(0xFF111318)
val RtBorder    = Color(0xFF262B35)
val RtTrack     = Color(0xFF1F2530)
val RtRedBright = Color(0xFFE53935)
val RtRedDeep   = Color(0xFFB71C1C)
val RtRedDark   = Color(0xFF7F1313)
val RtGold      = Color(0xFFFFC107)
val RtSilver    = Color(0xFFC0C4CC)
val RtBronze    = Color(0xFFCD7F32)
val RtGreen     = Color(0xFF4CAF50)
val RtMuted     = Color(0xFF9E9E9E)
val RtMono      = FontFamily.Monospace

// Black screen background with a soft red glow at the top
@Composable
fun RtScreen(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RagetrackBlack)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF2A0D0D), Color.Transparent))
                )
        )
        content()
    }
}

// Dark rounded card with a thin border
@Composable
fun RtCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(14.dp),
    borderColor: Color = RtBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(RtSurface)
            .border(1.dp, borderColor, shape),
        content = content
    )
}

// Screen title with a red bar on the left and an action button on the right
@Composable
fun RtHeader(title: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(RtRedBright)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                letterSpacing = 1.sp,
                color = RtRedBright
            )
        }
        val shape = RoundedCornerShape(8.dp)
        Box(
            modifier = Modifier
                .clip(shape)
                .border(1.dp, RtBorder, shape)
                .clickable(onClick = onAction)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = actionLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = RtMuted
            )
        }
    }
}

// Big gradient button
@Composable
fun RtPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    startColor: Color = RtRedDeep,
    endColor: Color = RtRedDark
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    if (enabled) listOf(startColor, endColor) else listOf(RtBorder, RtBorder)
                )
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            letterSpacing = 2.sp,
            color = if (enabled) Color.White else RtMuted
        )
    }
}

@Composable
fun rtSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = RtRedDeep,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = RtMuted,
    uncheckedTrackColor = RtBorder,
    uncheckedBorderColor = Color.Transparent
)