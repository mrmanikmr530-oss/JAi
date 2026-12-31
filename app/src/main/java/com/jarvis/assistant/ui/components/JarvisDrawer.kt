package com.jarvis.assistant.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.R
import com.jarvis.assistant.audio.UiSoundPlayer
import com.jarvis.assistant.data.ConversationEntry
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.bounceClick

@Composable
fun JarvisDrawerOverlay(
    visible: Boolean,
    recentHistory: List<ConversationEntry>,
    onDismiss: () -> Unit,
    onOpenHome: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenDevelopment: () -> Unit,
    onOpenGitHubSettings: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenSupport: () -> Unit
) {
    val isDark = LocalJarvisPalette.current.isDark
    val glassBg = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xF504141F), Color(0xF5030C13), Color(0xF502070B)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFAFFFFFF), Color(0xFAF4F5FF), Color(0xFAEBEEFF)))
    }
    val cardBg = if (isDark) Color(0xE0071722) else Color(0xEFFFFFFF)
    val cardBorder = if (isDark) Color(0xFF1A4254) else Color(0xFFD5DCF5)
    val textPrimary = if (isDark) Color(0xFFECFEFF) else Color(0xFF111827)
    val textMuted = if (isDark) Color(0xFF8FB4C4) else Color(0xFF64748B)
    val cyanAccent = if (isDark) Color(0xFF22D3EE) else Color(0xFF6C5CE7)

    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally { -it },
        exit = slideOutHorizontally { -it }
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                .background(glassBg)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(listOf(Color(0xAA60A5FA), Color(0x443B82F6), Color(0x226366F1))),
                    shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
                )
                .safeDrawingPadding()
        ) {
            // Subtle floating ambient dots inside drawer
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dots = listOf(
                    Offset(size.width * 0.72f, size.height * 0.14f) to 3.5f,
                    Offset(size.width * 0.25f, size.height * 0.34f) to 2.5f,
                    Offset(size.width * 0.85f, size.height * 0.52f) to 3.0f,
                    Offset(size.width * 0.18f, size.height * 0.72f) to 2.5f,
                    Offset(size.width * 0.76f, size.height * 0.86f) to 3.5f
                )
                dots.forEach { (pos, r) ->
                    drawCircle(Color(0x5593C5FD), r, pos)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                // Header card matching Screenshot 135919
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF818CF8), Color(0xFF22D3EE))))
                            .padding(3.dp)
                            .bounceClick { onDismiss(); onOpenSettings() }
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.avatar_idle),
                            contentDescription = "Jarvis",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Jarvis",
                            fontSize = 24.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Medium,
                            color = textPrimary
                        )
                        Text(
                            text = "YOUR AI COMPANION",
                            fontSize = 10.sp,
                            letterSpacing = 1.8.sp,
                            color = textMuted
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFF6366F1), Color(0xFF3B82F6))))
                                .padding(horizontal = 12.dp, vertical = 3.dp)
                        ) {
                            Text("v1.0", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Tap the picture to open profile & settings",
                    fontSize = 11.sp,
                    color = textMuted.copy(alpha = 0.78f),
                    modifier = Modifier.padding(start = 4.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth().height(0.8.dp).background(Color(0x337089D8)))
                Spacer(modifier = Modifier.height(14.dp))

                // SECTION: ACCOUNT
                DrawerSectionHeader("ACCOUNT", Color(0xFF22D3EE))
                DrawerGroupCard(cardBg, cardBorder) {
                    DrawerGlassItem("Profile & Settings", Color(0xFF22D3EE), Color(0xFF1D4E7A), { IconSettingsGear(Color(0xFFE0F2FE), Modifier.size(18.dp)) }) {
                        onDismiss(); onOpenSettings()
                    }
                    DrawerDivider()
                    DrawerGlassItem("3D Neural Memory", Color(0xFFE879F9), Color(0xFF5B2168), { IconSparkle(Color(0xFFFDF4FF), Modifier.size(18.dp)) }) {
                        onDismiss(); onOpenMemory()
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // SECTION: ASSISTANT
                DrawerSectionHeader("ASSISTANT", Color(0xFF60A5FA))
                DrawerGroupCard(cardBg, cardBorder) {
                    DrawerGlassItem("Chat", Color(0xFF60A5FA), Color(0xFF1E3A8A), { IconChatBubble(Color(0xFFEFF6FF), Modifier.size(18.dp)) }) {
                        onDismiss(); onOpenChat()
                    }
                    DrawerDivider()
                    DrawerGlassItem("Live Avatar", Color(0xFFA78BFA), Color(0xFF4C1D95), { IconMic(Color(0xFFF5F3FF), Modifier.size(18.dp)) }) {
                        onDismiss(); onOpenHome()
                    }
                    DrawerDivider()
                    DrawerGlassItem("Camera Vision", Color(0xFF2DD4BF), Color(0xFF115E59), { IconCamera(Color(0xFFF0FDFA), Modifier.size(18.dp)) }) {
                        onDismiss(); onOpenCamera()
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // SECTION: DEVELOPMENT
                DrawerSectionHeader("DEVELOPMENT", Color(0xFFFBBF24))
                DrawerGroupCard(cardBg, cardBorder) {
                    DrawerGlassItem("APK Builder (GitHub)", Color(0xFFFBBF24), Color(0xFF78350F), { IconEdit(Color(0xFFFFFBEB), Modifier.size(17.dp)) }) {
                        onDismiss(); onOpenDevelopment()
                    }
                    DrawerDivider()
                    DrawerGlassItem("GitHub Settings", Color(0xFF34D399), Color(0xFF065F46), { IconRefresh(Color(0xFFECFDF5), Modifier.size(17.dp)) }) {
                        onDismiss(); onOpenGitHubSettings()
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // SECTION: SUPPORT
                DrawerSectionHeader("APPEARANCE & SUPPORT", Color(0xFFF472B6))
                DrawerGroupCard(cardBg, cardBorder) {
                    DrawerGlassItem("Themes & Settings", Color(0xFFF472B6), Color(0xFF831843), { IconSettingsGear(Color(0xFFFDF2F8), Modifier.size(18.dp)) }) {
                        onDismiss(); onOpenSettings()
                    }
                    DrawerDivider()
                    DrawerGlassItem("Support & Contact", Color(0xFF22D3EE), Color(0xFF0C4A6E), { IconSparkle(Color(0xFFE0F2FE), Modifier.size(17.dp)) }) {
                        onDismiss(); onOpenSupport()
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = "Developed by Maruf Hossain",
                    fontSize = 11.sp,
                    color = textMuted,
                    modifier = Modifier.padding(start = 6.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Jarvis AI v1.0",
                    fontSize = 11.sp,
                    color = textMuted.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 6.dp, bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun DrawerSectionHeader(title: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.width(3.dp).height(12.dp).clip(RoundedCornerShape(2.dp)).background(accent))
        Text(text = title, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB5C7F2))
        Box(modifier = Modifier.weight(1f).height(0.8.dp).background(Color(0x337089D8)))
    }
}

@Composable
private fun DrawerGroupCard(bg: Color, border: Color, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(20.dp))
    ) {
        content()
    }
}

@Composable
private fun DrawerDivider() {
    Box(modifier = Modifier.fillMaxWidth().padding(start = 64.dp, end = 14.dp).height(0.6.dp).background(Color(0x287089D8)))
}

@Composable
private fun DrawerGlassItem(
    title: String,
    badgeStroke: Color,
    badgeBg: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { UiSoundPlayer.playClick(); onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeBg.copy(alpha = 0.72f))
                    .border(1.dp, badgeStroke.copy(alpha = 0.75f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Normal, color = Color(0xFFECFEFF))
        }
        Text(text = "›", fontSize = 18.sp, color = Color(0xFF8CA2DB))
    }
}
