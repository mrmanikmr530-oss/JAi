package com.jarvis.assistant.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.audio.UiSoundPlayer

object HudShapes {
    val CardLarge = CutCornerShape(topStart = 16.dp, topEnd = 6.dp, bottomEnd = 16.dp, bottomStart = 6.dp)
    val CardMedium = CutCornerShape(topStart = 12.dp, topEnd = 4.dp, bottomEnd = 12.dp, bottomStart = 4.dp)
    val Button = CutCornerShape(topStart = 10.dp, topEnd = 3.dp, bottomEnd = 10.dp, bottomStart = 3.dp)
    val Small = CutCornerShape(topStart = 7.dp, topEnd = 2.dp, bottomEnd = 7.dp, bottomStart = 2.dp)
    val IconBox = CutCornerShape(6.dp)
    val Toggle = CutCornerShape(topStart = 8.dp, topEnd = 2.dp, bottomEnd = 8.dp, bottomStart = 2.dp)
    val Chip = CutCornerShape(topStart = 8.dp, topEnd = 2.dp, bottomEnd = 8.dp, bottomStart = 2.dp)
}

@Composable
fun HudCutCard(
    modifier: Modifier = Modifier,
    shape: CutCornerShape = HudShapes.CardLarge,
    background: Color = Color(0xE0061520),
    borderColor: Color = Color(0xFF1A4E61),
    borderWidth: Dp = 1.1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(borderWidth, borderColor, shape),
        content = content
    )
}

@Composable
fun HudCutButton(
    text: String,
    modifier: Modifier = Modifier,
    background: Brush = Brush.horizontalGradient(listOf(Color(0xFF0A2A3B), Color(0xFF082230))),
    borderColor: Color = Color(0xFF22D3EE),
    textColor: Color = Color(0xFFECFEFF),
    shape: CutCornerShape = HudShapes.Button,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.3.dp, borderColor, shape)
            .bounceClick {
                UiSoundPlayer.playClick()
                onClick()
            }
            .padding(horizontal = 15.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
fun HudCutToggle(
    checked: Boolean,
    accent: Color,
    onToggle: () -> Unit
) {
    val trackShape = HudShapes.Toggle
    val thumbShape = CutCornerShape(topStart = 6.dp, topEnd = 2.dp, bottomEnd = 6.dp, bottomStart = 2.dp)
    Row(
        modifier = Modifier
            .width(62.dp)
            .height(32.dp)
            .clip(trackShape)
            .background(if (checked) accent.copy(alpha = 0.22f) else Color(0xFF0B1C26))
            .border(1.2.dp, if (checked) accent else Color(0xFF264E63), trackShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    UiSoundPlayer.playClick()
                    onToggle()
                }
            )
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (checked) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("ON", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = accent)
            }
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(26.dp)
                    .clip(thumbShape)
                    .background(accent)
            )
        } else {
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(26.dp)
                    .clip(thumbShape)
                    .background(Color(0xFF476D80))
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("OFF", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7CA0B3))
            }
        }
    }
}
