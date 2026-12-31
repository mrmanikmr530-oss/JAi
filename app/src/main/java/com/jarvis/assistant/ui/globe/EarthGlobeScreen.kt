package com.jarvis.assistant.ui.globe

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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.audio.UiSoundPlayer
import com.jarvis.assistant.ui.theme.HudCutButton
import com.jarvis.assistant.ui.theme.HudCutCard
import com.jarvis.assistant.ui.theme.HudShapes
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class GlobeCity(
    val name: String,
    val region: String,
    val latDeg: Float,
    val lonDeg: Float,
    val utc: String,
    val webUrl: String? = null
)

private val globeCities = listOf(
    GlobeCity("Dhaka", "Bangladesh", 23.81f, 90.41f, "UTC+6", "https://bangladesh.gov.bd"),
    GlobeCity("Gov Office", "Bangladesh Portal", 23.73f, 90.40f, "UTC+6", "https://bangladesh.gov.bd"),
    GlobeCity("Playground", "Poki Games", 23.88f, 90.35f, "UTC+6", "https://poki.com"),
    GlobeCity("College", "Education Hub", 23.75f, 90.38f, "UTC+6", "https://en.wikipedia.org/wiki/Education"),
    GlobeCity("London", "United Kingdom", 51.51f, -0.13f, "UTC+0"),
    GlobeCity("New York", "USA", 40.71f, -74.01f, "UTC-5"),
    GlobeCity("Tokyo", "Japan", 35.68f, 139.65f, "UTC+9"),
    GlobeCity("Dubai", "UAE", 25.20f, 55.27f, "UTC+4"),
    GlobeCity("Singapore", "Singapore", 1.35f, 103.82f, "UTC+8"),
    GlobeCity("Sydney", "Australia", -33.87f, 151.21f, "UTC+10"),
    GlobeCity("Paris", "France", 48.86f, 2.35f, "UTC+1"),
    GlobeCity("Cairo", "Egypt", 30.04f, 31.24f, "UTC+2"),
    GlobeCity("Sao Paulo", "Brazil", -23.55f, -46.63f, "UTC-3")
)

private data class LatLon(val lat: Float, val lon: Float)

private fun buildContinentPoints(): List<LatLon> {
    val pts = mutableListOf<LatLon>()
    fun fillPolyBox(latMin: Int, latMax: Int, lonMin: Int, lonMax: Int, step: Int = 5) {
        var la = latMin
        while (la <= latMax) {
            var lo = lonMin
            while (lo <= lonMax) {
                pts.add(LatLon(la.toFloat(), lo.toFloat()))
                lo += step
            }
            la += step
        }
    }
    // North America
    fillPolyBox(45, 68, -140, -65, 6)
    fillPolyBox(25, 48, -125, -75, 5)
    fillPolyBox(14, 28, -108, -85, 5)
    // Greenland
    fillPolyBox(62, 78, -52, -22, 6)
    // South America
    fillPolyBox(-8, 10, -78, -36, 5)
    fillPolyBox(-28, -5, -70, -40, 5)
    fillPolyBox(-52, -26, -72, -55, 6)
    // Europe
    fillPolyBox(40, 58, -8, 28, 5)
    fillPolyBox(56, 70, 5, 32, 6)
    // Africa
    fillPolyBox(10, 34, -14, 34, 5)
    fillPolyBox(-12, 12, 10, 44, 5)
    fillPolyBox(-34, -10, 16, 36, 5)
    // Asia
    fillPolyBox(36, 68, 32, 140, 6)
    fillPolyBox(18, 38, 44, 122, 5)
    fillPolyBox(6, 28, 68, 106, 4)
    fillPolyBox(22, 42, 118, 142, 5)
    // Australia
    fillPolyBox(-36, -14, 116, 152, 5)
    // Antarctica
    fillPolyBox(-80, -68, -180, 180, 10)
    return pts
}

