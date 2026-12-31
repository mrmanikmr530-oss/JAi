package com.jarvis.assistant.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.R
import com.jarvis.assistant.audio.UiSoundPlayer
import com.jarvis.assistant.data.ConversationEntry
import com.jarvis.assistant.data.CustomSkill
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.data.MemoryCategory
import com.jarvis.assistant.ui.orb.OrbState
import com.jarvis.assistant.ui.theme.HudCutButton
import com.jarvis.assistant.ui.theme.HudCutCard
import com.jarvis.assistant.ui.theme.HudShapes
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.bounceClick
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HomeScreen(
    orbState: OrbState,
    audioLevel: Float,
    hasApiKey: Boolean,
    transientError: String?,
    memoryCount: Int,
    storageLabel: String,
    wakeWordEnabled: Boolean,
    recentHistory: List<ConversationEntry>,
    liveUserTranscript: String = "",
    liveAssistantTranscript: String = "",
    onClearConversation: () -> Unit = {},
    onOrbTap: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNeuralMemory: (MemoryCategory?) -> Unit,
    onOpenCameraVision: () -> Unit,
    onOpenDevelopment: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    onOpenEarthGlobe: () -> Unit = {},
    onOpenAgents: () -> Unit = {},
    onOpenBrowser: () -> Unit = {},
    onOpenFileManager: () -> Unit = {},
    onSubmitTask: (String) -> Unit,
    customSkills: List<CustomSkill> = emptyList(),
    onSaveSkill: (title: String, content: String) -> Unit = { _, _ -> },
    onReloadSkills: () -> Unit = {},
    wallpaperType: String = JarvisPreferences.WALLPAPER_COLOR,
    wallpaperColor: Long = 0xFF030D14L,
    customWallpaperPath: String = "",
    selectedCharacter: String = JarvisPreferences.CHARACTER_NOVA
) {
    val isDark = LocalJarvisPalette.current.isDark
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF04141F), Color(0xFF030C13), Color(0xFF02070B)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF2FAFC), Color(0xFFE7F5F9), Color(0xFFDDF0F7)))
    }
    val cardBg = if (isDark) Color(0xE0061520) else Color(0xF8FFFFFF)
    val cardBorder = if (isDark) Color(0xFF1A4E61) else Color(0xFFBBDDE8)
    val textPrimary = if (isDark) Color(0xFFECFEFF) else Color(0xFF08202C)
    val textMuted = if (isDark) Color(0xFF8FB4C4) else Color(0xFF4B6D7D)
    val cyan = if (isDark) Color(0xFF22D3EE) else Color(0xFF0891B2)
    val mint = Color(0xFF34D399)
    val violet = Color(0xFFA78BFA)
    val gold = Color(0xFFFBBF24)

    // True clear tracking: hides everything up to clearedAtIndex until a new message arrives
    var clearedAtSize by remember { mutableIntStateOf(0) }
    var isCleared by remember { mutableStateOf(false) }

    val liveUser = liveUserTranscript.trim()
    val liveAsst = liveAssistantTranscript.trim()

    LaunchedEffect(recentHistory.size, liveUser, liveAsst) {
        if (isCleared && (recentHistory.size > clearedAtSize || liveUser.isNotEmpty() || liveAsst.isNotEmpty())) {
            isCleared = false
        }
    }

    val visibleHistory = if (isCleared) {
        emptyList()
    } else {
        val fromIdx = clearedAtSize.coerceIn(0, recentHistory.size)
        recentHistory.drop(fromIdx).takeLast(16)
    }

    // Zero-latency speaking frame toggle using rememberUpdatedState
    val latestAudio by rememberUpdatedState(audioLevel)
    var mouthOpen by remember { mutableStateOf(false) }
    LaunchedEffect(orbState) {
        if (orbState == OrbState.SPEAKING) {
            while (true) {
                mouthOpen = latestAudio > 0.06f || !mouthOpen
                delay(if (latestAudio > 0.14f) 110L else 180L)
            }
        } else {
            mouthOpen = false
        }
    }

    val avatarResId = when (selectedCharacter) {
        JarvisPreferences.CHARACTER_ARIA -> if (orbState == OrbState.SPEAKING && mouthOpen) R.drawable.avatar_talk_1 else R.drawable.avatar_idle
        JarvisPreferences.CHARACTER_SORA -> if (orbState == OrbState.SPEAKING && mouthOpen) R.drawable.char_sora_talk else R.drawable.char_sora_idle
        else -> if (orbState == OrbState.SPEAKING && mouthOpen) R.drawable.char_nova_talk else R.drawable.char_nova_idle
    }

    val inf = rememberInfiniteTransition(label = "hud_avatar")
    val orbFlow by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(durationMillis = if (orbState == OrbState.SPEAKING || orbState == OrbState.THINKING) 1100 else 2600, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "orbFlow"
    )
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val ringSpin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6400, easing = LinearEasing), RepeatMode.Restart),
        label = "ringSpin"
    )

    val isActive = orbState != OrbState.STANDBY
    val statusLabel = when (orbState) {
        OrbState.LISTENING -> "LISTENING"
        OrbState.THINKING -> "THINKING"
        OrbState.SPEAKING -> "SPEAKING"
        OrbState.STANDBY -> "STANDBY"
    }
    val statusColor = when (orbState) {
        OrbState.LISTENING -> cyan
        OrbState.SPEAKING -> mint
        OrbState.THINKING -> gold
        OrbState.STANDBY -> if (hasApiKey) cyan else textMuted
    }

    Box(modifier = Modifier.fillMaxSize().background(bgBrush)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar with logo + Globe/Agents/Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.jarvis_logo),
                        contentDescription = "Jarvis Logo",
                        modifier = Modifier.size(30.dp).clip(HudShapes.IconBox)
                    )
                    Text(
                        text = "JARVIS",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.6.sp,
                        color = cyan
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudCutButton(
                        text = "Globe",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = cyan.copy(alpha = 0.75f),
                        textColor = cyan,
                        onClick = onOpenEarthGlobe
                    )
                    HudCutButton(
                        text = "Agents",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = mint.copy(alpha = 0.75f),
                        textColor = mint,
                        onClick = onOpenAgents
                    )
                    HudCutButton(
                        text = "Settings",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = cardBorder,
                        textColor = textPrimary,
                        onClick = onOpenSettings
                    )
                }
            }

            // Centerpiece: 4 circuit cards + animated data orbs flowing into holographic head avatar
            Row(
                modifier = Modifier.fillMaxWidth().height(276.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.width(126.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HudModuleCard("MEMORY", cyan, cardBg, textPrimary) {
                        UiSoundPlayer.playClick()
                        onOpenNeuralMemory(MemoryCategory.PINNED)
                    }
                    HudModuleCard("SKILLS", mint, cardBg, textPrimary) {
                        UiSoundPlayer.playClick()
                        onOpenChat()
                    }
                    HudModuleCard("SOUL", violet, cardBg, textPrimary) {
                        UiSoundPlayer.playClick()
                        onOpenNeuralMemory(MemoryCategory.PREFERENCES)
                    }
                    HudModuleCard("SYSTEM", gold, cardBg, textPrimary) {
                        UiSoundPlayer.playClick()
                        onOpenDevelopment()
                    }
                }

                Box(modifier = Modifier.weight(1f).height(276.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val headCx = w * 0.62f
                        val headCy = h * 0.50f
                        val headR = minOf(w * 0.40f, h * 0.36f)

                        // Ambient holographic glow behind avatar
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(statusColor.copy(alpha = 0.30f + 0.16f * pulse), Color.Transparent),
                                center = Offset(headCx, headCy),
                                radius = headR * 1.65f
                            ),
                            radius = headR * 1.65f,
                            center = Offset(headCx, headCy)
                        )

                        // Circuit lines + traveling energy orbs from each left card into the head
                        val anchorsY = listOf(h * 0.13f, h * 0.37f, h * 0.62f, h * 0.87f)
                        val colors = listOf(cyan, mint, violet, gold)
                        anchorsY.forEachIndexed { idx, y0 ->
                            val targetY = headCy + (idx - 1.5f) * (headR * 0.36f)
                            val targetX = headCx - headR * 0.90f
                            val midX = w * 0.16f

                            val path = Path().apply {
                                moveTo(0f, y0)
                                lineTo(midX, y0)
                                lineTo(midX + 14.dp.toPx(), targetY)
                                lineTo(targetX, targetY)
                            }
                            drawPath(
                                path = path,
                                color = colors[idx].copy(alpha = if (isActive) 0.72f else 0.38f),
                                style = Stroke(if (isActive) 2.dp.toPx() else 1.4.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Traveling glowing orb entering the head
                            val t = (orbFlow + idx * 0.25f) % 1f
                            val ox: Float
                            val oy: Float
                            if (t < 0.30f) {
                                val u = t / 0.30f
                                ox = midX * u
                                oy = y0
                            } else if (t < 0.65f) {
                                val u = (t - 0.30f) / 0.35f
                                ox = midX + 14.dp.toPx() * u
                                oy = y0 + (targetY - y0) * u
                            } else {
                                val u = (t - 0.65f) / 0.35f
                                ox = (midX + 14.dp.toPx()) + (targetX - (midX + 14.dp.toPx())) * u
                                oy = targetY
                            }
                            val orbSize = if (isActive) 5.5.dp.toPx() else 3.8.dp.toPx()
                            drawCircle(colors[idx].copy(alpha = 0.40f), orbSize * 1.9f, Offset(ox, oy))
                            drawCircle(Color.White, orbSize * 0.55f, Offset(ox, oy))
                            drawCircle(colors[idx], orbSize * 0.85f, Offset(ox, oy), style = Stroke(1.dp.toPx()))
                        }

                        // Rotating segmented neural HUD rings around head
                        drawArc(
                            color = statusColor.copy(alpha = 0.85f),
                            startAngle = ringSpin,
                            sweepAngle = 72f,
                            useCenter = false,
                            topLeft = Offset(headCx - headR * 1.20f, headCy - headR * 1.20f),
                            size = Size(headR * 2.40f, headR * 2.40f),
                            style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = statusColor.copy(alpha = 0.48f),
                            startAngle = -ringSpin * 1.3f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(headCx - headR * 1.08f, headCy - headR * 1.08f),
                            size = Size(headR * 2.16f, headR * 2.16f),
                            style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round)
                        )

                        // Soundwave pulse dots when active
                        if (isActive) {
                            val amp = 1.0f + (audioLevel * 0.35f) + pulse * 0.12f
                            drawCircle(
                                color = statusColor.copy(alpha = 0.25f),
                                radius = headR * 1.26f * amp,
                                center = Offset(headCx, headCy),
                                style = Stroke(1.1.dp.toPx())
                            )
                        }
                    }

                    // Selectable holographic animated human avatar portrait
                    Box(
                        modifier = Modifier
                            .padding(start = 52.dp)
                            .size(134.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFF041824) else Color(0xFFE0F4FA))
                            .border(2.2.dp, statusColor, CircleShape)
                            .bounceClick {
                                UiSoundPlayer.playClick()
                                onOrbTap()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = avatarResId),
                            contentDescription = "Jarvis Avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    }
                }
            }

            // Status pill + Messenger-ordered live conversation card
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HudCutCard(
                    shape = HudShapes.Small,
                    background = cardBg,
                    borderColor = statusColor.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(6.dp).background(statusColor))
                        Text(
                            text = statusLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.6.sp,
                            color = statusColor
                        )
                    }
                }

                if (!transientError.isNullOrBlank()) {
                    Text(
                        text = transientError,
                        fontSize = 12.sp,
                        color = Color(0xFFFCA5A5),
                        textAlign = TextAlign.Center
                    )
                }

                if (visibleHistory.isEmpty() && liveUser.isEmpty() && liveAsst.isEmpty() && !isActive) {
                    HudCutCard(
                        modifier = Modifier.fillMaxWidth().height(148.dp),
                        shape = HudShapes.CardLarge,
                        background = cardBg,
                        borderColor = cardBorder
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (!hasApiKey) "Setup API Key" else "Neural memory",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (!hasApiKey) "Add your Groq or Gemini API key in Settings."
                                else "See what your assistant remembers, as a 3D brain ($memoryCount).",
                                fontSize = 12.5.sp,
                                color = textMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            HudCutButton(
                                text = if (!hasApiKey) "Open Settings" else "Open 3D brain",
                                background = Brush.horizontalGradient(listOf(cyan.copy(alpha = 0.22f), cyan.copy(alpha = 0.10f))),
                                borderColor = cyan,
                                textColor = textPrimary,
                                shape = HudShapes.Button,
                                onClick = { if (!hasApiKey) onOpenSettings() else onOpenNeuralMemory(null) }
                            )
                        }
                    }
                } else {
                    HudCutCard(
                        modifier = Modifier.fillMaxWidth().height(152.dp),
                        shape = HudShapes.CardLarge,
                        background = cardBg,
                        borderColor = cardBorder
                    ) {
                        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(modifier = Modifier.width(3.dp).height(14.dp).background(cyan))
                                    Text("Conversation", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                                }
                                HudCutButton(
                                    text = "Clear",
                                    background = Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)),
                                    borderColor = cardBorder,
                                    textColor = textMuted,
                                    shape = HudShapes.Small,
                                    onClick = {
                                        clearedAtSize = recentHistory.size
                                        isCleared = true
                                        onClearConversation()
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            val convScroll = rememberScrollState()
                            LaunchedEffect(visibleHistory.size, liveUser, liveAsst) {
                                convScroll.animateScrollTo(convScroll.maxValue)
                            }
                            Column(
                                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(convScroll),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (visibleHistory.isEmpty() && liveUser.isEmpty() && liveAsst.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("Start speaking...", fontSize = 12.5.sp, color = textMuted)
                                    }
                                } else {
                                    // Strict chronological Messenger order: older above, newer below
                                    visibleHistory.forEach { entry ->
                                        val isUser = entry.role.equals("user", ignoreCase = true)
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                                        ) {
                                            Text(
                                                if (isUser) "You" else "Jarvis",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isUser) textMuted else cyan
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(HudShapes.Small)
                                                    .background(if (isUser) cyan.copy(alpha = 0.18f) else Color.Transparent)
                                                    .padding(horizontal = if (isUser) 10.dp else 2.dp, vertical = if (isUser) 5.dp else 2.dp)
                                            ) {
                                                Text(entry.text, fontSize = 12.sp, color = textPrimary)
                                            }
                                        }
                                    }
                                    // Live user message BELOW history, live AI reply BELOW user message
                                    if (liveUser.isNotEmpty()) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.End
                                        ) {
                                            Text("You (live)", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = mint)
                                            Box(
                                                modifier = Modifier
                                                    .clip(HudShapes.Small)
                                                    .background(mint.copy(alpha = 0.18f))
                                                    .border(0.8.dp, mint.copy(alpha = 0.6f), HudShapes.Small)
                                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                            ) {
                                                Text(liveUser, fontSize = 12.sp, color = textPrimary)
                                            }
                                        }
                                    }
                                    if (liveAsst.isNotEmpty()) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.Start
                                        ) {
                                            Text("Jarvis (live)", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = cyan)
                                            Box(
                                                modifier = Modifier
                                                    .clip(HudShapes.Small)
                                                    .background(cyan.copy(alpha = 0.12f))
                                                    .border(0.8.dp, cyan.copy(alpha = 0.55f), HudShapes.Small)
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                            ) {
                                                Text(liveAsst, fontSize = 12.sp, color = textPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom action buttons + Start talking CTA
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudCutButton(
                        text = "Chat",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = cardBorder,
                        textColor = textPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenChat
                    )
                    HudCutButton(
                        text = "Browser",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = cyan.copy(alpha = 0.7f),
                        textColor = cyan,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenBrowser
                    )
                    HudCutButton(
                        text = "Files",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = gold.copy(alpha = 0.7f),
                        textColor = gold,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFileManager
                    )
                    HudCutButton(
                        text = "APK",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = cardBorder,
                        textColor = textPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenDevelopment
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(HudShapes.Button)
                        .background(
                            if (isActive) Brush.horizontalGradient(listOf(Color(0xFF230A10), Color(0xFF14070B)))
                            else Brush.horizontalGradient(listOf(Color(0xFF0A2E40), Color(0xFF072130)))
                        )
                        .border(1.4.dp, if (isActive) Color(0xFFEF4444) else cyan, HudShapes.Button)
                        .bounceClick {
                            UiSoundPlayer.playClick()
                            onOrbTap()
                        }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isActive) "Stop" else "Start talking",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        color = if (isActive) Color(0xFFFCA5A5) else textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun HudModuleCard(
    label: String,
    accent: Color,
    bg: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HudShapes.CardMedium)
            .background(bg)
            .border(1.2.dp, accent.copy(alpha = 0.80f), HudShapes.CardMedium)
            .bounceClick { onClick() }
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(HudShapes.IconBox)
                .background(accent.copy(alpha = 0.16f))
                .border(0.9.dp, accent.copy(alpha = 0.82f), HudShapes.IconBox),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.size(7.dp).background(accent))
        }
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = textColor,
            maxLines = 1
        )
    }
}
