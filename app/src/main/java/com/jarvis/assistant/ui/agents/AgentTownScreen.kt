package com.jarvis.assistant.ui.agents

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.sin
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.agents.AgentRole
import com.jarvis.assistant.agents.AgentState
import com.jarvis.assistant.agents.AgentStatus
import com.jarvis.assistant.agents.AgentTaskRecord
import com.jarvis.assistant.agents.AgentTownManager
import com.jarvis.assistant.audio.UiSoundPlayer
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.ui.theme.HudCutButton
import com.jarvis.assistant.ui.theme.HudCutCard
import com.jarvis.assistant.ui.theme.HudShapes
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.bounceClick

@Composable
fun AgentTownScreen(
    prefs: JarvisPreferences,
    onBack: () -> Unit,
    onOpenBrowser: (String) -> Unit = {},
    onOpenFiles: () -> Unit = {},
    onOpenWorld: () -> Unit = {}
) {
    val context = LocalContext.current
    val isDark = LocalJarvisPalette.current.isDark
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF04141F), Color(0xFF030C13), Color(0xFF02070B)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF2FAFC), Color(0xFFE7F5F9), Color(0xFFDDF0F7)))
    }
    val cardBg = if (isDark) Color(0xE0061520) else Color(0xF8FFFFFF)
    val cardBorder = if (isDark) Color(0xFF1A4E61) else Color(0xFFBBDDE8)
    val cyan = if (isDark) Color(0xFF22D3EE) else Color(0xFF0891B2)
    val mint = Color(0xFF34D399)
    val gold = Color(0xFFFBBF24)
    val danger = Color(0xFFEF4444)
    val textPrimary = if (isDark) Color(0xFFECFEFF) else Color(0xFF08202C)
    val textMuted = if (isDark) Color(0xFF8FB4C4) else Color(0xFF4B6D7D)

    val manager = remember { AgentTownManager.getInstance(context) }
    val agents by manager.agents.collectAsState()
    val history by manager.history.collectAsState()
    val bossNotification by manager.bossNotification.collectAsState()

    var selectedTarget by remember { mutableStateOf(AgentRole.BOSS) } // BOSS = Auto delegate
    var commandInput by remember { mutableStateOf("") }
    var viewingRecord by remember { mutableStateOf<AgentTaskRecord?>(null) }

    val inf = rememberInfiniteTransition(label = "agent_pulse")
    val pulse by inf.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    val workingCount = agents.count { it.status == AgentStatus.WORKING }
    val totalDone = agents.sumOf { it.completedCount }

    Box(modifier = Modifier.fillMaxSize().background(bgBrush)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("AGENT TOWN", fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, color = cyan)
                    Text("Boss: Jarvis  |  $workingCount working  |  $totalDone done", fontSize = 11.sp, color = textMuted)
                }
                HudCutButton(
                    text = "Back",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = cardBorder,
                    textColor = textPrimary,
                    onClick = onBack
                )
            }

            // Video-style top mode switcher: Agents | World | Browser
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudCutButton(
                    text = "Agents",
                    background = Brush.horizontalGradient(listOf(cyan.copy(alpha = 0.25f), cyan.copy(alpha = 0.10f))),
                    borderColor = cyan,
                    textColor = cyan,
                    modifier = Modifier.weight(1f),
                    onClick = {}
                )
                HudCutButton(
                    text = "World",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = mint.copy(alpha = 0.7f),
                    textColor = mint,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenWorld
                )
                HudCutButton(
                    text = "Browser",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = gold.copy(alpha = 0.7f),
                    textColor = gold,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenBrowser("https://www.google.com") }
                )
            }

            // Live animated Agent Town Office Floorplan Map Canvas
            HudCutCard(
                modifier = Modifier.fillMaxWidth().height(116.dp),
                shape = HudShapes.CardMedium,
                background = if (isDark) Color(0xE0031018) else Color(0xFFE7F5F9),
                borderColor = cardBorder
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    val cols = 3
                    val rows = 2
                    val cellW = size.width / cols
                    val cellH = size.height / rows
                    agents.take(6).forEachIndexed { i, ag ->
                        val col = i % cols
                        val row = i / cols
                        val x0 = col * cellW + 4.dp.toPx()
                        val y0 = row * cellH + 4.dp.toPx()
                        val rw = cellW - 8.dp.toPx()
                        val rh = cellH - 8.dp.toPx()
                        val accent = Color(ag.role.accentHex)
                        val isWork = ag.status == AgentStatus.WORKING
                        drawRect(accent.copy(alpha = if (isWork) 0.18f else 0.06f), Offset(x0, y0), Size(rw, rh))
                        drawRect(if (isWork) accent else accent.copy(alpha = 0.45f), Offset(x0, y0), Size(rw, rh), style = Stroke(if (isWork) 1.6.dp.toPx() else 0.9.dp.toPx()))
                        val cx = x0 + rw * 0.5f + if (isWork) sin(pulse * 6.28f + i) * 5.dp.toPx() else 0f
                        val cy = y0 + rh * 0.5f
                        drawCircle(accent.copy(alpha = if (isWork) 0.45f else 0.22f), if (isWork) 11.dp.toPx() else 7.dp.toPx(), Offset(cx, cy))
                        drawCircle(if (isWork) Color.White else accent, 3.8.dp.toPx(), Offset(cx, cy))
                    }
                }
            }

            // Boss live notification banner
            if (!bossNotification.isNullOrBlank()) {
                HudCutCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = HudShapes.CardMedium,
                    background = cyan.copy(alpha = 0.16f),
                    borderColor = cyan
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bossNotification.orEmpty(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "OK",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = cyan,
                            modifier = Modifier.clickable { manager.dismissNotification() }.padding(start = 10.dp)
                        )
                    }
                }
            }

            // Boss Command Card
            HudCutCard(
                modifier = Modifier.fillMaxWidth(),
                shape = HudShapes.CardLarge,
                background = cardBg,
                borderColor = cyan.copy(alpha = 0.85f)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("JARVIS  [BOSS]", fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = cyan)
                            Text("Assign any task below — Boss delegates in real time.", fontSize = 11.sp, color = textMuted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HudCutButton(
                                text = "Browser",
                                background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                                borderColor = Color(0xFF38BDF8),
                                textColor = Color(0xFF38BDF8),
                                onClick = { onOpenBrowser("https://www.google.com") }
                            )
                            HudCutButton(
                                text = "Files",
                                background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                                borderColor = gold,
                                textColor = gold,
                                onClick = onOpenFiles
                            )
                        }
                    }

                    // Target agent selector chips
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AgentRole.entries.forEach { role ->
                            val label = if (role == AgentRole.BOSS) "Auto (Boss)" else role.displayName
                            val active = selectedTarget == role
                            val accent = Color(role.accentHex)
                            Box(
                                modifier = Modifier
                                    .clip(HudShapes.Chip)
                                    .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
                                    .border(1.dp, if (active) accent else cardBorder, HudShapes.Chip)
                                    .clickable { selectedTarget = role }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(label, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, color = if (active) accent else textMuted)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(HudShapes.Button)
                                .background(if (isDark) Color(0xFF02090F) else Color(0xFFF1F5F9))
                                .border(1.dp, cardBorder, HudShapes.Button)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (commandInput.isEmpty()) {
                                Text("Give a task to Boss or agent...", fontSize = 12.5.sp, color = textMuted)
                            }
                            BasicTextField(
                                value = commandInput,
                                onValueChange = { commandInput = it },
                                singleLine = true,
                                textStyle = TextStyle(color = textPrimary, fontSize = 12.5.sp),
                                cursorBrush = SolidColor(cyan),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        HudCutButton(
                            text = "Dispatch",
                            background = Brush.horizontalGradient(listOf(cyan.copy(alpha = 0.28f), cyan.copy(alpha = 0.12f))),
                            borderColor = cyan,
                            textColor = textPrimary,
                            onClick = {
                                if (commandInput.isNotBlank()) {
                                    UiSoundPlayer.playClick()
                                    val task = commandInput
                                    commandInput = ""
                                    manager.dispatchTask(prefs, task, selectedTarget)
                                }
                            }
                        )
                    }
                }
            }

            // Agent Roster & Recent Logs
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text("Specialist Agents (${agents.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textMuted, modifier = Modifier.padding(start = 2.dp))
                }
                items(agents, key = { it.role.agentId }) { agent ->
                    AgentRosterCard(
                        agent = agent,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        textPrimary = textPrimary,
                        textMuted = textMuted,
                        mint = mint,
                        gold = gold,
                        danger = danger,
                        pulse = pulse,
                        onSelectForTask = {
                            selectedTarget = agent.role
                            if (agent.role == AgentRole.ATLAS && agent.lastOutput.contains("http")) {
                                val url = Regex("https?://[^\\s)]+").find(agent.lastOutput)?.value
                                if (url != null) onOpenBrowser(url)
                            }
                        },
                        onViewOutput = {
                            val rec = history.firstOrNull { it.role == agent.role }
                            if (rec != null) viewingRecord = rec
                        }
                    )
                }

                if (history.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Recent Task Reports (${history.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textMuted, modifier = Modifier.padding(start = 2.dp))
                    }
                    items(history.take(12), key = { it.id }) { rec ->
                        val accent = Color(rec.role.accentHex)
                        HudCutCard(
                            modifier = Modifier.fillMaxWidth().bounceClick { viewingRecord = rec },
                            shape = HudShapes.CardMedium,
                            background = cardBg,
                            borderColor = if (rec.success) accent.copy(alpha = 0.6f) else danger.copy(alpha = 0.6f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${rec.role.displayName}  |  ${rec.timestamp}", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent)
                                    Text(if (rec.success) "DONE" else "ERR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (rec.success) mint else danger)
                                }
                                Text(rec.prompt, fontSize = 12.sp, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Saved: AgentLogs/${rec.savedFilePath}", fontSize = 10.5.sp, color = textMuted)
                            }
                        }
                    }
                }
            }
        }
    }

    viewingRecord?.let { rec ->
        AlertDialog(
            onDismissRequest = { viewingRecord = null },
            containerColor = if (isDark) Color(0xFF071722) else Color.White,
            title = {
                Text("${rec.role.displayName} Report", color = Color(rec.role.accentHex), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().height(300.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Task: ${rec.prompt}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = cyan)
                    Text("File: Documents/Jarvis/AgentLogs/${rec.savedFilePath}", fontSize = 10.5.sp, color = textMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(rec.output, fontSize = 12.5.sp, color = textPrimary, lineHeight = 18.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingRecord = null }) { Text("Close", color = cyan) }
            }
        )
    }
}

