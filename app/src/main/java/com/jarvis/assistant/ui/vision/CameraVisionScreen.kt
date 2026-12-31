package com.jarvis.assistant.ui.vision

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.ConversationEntry
import com.jarvis.assistant.ui.orb.OrbState
import com.jarvis.assistant.ui.theme.NeuralColors
import com.jarvis.assistant.ui.theme.bounceClick
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream

@SuppressLint("MissingPermission")
@Composable
fun CameraVisionScreen(
    orbState: OrbState,
    recentHistory: List<ConversationEntry>,
    onSendFrame: (ByteArray) -> Unit,
    onEnsureLiveSession: () -> Unit,
    onToggleTalk: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var useFrontCamera by remember { mutableStateOf(false) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var streamingActive by remember { mutableStateOf(true) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
        if (granted) onEnsureLiveSession()
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPerm) {
            permLauncher.launch(Manifest.permission.CAMERA)
        } else {
            onEnsureLiveSession()
        }
    }

    // Periodically capture compact JPEG frame from TextureView and stream to Gemini Live
    LaunchedEffect(hasCameraPerm, streamingActive, orbState, textureViewRef) {
        while (hasCameraPerm && streamingActive) {
            delay(1_400L)
            val tv = textureViewRef ?: continue
            if (!tv.isAvailable) continue
            try {
                val bmp = tv.bitmap ?: continue
                val maxW = 512
                val scale = if (bmp.width > maxW) maxW.toFloat() / bmp.width else 1f
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        bmp,
                        (bmp.width * scale).toInt().coerceAtLeast(1),
                        (bmp.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    bmp
                }
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 65, out)
                val bytes = out.toByteArray()
                if (scaled !== bmp) scaled.recycle()
                bmp.recycle()
                if (bytes.isNotEmpty() && orbState != OrbState.STANDBY) {
                    onSendFrame(bytes)
                }
            } catch (_: Throwable) {
                // Skip transient frame capture errors
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasCameraPerm) {
            Camera2Preview(
                useFrontCamera = useFrontCamera,
                onTextureReady = { tv -> textureViewRef = tv }
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Camera Access Needed",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Allow camera permission so Jarvis can see and understand what you show in real time.",
                    color = NeuralColors.TextSecondary,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(NeuralColors.PrimaryGradient)
                        .bounceClick { permLauncher.launch(Manifest.permission.CAMERA) }
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text("Grant Camera Permission", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Top Overlay Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0x99040D18))
                    .border(1.dp, NeuralColors.CyanGlow.copy(alpha = 0.55f), CircleShape)
                    .bounceClick(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Text("←", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xB3040D18))
                    .border(1.dp, NeuralColors.CyanGlow.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (orbState != OrbState.STANDBY && streamingActive) Color(0xFF22C55E)
                            else Color(0xFFFACC15)
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (orbState != OrbState.STANDBY) "LIVE VISION · ${orbState.name}" else "VISION READY",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0x99040D18))
                    .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                    .bounceClick { useFrontCamera = !useFrontCamera }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = if (useFrontCamera) "Rear" else "Front",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Bottom Live Caption + Voice Control Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xCC02060D), Color(0xEE02060D))
                    )
                )
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val latest = recentHistory.firstOrNull()
            if (latest != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xB8081628))
                        .border(1.dp, NeuralColors.CyanGlow.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "${if (latest.role == "user") "YOU" else "JARVIS"}: ${latest.text}",
                        color = Color.White,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(if (streamingActive) Color(0xB30F2942) else Color(0xB33B1D2A))
                        .border(1.dp, NeuralColors.CyanGlow.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                        .bounceClick { streamingActive = !streamingActive },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (streamingActive) "Pause Eye" else "Resume Eye",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(NeuralColors.PrimaryGradient)
                        .bounceClick(onClick = onToggleTalk),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (orbState != OrbState.STANDBY) "Stop Talking" else "Start Talking",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun Camera2Preview(
    useFrontCamera: Boolean,
    onTextureReady: (TextureView) -> Unit
) {
    val context = LocalContext.current
    val cameraManager = remember { context.getSystemService(Context.CAMERA_SERVICE) as CameraManager }
    var activeDevice by remember { mutableStateOf<CameraDevice?>(null) }
    var activeSession by remember { mutableStateOf<CameraCaptureSession?>(null) }
    var bgThread by remember { mutableStateOf<HandlerThread?>(null) }

    fun closeCamera() {
        runCatching { activeSession?.close() }
        activeSession = null
        runCatching { activeDevice?.close() }
        activeDevice = null
        runCatching { bgThread?.quitSafely() }
        bgThread = null
    }

    DisposableEffect(useFrontCamera) {
        onDispose { closeCamera() }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            TextureView(ctx).also { tv ->
                onTextureReady(tv)
                tv.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        openCameraInto(cameraManager, tv, useFrontCamera,
                            onOpened = { dev, sess, thread ->
                                activeDevice = dev
                                activeSession = sess
                                bgThread = thread
                            }
                        )
                    }
                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        closeCamera()
                        return true
                    }
                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                }
            }
        },
        update = { tv ->
            onTextureReady(tv)
        }
    )
}

@SuppressLint("MissingPermission")
private fun openCameraInto(
    cameraManager: CameraManager,
    textureView: TextureView,
    useFront: Boolean,
    onOpened: (CameraDevice, CameraCaptureSession?, HandlerThread) -> Unit
) {
    val desiredFacing = if (useFront) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
    val camId = cameraManager.cameraIdList.firstOrNull { id ->
        cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == desiredFacing
    } ?: cameraManager.cameraIdList.firstOrNull() ?: return

    val thread = HandlerThread("JarvisCameraThread").apply { start() }
    val handler = Handler(thread.looper)

    runCatching {
        cameraManager.openCamera(camId, object : CameraDevice.StateCallback() {
            override fun onOpened(camera: CameraDevice) {
                val st = textureView.surfaceTexture ?: return
                st.setDefaultBufferSize(640, 480)
                val surface = Surface(st)
                val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                    addTarget(surface)
                    set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                }
                @Suppress("DEPRECATION")
                camera.createCaptureSession(
                    listOf(surface),
                    object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(session: CameraCaptureSession) {
                            runCatching {
                                session.setRepeatingRequest(req.build(), null, handler)
                            }
                            onOpened(camera, session, thread)
                        }
                        override fun onConfigureFailed(session: CameraCaptureSession) {
                            onOpened(camera, null, thread)
                        }
                    },
                    handler
                )
            }
            override fun onDisconnected(camera: CameraDevice) {
                camera.close()
                thread.quitSafely()
            }
            override fun onError(camera: CameraDevice, error: Int) {
                camera.close()
                thread.quitSafely()
            }
        }, handler)
    }
}
