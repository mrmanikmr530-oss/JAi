package com.jarvis.assistant.agents

import android.content.Context
import android.webkit.URLUtil
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.ui.files.AiFileStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AgentStatus { IDLE, WORKING, DONE, ERROR }

enum class AgentRole(
    val agentId: String,
    val displayName: String,
    val title: String,
    val accentHex: Long,
    val systemPrompt: String
) {
    BOSS(
        "boss",
        "Jarvis",
        "Master Boss / Orchestrator",
        0xFF22D3EEL,
        "You are Jarvis, the Boss orchestrator commanding 6 specialist AI agents (Atlas, Nova, Aria, Echo, Sentinel, Vega). Be crisp, decisive, and action-oriented."
    ),
    ATLAS(
        "atlas",
        "Atlas",
        "Web Browser & Research",
        0xFF38BDF8L,
        "You are Atlas, the Web Browser & Research specialist. Summarize information clearly, extract actionable points, and provide clean URLs when helpful."
    ),
    NOVA(
        "nova",
        "Nova",
        "Pro Coding & APK Builder",
        0xFF34D399L,
        "You are Nova, a principal full-stack & Android Kotlin/Compose software engineer. Remember all prior code history provided to you, maintain architectural consistency, handle edge cases, and output clean, production-grade, complete code without placeholders or ellipses."
    ),
    ARIA(
        "aria",
        "Aria",
        "Files & Downloads Manager",
        0xFFFBBF24L,
        "You are Aria, the AI File & Download Manager specialist. Organize, download, save, and summarize files inside Documents/Jarvis/ (especially Downloads/)."
    ),
    ECHO(
        "echo",
        "Echo",
        "Notes & Communication",
        0xFFA78BFA.toLong(),
        "You are Echo, the Notes & Communication specialist. Draft clear messages, emails, checklists, and concise notes."
    ),
    SENTINEL(
        "sentinel",
        "Sentinel",
        "System & Automation",
        0xFFF43F5EL,
        "You are Sentinel, the System & Automation specialist. Audit workflows, permissions, wake-word, performance, and security."
    ),
    VEGA(
        "vega",
        "Vega",
        "Vision & Data Analyst",
        0xFFFB923CL,
        "You are Vega, the Vision & Analytics specialist. Turn raw data, pages, or visual observations into structured insights."
    )
}

data class AgentState(
    val role: AgentRole,
    val status: AgentStatus = AgentStatus.IDLE,
    val progress: Float = 0f,
    val currentTask: String = "",
    val lastOutput: String = "",
    val completedCount: Int = 0
)

data class AgentTaskRecord(
    val id: String,
    val role: AgentRole,
    val prompt: String,
    val output: String,
    val savedFilePath: String,
    val timestamp: String,
    val success: Boolean
)