@Composable
fun EarthGlobeScreen(
    onBack: () -> Unit,
    onAskAtlas: (String) -> Unit = {},
    onOpenBrowserUrl: (String) -> Unit = {}
) {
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
    val textPrimary = if (isDark) Color(0xFFECFEFF) else Color(0xFF08202C)
    val textMuted = if (isDark) Color(0xFF8FB4C4) else Color(0xFF4B6D7D)

    val continents = remember { buildContinentPoints() }
    var yawDeg by remember { mutableFloatStateOf(-90.41f) }
    var pitchDeg by remember { mutableFloatStateOf(-23.81f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var autoSpin by remember { mutableStateOf(true) }
    var selectedCity by remember { mutableStateOf(globeCities.first()) }
    var targetYaw by remember { mutableStateOf<Float?>(null) }
    var targetPitch by remember { mutableStateOf<Float?>(null) }

    val inf = rememberInfiniteTransition(label = "globe_anim")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val orbitPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit"
    )

    LaunchedEffect(autoSpin, targetYaw, targetPitch) {
        while (true) {
            delay(16L)
            val ty = targetYaw
            val tp = targetPitch
            if (ty != null && tp != null) {
                val dy = ty - yawDeg
                val dp = tp - pitchDeg
                if (kotlin.math.abs(dy) < 0.35f && kotlin.math.abs(dp) < 0.35f) {
                    yawDeg = ty
                    pitchDeg = tp
                    targetYaw = null
                    targetPitch = null
                } else {
                    yawDeg += dy * 0.14f
                    pitchDeg += dp * 0.14f
                }
            } else if (autoSpin) {
                yawDeg = (yawDeg + 0.32f) % 360f
            }
        }
    }

    fun project(latDeg: Float, lonDeg: Float, radius: Float, cx: Float, cy: Float): Triple<Float, Float, Float> {
        val lat = latDeg * PI.toFloat() / 180f
        val lon = (lonDeg + yawDeg) * PI.toFloat() / 180f
        val x0 = cos(lat) * sin(lon)
        val y0 = sin(lat)
        val z0 = cos(lat) * cos(lon)

        val p = pitchDeg * PI.toFloat() / 180f
        val y1 = y0 * cos(p) - z0 * sin(p)
        val z1 = y0 * sin(p) + z0 * cos(p)

        return Triple(cx + x0 * radius, cy - y1 * radius, z1)
    }

    Box(modifier = Modifier.fillMaxSize().background(bgBrush)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("EARTH 3D GLOBE", fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, color = cyan)
                    Text("Drag to explore anywhere | Real-time HUD", fontSize = 11.sp, color = textMuted)
                }
                HudCutButton(
                    text = "Back",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = cardBorder,
                    textColor = textPrimary,
                    onClick = onBack
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(HudShapes.CardLarge)
                    .background(if (isDark) Color(0xCC020B12) else Color(0xE8E2F3F8))
                    .border(1.2.dp, cardBorder, HudShapes.CardLarge)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            autoSpin = false
                            targetYaw = null
                            targetPitch = null
                            yawDeg += dragAmount.x * 0.42f
                            pitchDeg = (pitchDeg + dragAmount.y * 0.36f).coerceIn(-80f, 80f)
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val baseR = minOf(size.width, size.height) * 0.36f
                    val r = (baseR * zoom).coerceIn(size.width * 0.20f, size.width * 0.56f)

                    // Deep starfield
                    for (s in 0 until 42) {
                        val sx = ((s * 97.3f + orbitPhase * 8f) % size.width)
                        val sy = ((s * 53.7f) % size.height)
                        val alpha = if (isDark) 0.16f + (s % 4) * 0.08f else 0.08f
                        drawCircle(cyan.copy(alpha = alpha), radius = if (s % 5 == 0) 2.0f else 1.1f, center = Offset(sx, sy))
                    }

                    // Outer atmospheric halo
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(cyan.copy(alpha = 0.28f + 0.08f * pulse), cyan.copy(alpha = 0.05f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = r * 1.48f
                        ),
                        radius = r * 1.48f,
                        center = Offset(cx, cy)
                    )

                    // Globe body ocean shader
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = if (isDark) listOf(Color(0xFF0A3950), Color(0xFF041C2B), Color(0xFF020C14))
                            else listOf(Color(0xFF38BDF8), Color(0xFF0369A1), Color(0xFF0C4A6E)),
                            center = Offset(cx - r * 0.28f, cy - r * 0.28f),
                            radius = r * 1.35f
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )

                    // Latitude wireframe rings
                    for (lat in -60..60 step 30) {
                        val path = Path()
                        var started = false
                        for (lon in -180..180 step 10) {
                            val (px, py, pz) = project(lat.toFloat(), lon.toFloat(), r, cx, cy)
                            if (pz > 0f) {
                                if (!started) { path.moveTo(px, py); started = true } else path.lineTo(px, py)
                            } else {
                                started = false
                            }
                        }
                        drawPath(path, cyan.copy(alpha = 0.20f), style = Stroke(0.9.dp.toPx()))
                    }

                    // Longitude wireframe arcs
                    for (lon in -180 until 180 step 30) {
                        val path = Path()
                        var started = false
                        for (lat in -90..90 step 8) {
                            val (px, py, pz) = project(lat.toFloat(), lon.toFloat(), r, cx, cy)
                            if (pz > 0f) {
                                if (!started) { path.moveTo(px, py); started = true } else path.lineTo(px, py)
                            } else {
                                started = false
                            }
                        }
                        drawPath(path, cyan.copy(alpha = 0.16f), style = Stroke(0.9.dp.toPx()))
                    }

                    // Continent landmass holographic nodes
                    continents.forEach { pt ->
                        val (px, py, pz) = project(pt.lat, pt.lon, r, cx, cy)
                        if (pz > -0.05f) {
                            val depth = ((pz + 0.05f) / 1.05f).coerceIn(0f, 1f)
                            drawCircle(
                                color = mint.copy(alpha = 0.28f + 0.62f * depth),
                                radius = (1.6f + 2.2f * depth) * zoom.coerceIn(0.8f, 1.3f),
                                center = Offset(px, py)
                            )
                        }
                    }

                    // Great-circle live data arc from Dhaka to selected city
                    val origin = globeCities.first()
                    if (selectedCity.name != origin.name) {
                        val (ox, oy, oz) = project(origin.latDeg, origin.lonDeg, r, cx, cy)
                        val (dx, dy, dz) = project(selectedCity.latDeg, selectedCity.lonDeg, r, cx, cy)
                        if (oz > -0.2f || dz > -0.2f) {
                            val midX = (ox + dx) / 2f
                            val midY = (oy + dy) / 2f - r * 0.26f
                            val arc = Path().apply {
                                moveTo(ox, oy)
                                quadraticTo(midX, midY, dx, dy)
                            }
                            drawPath(arc, gold.copy(alpha = 0.85f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }

                    // Pulsing city beacons
                    globeCities.forEach { city ->
                        val (px, py, pz) = project(city.latDeg, city.lonDeg, r, cx, cy)
                        if (pz > 0f) {
                            val isSel = city.name == selectedCity.name
                            val dotColor = if (isSel) gold else cyan
                            if (isSel) {
                                drawCircle(dotColor.copy(alpha = 0.35f * (1f - pulse)), r * 0.08f + r * 0.08f * pulse, Offset(px, py))
                            }
                            drawCircle(dotColor, if (isSel) 5.5.dp.toPx() else 3.2.dp.toPx(), Offset(px, py))
                            drawCircle(Color.White, if (isSel) 2.2.dp.toPx() else 1.2.dp.toPx(), Offset(px, py))
                        }
                    }

                    // Globe sharp cyan rim
                    drawCircle(cyan.copy(alpha = 0.85f), r, Offset(cx, cy), style = Stroke(1.6.dp.toPx()))

                    // Orbiting satellites
                    val orbA = r * 1.24f
                    val orbB = r * 0.42f
                    val sat1X = cx + cos(orbitPhase) * orbA
                    val sat1Y = cy + sin(orbitPhase) * orbB - r * 0.12f
                    drawOval(
                        color = cyan.copy(alpha = 0.28f),
                        topLeft = Offset(cx - orbA, cy - orbB - r * 0.12f),
                        size = androidx.compose.ui.geometry.Size(orbA * 2f, orbB * 2f),
                        style = Stroke(1.dp.toPx())
                    )
                    drawCircle(gold.copy(alpha = 0.4f), 9.dp.toPx(), Offset(sat1X, sat1Y))
                    drawCircle(gold, 3.2.dp.toPx(), Offset(sat1X, sat1Y))

                    val orb2Phase = -orbitPhase * 0.7f + 1.4f
                    val sat2X = cx + cos(orb2Phase) * (r * 1.18f)
                    val sat2Y = cy + sin(orb2Phase) * (r * 0.78f)
                    drawCircle(mint.copy(alpha = 0.35f), 7.dp.toPx(), Offset(sat2X, sat2Y))
                    drawCircle(mint, 2.8.dp.toPx(), Offset(sat2X, sat2Y))
                }

                // Live coordinate readout overlay
                HudCutCard(
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    shape = HudShapes.Chip,
                    background = cardBg.copy(alpha = 0.85f),
                    borderColor = cyan.copy(alpha = 0.7f)
                ) {
                    val latRead = -pitchDeg
                    val lonRead = -yawDeg % 360f
                    Text(
                        text = String.format(Locale.US, "LAT %.1f  LON %.1f  |  %.1fx", latRead, lonRead, zoom),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                // Zoom controls overlay
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HudCutButton(
                        text = "+",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = cyan,
                        textColor = cyan,
                        onClick = { zoom = (zoom + 0.2f).coerceAtMost(1.8f) }
                    )
                    HudCutButton(
                        text = "-",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = cardBorder,
                        textColor = textPrimary,
                        onClick = { zoom = (zoom - 0.2f).coerceAtLeast(0.65f) }
                    )
                }
            }

            // City selector chips
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                globeCities.forEach { city ->
                    val active = city.name == selectedCity.name
                    Box(
                        modifier = Modifier
                            .clip(HudShapes.Chip)
                            .background(if (active) cyan.copy(alpha = 0.22f) else cardBg)
                            .border(1.dp, if (active) cyan else cardBorder, HudShapes.Chip)
                            .clickable {
                                UiSoundPlayer.playClick()
                                selectedCity = city
                                autoSpin = false
                                targetYaw = -city.lonDeg
                                targetPitch = -city.latDeg
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = city.name,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) cyan else textPrimary
                        )
                    }
                }
            }

            // Selected city & controls card
            HudCutCard(modifier = Modifier.fillMaxWidth(), shape = HudShapes.CardMedium, background = cardBg, borderColor = cardBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${selectedCity.name}, ${selectedCity.region}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                        Text(
                            String.format(Locale.US, "%.2f N/S, %.2f E/W  |  %s", selectedCity.latDeg, selectedCity.lonDeg, selectedCity.utc),
                            fontSize = 11.sp,
                            color = textMuted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudCutButton(
                            text = if (autoSpin) "Spin ON" else "Spin OFF",
                            background = Brush.horizontalGradient(
                                if (autoSpin) listOf(mint.copy(alpha = 0.22f), mint.copy(alpha = 0.08f))
                                else listOf(cardBg, cardBg)
                            ),
                            borderColor = if (autoSpin) mint else cardBorder,
                            textColor = if (autoSpin) mint else textMuted,
                            onClick = { autoSpin = !autoSpin }
                        )
                        if (!selectedCity.webUrl.isNullOrBlank()) {
                            HudCutButton(
                                text = "Open",
                                background = Brush.horizontalGradient(listOf(gold.copy(alpha = 0.24f), gold.copy(alpha = 0.08f))),
                                borderColor = gold,
                                textColor = gold,
                                onClick = { onOpenBrowserUrl(selectedCity.webUrl!!) }
                            )
                        }
                        HudCutButton(
                            text = "Ask Atlas",
                            background = Brush.horizontalGradient(listOf(cyan.copy(alpha = 0.22f), cyan.copy(alpha = 0.08f))),
                            borderColor = cyan,
                            textColor = cyan,
                            onClick = { onAskAtlas("Give me key facts, current timezone (${selectedCity.utc}), and top landmarks of ${selectedCity.name}, ${selectedCity.region}.") }
                        )
                    }
                }
            }
        }
    }
}
