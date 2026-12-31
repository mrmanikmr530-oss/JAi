package com.jarvis.assistant.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.data.NeuralMemoryStore
import com.jarvis.assistant.live.LiveVoiceSession
import com.jarvis.assistant.tools.ToolDispatcher
import com.jarvis.assistant.ui.orb.OrbState
import com.jarvis.assistant.wake.WakeWordEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

/**
 * Serializes all microphone transitions so only WakeWordEngine OR LiveVoiceSession owns the mic.
 */
class JarvisController private constructor(context: Context) {

    private val appContext = context.applicationContext
    val prefs = JarvisPreferences(appContext)
    val memoryStore = NeuralMemoryStore.getInstance(appContext)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val micExecutor = Executors.newSingleThreadExecutor()

    private val wakeWordEngine = WakeWordEngine(appContext)
    private val _pendingBrowserUrl = MutableStateFlow<String?>(null)
    val pendingBrowserUrl: StateFlow<String?> = _pendingBrowserUrl.asStateFlow()

    private val _liveUserTranscript = MutableStateFlow("")
    val liveUserTranscript: StateFlow<String> = _liveUserTranscript.asStateFlow()

    private val _liveAssistantTranscript = MutableStateFlow("")
    val liveAssistantTranscript: StateFlow<String> = _liveAssistantTranscript.asStateFlow()

    fun clearLiveTranscripts() {
        _liveUserTranscript.value = ""
        _liveAssistantTranscript.value = ""
    }

    fun consumePendingBrowserUrl(): String? {
        val u = _pendingBrowserUrl.value
        _pendingBrowserUrl.value = null
        return u
    }

    private val toolDispatcher = ToolDispatcher(
        context = appContext,
        prefs = prefs,
        onVoiceSwitched = {
            activeSession?.requestVoiceReconnect()
        },
        onOpenAiBrowser = { url ->
            _pendingBrowserUrl.value = url
        },
        onAgentCompleted = { agentName, summary, success ->
            val badge = if (success) "$agentName finished task" else "$agentName hit an error"
            memoryStore.appendConversation("assistant", "[$badge] $summary")
            showTransientError(badge)
        }
    )

    private val _orbState = MutableStateFlow(OrbState.STANDBY)
    val orbState: StateFlow<OrbState> = _orbState.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _transientError = MutableStateFlow<String?>(null)
    val transientError: StateFlow<String?> = _transientError.asStateFlow()

    private val _phoneTaskRunning = MutableStateFlow(false)
    val phoneTaskRunning: StateFlow<Boolean> = _phoneTaskRunning.asStateFlow()

    @Volatile
    private var activeSession: LiveVoiceSession? = null
    private var errorClearJob: Job? = null

    fun syncWakeWordServiceState() {
        val shouldRun = prefs.isWakeWordEnabled() && hasRecordAudioPermission()
        if (shouldRun) {
            val intent = Intent(appContext, JarvisForegroundService::class.java)
            ContextCompat.startForegroundService(appContext, intent)
            ensureWakeListeningIfStandby()
        } else {
            stopWakeWordOnly()
            if (activeSession == null) {
                appContext.stopService(Intent(appContext, JarvisForegroundService::class.java))
            }
        }
    }

    fun ensureWakeListeningIfStandby() {
        micExecutor.execute {
            if (activeSession != null) return@execute
            if (!prefs.isWakeWordEnabled() || !hasRecordAudioPermission()) {
                wakeWordEngine.stopSync()
                return@execute
            }
            if (!wakeWordEngine.isRunning()) {
                wakeWordEngine.start(
                    onWakeDetected = { onWakePhraseDetected() },
                    onError = { err -> showTransientError(err) }
                )
            }
        }
    }

    fun stopWakeWordOnly() {
        micExecutor.execute {
            wakeWordEngine.stopSync()
        }
    }

    fun toggleManualSession() {
        micExecutor.execute {
            val running = activeSession
            if (running != null) {
                running.stop()
                return@execute
            }
            if (!hasRecordAudioPermission()) {
                showTransientError("mic permission needed")
                return@execute
            }
            if (prefs.getApiKey().isNullOrBlank()) {
                showTransientError("add your api key in settings")
                return@execute
            }
            wakeWordEngine.stopSync()
            startLiveSessionInternal()
        }
    }

    fun sendVideoFrame(jpegBytes: ByteArray) {
        activeSession?.sendVideoFrame(jpegBytes)
    }

