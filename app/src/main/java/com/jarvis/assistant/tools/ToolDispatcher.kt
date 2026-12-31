package com.jarvis.assistant.tools

import android.content.Context
import com.google.gson.JsonObject
import com.jarvis.assistant.data.JarvisConstants
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.data.MemoryCategory
import com.jarvis.assistant.agents.AgentRole
import com.jarvis.assistant.agents.AgentTownManager
import com.jarvis.assistant.data.NeuralMemoryStore
import com.jarvis.assistant.ui.files.AiFileStorage
import java.net.URLEncoder
import java.util.ArrayDeque
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Dispatches all 16 tools with safety guards, 25-step budget, 3-repeat stuck check,
 * 5s timeout, cancel flag, and a 50-entry in-memory audit log (never logging typed text or keys).
 */
class ToolDispatcher(
    context: Context,
    private val prefs: JarvisPreferences,
    private val onVoiceSwitched: (String) -> Unit,
    private val onOpenAiBrowser: (String) -> Unit = {},
    private val onAgentCompleted: (agentName: String, summary: String, success: Boolean) -> Unit = { _, _, _ -> }
) {

    data class AuditEntry(val timestampMs: Long, val tool: String, val ok: Boolean)

    private val screenInspector = ScreenInspector(context.applicationContext)
    private val directTools = DirectTools(context.applicationContext)
    private val appContext = context.applicationContext
    private val memoryStore = NeuralMemoryStore.getInstance(appContext)
    private val agentManager = AgentTownManager.getInstance(appContext)
    private val executor = Executors.newSingleThreadExecutor()

    private val cancelled = AtomicBoolean(false)
    private var stepsUsed = 0
    private var lastActionSignature = ""
    private var repeatCount = 0

    private val auditLog = ArrayDeque<AuditEntry>(MAX_AUDIT_ENTRIES)

    fun resetTaskState() {
        cancelled.set(false)
        stepsUsed = 0
        lastActionSignature = ""
        repeatCount = 0
    }

    fun cancel() {
        cancelled.set(true)
    }

    fun isPhoneTaskTool(name: String): Boolean {
        return name in setOf(
            "inspect_screen", "tap", "type_text", "scroll", "press_key", "wait",
            "open_app", "open_url", "call_contact"
        )
    }

    fun dispatch(name: String, args: JsonObject): JsonObject {
        if (cancelled.get()) {
            return recordAndReturn(name, fail("cancelled", "Stopped by user."))
        }

        if (name != "task_done" && stepsUsed >= MAX_STEPS) {
            return recordAndReturn(
                name,
                fail("step_limit", "Reached the 25-step task budget. Tell the user where you stopped.")
            )
        }

        val actionSig = buildRepeatSignature(name, args)
        if (actionSig == lastActionSignature && name != "wait" && name != "inspect_screen") {
            repeatCount++
            if (repeatCount >= 3) {
                return recordAndReturn(
                    name,
                    fail("stuck", "Repeated the same action 3 times. Try something else or ask the user.")
                )
            }
        } else {
            lastActionSignature = actionSig
            repeatCount = 1
        }

        if (name != "task_done") {
            stepsUsed++
        }

        val future = executor.submit(Callable { executeTool(name, args) })
        val result = try {
            future.get(TOOL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        } catch (_: TimeoutException) {
            future.cancel(true)
            fail("timeout", "Tool '$name' timed out after 5 seconds.")
        } catch (t: Throwable) {
            fail("tool_error", t.message ?: "Tool execution failed.")
        }

        return recordAndReturn(name, result)
    }

    fun getAuditSnapshot(): List<AuditEntry> = synchronized(auditLog) { auditLog.toList() }

    private fun executeTool(name: String, args: JsonObject): JsonObject {
        return when (name) {
            "inspect_screen" -> screenInspector.inspect()
            "tap" -> screenInspector.tap(
                number = args.int("number"),
                label = args.str("label"),
                mode = args.str("mode", "tap"),
                userConfirmed = args.bool("user_confirmed", false)
            )
            "type_text" -> screenInspector.typeText(
                number = args.int("number"),
                label = args.str("label"),
                text = args.str("text"),
                submit = args.bool("submit", false),
                clearFirst = args.bool("clear_first", false)
            )
            "scroll" -> screenInspector.scroll(
                direction = args.str("direction", "down"),
                amount = args.str("amount", "step")
            )
            "press_key" -> screenInspector.pressKey(args.str("key"))
            "wait" -> screenInspector.waitAndInspect(args.long("ms", 800L))

            "open_app" -> directTools.openApp(args.str("app_name"))
            "open_url" -> handleOpenAiBrowser(args.str("url"), "")
            "media_control" -> directTools.mediaControl(args.str("action"))
            "set_volume" -> directTools.setVolume(
                percent = if (args.has("percent") && !args.get("percent").isJsonNull) args.int("percent") else null,
                direction = if (args.has("direction") && !args.get("direction").isJsonNull) args.str("direction") else null
            )
            "set_flashlight" -> directTools.setFlashlight(args.bool("on", false))
            "set_alarm" -> directTools.setAlarm(
                hour = args.int("hour", -1),
                minute = args.int("minute", -1),
                label = args.str("label").ifBlank { null }
            )
            "set_timer" -> directTools.setTimer(
                seconds = args.int("seconds", -1),
                label = args.str("label").ifBlank { null }
            )
            "call_contact" -> directTools.callContact(
                name = args.str("name"),
                userConfirmed = args.bool("user_confirmed", false)
            )
            "set_voice" -> handleSetVoice(args.str("name"))
            "save_memory" -> handleSaveMemory(args.str("text"), args.str("category", "Pinned"))
            "search_memory" -> handleSearchMemory(args.str("query", ""))
            "save_html_file" -> handleSaveHtmlFile(args.str("filename"), args.str("html_content"))
            "delegate_to_agent" -> handleDelegateToAgent(args.str("agent", "auto"), args.str("task"))
            "open_ai_browser" -> handleOpenAiBrowser(args.str("url", ""), args.str("query", ""))
            "create_ai_file" -> handleCreateAiFile(args.str("folder", "Notes"), args.str("filename"), args.str("content"))
            "list_ai_files" -> handleListAiFiles()
            "task_done" -> {
                val summary = args.str("summary")
                resetTaskState()
                JsonObject().apply {
                    addProperty("ok", true)
                    addProperty("summary", summary)
                }
            }
            else -> fail("unknown_tool", "Unknown tool: $name")
        }
    }

    private fun handleDelegateToAgent(agentRaw: String, task: String): JsonObject {
        if (task.isBlank()) {
            return fail("empty_task", "Task description cannot be empty.")
        }
        val key = agentRaw.trim().lowercase()
        val targetRole = when (key) {
            "atlas", "web", "browser", "research" -> AgentRole.ATLAS
            "nova", "code", "apk", "builder", "html" -> AgentRole.NOVA
            "aria", "file", "files", "storage" -> AgentRole.ARIA
            "echo", "note", "notes", "message" -> AgentRole.ECHO
            "sentinel", "system", "security" -> AgentRole.SENTINEL
            "vega", "data", "vision" -> AgentRole.VEGA
            else -> AgentRole.BOSS // auto-select best agent
        }
        val chosen = if (targetRole == AgentRole.BOSS) agentManager.pickBestAgent(task) else targetRole
        agentManager.dispatchTask(
            prefs = prefs,
            task = task,
            targetRole = chosen,
            onComplete = { rec ->
                onAgentCompleted(rec.role.displayName, rec.output.take(400), rec.success)
            }
        )
        return JsonObject().apply {
            addProperty("ok", true)
            addProperty("agent", chosen.displayName)
            addProperty("role", chosen.title)
            addProperty("message", "Assigned task to ${chosen.displayName} (${chosen.title}). The user will be notified as soon as it finishes.")
        }
    }

    private fun handleOpenAiBrowser(rawUrl: String, query: String): JsonObject {
        val targetUrl = when {
            rawUrl.trim().startsWith("http://") || rawUrl.trim().startsWith("https://") -> rawUrl.trim()
            rawUrl.trim().contains(".") && !rawUrl.trim().contains(" ") -> "https://${rawUrl.trim()}"
            query.isNotBlank() -> "https://www.google.com/search?q=${URLEncoder.encode(query.trim(), "UTF-8")}"
            rawUrl.isNotBlank() -> "https://www.google.com/search?q=${URLEncoder.encode(rawUrl.trim(), "UTF-8")}"
            else -> "https://www.google.com"
        }
        onOpenAiBrowser(targetUrl)
        return JsonObject().apply {
            addProperty("ok", true)
            addProperty("url", targetUrl)
            addProperty("message", "Opened $targetUrl in the built-in AI Browser.")
        }
    }

    private fun handleCreateAiFile(folder: String, filename: String, content: String): JsonObject {
        val safeFolder = folder.ifBlank { "Notes" }
        val safeName = filename.ifBlank { "file_${System.currentTimeMillis()}.txt" }
        val saved = AiFileStorage.saveTextFile(appContext, safeFolder, safeName, content)
        return JsonObject().apply {
            addProperty("ok", true)
            addProperty("saved_to", "Documents/Jarvis/$safeFolder/${saved.name}")
            addProperty("message", "Created file ${saved.name} inside AI File Manager ($safeFolder).")
        }
    }

    private fun handleListAiFiles(): JsonObject {
        val summary = AiFileStorage.listWorkspaceSummary(appContext)
        return JsonObject().apply {
            addProperty("ok", true)
            addProperty("files", summary)
        }
    }

    private fun handleSaveHtmlFile(filename: String, htmlContent: String): JsonObject {
        if (htmlContent.isBlank()) {
            return fail("empty_html", "HTML content cannot be empty.")
        }
        val savedPath = memoryStore.saveHtmlFile(filename, htmlContent)
        return JsonObject().apply {
            addProperty("ok", true)
            addProperty("saved_to", savedPath)
            addProperty("message", "Saved HTML file to $savedPath.")
        }
    }

    private fun handleSaveMemory(text: String, categoryRaw: String): JsonObject {
        val cat = MemoryCategory.fromKey(categoryRaw)
        val saved = memoryStore.addMemory(text, cat)
            ?: return fail("empty_memory", "Cannot save an empty memory.")
        return JsonObject().apply {
            addProperty("ok", true)
            addProperty("id", saved.id)
            addProperty("category", cat.label)
            addProperty("region", saved.regionName)
            addProperty("saved_to", saved.sourceFile)
            addProperty("message", "Saved to ${cat.label} in Neural Memory.")
        }
    }

    private fun handleSearchMemory(query: String): JsonObject {
        val results = memoryStore.searchMemories(query)
        val summary = if (results.isEmpty()) {
            "No matching memories found."
        } else {
            results.joinToString("; ") { "[${it.memoryCategory.label}] ${it.text}" }
        }
        return JsonObject().apply {
            addProperty("ok", true)
            addProperty("count", results.size)
            addProperty("results", summary)
        }
    }

    private fun handleSetVoice(rawName: String): JsonObject {
        val matched = JarvisConstants.ALL_VOICES.firstOrNull {
            it.equals(rawName.trim(), ignoreCase = true)
        } ?: return fail(
            "invalid_voice",
            "Voice must be one of: ${JarvisConstants.ALL_VOICES.joinToString(", ")}"
        )

        prefs.setVoice(matched)
        onVoiceSwitched(matched)
        return JsonObject().apply {
            addProperty("ok", true)
            addProperty("voice", matched)
            addProperty("message", "Voice switched to $matched.")
        }
    }

    private fun recordAndReturn(tool: String, result: JsonObject): JsonObject {
        val ok = result.get("ok")?.asBoolean ?: false
        synchronized(auditLog) {
            if (auditLog.size >= MAX_AUDIT_ENTRIES) {
                auditLog.removeFirst()
            }
            auditLog.addLast(AuditEntry(System.currentTimeMillis(), tool, ok))
        }
        return result
    }

    private fun buildRepeatSignature(name: String, args: JsonObject): String {
        // Never include typed text in any diagnostic or signature log.
        return when (name) {
            "type_text" -> "$name:${args.int("number")}:${args.str("label")}"
            else -> "$name:$args"
        }
    }

    private fun fail(error: String, hint: String): JsonObject {
        return JsonObject().apply {
            addProperty("ok", false)
            addProperty("error", error)
            addProperty("hint", hint)
        }
    }

    private fun JsonObject.str(key: String, default: String = ""): String {
        val el = get(key) ?: return default
        return if (el.isJsonNull) default else el.asString
    }

    private fun JsonObject.int(key: String, default: Int = 0): Int {
        val el = get(key) ?: return default
        return if (el.isJsonNull) default else runCatching { el.asInt }.getOrDefault(default)
    }

    private fun JsonObject.long(key: String, default: Long = 0L): Long {
        val el = get(key) ?: return default
        return if (el.isJsonNull) default else runCatching { el.asLong }.getOrDefault(default)
    }

    private fun JsonObject.bool(key: String, default: Boolean = false): Boolean {
        val el = get(key) ?: return default
        return if (el.isJsonNull) default else runCatching { el.asBoolean }.getOrDefault(default)
    }

    companion object {
        private const val MAX_STEPS = 25
        private const val TOOL_TIMEOUT_SECONDS = 5L
        private const val MAX_AUDIT_ENTRIES = 50
    }
}