class AgentTownManager private constructor(private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dateFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val fileFmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())

    private val _agents = MutableStateFlow(
        AgentRole.entries.filter { it != AgentRole.BOSS }.map { AgentState(role = it) }
    )
    val agents: StateFlow<List<AgentState>> = _agents.asStateFlow()

    private val _history = MutableStateFlow<List<AgentTaskRecord>>(emptyList())
    val history: StateFlow<List<AgentTaskRecord>> = _history.asStateFlow()

    private val _bossNotification = MutableStateFlow<String?>(null)
    val bossNotification: StateFlow<String?> = _bossNotification.asStateFlow()

    private val _lastDispatchedRole = MutableStateFlow<AgentRole?>(null)
    val lastDispatchedRole: StateFlow<AgentRole?> = _lastDispatchedRole.asStateFlow()

    private fun novaHistoryFile(): File {
        val dir = File(AiFileStorage.getRootDir(appContext), "AgentLogs").apply { mkdirs() }
        return File(dir, "nova_history.json")
    }

    private fun loadNovaHistory(): JSONArray {
        val f = novaHistoryFile()
        if (!f.exists()) return JSONArray()
        return runCatching { JSONArray(f.readText(Charsets.UTF_8)) }.getOrDefault(JSONArray())
    }

    private fun appendNovaHistory(prompt: String, output: String) {
        runCatching {
            val arr = loadNovaHistory()
            arr.put(JSONObject().apply {
                put("time", dateFmt.format(Date()))
                put("prompt", prompt.take(600))
                put("output", output.take(1800))
            })
            val trimmed = JSONArray()
            val start = (arr.length() - 8).coerceAtLeast(0)
            for (i in start until arr.length()) {
                trimmed.put(arr.getJSONObject(i))
            }
            novaHistoryFile().writeText(trimmed.toString(2), Charsets.UTF_8)
        }
    }

    private fun buildNovaMemoryContext(): String {
        val arr = loadNovaHistory()
        if (arr.length() == 0) return ""
        val sb = StringBuilder("\n\nPREVIOUS NOVA CODING MEMORY:\n")
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            sb.append("- [${item.optString("time")}] Request: ${item.optString("prompt")}\n")
            sb.append("  Summary/Code: ${item.optString("output").take(450)}\n")
        }
        return sb.toString()
    }

    private fun downloadUrlToDownloads(rawUrl: String): Result<File> {
        return runCatching {
            val conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20000
                readTimeout = 60000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android; Jarvis AI Browser)")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("HTTP $code downloading $rawUrl")
            }
            val contentDisp = conn.getHeaderField("Content-Disposition")
            val mime = conn.contentType
            val guess = URLUtil.guessFileName(rawUrl, contentDisp, mime)
            val safeName = guess.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "aria_dl_${fileFmt.format(Date())}" }
            val dir = File(AiFileStorage.getRootDir(appContext), "Downloads").apply { mkdirs() }
            val target = File(dir, safeName)
            conn.inputStream.use { inp ->
                FileOutputStream(target).use { out -> inp.copyTo(out) }
            }
            conn.disconnect()
            target
        }
    }

    fun dismissNotification() {
        _bossNotification.value = null
    }

    fun pickBestAgent(task: String): AgentRole {
        val q = task.lowercase(Locale.ROOT)
        return when {
            listOf("download", "ডাউনলোড", "file", "folder", "storage", "save", "zip", "dir", "document", "read", "ফাইল", "ফোল্ডার", "স্টোরেজ").any { q.contains(it) } -> AgentRole.ARIA
            listOf("http", "www", "web", "browser", "search", "google", "site", "url", "page", "research", "news", "খোঁজ", "ব্রাউজ").any { q.contains(it) } -> AgentRole.ATLAS
            listOf("code", "kotlin", "apk", "build", "bug", "error", "gradle", "html", "python", "app", "script", "কোড", "বিল্ড").any { q.contains(it) } -> AgentRole.NOVA
            listOf("note", "email", "message", "sms", "whatsapp", "draft", "reply", "write", "নোট", "মেসেজ", "ইমেইল").any { q.contains(it) } -> AgentRole.ECHO
            listOf("system", "battery", "security", "check", "audit", "permission", "wake", "status", "সিস্টেম", "সিকিউরিটি").any { q.contains(it) } -> AgentRole.SENTINEL
            listOf("data", "analyze", "report", "table", "chart", "vision", "image", "camera", "ডাটা", "রিপোর্ট", "ক্যামেরা").any { q.contains(it) } -> AgentRole.VEGA
            else -> AgentRole.ATLAS
        }
    }

    fun dispatchTask(
        prefs: JarvisPreferences,
        task: String,
        targetRole: AgentRole? = null,
        onComplete: ((AgentTaskRecord) -> Unit)? = null
    ) {
        val cleanTask = task.trim()
        if (cleanTask.isEmpty()) return

        val assigned = if (targetRole == null || targetRole == AgentRole.BOSS) pickBestAgent(cleanTask) else targetRole
        _lastDispatchedRole.value = assigned
        _bossNotification.value = "Boss assigned task to ${assigned.displayName} (${assigned.title})"

        updateAgent(assigned) {
            it.copy(status = AgentStatus.WORKING, progress = 0.18f, currentTask = cleanTask)
        }

        scope.launch {
            delay(200)
            updateAgent(assigned) { it.copy(progress = 0.40f) }

            // Real direct download handling for Aria when task contains a URL
            var directDownloadNote = ""
            if (assigned == AgentRole.ARIA) {
                val urlMatch = Regex("https?://[^\\s)\"']+").find(cleanTask)?.value
                if (urlMatch != null) {
                    val dl = downloadUrlToDownloads(urlMatch)
                    directDownloadNote = dl.fold(
                        onSuccess = { f -> "Downloaded ${f.name} (${AiFileStorage.formatSize(f.length())}) directly into Documents/Jarvis/Downloads/${f.name}." },
                        onFailure = { e -> "Direct download failed for $urlMatch: ${e.message}" }
                    )
                }
            }

            val contextExtra = when (assigned) {
                AgentRole.ARIA -> "\n\nCurrent Documents/Jarvis/ workspace:\n${AiFileStorage.listWorkspaceSummary(appContext)}" +
                    if (directDownloadNote.isNotEmpty()) "\n\nDownload result: $directDownloadNote" else ""
                AgentRole.NOVA -> buildNovaMemoryContext()
                else -> ""
            }

            val result = if (assigned == AgentRole.ARIA && directDownloadNote.startsWith("Downloaded")) {
                Result.success(directDownloadNote)
            } else {
                callActiveAi(prefs, assigned.systemPrompt, cleanTask + contextExtra)
            }

            updateAgent(assigned) { it.copy(progress = 0.85f) }

            val ok = result.isSuccess
            val outputText = result.getOrElse { err ->
                "Task execution failed: ${err.message ?: "Check API key in Settings."}"
            }

            val logFileName = "${assigned.agentId}_${fileFmt.format(Date())}.txt"
            val savedFile = AiFileStorage.saveTextFile(
                appContext,
                "AgentLogs",
                logFileName,
                "AGENT: ${assigned.displayName} (${assigned.title})\nTIME: ${dateFmt.format(Date())}\nTASK:\n$cleanTask\n\nRESULT:\n$outputText"
            )

            if (assigned == AgentRole.ECHO && ok) {
                AiFileStorage.saveTextFile(appContext, "Notes", "note_${fileFmt.format(Date())}.txt", outputText)
            } else if (assigned == AgentRole.NOVA && ok) {
                appendNovaHistory(cleanTask, outputText)
                if (outputText.contains("<html", ignoreCase = true)) {
                    val match = Regex("(?is)(<!doctype html.*</html>|<html.*</html>)").find(outputText)
                    if (match != null) {
                        AiFileStorage.saveTextFile(appContext, "Html", "nova_${fileFmt.format(Date())}.html", match.value)
                    }
                } else if (outputText.contains("```")) {
                    AiFileStorage.saveTextFile(appContext, "Projects", "nova_code_${fileFmt.format(Date())}.md", outputText)
                }
            }

            val record = AgentTaskRecord(
                id = "${System.currentTimeMillis()}",
                role = assigned,
                prompt = cleanTask,
                output = outputText,
                savedFilePath = savedFile.name,
                timestamp = dateFmt.format(Date()),
                success = ok
            )

            _history.update { listOf(record) + it.take(49) }
            updateAgent(assigned) {
                it.copy(
                    status = if (ok) AgentStatus.DONE else AgentStatus.ERROR,
                    progress = 1f,
                    lastOutput = outputText,
                    completedCount = if (ok) it.completedCount + 1 else it.completedCount
                )
            }

            _bossNotification.value = if (ok) {
                "${assigned.displayName} finished task & saved ${savedFile.name}"
            } else {
                "${assigned.displayName} encountered an error. Check Settings API key."
            }

            withContext(Dispatchers.Main) {
                onComplete?.invoke(record)
            }
        }
    }

    private fun updateAgent(role: AgentRole, transform: (AgentState) -> AgentState) {
        _agents.update { list ->
            list.map { if (it.role == role) transform(it) else it }
        }
    }

    private fun callActiveAi(prefs: JarvisPreferences, systemPrompt: String, userPrompt: String): Result<String> {
        val provider = prefs.getChatProvider()
        val groqKey = prefs.getGroqApiKey().orEmpty().trim()
        val geminiKey = prefs.getApiKey().orEmpty().trim()

        return when {
            provider == JarvisPreferences.PROVIDER_GROQ && groqKey.isNotEmpty() -> {
                val model = prefs.getChatModel().ifBlank { JarvisPreferences.DEFAULT_GROQ_MODEL }
                callGroq(groqKey, model, systemPrompt, userPrompt)
            }
            geminiKey.isNotEmpty() -> {
                val model = if (provider == JarvisPreferences.PROVIDER_GEMINI) prefs.getChatModel().ifBlank { "gemini-2.5-flash" } else "gemini-2.5-flash"
                callGemini(geminiKey, model, systemPrompt, userPrompt)
            }
            groqKey.isNotEmpty() -> {
                callGroq(groqKey, JarvisPreferences.DEFAULT_GROQ_MODEL, systemPrompt, userPrompt)
            }
            else -> Result.failure(IllegalStateException("No Groq or Gemini API key configured in Settings."))
        }
    }

    private fun callGroq(apiKey: String, model: String, systemPrompt: String, userPrompt: String): Result<String> {
        return runCatching {
            val conn = (URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 45000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json")
            }
            val body = JSONObject().apply {
                put("model", model)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", systemPrompt))
                    put(JSONObject().put("role", "user").put("content", userPrompt))
                })
                put("temperature", 0.4)
            }
            OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            conn.disconnect()
            if (code !in 200..299) throw IllegalStateException("Groq HTTP $code: ${resp.take(180)}")
            val json = JSONObject(resp)
            json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
        }
    }

    private fun callGemini(apiKey: String, model: String, systemPrompt: String, userPrompt: String): Result<String> {
        return runCatching {
            val safeModel = if (model.startsWith("gemini-")) model else "gemini-2.5-flash"
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent?key=$apiKey"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 45000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val body = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().put("role", "user").put("parts", JSONArray().put(
                        JSONObject().put("text", "$systemPrompt\n\nTask:\n$userPrompt")
                    )))
                })
            }
            OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            conn.disconnect()
            if (code !in 200..299) throw IllegalStateException("Gemini HTTP $code: ${resp.take(180)}")
            val json = JSONObject(resp)
            json.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
        }
    }

    companion object {
        @Volatile
        private var instance: AgentTownManager? = null

        fun getInstance(context: Context): AgentTownManager {
            return instance ?: synchronized(this) {
                instance ?: AgentTownManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
