package com.jarvis.assistant.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.NeuralColors
import com.jarvis.assistant.ui.theme.bounceClick

@Composable
fun SupportScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalJarvisPalette.current
    val isDark = palette.isDark

    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(NeuralColors.BgTop, NeuralColors.BgMid, NeuralColors.BgBottom))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF3F8FF), Color(0xFFFFFFFF), Color(0xFFEEF4FF)))
    }
    val cardBg = if (isDark) Color(0xCC0A182B) else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) NeuralColors.GlassBorder else Color(0xFFD5E1EE)
    val textPrimary = if (isDark) NeuralColors.TextPrimary else Color(0xFF0F172A)
    val textSecondary = if (isDark) NeuralColors.TextSecondary else Color(0xFF475569)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(cardBg)
                    .border(1.dp, cardBorder, CircleShape)
                    .bounceClick(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(18.dp)) {
                    val m = size.height / 2f
                    drawLine(textPrimary, Offset(size.width * 0.8f, m), Offset(size.width * 0.2f, m), 2.2f, StrokeCap.Round)
                    drawLine(textPrimary, Offset(size.width * 0.46f, m - size.height * 0.28f), Offset(size.width * 0.2f, m), 2.2f, StrokeCap.Round)
                    drawLine(textPrimary, Offset(size.width * 0.46f, m + size.height * 0.28f), Offset(size.width * 0.2f, m), 2.2f, StrokeCap.Round)
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = "Support & Contact",
                    color = textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Direct developer assistance",
                    color = textSecondary,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Developer profile card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(1.2.dp, NeuralColors.CyanGlow.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(NeuralColors.PrimaryGradient),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "MH",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Maruf Hossain",
                color = textPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Developer · Flika Soft",
                color = if (isDark) NeuralColors.CyanGlow else Color(0xFF0284C7),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Need help, customization, or want to report a bug? Reach out anytime using any channel below.",
                color = textSecondary,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Email Card
        SupportActionCard(
            title = "Email",
            subtitle = "marufhossain2523@gmail.com",
            accent = NeuralColors.CyanGlow,
            cardBg = cardBg,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            iconType = "email"
        ) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:marufhossain2523@gmail.com"))
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // WhatsApp Card
        SupportActionCard(
            title = "WhatsApp",
            subtitle = "01812276755",
            accent = Color(0xFF22C55E),
            cardBg = cardBg,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            iconType = "whatsapp"
        ) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/8801812276755"))
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Telegram Card
        SupportActionCard(
            title = "Telegram",
            subtitle = "https://t.me/DevMaruf_Bd",
            accent = Color(0xFF38BDF8),
            cardBg = cardBg,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            iconType = "telegram"
        ) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/DevMaruf_Bd"))
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SupportActionCard(
    title: String,
    subtitle: String,
    accent: Color,
    cardBg: Color,
    textPrimary: Color,
    textSecondary: Color,
    iconType: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .border(1.2.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(22.dp)) {
                val w = size.width
                val h = size.height
                when (iconType) {
                    "email" -> {
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(w * 0.12f, h * 0.24f),
                            size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.52f),
                            style = Stroke(width = 2.2f)
                        )
                        val p = Path().apply {
                            moveTo(w * 0.14f, h * 0.28f)
                            lineTo(w * 0.5f, h * 0.56f)
                            lineTo(w * 0.86f, h * 0.28f)
                        }
                        drawPath(p, accent, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
                    }
                    "whatsapp" -> {
                        drawCircle(accent, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.48f), style = Stroke(width = 2.2f))
                        val tail = Path().apply {
                            moveTo(w * 0.26f, h * 0.74f)
                            lineTo(w * 0.18f, h * 0.88f)
                            lineTo(w * 0.38f, h * 0.80f)
                        }
                        drawPath(tail, accent, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
                    }
                    else -> {
                        val plane = Path().apply {
                            moveTo(w * 0.12f, h * 0.48f)
                            lineTo(w * 0.88f, h * 0.16f)
                            lineTo(w * 0.70f, h * 0.84f)
                            lineTo(w * 0.46f, h * 0.62f)
                            close()
                        }
                        drawPath(plane, accent, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = textSecondary,
                fontSize = 13.sp
            )
        }

        Text(
            text = "Open →",
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
