package com.jarvis.assistant.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * Exact Obsidian Teal-Navy & Electric Cyan palette cloned from the ANTROX AI video (MomJWoKVpQc).
 */
object NeuralColors {
    val BgTop = Color(0xFF04141F)
    val BgMid = Color(0xFF030D14)
    val BgBottom = Color(0xFF02070B)
    val CardBg = Color(0xD9071722)
    val CardBgSolid = Color(0xFF071622)
    val CardBorder = Color(0xFF1A4254)
    val GlassBorder = Color(0xFF22D3EE)

    val CyanGlow = Color(0xFF22D3EE)      // Primary Electric Cyan
    val BlueAccent = Color(0xFF0EA5E9)    // Bright Sky Blue
    val PurpleAccent = Color(0xFFA78BFA)  // Soul Violet
    val MagentaAccent = Color(0xFF34D399) // Skills Mint
    val AmberSkills = Color(0xFFFBBF24)   // System Gold
    val SoulViolet = Color(0xFFA78BFA)
    val SystemGold = Color(0xFFFBBF24)

    val TextPrimary = Color(0xFFECFEFF)
    val TextSecondary = Color(0xFF8FB4C4)
    val TextMuted = Color(0xFF5A7B8A)

    val PrimaryGradient = Brush.horizontalGradient(
        colors = listOf(Color(0xFF0891B2), Color(0xFF22D3EE), Color(0xFF38BDF8))
    )
    val TitleGradient = Brush.horizontalGradient(
        colors = listOf(Color(0xFF22D3EE), Color(0xFF67E8F9), Color(0xFF0EA5E9))
    )
}

@Immutable
data class JarvisPalette(
    val background: Color,
    val primary: Color,
    val secondary: Color,
    val divider: Color,
    val isDark: Boolean
)

val DarkJarvisPalette = JarvisPalette(
    background = NeuralColors.BgMid,
    primary = NeuralColors.TextPrimary,
    secondary = NeuralColors.TextSecondary,
    divider = NeuralColors.CardBorder,
    isDark = true
)

val LightJarvisPalette = JarvisPalette(
    background = Color(0xFFF0F9FC),
    primary = Color(0xFF08202C),
    secondary = Color(0xFF476978),
    divider = Color(0xFFCAE3EC),
    isDark = false
)

val LocalJarvisPalette = staticCompositionLocalOf { DarkJarvisPalette }

object JarvisTypography {
    val bodyLight = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    )

    val titleLight = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp
    )

    val statusMono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 1.6.sp
    )
}

@Composable
fun JarvisTheme(
    isDark: Boolean,
    content: @Composable () -> Unit
) {
    val palette = if (isDark) DarkJarvisPalette else LightJarvisPalette
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            val topColor = if (isDark) NeuralColors.BgTop else Color(0xFFF0F9FC)
            val botColor = if (isDark) NeuralColors.BgBottom else Color(0xFFE3F3F8)
            window.statusBarColor = topColor.toArgb()
            window.navigationBarColor = botColor.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    val materialColors = if (isDark) {
        darkColorScheme(
            primary = NeuralColors.CyanGlow,
            onPrimary = Color(0xFF021017),
            background = NeuralColors.BgMid,
            onBackground = NeuralColors.TextPrimary,
            surface = NeuralColors.CardBgSolid,
            onSurface = NeuralColors.TextPrimary,
            secondary = NeuralColors.MagentaAccent,
            outline = NeuralColors.CardBorder
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF0891B2),
            onPrimary = Color.White,
            background = Color(0xFFF0F9FC),
            onBackground = Color(0xFF08202C),
            surface = Color.White,
            onSurface = Color(0xFF08202C),
            secondary = Color(0xFF0EA5E9),
            outline = Color(0xFFCAE3EC)
        )
    }

    CompositionLocalProvider(LocalJarvisPalette provides palette) {
        MaterialTheme(
            colorScheme = materialColors,
            content = content
        )
    }
}
