package com.jarvis.assistant

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.MemoryCategory
import com.jarvis.assistant.service.JarvisController
import com.jarvis.assistant.service.OverlayBubbleService
import com.jarvis.assistant.agents.AgentRole
import com.jarvis.assistant.agents.AgentTownManager
import com.jarvis.assistant.ui.agents.AgentTownScreen
import com.jarvis.assistant.ui.browser.AiBrowserScreen
import com.jarvis.assistant.ui.chat.ChatScreen
import com.jarvis.assistant.ui.files.AiFileManagerScreen
import com.jarvis.assistant.ui.globe.EarthGlobeScreen
import com.jarvis.assistant.ui.home.HomeScreen
import com.jarvis.assistant.ui.memory.NeuralMemoryScreen
import com.jarvis.assistant.ui.settings.AccessibilityExplainerView
import com.jarvis.assistant.ui.settings.ApiKeyEntryView
import com.jarvis.assistant.ui.settings.DevelopmentScreen
import com.jarvis.assistant.ui.settings.GitHubSettingsScreen
import com.jarvis.assistant.ui.settings.SettingsScreen
import com.jarvis.assistant.ui.settings.SupportScreen
import com.jarvis.assistant.ui.settings.VoicePickerScreen
import com.jarvis.assistant.ui.settings.WallpaperScreen
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.JarvisTypography
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.vision.CameraVisionScreen

class MainActivity : ComponentActivity() {

    private enum class Route {
        HOME,
        CHAT,
        SETTINGS,
        API_KEY,
        VOICE_PICKER,
        ACCESSIBILITY_EXPLAINER,
        NEURAL_MEMORY,
        CAMERA_VISION,
        SUPPORT,
        DEVELOPMENT,
        GITHUB_SETTINGS,
        GROQ_KEY,
        WALLPAPER,
        EARTH_GLOBE,
        AGENTS,
        AI_BROWSER,
        AI_FILE_MANAGER
    }

    private lateinit var controller: JarvisController
    private var showBatteryPrompt by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        controller.syncWakeWordServiceState()
        maybeShowBatteryPrompt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller = JarvisController.getInstance(applicationContext)
        requestStartupPermissions()

