package com.jarvis.assistant.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.jarvis.assistant.audio.UiSoundPlayer
import com.jarvis.assistant.ui.orb.OrbState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class OverlayBubbleService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var bubbleView: RedEyeBubbleView? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val controller = JarvisController.getInstance(applicationContext)
        val sizePx = dpToPx(controller.prefs.getOverlaySizeDp())

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 260
        }

        val view = RedEyeBubbleView(this).apply {
            setOnTouchListener(createDragTouchListener(controller))
        }
        bubbleView = view

        runCatching {
            windowManager?.addView(view, params)
        }.onFailure {
            stopSelf()
            return
        }

        scope.launch {
            controller.orbState.collectLatest { state ->
                bubbleView?.orbState = state
            }
        }
        scope.launch {
            controller.audioLevel.collectLatest { level ->
                bubbleView?.audioLevel = level
            }
        }
        scope.launch {
            controller.prefs.overlaySizeDpFlow.collectLatest { newSizeDp ->
                val p = params ?: return@collectLatest
                val v = bubbleView ?: return@collectLatest
                val newPx = dpToPx(newSizeDp)
                if (p.width != newPx || p.height != newPx) {
                    p.width = newPx
                    p.height = newPx
                    runCatching { windowManager?.updateViewLayout(v, p) }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        bubbleView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        bubbleView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createDragTouchListener(controller: JarvisController): View.OnTouchListener {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        return View.OnTouchListener { view, event ->
            val p = params ?: return@OnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = p.x
                    initialY = p.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    p.x = initialX + dx
                    p.y = initialY + dy
                    runCatching { windowManager?.updateViewLayout(view, p) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        UiSoundPlayer.playClick()
                        controller.toggleManualSession()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt().coerceAtLeast(48)
    }

    private class RedEyeBubbleView(context: Context) : View(context) {
        @Volatile
        var orbState: OrbState = OrbState.STANDBY

        @Volatile
        var audioLevel: Float = 0f

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val rect = RectF()
        private val lidPath = Path()
        private var startMs = System.currentTimeMillis()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = min(w, h) * 0.44f

            val elapsed = (System.currentTimeMillis() - startMs) / 1000f
            val speed = when (orbState) {
                OrbState.SPEAKING -> 2.1f
                OrbState.LISTENING -> 1.5f
                OrbState.THINKING -> 2.8f
                OrbState.STANDBY -> 1.0f
            }
            val t = elapsed * speed
            val pulse = 0.5f + 0.5f * sin(t * 2.6f).toFloat()
            val liveBoost = audioLevel.coerceIn(0f, 1f) * 0.16f

            // Blink cycle every ~5.2s
            val blinkPhase = (elapsed % 5.2f)
            val blink = when {
                blinkPhase in 4.92f..5.04f -> ((blinkPhase - 4.92f) / 0.12f)
                blinkPhase in 5.04f..5.16f -> (1f - (blinkPhase - 5.04f) / 0.12f)
                else -> 0f
            }.coerceIn(0f, 0.92f)

            val crimson = if (orbState == OrbState.THINKING) Color.parseColor("#FF5A1F") else Color.parseColor("#FF1A1A")
            val deepRed = Color.parseColor("#8B0000")
            val darkBlack = Color.parseColor("#050000")

            // Outer fiery dark glow halo
            paint.style = Paint.Style.FILL
            paint.shader = RadialGradient(
                cx, cy, r * 1.15f,
                intArrayOf(
                    Color.argb((170 + (pulse * 55).toInt()).coerceIn(0, 255), 255, 20, 20),
                    Color.argb(120, 90, 0, 0),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.45f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r * 1.15f, paint)
            paint.shader = null

            // Pitch-black circular armored shell
            paint.color = darkBlack
            canvas.drawCircle(cx, cy, r * 0.96f, paint)

            // Outer spinning razor sawtooth crimson spikes
            val rotDeg = (t * 58f) % 360f
            paint.color = crimson
            val spikePath = Path()
            for (i in 0 until 12) {
                val a0 = (rotDeg + i * 30f) * (PI / 180.0)
                val aMid = (rotDeg + i * 30f + 13f) * (PI / 180.0)
                val a1 = (rotDeg + i * 30f + 26f) * (PI / 180.0)
                val rIn = r * 0.88f
                val rOut = r * (if (i % 2 == 0) 1.07f else 1.00f)
                spikePath.reset()
                spikePath.moveTo(cx + (cos(a0) * rIn).toFloat(), cy + (sin(a0) * rIn).toFloat())
                spikePath.lineTo(cx + (cos(aMid) * rOut).toFloat(), cy + (sin(aMid) * rOut).toFloat())
                spikePath.lineTo(cx + (cos(a1) * rIn).toFloat(), cy + (sin(a1) * rIn).toFloat())
                spikePath.close()
                canvas.drawPath(spikePath, paint)
            }

            // Fiery sclera almond / circular eye rim
            val eyeHalfW = r * 0.78f
            val openFactor = (1f - blink) * (0.86f + liveBoost * 0.5f)
            val eyeHalfH = r * 0.58f * openFactor.coerceAtLeast(0.06f)

            lidPath.reset()
            lidPath.moveTo(cx - eyeHalfW, cy)
            lidPath.quadTo(cx, cy - eyeHalfH * 1.42f, cx + eyeHalfW, cy)
            lidPath.quadTo(cx, cy + eyeHalfH * 1.42f, cx - eyeHalfW, cy)
            lidPath.close()

            canvas.save()
            canvas.clipPath(lidPath)

            // Dark blood sclera
            paint.shader = RadialGradient(
                cx, cy, eyeHalfW,
                intArrayOf(deepRed, Color.parseColor("#1A0000"), darkBlack),
                floatArrayOf(0.0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, eyeHalfW, paint)
            paint.shader = null

            // Radial iris fibers
            val irisR = r * (0.48f + pulse * 0.04f + liveBoost * 0.14f)
            paint.color = crimson
            paint.alpha = 70
            canvas.drawCircle(cx, cy, irisR * 1.08f, paint)
            paint.alpha = 255

            val fiberCount = 24
            strokePaint.strokeWidth = (r * 0.032f).coerceAtLeast(1.8f)
            for (i in 0 until fiberCount) {
                val ang = (i * (360f / fiberCount) + t * 22f) * (PI / 180.0)
                val rIn = irisR * 0.34f
                val rOut = irisR * (0.82f + 0.18f * sin((t * 4f + i * 1.3f).toDouble()).toFloat())
                strokePaint.color = if (i % 2 == 0) crimson else Color.parseColor("#FF6B6B")
                canvas.drawLine(
                    cx + (cos(ang) * rIn).toFloat(),
                    cy + (sin(ang) * rIn).toFloat(),
                    cx + (cos(ang) * rOut).toFloat(),
                    cy + (sin(ang) * rOut).toFloat(),
                    strokePaint
                )
            }

            // Terrifying vertical predator slit pupil
            val slitW = irisR * (0.16f + liveBoost * 0.12f).coerceIn(0.12f, 0.30f)
            val slitH = irisR * (0.76f + pulse * 0.08f)
            val slitPath = Path().apply {
                moveTo(cx, cy - slitH)
                quadTo(cx + slitW * 1.8f, cy, cx, cy + slitH)
                quadTo(cx - slitW * 1.8f, cy, cx, cy - slitH)
                close()
            }
            paint.color = Color.BLACK
            canvas.drawPath(slitPath, paint)
            strokePaint.color = Color.parseColor("#FF1A1A")
            strokePaint.strokeWidth = (r * 0.048f).coerceAtLeast(2.0f)
            canvas.drawPath(slitPath, strokePaint)

            // Razor hot core dot + glint
            paint.color = Color.parseColor("#FF2A2A")
            canvas.drawCircle(cx, cy, (irisR * 0.11f).coerceAtLeast(2f), paint)
            paint.color = Color.WHITE
            paint.alpha = 225
            canvas.drawCircle(cx - irisR * 0.28f, cy - irisR * 0.26f, (irisR * 0.10f).coerceAtLeast(1.8f), paint)
            paint.alpha = 255

            canvas.restore()

            // Glowing red eyelid outline
            strokePaint.color = crimson
            strokePaint.strokeWidth = (r * 0.06f).coerceAtLeast(2.5f)
            canvas.drawPath(lidPath, strokePaint)

            postInvalidateOnAnimation()
        }
    }

    companion object {
        const val ACTION_STOP = "com.jarvis.assistant.overlay.STOP"

        fun sync(context: Context, enabled: Boolean) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, OverlayBubbleService::class.java)
            if (enabled && Settings.canDrawOverlays(appCtx)) {
                runCatching { appCtx.startService(intent) }
            } else {
                runCatching { appCtx.stopService(intent) }
            }
        }
    }
}