    fun ensureLiveSessionForVision() {
        micExecutor.execute {
            if (activeSession != null) return@execute
            if (!hasRecordAudioPermission()) {
                showTransientError("mic permission needed")
                return@execute
            }
            if (prefs.getApiKey().isNullOrBlank()) {
                showTransientError("add your api key in settings")
                return@execute
            }
            wakeWordEngine.stopSync()
            startLiveSessionInternal()
        }
    }

    fun submitTaskText(task: String) {
        val clean = task.trim()
        if (clean.isEmpty()) return
        memoryStore.appendConversation("user", clean)
        micExecutor.execute {
            val running = activeSession
            if (running != null) {
                running.sendTaskText(clean)
                return@execute
            }
            if (!hasRecordAudioPermission()) {
                showTransientError("mic permission needed")
                return@execute
            }
            if (prefs.getApiKey().isNullOrBlank()) {
                showTransientError("add your api key in settings")
                return@execute
            }
            wakeWordEngine.stopSync()
            startLiveSessionInternal(initialTask = clean)
        }
    }

    fun cancelActiveTask() {
        toolDispatcher.cancel()
        _phoneTaskRunning.value = false
        JarvisForegroundService.updateNotificationState(appContext, taskRunning = false)
    }

    fun stopAll() {
        micExecutor.execute {
            activeSession?.stop()
            activeSession = null
            wakeWordEngine.stopSync()
            _orbState.value = OrbState.STANDBY
            _audioLevel.value = 0f
            _phoneTaskRunning.value = false
            _liveUserTranscript.value = ""
            _liveAssistantTranscript.value = "" 
        }
    }

    private fun onWakePhraseDetected() {
        micExecutor.execute {
            wakeWordEngine.stopSync()
            if (prefs.getApiKey().isNullOrBlank()) {
                showTransientError("add your api key in settings")
                if (prefs.isWakeWordEnabled() && hasRecordAudioPermission()) {
                    wakeWordEngine.start(
                        onWakeDetected = { onWakePhraseDetected() },
                        onError = { err -> showTransientError(err) }
                    )
                }
                return@execute
            }
            startLiveSessionInternal()
        }
    }

    private fun startLiveSessionInternal(initialTask: String? = null) {
        if (activeSession != null) return
        val session = LiveVoiceSession(
            context = appContext,
            prefs = prefs,
            toolDispatcher = toolDispatcher,
            onStateChanged = { state -> _orbState.value = state },
            onAudioLevel = { level -> _audioLevel.value = level },
            onPhoneTaskRunning = { running ->
                _phoneTaskRunning.value = running
                if (prefs.isWakeWordEnabled()) {
                    JarvisForegroundService.updateNotificationState(appContext, taskRunning = running)
                }
            },
            onError = { err -> showTransientError(err) },
            memoriesProvider = { memoryStore.buildMemorySummaryForPrompt() },
            skillsProvider = { memoryStore.buildSkillsSummaryForPrompt() },
            onTranscript = { role, text -> memoryStore.appendConversation(role, text) },
            onLiveTranscript = { role, fullText ->
                if (role == "user") _liveUserTranscript.value = fullText
                else _liveAssistantTranscript.value = fullText
            },
            initialTaskText = initialTask,
            onSessionFinished = { handleSessionFinished() }
        )
        activeSession = session
        session.start()
    }

    private fun handleSessionFinished() {
        micExecutor.execute {
            activeSession = null
            _orbState.value = OrbState.STANDBY
            _audioLevel.value = 0f
            _phoneTaskRunning.value = false
            if (prefs.isWakeWordEnabled() && hasRecordAudioPermission()) {
                JarvisForegroundService.updateNotificationState(appContext, taskRunning = false)
                wakeWordEngine.start(
                    onWakeDetected = { onWakePhraseDetected() },
                    onError = { err -> showTransientError(err) }
                )
            }
        }
    }

    private fun showTransientError(message: String) {
        scope.launch {
            errorClearJob?.cancel()
            _transientError.value = message.lowercase()
            errorClearJob = launch {
                delay(4_500L)
                _transientError.value = null
            }
        }
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        @Volatile
        private var instance: JarvisController? = null

        fun getInstance(context: Context): JarvisController {
            return instance ?: synchronized(this) {
                instance ?: JarvisController(context.applicationContext).also { instance = it }
            }
        }
    }
}
