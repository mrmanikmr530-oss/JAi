package com.jarvis.assistant.ui.memory

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.data.ConversationEntry
import com.jarvis.assistant.data.MemoryCategory
import com.jarvis.assistant.data.MemoryItem
import com.jarvis.assistant.data.NeuralMemoryStore
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.NeuralColors
import com.jarvis.assistant.ui.theme.bounceClick
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private data class BrainParticle(
    val x: Float,
    val y: Float,
    val z: Float,
    val size: Float,
    val ridgeWeight: Float,
    val isCerebellum: Boolean = false
)

private data class ProjectedMemoryNode(
    val item: MemoryItem,
    val screenX: Float,
    val screenY: Float,
    val depth: Float,
    val radius: Float
)

/**
 * Generates an anatomical 3D point cloud resembling a human brain:
 * dual cerebral hemispheres, sulci/gyri surface ridges, cerebellum, and brainstem.
 */
private fun buildBrainPointCloud(): List<BrainParticle> {
    val rng = Random(4242)
    val pts = ArrayList<BrainParticle>(4200)

    // 1. Cerebral cortex (two hemispheres)
    repeat(2600) {
        val side = if (it % 2 == 0) 1f else -1f
        val u = rng.nextFloat() * 2f * PI.toFloat()
        val v = (rng.nextFloat() * 2f - 1f) * 0.96f
        val s = sqrt((1f - v * v).coerceAtLeast(0f))

        // Elongated lateral profile
        val rawX = (s * cos(u)) * 1.12f
        val rawY = (v * 0.62f) - 0.08f
        val rawZ = (s * sin(u)) * 0.56f

        // Fold hemisphere inward at longitudinal fissure
        val absZ = abs(rawZ)
        val zShaped = side * (absZ * 0.76f + 0.09f)

        // Taper frontal vs occipital slightly
        val yTaper = if (rawX < -0.5f) rawY * 0.85f + 0.06f else rawY
        // Slightly flatten ventral base
        val yFlat = if (yTaper > 0.24f) 0.24f + (yTaper - 0.24f) * 0.45f else yTaper

        // Sulci/gyri wave modulation for crisp glowing MRI ridge lines
        val ridge = (sin(rawX * 8.5f + yFlat * 6.2f) * cos(zShaped * 9.0f + rawX * 4.0f) + 1f) * 0.5f
        val bump = 0.94f + ridge * 0.11f

        // Slight clustering toward ridges
        if (ridge > 0.38f || rng.nextFloat() < 0.32f) {
            pts.add(
                BrainParticle(
                    x = rawX * bump,
                    y = yFlat * bump,
                    z = zShaped * bump,
                    size = 1.0f + ridge * 1.45f,
                    ridgeWeight = ridge
                )
            )
        }
    }

    // 2. Cerebellum (lower back)
    repeat(620) {
        val u = rng.nextFloat() * 2f * PI.toFloat()
        val v = rng.nextFloat() * 2f - 1f
        val s = sqrt((1f - v * v).coerceAtLeast(0f))
        val cx = 0.56f + s * cos(u) * 0.36f
        val cy = 0.44f + v * 0.22f
        val cz = s * sin(u) * 0.42f
        val folia = (sin(cy * 36f + cx * 10f) + 1f) * 0.5f
        pts.add(
            BrainParticle(
                x = cx,
                y = cy,
                z = cz,
                size = 0.9f + folia * 1.2f,
                ridgeWeight = 0.45f + folia * 0.55f,
                isCerebellum = true
            )
        )
    }

    // 3. Brainstem
    repeat(280) {
        val t = rng.nextFloat() // 0..1 top to bottom
        val angle = rng.nextFloat() * 2f * PI.toFloat()
        val r = (0.14f - t * 0.045f) * (0.75f + rng.nextFloat() * 0.3f)
        val bx = 0.24f + t * 0.10f + cos(angle) * r
        val by = 0.38f + t * 0.52f
        val bz = sin(angle) * r * 0.85f
        pts.add(
            BrainParticle(
                x = bx,
                y = by,
                z = bz,
                size = 1.0f + rng.nextFloat() * 0.8f,
                ridgeWeight = 0.55f
            )
        )
    }

    // 3b. Inner subcortical neural web & corpus callosum bridges (rich dense interior)
    repeat(460) {
        val u = rng.nextFloat() * 2f * PI.toFloat()
        val v = rng.nextFloat() * 2f - 1f
        val s = sqrt((1f - v * v).coerceAtLeast(0f))
        val rad = 0.25f + rng.nextFloat() * 0.48f
        pts.add(
            BrainParticle(
                x = s * cos(u) * rad * 1.15f,
                y = v * rad * 0.62f,
                z = s * sin(u) * rad * 0.72f,
                size = 0.75f + rng.nextFloat() * 1.1f,
                ridgeWeight = 0.48f + rng.nextFloat() * 0.45f
            )
        )
    }

    // 4. Subtle ambient starfield particles around brain
    repeat(220) {
        pts.add(
            BrainParticle(
                x = (rng.nextFloat() * 2f - 1f) * 2.1f,
                y = (rng.nextFloat() * 2f - 1f) * 2.1f,
                z = (rng.nextFloat() * 2f - 1f) * 1.4f,
                size = 0.8f + rng.nextFloat() * 0.7f,
                ridgeWeight = 0.18f
            )
        )
    }

    return pts
}