@Composable
private fun AgentRosterCard(
    agent: AgentState,
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textMuted: Color,
    mint: Color,
    gold: Color,
    danger: Color,
    pulse: Float,
    onSelectForTask: () -> Unit,
    onViewOutput: () -> Unit
) {
    val accent = Color(agent.role.accentHex)
    val statusColor = when (agent.status) {
        AgentStatus.IDLE -> textMuted
        AgentStatus.WORKING -> gold
        AgentStatus.DONE -> mint
        AgentStatus.ERROR -> danger
    }
    HudCutCard(
        modifier = Modifier.fillMaxWidth().bounceClick { onSelectForTask() },
        shape = HudShapes.CardMedium,
        background = cardBg,
        borderColor = if (agent.status == AgentStatus.WORKING) gold else accent.copy(alpha = 0.55f)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(if (agent.status == AgentStatus.WORKING) statusColor.copy(alpha = pulse) else accent)
                    )
                    Column {
                        Text(agent.role.displayName, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                        Text(agent.role.title, fontSize = 11.sp, color = textMuted)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = agent.status.name,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    if (agent.lastOutput.isNotBlank()) {
                        Text(
                            text = "Log",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            modifier = Modifier.clickable { onViewOutput() }.padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            if (agent.status == AgentStatus.WORKING) {
                Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(cardBorder.copy(alpha = 0.4f))) {
                    Box(modifier = Modifier.fillMaxWidth(agent.progress.coerceIn(0.08f, 1f)).height(4.dp).background(gold))
                }
                Text("Working: ${agent.currentTask}", fontSize = 11.sp, color = gold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else if (agent.lastOutput.isNotBlank()) {
                Text(agent.lastOutput.replace("\n", " "), fontSize = 11.sp, color = textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