        setContent {
            val isDark by controller.prefs.isDarkThemeFlow.collectAsState()
            val orbState by controller.orbState.collectAsState()
            val audioLevel by controller.audioLevel.collectAsState()
            val hasApiKey by controller.prefs.hasApiKeyFlow.collectAsState()
            val maskedKey by controller.prefs.maskedApiKeyFlow.collectAsState()
            val maskedGroqKey by controller.prefs.groqKeyFlow.collectAsState()
            val chatProvider by controller.prefs.chatProviderFlow.collectAsState()
            val chatModel by controller.prefs.chatModelFlow.collectAsState()
            val selectedVoice by controller.prefs.voiceFlow.collectAsState()
            val wakeWordEnabled by controller.prefs.wakeWordEnabledFlow.collectAsState()
            val wallpaperType by controller.prefs.wallpaperTypeFlow.collectAsState()
            val wallpaperColor by controller.prefs.wallpaperColorFlow.collectAsState()
            val customWallpaperPath by controller.prefs.customWallpaperPathFlow.collectAsState()
            val selectedCharacter by controller.prefs.selectedCharacterFlow.collectAsState()
            val overlayEnabled by controller.prefs.overlayEnabledFlow.collectAsState()
            val overlaySizeDp by controller.prefs.overlaySizeDpFlow.collectAsState()
            val transientError by controller.transientError.collectAsState()
            val memories by controller.memoryStore.memories.collectAsState()
            val history by controller.memoryStore.history.collectAsState()
            val liveUserTranscript by controller.liveUserTranscript.collectAsState()
            val liveAssistantTranscript by controller.liveAssistantTranscript.collectAsState()
            val pendingBrowserUrl by controller.pendingBrowserUrl.collectAsState()
            val storageLabel by controller.memoryStore.storageLabel.collectAsState()
            val customSkills by controller.memoryStore.customSkills.collectAsState()
            var memoryInitialFilter by remember { mutableStateOf<MemoryCategory?>(null) }

            var route by remember { mutableStateOf(Route.HOME) }
            var browserInitialUrl by remember { mutableStateOf("https://www.google.com") }
            val agentManager = remember { AgentTownManager.getInstance(applicationContext) }

            LaunchedEffect(pendingBrowserUrl) {
                val url = pendingBrowserUrl
                if (!url.isNullOrBlank()) {
                    browserInitialUrl = url
                    controller.consumePendingBrowserUrl()
                    route = Route.AI_BROWSER
                }
            }

            BackHandler(enabled = route != Route.HOME) {
                route = when (route) {
                    Route.API_KEY, Route.GROQ_KEY, Route.VOICE_PICKER, Route.ACCESSIBILITY_EXPLAINER, Route.SUPPORT, Route.WALLPAPER, Route.GITHUB_SETTINGS -> Route.SETTINGS
                    Route.SETTINGS, Route.NEURAL_MEMORY, Route.CAMERA_VISION, Route.DEVELOPMENT, Route.CHAT, Route.EARTH_GLOBE, Route.AGENTS, Route.AI_BROWSER, Route.AI_FILE_MANAGER -> Route.HOME
                    Route.HOME -> Route.HOME
                }
            }

            JarvisTheme(isDark = isDark) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = route,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(240)) + slideInHorizontally(animationSpec = tween(240)) { it / 12 }) togetherWith
                                (fadeOut(animationSpec = tween(180)) + slideOutHorizontally(animationSpec = tween(180)) { -it / 12 })
                        },
                        label = "jarvis_nav"
                    ) { currentRoute ->
                        when (currentRoute) {
                            Route.HOME -> HomeScreen(
                                orbState = orbState,
                                audioLevel = audioLevel,
                                hasApiKey = hasApiKey,
                                transientError = transientError,
                                memoryCount = memories.size,
                                storageLabel = storageLabel,
                                wakeWordEnabled = wakeWordEnabled,
                                recentHistory = history,
                                liveUserTranscript = liveUserTranscript,
                                liveAssistantTranscript = liveAssistantTranscript,
                                onClearConversation = { controller.clearLiveTranscripts() },
                                onOrbTap = { controller.toggleManualSession() },
                                onOpenSettings = { route = Route.SETTINGS },
                                onOpenNeuralMemory = { filter ->
                                    memoryInitialFilter = filter
                                    route = Route.NEURAL_MEMORY
                                },
                                onOpenCameraVision = { route = Route.CAMERA_VISION },
                                onOpenDevelopment = { route = Route.DEVELOPMENT },
                                onOpenChat = { route = Route.CHAT },
                                onOpenEarthGlobe = { route = Route.EARTH_GLOBE },
                                onOpenAgents = { route = Route.AGENTS },
                                onOpenBrowser = {
                                    browserInitialUrl = "https://www.google.com"
                                    route = Route.AI_BROWSER
                                },
                                onOpenFileManager = { route = Route.AI_FILE_MANAGER },
                                onSubmitTask = { task -> controller.submitTaskText(task) },
                                customSkills = customSkills,
                                onSaveSkill = { title, content -> controller.memoryStore.saveCustomSkill(title, content) },
                                onReloadSkills = { controller.memoryStore.reloadSkills() },
                                wallpaperType = wallpaperType,
                                wallpaperColor = wallpaperColor,
                                customWallpaperPath = customWallpaperPath,
                                selectedCharacter = selectedCharacter
                            )

                            Route.CHAT -> ChatScreen(
                                apiKey = controller.prefs.getApiKey(),
                                groqApiKey = controller.prefs.getGroqApiKey(),
                                initialProvider = chatProvider,
                                initialModel = chatModel,
                                onChangeProvider = { p -> controller.prefs.setChatProvider(p) },
                                onChangeModel = { m -> controller.prefs.setChatModel(m) },
                                userName = controller.prefs.getUserName(),
                                onOpenDrawer = { route = Route.HOME },
                                onOpenVoiceHome = { route = Route.HOME },
                                onOpenSettings = { route = Route.SETTINGS },
                                onBack = { route = Route.HOME }
                            )

                            Route.CAMERA_VISION -> CameraVisionScreen(
                                orbState = orbState,
                                recentHistory = history,
                                onSendFrame = { frame -> controller.sendVideoFrame(frame) },
                                onEnsureLiveSession = { controller.ensureLiveSessionForVision() },
                                onToggleTalk = { controller.toggleManualSession() },
                                onBack = { route = Route.HOME }
                            )

                            Route.NEURAL_MEMORY -> NeuralMemoryScreen(
                                memoryStore = controller.memoryStore,
                                isLiveSession = orbState != com.jarvis.assistant.ui.orb.OrbState.STANDBY,
                                initialCategoryFilter = memoryInitialFilter,
                                onBack = { route = Route.HOME }
                            )

                            Route.SETTINGS -> SettingsScreen(
                                maskedApiKey = maskedKey,
                                maskedGroqKey = maskedGroqKey,
                                selectedVoice = selectedVoice,
                                wakeWordEnabled = wakeWordEnabled,
                                isDarkTheme = isDark,
                                wallpaperType = wallpaperType,
                                overlayEnabled = overlayEnabled,
                                overlaySizeDp = overlaySizeDp,
                                onBack = { route = Route.HOME },
                                onOpenApiKey = { route = Route.API_KEY },
                                onOpenGroqKey = { route = Route.GROQ_KEY },
                                onOpenGitHubSettings = { route = Route.GITHUB_SETTINGS },
                                onOpenVoicePicker = { route = Route.VOICE_PICKER },
                                onOpenWallpaper = { route = Route.WALLPAPER },
                                onOpenDevelopment = { route = Route.DEVELOPMENT },
                                onOpenEarthGlobe = { route = Route.EARTH_GLOBE },
                                onOpenAgents = { route = Route.AGENTS },
                                onOpenBrowser = {
                                    browserInitialUrl = "https://www.google.com"
                                    route = Route.AI_BROWSER
                                },
                                onOpenFileManager = { route = Route.AI_FILE_MANAGER },
                                onOpenChat = { route = Route.CHAT },
                                onOpenCameraVision = { route = Route.CAMERA_VISION },
                                onOpenNeuralMemory = {
                                    memoryInitialFilter = null
                                    route = Route.NEURAL_MEMORY
                                },
                                onToggleWakeWord = { enabled ->
                                    controller.prefs.setWakeWordEnabled(enabled)
                                    controller.syncWakeWordServiceState()
                                },
                                onToggleOverlay = { enabled ->
                                    controller.prefs.setOverlayEnabled(enabled)
                                    OverlayBubbleService.sync(applicationContext, enabled)
                                },
                                onChangeOverlaySize = { sizeDp ->
                                    controller.prefs.setOverlaySizeDp(sizeDp)
                                },
                                onToggleTheme = { dark ->
                                    controller.prefs.setDarkTheme(dark)
                                },
                                onOpenPhoneControlExplainer = {
                                    route = Route.ACCESSIBILITY_EXPLAINER
                                },
                                onOpenSupport = { route = Route.SUPPORT }
                            )

                            Route.WALLPAPER -> WallpaperScreen(
                                wallpaperType = wallpaperType,
                                wallpaperColor = wallpaperColor,
                                customWallpaperPath = customWallpaperPath,
                                selectedCharacter = selectedCharacter,
                                onSelectCharacter = { charId ->
                                    controller.prefs.setSelectedCharacter(charId)
                                },
                                onSelectColor = { argb ->
                                    controller.prefs.setWallpaperColor(argb)
                                    controller.prefs.setWallpaperType(com.jarvis.assistant.data.JarvisPreferences.WALLPAPER_COLOR)
                                },
                                onSelectCustomMedia = { type, localPath ->
                                    controller.prefs.setCustomWallpaperPath(localPath)
                                    controller.prefs.setWallpaperType(type)
                                },
                                onBack = { route = Route.SETTINGS }
                            )

                            Route.DEVELOPMENT -> DevelopmentScreen(
                                memoryCount = memories.size,
                                historyCount = history.size,
                                skillCount = customSkills.size,
                                storageLabel = storageLabel,
                                onReloadSkills = { controller.memoryStore.reloadSkills() },
                                onOpenSupport = { route = Route.SUPPORT },
                                onOpenNeuralMemory = {
                                    memoryInitialFilter = null
                                    route = Route.NEURAL_MEMORY
                                },
                                onOpenGitHubSettings = { route = Route.GITHUB_SETTINGS },
                                onBack = { route = Route.HOME }
                            )

                            Route.GITHUB_SETTINGS -> GitHubSettingsScreen(
                                onOpenBuilder = { route = Route.DEVELOPMENT },
                                onBack = { route = Route.SETTINGS }
                            )

                            Route.GROQ_KEY -> ApiKeyEntryView(
                                initialKey = controller.prefs.getGroqApiKey().orEmpty(),
                                isGroq = true,
                                onSave = { key ->
                                    controller.prefs.setGroqApiKey(key)
                                    route = Route.SETTINGS
                                },
                                onClear = {
                                    controller.prefs.clearGroqApiKey()
                                },
                                onCancel = { route = Route.SETTINGS }
                            )

                            Route.SUPPORT -> SupportScreen(
                                onBack = { route = Route.SETTINGS }
                            )

                            Route.API_KEY -> ApiKeyEntryView(
                                initialKey = controller.prefs.getApiKey().orEmpty(),
                                onSave = { key ->
                                    controller.prefs.setApiKey(key)
                                    route = Route.SETTINGS
                                },
                                onClear = {
                                    controller.prefs.clearApiKey()
                                },
                                onCancel = { route = Route.SETTINGS }
                            )

                            Route.VOICE_PICKER -> VoicePickerScreen(
                                prefs = controller.prefs,
                                selectedVoice = selectedVoice,
                                onSelectVoice = { voice -> controller.prefs.setVoice(voice) },
                                onBack = { route = Route.SETTINGS }
                            )

                            Route.ACCESSIBILITY_EXPLAINER -> AccessibilityExplainerView(
                                onBack = { route = Route.SETTINGS }
                            )

                            Route.EARTH_GLOBE -> EarthGlobeScreen(
                                onBack = { route = Route.HOME },
                                onAskAtlas = { prompt ->
                                    agentManager.dispatchTask(controller.prefs, prompt, AgentRole.ATLAS)
                                    route = Route.AGENTS
                                },
                                onOpenBrowserUrl = { url ->
                                    browserInitialUrl = url
                                    route = Route.AI_BROWSER
                                }
                            )

                            Route.AGENTS -> AgentTownScreen(
                                prefs = controller.prefs,
                                onBack = { route = Route.HOME },
                                onOpenBrowser = { url ->
                                    browserInitialUrl = url
                                    route = Route.AI_BROWSER
                                },
                                onOpenFiles = { route = Route.AI_FILE_MANAGER },
                                onOpenWorld = { route = Route.EARTH_GLOBE }
                            )

                            Route.AI_BROWSER -> AiBrowserScreen(
                                prefs = controller.prefs,
                                initialUrl = browserInitialUrl,
                                onBack = { route = Route.HOME },
                                onOpenAgents = { route = Route.AGENTS }
                            )

                            Route.AI_FILE_MANAGER -> AiFileManagerScreen(
                                onBack = { route = Route.HOME },
                                onAskBossWithFile = { prompt ->
                                    agentManager.dispatchTask(controller.prefs, prompt, AgentRole.BOSS)
                                    route = Route.AGENTS
                                }
                            )
                        }
                    }



                    if (showBatteryPrompt) {
                        BatteryExemptionOverlay(
                            onAllow = {
                                controller.prefs.markBatteryPromptShown()
                                showBatteryPrompt = false
                                openBatteryExemptionSettings()
                            },
                            onDismiss = {
                                controller.prefs.markBatteryPromptShown()
                                showBatteryPrompt = false
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        controller.syncWakeWordServiceState()
        OverlayBubbleService.sync(applicationContext, controller.prefs.isOverlayEnabled())
    }

    private fun requestStartupPermissions() {
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            controller.syncWakeWordServiceState()
            maybeShowBatteryPrompt()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun maybeShowBatteryPrompt() {
        if (!controller.prefs.isWakeWordEnabled() || controller.prefs.hasShownBatteryPrompt()) {
            return
        }
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            showBatteryPrompt = true
        } else {
            controller.prefs.markBatteryPromptShown()
        }
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryExemptionSettings() {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:$packageName")
        }
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
    }
}

@Composable
private fun BatteryExemptionOverlay(
    onAllow: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalJarvisPalette.current
    val onePx = with(LocalDensity.current) { 1.toDp() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background.copy(alpha = 0.88f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.background)
                .border(onePx, palette.divider)
                .padding(22.dp)
        ) {
            Text(
                text = "background wake word",
                style = JarvisTypography.statusMono,
                color = palette.primary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Allow unrestricted battery use so Jarvis can keep listening for \"hey jarvis\" when the screen is off.",
                style = JarvisTypography.bodyLight,
                color = palette.secondary
            )
            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "later",
                    style = JarvisTypography.statusMono,
                    color = palette.secondary,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
                Text(
                    text = "allow",
                    style = JarvisTypography.statusMono,
                    color = palette.primary,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onAllow
                        )
                        .padding(start = 12.dp, top = 6.dp, bottom = 6.dp)
                )
            }
        }
    }
}