@Composable
fun NeuralMemoryScreen(
    memoryStore: NeuralMemoryStore,
    isLiveSession: Boolean,
    initialCategoryFilter: MemoryCategory? = null,
    onBack: () -> Unit
) {
    val memories by memoryStore.memories.collectAsState()
    val history by memoryStore.history.collectAsState()
    val storageLabel by memoryStore.storageLabel.collectAsState()

    val isDark = LocalJarvisPalette.current.isDark
    val focusManager = LocalFocusManager.current
    val brainCloud = remember { buildBrainPointCloud() }

    var yaw by remember { mutableFloatStateOf(0.18f) }
    var pitch by remember { mutableFloatStateOf(-0.10f) }
    var zoom by remember { mutableFloatStateOf(1.05f) }

    var selectedCategoryFilter by remember { mutableStateOf(initialCategoryFilter) }
    var selectedNode by remember { mutableStateOf<MemoryItem?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }

    var inputText by remember { mutableStateOf("") }
    var inputCategory by remember { mutableStateOf(MemoryCategory.PINNED) }
    var categoryMenuOpen by remember { mutableStateOf(false) }

    var projectedNodes by remember { mutableStateOf<List<ProjectedMemoryNode>>(emptyList()) }

    val inf = rememberInfiniteTransition(label = "brain_live")
    val pulsePhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_phase"
    )
    val autoDrift by inf.animateFloat(
        initialValue = -0.14f,
        targetValue = 0.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auto_drift"
    )

    val counts = remember(memories) {
        val m = mutableMapOf<MemoryCategory, Int>()
        MemoryCategory.entries.forEach { m[it] = 0 }
        memories.forEach { item ->
            val cat = item.memoryCategory
            m[cat] = (m[cat] ?: 0) + 1
        }
        m
    }


    val conversationAsNodes = remember(history) {
        val out = mutableListOf<MemoryItem>()
        val chron = history.reversed()
        var idx = 0
        while (idx < chron.size && out.size < 40) {
            val cur = chron[idx]
            if (cur.role.equals("user", ignoreCase = true)) {
                val nextReply = chron.getOrNull(idx + 1)?.takeIf { it.role.equals("assistant", ignoreCase = true) }
                val combined = buildString {
                    append("YOU: ")
                    append(cur.text)
                    if (nextReply != null) {
                        append("\n\nJARVIS: ")
                        append(nextReply.text)
                    }
                }
                val rng = Random(cur.id.hashCode() + idx * 31)
                val yawDeg = -160f + rng.nextFloat() * 320f
                val rad = 0.44f + rng.nextFloat() * 0.36f
                val ang = Math.toRadians(yawDeg.toDouble())
                out.add(
                    MemoryItem(
                        id = "chat_${cur.id}",
                        text = combined,
                        category = MemoryCategory.PROJECTS.name,
                        regionName = "Conversation Memory",
                        brainX = (cos(ang) * rad * 1.1f).toFloat().coerceIn(-0.95f, 0.95f),
                        brainY = (rng.nextFloat() * 0.72f - 0.36f).coerceIn(-0.56f, 0.56f),
                        brainZ = (sin(ang) * rad * 0.78f).toFloat().coerceIn(-0.72f, 0.72f),
                        timestampMs = cur.timestampMs,
                        sourceFile = "Documents/Jarvis/history.json"
                    )
                )
                idx += if (nextReply != null) 2 else 1
            } else {
                val rng = Random(cur.id.hashCode() + idx * 17)
                val ang = Math.toRadians((rng.nextFloat() * 360f).toDouble())
                val rad = 0.46f + rng.nextFloat() * 0.34f
                out.add(
                    MemoryItem(
                        id = "chat_${cur.id}",
                        text = "JARVIS: ${cur.text}",
                        category = MemoryCategory.PREFERENCES.name,
                        regionName = "Conversation Memory",
                        brainX = (cos(ang) * rad * 1.1f).toFloat().coerceIn(-0.95f, 0.95f),
                        brainY = (rng.nextFloat() * 0.72f - 0.36f).toFloat().coerceIn(-0.56f, 0.56f),
                        brainZ = (sin(ang) * rad * 0.78f).toFloat().coerceIn(-0.72f, 0.72f),
                        timestampMs = cur.timestampMs,
                        sourceFile = "Documents/Jarvis/history.json"
                    )
                )
                idx++
            }
        }
        out
    }

    val visibleMemories = remember(memories, conversationAsNodes, selectedCategoryFilter) {
        val all = if (selectedCategoryFilter == null) memories + conversationAsNodes
        else memories.filter { it.memoryCategory == selectedCategoryFilter }
        all
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (isDark) listOf(Color(0xFF030811), Color(0xFF050E1B), Color(0xFF02060C))
                    else listOf(Color(0xFF0D1D33), Color(0xFF142A47), Color(0xFF0A1729))
                )
            )
            .safeDrawingPadding()
            .imePadding()
    ) {
        // 1. Interactive 3D Particle Brain Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        yaw += pan.x * 0.0065f
                        pitch = (pitch - pan.y * 0.0055f).coerceIn(-0.95f, 0.95f)
                        zoom = (zoom * gestureZoom).coerceIn(0.72f, 2.85f)
                    }
                }
                .pointerInput(visibleMemories, projectedNodes) {
                    detectTapGestures { tapOffset ->
                        val hit = projectedNodes
                            .minByOrNull { hypot(it.screenX - tapOffset.x, it.screenY - tapOffset.y) }
                        if (hit != null && hypot(hit.screenX - tapOffset.x, hit.screenY - tapOffset.y) <= (hit.radius + 36f)) {
                            selectedNode = hit.item
                        } else {
                            selectedNode = null
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.50f
            val baseScale = minOf(w, h) * 0.45f * zoom

            // Subtle ambient radial halo behind brain
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF0C3B66).copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = baseScale * 1.45f
                ),
                center = Offset(cx, cy),
                radius = baseScale * 1.45f
            )

            val effYaw = yaw + autoDrift * 0.45f
            val cosY = cos(effYaw)
            val sinY = sin(effYaw)
            val cosP = cos(pitch)
            val sinP = sin(pitch)

            fun project(x: Float, y: Float, z: Float): Triple<Float, Float, Float> {
                val rx = x * cosY - z * sinY
                val rz1 = x * sinY + z * cosY
                val ry = y * cosP - rz1 * sinP
                val rz = y * sinP + rz1 * cosP
                val fov = 3.2f
                val factor = fov / (fov + rz + 1.15f)
                return Triple(cx + rx * baseScale * factor, cy + ry * baseScale * factor, rz)
            }

            // Draw brain particle cloud
            for (pt in brainCloud) {
                val (sx, sy, depth) = project(pt.x, pt.y, pt.z)
                if (sx < -20f || sx > w + 20f || sy < -20f || sy > h + 20f) continue
                val depthAlpha = ((1.25f - depth) / 2.2f).coerceIn(0.10f, 0.96f)
                val alpha = (depthAlpha * (0.25f + pt.ridgeWeight * 0.78f)).coerceIn(0.08f, 0.95f)
                val ptColor = when {
                    pt.ridgeWeight > 0.78f -> Color(0xFF9BE7FF)
                    pt.isCerebellum -> Color(0xFF38BDF8)
                    else -> Color(0xFF0EA5E9)
                }
                drawCircle(
                    color = ptColor.copy(alpha = alpha),
                    radius = pt.size * zoom.coerceIn(0.75f, 1.55f),
                    center = Offset(sx, sy)
                )
            }

            // Project active memory nodes
            val currentNodes = visibleMemories.map { item ->
                val (sx, sy, depth) = project(item.brainX, item.brainY, item.brainZ)
                ProjectedMemoryNode(
                    item = item,
                    screenX = sx,
                    screenY = sy,
                    depth = depth,
                    radius = (11f + (1f - depth).coerceIn(0f, 1f) * 6f) * zoom.coerceIn(0.8f, 1.4f)
                )
            }
            projectedNodes = currentNodes

            // Draw glowing curved neural synapses connecting memory nodes
            if (currentNodes.size >= 2) {
                for (i in currentNodes.indices) {
                    val a = currentNodes[i]
                    val nextIndices = listOf(
                        (i + 1) % currentNodes.size,
                        (i + 2) % currentNodes.size,
                        (i + 3) % currentNodes.size
                    ).distinct()
                    for (j in nextIndices) {
                        if (j <= i && currentNodes.size <= 3) continue
                        val b = currentNodes[j]
                        val midX = (a.screenX + b.screenX) * 0.5f
                        val midY = (a.screenY + b.screenY) * 0.5f - (32f + (i % 3) * 18f)
                        val synColor = a.item.memoryCategory.color
                        val path = Path().apply {
                            moveTo(a.screenX, a.screenY)
                            quadraticBezierTo(midX, midY, b.screenX, b.screenY)
                        }
                        drawPath(
                            path = path,
                            color = synColor.copy(alpha = 0.34f),
                            style = Stroke(width = 1.8f, cap = StrokeCap.Round)
                        )
                        // Traveling light pulse along quadratic Bezier curve
                        val t = (pulsePhase + i * 0.27f + j * 0.13f) % 1f
                        val inv = 1f - t
                        val px = inv * inv * a.screenX + 2 * inv * t * midX + t * t * b.screenX
                        val py = inv * inv * a.screenY + 2 * inv * t * midY + t * t * b.screenY
                        drawCircle(
                            color = Color.White.copy(alpha = 0.9f),
                            radius = 3.2f,
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = synColor.copy(alpha = 0.55f),
                            radius = 7.5f,
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // Draw glowing memory nodes on top
            for (node in currentNodes.sortedByDescending { it.depth }) {
                val catColor = node.item.memoryCategory.color
                val isSelected = selectedNode?.id == node.item.id
                val pulseBoost = 1f + sin((pulsePhase * 2f * PI).toFloat() + node.item.id.hashCode() % 7) * 0.16f
                val r = node.radius * (if (isSelected) 1.35f else 1f) * pulseBoost

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(catColor.copy(alpha = 0.65f), Color.Transparent),
                        center = Offset(node.screenX, node.screenY),
                        radius = r * 2.5f
                    ),
                    center = Offset(node.screenX, node.screenY),
                    radius = r * 2.5f
                )
                drawCircle(
                    color = catColor.copy(alpha = 0.92f),
                    radius = r * 0.68f,
                    center = Offset(node.screenX, node.screenY)
                )
                drawCircle(
                    color = Color.White,
                    radius = r * 0.34f,
                    center = Offset(node.screenX, node.screenY)
                )
                if (isSelected) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = r * 1.15f,
                        center = Offset(node.screenX, node.screenY),
                        style = Stroke(width = 2.2f)
                    )
                }
            }
        }

        // 2. Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular Back Button
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xB3091628))
                    .border(1.dp, NeuralColors.GlassBorder, CircleShape)
                    .bounceClick(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(18.dp)) {
                    val m = size.height / 2f
                    drawLine(
                        color = Color.White,
                        start = Offset(size.width * 0.82f, m),
                        end = Offset(size.width * 0.18f, m),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(size.width * 0.45f, m - size.height * 0.28f),
                        end = Offset(size.width * 0.18f, m),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(size.width * 0.45f, m + size.height * 0.28f),
                        end = Offset(size.width * 0.18f, m),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NEURAL MEMORY",
                    color = NeuralColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp
                )
                Text(
                    text = "${memories.size} saved · ${if (isLiveSession) "live" else "offline"}",
                    color = NeuralColors.CyanGlow.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            // History / List view toggle chip
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xB3091628))
                    .border(1.dp, NeuralColors.GlassBorder, RoundedCornerShape(20.dp))
                    .clickable { showHistorySheet = !showHistorySheet }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (showHistorySheet) "3D Brain" else "History",
                    color = NeuralColors.CyanGlow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // 3. Floating Glass Legend Card (Top-Left)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 74.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xB8081426))
                .border(1.dp, NeuralColors.GlassBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MemoryCategory.entries.forEach { cat ->
                val active = selectedCategoryFilter == cat
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            selectedCategoryFilter = if (selectedCategoryFilter == cat) null else cat
                            selectedNode = null
                        }
                        .background(if (active) cat.color.copy(alpha = 0.16f) else Color.Transparent)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(cat.color)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${cat.label}  ${counts[cat] ?: 0}",
                        color = if (active) Color.White else cat.color,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // Storage badge (top right under header)
        Text(
            text = storageLabel,
            color = NeuralColors.TextMuted,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 18.dp, top = 76.dp)
        )

        // 4. Selected Memory Node Detail Card (above input bar)
        AnimatedVisibility(
            visible = selectedNode != null && !showHistorySheet,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 148.dp)
        ) {
            selectedNode?.let { item ->
                val cat = item.memoryCategory
                val formattedDate = remember(item.timestampMs) {
                    SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.US).format(Date(item.timestampMs))
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xE60B223C), Color(0xF0061426))))
                        .border(1.5.dp, cat.color.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(cat.color)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${cat.label} · ${item.regionName}",
                                color = cat.color,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "✕",
                            color = NeuralColors.TextSecondary,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .clickable { selectedNode = null }
                                .padding(horizontal = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = item.text,
                        color = NeuralColors.TextPrimary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "$formattedDate · ${item.sourceFile}",
                        color = NeuralColors.TextMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (!item.id.startsWith("chat_")) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF13263E))
                                .border(1.dp, NeuralColors.GlassBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    memoryStore.togglePin(item.id)
                                    selectedNode = memoryStore.memories.value.firstOrNull { it.id == item.id }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (cat == MemoryCategory.PINNED) "Unpin" else "Pin",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x33EF4444))
                                .border(1.dp, Color(0x88EF4444), RoundedCornerShape(12.dp))
                                .clickable {
                                    memoryStore.deleteMemory(item.id)
                                    selectedNode = null
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Delete",
                                color = Color(0xFFFCA5A5),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // 5. Full Memory & Conversation History Overlay
        AnimatedVisibility(
            visible = showHistorySheet,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 74.dp, bottom = 142.dp, start = 16.dp, end = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xF0061120))
                    .border(1.dp, NeuralColors.GlassBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "Saved Memories (${visibleMemories.size}) · $storageLabel",
                    color = NeuralColors.CyanGlow,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleMemories, key = { it.id }) { item ->
                        val cat = item.memoryCategory
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0C1D33))
                                .border(1.dp, cat.color.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedNode = item
                                    showHistorySheet = false
                                }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${cat.label} · ${item.regionName}",
                                    color = cat.color,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(item.timestampMs)),
                                    color = NeuralColors.TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.text,
                                color = NeuralColors.TextPrimary,
                                fontSize = 14.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (history.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Live Conversation History (${history.size})",
                                    color = NeuralColors.MagentaAccent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Clear",
                                    color = Color(0xFFFCA5A5),
                                    fontSize = 12.sp,
                                    modifier = Modifier.clickable { memoryStore.clearHistory() }
                                )
                            }
                        }
                        items(history.take(30), key = { it.id }) { entry ->
                            HistoryRow(entry)
                        }
                    }
                }
            }
        }

        // 6. Bottom Add-Memory Input Dock (single clean placeholder!)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xE6081426))
                .border(1.dp, NeuralColors.GlassBorder, RoundedCornerShape(26.dp))
                .padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0A1D2B))
                    .border(1.dp, Color(0xFF1F3D55), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = "Type something to remember...",
                        color = NeuralColors.TextSecondary.copy(alpha = 0.72f),
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    textStyle = TextStyle(
                        color = NeuralColors.TextPrimary,
                        fontSize = 15.sp
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(NeuralColors.CyanGlow),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (inputText.isNotBlank()) {
                                val created = memoryStore.addMemory(inputText, inputCategory)
                                inputText = ""
                                selectedNode = created
                                focusManager.clearFocus()
                            }
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF0E1D33))
                            .border(1.dp, inputCategory.color.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                            .clickable { categoryMenuOpen = true }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(inputCategory.color)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${inputCategory.label} ▾",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    DropdownMenu(
                        expanded = categoryMenuOpen,
                        onDismissRequest = { categoryMenuOpen = false },
                        modifier = Modifier.background(Color(0xFF0B1A2E))
                    ) {
                        MemoryCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(cat.color)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(cat.label, color = Color.White, fontSize = 14.sp)
                                    }
                                },
                                onClick = {
                                    inputCategory = cat
                                    categoryMenuOpen = false
                                }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(NeuralColors.PrimaryGradient)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (inputText.isNotBlank()) {
                                val created = memoryStore.addMemory(inputText, inputCategory)
                                inputText = ""
                                selectedNode = created
                                focusManager.clearFocus()
                            }
                        }
                        .padding(horizontal = 26.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+ Add",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(entry: ConversationEntry) {
    val isUser = entry.role.equals("user", ignoreCase = true)
    val accent = if (isUser) NeuralColors.CyanGlow else NeuralColors.MagentaAccent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF091729))
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(
            text = if (isUser) "YOU" else "JARVIS",
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = entry.text,
            color = NeuralColors.TextPrimary,
            fontSize = 13.sp
        )
    }
}
