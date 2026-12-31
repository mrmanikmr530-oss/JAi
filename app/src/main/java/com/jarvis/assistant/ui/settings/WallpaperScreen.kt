package com.jarvis.assistant.ui.settings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.R
import com.jarvis.assistant.audio.UiSoundPlayer
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.ui.components.IconBack
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.bounceClick
import java.io.File

private data class ColorPreset(
    val label: String,
    val argb: Long
)

private data class CharacterOption(
    val id: String,
    val name: String,
    val subtitle: String,
    val drawableRes: Int
)

@Composable
fun WallpaperScreen(
    wallpaperType: String,
    wallpaperColor: Long,
    customWallpaperPath: String,
    selectedCharacter: String = JarvisPreferences.CHARACTER_NOVA,
    onSelectCharacter: (String) -> Unit = {},
    onSelectVideoPreset: (String) -> Unit = {},
    onSelectColor: (Long) -> Unit,
    onSelectCustomMedia: (type: String, localPath: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalJarvisPalette.current.isDark
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF141B44), Color(0xFF0C1230), Color(0xFF060A1E)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF6F7FF), Color(0xFFEEF0FF), Color(0xFFE7EBFF)))
    }
    val cardBg = if (isDark) Color(0xA6121A3E) else Color(0xF5FFFFFF)
    val cardBorder = if (isDark) Color(0x555E7CE2) else Color(0xFFD8DDF5)
    val cyanNeon = if (isDark) Color(0xFF38BDF8) else Color(0xFF6C5CE7)
    val cyanBright = if (isDark) Color(0xFF7DD3FC) else Color(0xFF4F46E5)
    val textPrimary = if (isDark) Color(0xFFF1F5FF) else Color(0xFF111827)
    val textMuted = if (isDark) Color(0xFF94A6D6) else Color(0xFF64748B)

    val characters = remember {
        listOf(
            CharacterOption(
                id = JarvisPreferences.CHARACTER_NOVA,
                name = "Nova",
                subtitle = "Cyber Studio",
                drawableRes = R.drawable.char_nova_idle
            ),
            CharacterOption(
                id = JarvisPreferences.CHARACTER_ARIA,
                name = "Aria",
                subtitle = "Violet Neon",
                drawableRes = R.drawable.avatar_idle
            ),
            CharacterOption(
                id = JarvisPreferences.CHARACTER_SORA,
                name = "Sora",
                subtitle = "Holo Studio",
                drawableRes = R.drawable.char_sora_idle
            )
        )
    }

    val colorPresets = remember {
        listOf(
            ColorPreset("Navy", 0xFF060A1EL),
            ColorPreset("Indigo", 0xFF111838L),
            ColorPreset("Obsidian", 0xFF030303L),
            ColorPreset("Abyss", 0xFF041421L),
            ColorPreset("Violet", 0xFF160B29L),
            ColorPreset("Crimson", 0xFF1D0205L)
        )
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = copyUriToInternal(context, uri, "custom_wallpaper_img.jpg")
            if (saved != null) {
                onSelectCustomMedia(JarvisPreferences.WALLPAPER_CUSTOM_IMAGE, saved)
                Toast.makeText(context, "Custom image wallpaper applied", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Failed to load selected image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top bar matching cloned Settings style
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x99121A3E))
                        .border(1.2.dp, cyanNeon.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .bounceClick { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    IconBack(cyanBright, Modifier.size(18.dp))
                }
                Text(
                    text = "Characters & Wallpaper",
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary
                )
                Spacer(modifier = Modifier.size(40.dp))
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Section 1: 3-Character Selector
            SectionLabel(title = "ASSISTANT CHARACTER (3 AVATARS)", accent = cyanNeon)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                characters.forEach { character ->
                    val isSelected = selectedCharacter == character.id
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(cardBg)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) cyanNeon else cardBorder,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .bounceClick {
                                UiSoundPlayer.playClick()
                                onSelectCharacter(character.id)
                                Toast.makeText(context, "${character.name} selected", Toast.LENGTH_SHORT).show()
                            }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.62f)
                                .clip(RoundedCornerShape(13.dp))
                        ) {
                            Image(
                                painter = painterResource(id = character.drawableRes),
                                contentDescription = character.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(cyanNeon),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.size(12.dp)) {
                                        val p = Path().apply {
                                            moveTo(size.width * 0.15f, size.height * 0.52f)
                                            lineTo(size.width * 0.42f, size.height * 0.78f)
                                            lineTo(size.width * 0.85f, size.height * 0.25f)
                                        }
                                        drawPath(
                                            p,
                                            Color(0xFF060A1E),
                                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = character.name,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) cyanBright else textPrimary
                        )
                        Text(
                            text = character.subtitle,
                            fontSize = 10.sp,
                            color = textMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Section 2: Solid Theme Colors
            SectionLabel(title = "THEME COLORS", accent = Color(0xFF818CF8))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                colorPresets.forEach { preset ->
                    val selected = wallpaperType == JarvisPreferences.WALLPAPER_COLOR && wallpaperColor == preset.argb
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                UiSoundPlayer.playClick()
                                onSelectColor(preset.argb)
                            }
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(preset.argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.2.dp,
                                    color = if (selected) cyanNeon else cardBorder,
                                    shape = CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = preset.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) cyanBright else textMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Section 3: Custom Image from Gallery
            SectionLabel(title = "CUSTOM GALLERY IMAGE", accent = Color(0xFF38BDF8))
            Spacer(modifier = Modifier.height(10.dp))

            val isCustomImg = wallpaperType == JarvisPreferences.WALLPAPER_CUSTOM_IMAGE && customWallpaperPath.isNotBlank()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardBg)
                    .border(
                        width = if (isCustomImg) 2.dp else 1.dp,
                        color = if (isCustomImg) cyanNeon else cardBorder,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .bounceClick { imagePicker.launch("image/*") }
                    .padding(vertical = 20.dp, horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isCustomImg) "Custom Image Active" else "Choose Image Wallpaper",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCustomImg) cyanBright else textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Select any JPG / PNG photo from your phone gallery",
                        fontSize = 12.sp,
                        color = textMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SectionLabel(title: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            color = Color(0xFFB6C6EA)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Color(0x3360A5FA))
        )
    }
}

private fun copyUriToInternal(context: Context, uri: Uri, filename: String): String? {
    return runCatching {
        val outFile = File(context.filesDir, filename)
        context.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        if (outFile.length() > 0L) outFile.absolutePath else null
    }.getOrNull()
}
