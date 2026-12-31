package com.jarvis.assistant.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class MemoryCategory(
    val label: String,
    val regionName: String,
    val color: Color,
    val baseYawDeg: Float,
    val baseYOffset: Float
) {
    PROJECTS("Projects", "Frontal Cortex", Color(0xFF22D3EE), -45f, -0.18f),
    PREFERENCES("Preferences", "Temporal Lobe", Color(0xFFC084FC), 15f, 0.08f),
    PEOPLE("People", "Limbic Core", Color(0xFFF43F5E), 80f, 0.14f),
    PINNED("Pinned", "Parietal Lobe", Color(0xFFFACC15), -5f, -0.32f),
    ROUTINES("Routines", "Cerebellum", Color(0xFF34D399), 140f, 0.28f);

    companion object {
        fun fromKey(raw: String?): MemoryCategory {
            if (raw.isNullOrBlank()) return PINNED
            return entries.firstOrNull {
                it.name.equals(raw.trim(), ignoreCase = true) ||
                    it.label.equals(raw.trim(), ignoreCase = true)
            } ?: PINNED
        }
    }
}

data class MemoryItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val category: String = MemoryCategory.PINNED.name,
    val regionName: String = MemoryCategory.PINNED.regionName,
    val brainX: Float = 0f,
    val brainY: Float = 0f,
    val brainZ: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis(),
    val sourceFile: String = "Documents/Jarvis/memories.json"
) {
    val memoryCategory: MemoryCategory
        get() = MemoryCategory.fromKey(category)
}

data class CustomSkill(
    val fileName: String,
    val title: String,
    val content: String
)

data class ConversationEntry(
    val id: String = UUID.randomUUID().toString(),
    val role: String,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

class NeuralMemoryStore private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _memories = MutableStateFlow<List<MemoryItem>>(emptyList())
    val memories: StateFlow<List<MemoryItem>> = _memories.asStateFlow()

    private val _history = MutableStateFlow<List<ConversationEntry>>(emptyList())
    val history: StateFlow<List<ConversationEntry>> = _history.asStateFlow()

    private val _storageLabel = MutableStateFlow("Documents/Jarvis")
    val storageLabel: StateFlow<String> = _storageLabel.asStateFlow()

    private val _lastSyncMs = MutableStateFlow(System.currentTimeMillis())
    val lastSyncMs: StateFlow<Long> = _lastSyncMs.asStateFlow()

    private val _customSkills = MutableStateFlow<List<CustomSkill>>(emptyList())
    val customSkills: StateFlow<List<CustomSkill>> = _customSkills.asStateFlow()

    init {
        loadAll()
        ioScope.launch { ensureSubfoldersAndLoadSkills() }
    }

    private fun publicJarvisDir(): File {
        @Suppress("DEPRECATION")
        val docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        return File(docs, "Jarvis")
    }

    private fun appFallbackDir(): File {
        val base = appContext.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: File(appContext.filesDir, "documents")
        return File(base, "Jarvis")
    }

    private fun htmlDirPublic(): File = File(publicJarvisDir(), "Html")
    private fun skillsDirPublic(): File = File(publicJarvisDir(), "Skills")
    private fun htmlDirFallback(): File = File(appFallbackDir(), "Html")
    private fun skillsDirFallback(): File = File(appFallbackDir(), "Skills")

    private fun ensureActiveDir(): File {
        val pub = publicJarvisDir()
        return try {
            if (!pub.exists()) pub.mkdirs()
            val probeOk = pub.exists() && pub.isDirectory && pub.canWrite()
            if (!probeOk) throw IllegalStateException("Cannot write public Documents/Jarvis")
            _storageLabel.value = "Documents/Jarvis"
            pub
        } catch (_: Throwable) {
            val fb = appFallbackDir()
            if (!fb.exists()) fb.mkdirs()
            _storageLabel.value = "Documents/Jarvis (synced)"
            fb
        }
    }

    private fun loadAll() {
        val loadedMemories = readJsonFile<List<MemoryItem>>(
            fileName = "memories.json",
            type = object : TypeToken<List<MemoryItem>>() {}.type
        )
        val loadedHistory = readJsonFile<List<ConversationEntry>>(
            fileName = "history.json",
            type = object : TypeToken<List<ConversationEntry>>() {}.type
        )

        if (!loadedMemories.isNullOrEmpty()) {
            _memories.value = loadedMemories
        } else {
            val seed = listOf(
                buildMemoryItem(
                    text = "Developer & User: Maruf Hossain",
                    category = MemoryCategory.PREFERENCES
                ),
                buildMemoryItem(
                    text = "All memories, history & status are stored in Documents/Jarvis (3 files only).",
                    category = MemoryCategory.PREFERENCES
                )
            )
            _memories.value = seed
            ioScope.launch { persistMemories(seed) }
        }

        if (!loadedHistory.isNullOrEmpty()) {
            _history.value = loadedHistory
        }
        ioScope.launch { persistStatusFile() }
    }

    private fun <T> readJsonFile(fileName: String, type: java.lang.reflect.Type): T? {
        val candidates = listOf(
            File(publicJarvisDir(), fileName),
            File(appFallbackDir(), fileName),
            File(File(appContext.filesDir, "Jarvis"), fileName)
        )
        for (file in candidates) {
            try {
                if (file.exists() && file.canRead()) {
                    val content = file.readText()
                    if (content.isNotBlank()) {
                        return gson.fromJson<T>(content, type)
                    }
                }
            } catch (_: Throwable) {
            }
        }
        return null
    }

    fun ensureSubfoldersAndLoadSkills() {
        runCatching { htmlDirPublic().mkdirs() }
        runCatching { skillsDirPublic().mkdirs() }
        runCatching { htmlDirFallback().mkdirs() }
        runCatching { skillsDirFallback().mkdirs() }
        reloadSkills()
    }

    fun reloadSkills() {
        val loaded = mutableListOf<CustomSkill>()
        val seen = mutableSetOf<String>()
        val dirs = listOf(
            skillsDirPublic(),
            skillsDirFallback(),
            File(File(appContext.filesDir, "Jarvis"), "Skills")
        )
        for (dir in dirs) {
            try {
                if (dir.exists() && dir.isDirectory && dir.canRead()) {
                    dir.listFiles()?.sortedBy { it.name.lowercase(Locale.ROOT) }?.forEach { f ->
                        val ext = f.extension.lowercase(Locale.ROOT)
                        if (f.isFile && (ext == "txt" || ext == "md") && seen.add(f.name.lowercase(Locale.ROOT))) {
                            val text = f.readText().trim()
                            if (text.isNotEmpty()) {
                                loaded.add(
                                    CustomSkill(
                                        fileName = f.name,
                                        title = f.nameWithoutExtension.replace('_', ' ').replace('-', ' '),
                                        content = text
                                    )
                                )
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
            }
        }
        _customSkills.value = loaded
    }

    fun saveCustomSkill(rawTitle: String, content: String): String? {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty()) return null
        val safeBase = sanitizeFileBase(rawTitle, "skill")
        val fileName = if (safeBase.endsWith(".txt", ignoreCase = true) || safeBase.endsWith(".md", ignoreCase = true)) {
            safeBase
        } else {
            "$safeBase.txt"
        }
        writeSubfolderFile("Skills", fileName, cleanContent, "text/plain")
        reloadSkills()
        return "Documents/Jarvis/Skills/$fileName"
    }

    fun saveHtmlFile(rawName: String, htmlContent: String): String {
        val safeBase = sanitizeFileBase(rawName, "page")
        val fileName = if (safeBase.endsWith(".html", ignoreCase = true)) safeBase else "$safeBase.html"
        writeSubfolderFile("Html", fileName, htmlContent, "text/html")
        return "Documents/Jarvis/Html/$fileName"
    }

    private fun sanitizeFileBase(raw: String, fallbackPrefix: String): String {
        val cleaned = raw.trim()
            .filter { it.isLetterOrDigit() || it == '_' || it == '-' || it == ' ' || it == '.' }
            .trim()
            .replace(' ', '_')
        return cleaned.ifBlank { "${fallbackPrefix}_${System.currentTimeMillis() % 10000}" }
    }

    fun buildSkillsSummaryForPrompt(): String {
        reloadSkills()
        val list = _customSkills.value
        if (list.isEmpty()) return "(no custom skill files in Documents/Jarvis/Skills yet)"
        return list.joinToString("\n\n") { skill ->
            "### Skill: ${skill.title}\n${skill.content.take(1200)}"
        }
    }

    fun addMemory(text: String, category: MemoryCategory): MemoryItem? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        val item = buildMemoryItem(clean, category)
        val updated = listOf(item) + _memories.value
        _memories.value = updated
        ioScope.launch {
            persistMemories(updated)
            persistStatusFile()
        }
        return item
    }

    fun deleteMemory(id: String) {
        val updated = _memories.value.filterNot { it.id == id }
        _memories.value = updated
        ioScope.launch {
            persistMemories(updated)
            persistStatusFile()
        }
    }

    fun togglePin(id: String) {
        val updated = _memories.value.map { item ->
            if (item.id == id) {
                val targetCategory = if (item.memoryCategory == MemoryCategory.PINNED) {
                    MemoryCategory.PROJECTS
                } else {
                    MemoryCategory.PINNED
                }
                val coords = generateCoordsForCategory(targetCategory, item.id.hashCode())
                item.copy(
                    category = targetCategory.name,
                    regionName = targetCategory.regionName,
                    brainX = coords.first,
                    brainY = coords.second,
                    brainZ = coords.third
                )
            } else {
                item
            }
        }
        _memories.value = updated
        ioScope.launch { persistMemories(updated) }
    }

    fun searchMemories(query: String): List<MemoryItem> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return _memories.value.take(15)
        return _memories.value.filter {
            it.text.lowercase(Locale.ROOT).contains(q) ||
                it.category.lowercase(Locale.ROOT).contains(q) ||
                it.regionName.lowercase(Locale.ROOT).contains(q)
        }
    }

    fun appendConversation(role: String, rawText: String) {
        val clean = rawText.trim()
        if (clean.isEmpty()) return
        val current = _history.value
        val last = current.firstOrNull()
        val now = System.currentTimeMillis()
        val updated = if (last != null && last.role == role && (now - last.timestampMs) < 3_000L && clean.length < 180) {
            val mergedText = if (clean.startsWith(last.text)) clean else "${last.text} $clean".trim()
            listOf(last.copy(text = mergedText, timestampMs = now)) + current.drop(1)
        } else {
            (listOf(ConversationEntry(role = role, text = clean, timestampMs = now)) + current).take(MAX_HISTORY)
        }
        _history.value = updated
        ioScope.launch {
            persistHistory(updated)
            persistStatusFile()
        }
    }

    fun clearHistory() {
        _history.value = emptyList()
        ioScope.launch {
            persistHistory(emptyList())
            persistStatusFile()
        }
    }

    fun getCategoryCounts(): Map<MemoryCategory, Int> {
        val map = mutableMapOf<MemoryCategory, Int>()
        MemoryCategory.entries.forEach { map[it] = 0 }
        _memories.value.forEach { item ->
            val cat = item.memoryCategory
            map[cat] = (map[cat] ?: 0) + 1
        }
        return map
    }

    fun buildMemorySummaryForPrompt(): String {
        val list = _memories.value.take(20)
        if (list.isEmpty()) return "(no saved memories yet)"
        return list.joinToString("\n") { "- [${it.memoryCategory.label}] ${it.text}" }
    }

    private fun buildMemoryItem(text: String, category: MemoryCategory): MemoryItem {
        val id = UUID.randomUUID().toString()
        val (x, y, z) = generateCoordsForCategory(category, id.hashCode() + text.hashCode())
        return MemoryItem(
            id = id,
            text = text,
            category = category.name,
            regionName = category.regionName,
            brainX = x,
            brainY = y,
            brainZ = z,
            timestampMs = System.currentTimeMillis(),
            sourceFile = "Documents/Jarvis/memories.json"
        )
    }

    private fun generateCoordsForCategory(category: MemoryCategory, seed: Int): Triple<Float, Float, Float> {
        val rng = Random(seed)
        val angleRad = Math.toRadians((category.baseYawDeg + rng.nextFloat() * 68f - 34f).toDouble())
        val radius = when (category) {
            MemoryCategory.ROUTINES -> 0.56f + rng.nextFloat() * 0.22f
            MemoryCategory.PEOPLE -> 0.35f + rng.nextFloat() * 0.28f
            else -> 0.52f + rng.nextFloat() * 0.30f
        }
        val x = (cos(angleRad) * radius * 1.12f).toFloat().coerceIn(-0.92f, 0.92f)
        val z = (sin(angleRad) * radius * 0.80f).toFloat().coerceIn(-0.72f, 0.72f)
        val y = (category.baseYOffset + rng.nextFloat() * 0.34f - 0.17f).coerceIn(-0.56f, 0.56f)
        return Triple(x, y, z)
    }

    private fun persistMemories(list: List<MemoryItem>) {
        val json = gson.toJson(list)
        writeFileSafely("memories.json", json, "application/json")
        _lastSyncMs.value = System.currentTimeMillis()
    }

    private fun persistHistory(list: List<ConversationEntry>) {
        val json = gson.toJson(list)
        writeFileSafely("history.json", json, "application/json")
        _lastSyncMs.value = System.currentTimeMillis()
    }

    private fun persistStatusFile() {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val counts = getCategoryCounts()
        val summary = buildString {
            appendLine("Jarvis Neural Memory Status")
            appendLine("Developer: Maruf Hossain")
            appendLine("Last Sync: $ts")
            appendLine("Total Memories: ${_memories.value.size}")
            counts.forEach { (cat, count) ->
                appendLine("  - ${cat.label}: $count")
            }
            appendLine("Total History Entries: ${_history.value.size}")
            appendLine("Custom Skills Loaded: ${_customSkills.value.size}")
            appendLine("Storage Folder: Documents/Jarvis")
        }
        writeFileSafely("status.txt", summary, "text/plain")
    }

    private fun writeFileSafely(fileName: String, content: String, mimeType: String) {
        try {
            val internalDir = File(appContext.filesDir, "Jarvis")
            if (!internalDir.exists()) internalDir.mkdirs()
            File(internalDir, fileName).writeText(content)
        } catch (_: Throwable) {
        }

        try {
            val dir = ensureActiveDir()
            File(dir, fileName).writeText(content)
            if (dir.absolutePath.contains("/Documents/Jarvis")) {
                return
            }
        } catch (_: Throwable) {
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = appContext.contentResolver
                val relPath = "${Environment.DIRECTORY_DOCUMENTS}/Jarvis/"
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
                val selectionArgs = arrayOf(fileName, relPath)
                var existingUri: Uri? = null
                resolver.query(
                    MediaStore.Files.getContentUri("external"),
                    arrayOf(MediaStore.MediaColumns._ID),
                    selection,
                    selectionArgs,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(0)
                        existingUri = Uri.withAppendedPath(MediaStore.Files.getContentUri("external"), id.toString())
                    }
                }
                val targetUri = existingUri ?: resolver.insert(
                    MediaStore.Files.getContentUri("external"),
                    ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    }
                )
                targetUri?.let { uri ->
                    resolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    }
                    _storageLabel.value = "Documents/Jarvis"
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun writeSubfolderFile(subfolder: String, fileName: String, content: String, mimeType: String) {
        try {
            val d = File(File(appContext.filesDir, "Jarvis"), subfolder)
            if (!d.exists()) d.mkdirs()
            File(d, fileName).writeText(content)
        } catch (_: Throwable) {
        }

        try {
            val d = File(publicJarvisDir(), subfolder)
            if (!d.exists()) d.mkdirs()
            File(d, fileName).writeText(content)
            return
        } catch (_: Throwable) {
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = appContext.contentResolver
                val relPath = "${Environment.DIRECTORY_DOCUMENTS}/Jarvis/$subfolder/"
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
                val selectionArgs = arrayOf(fileName, relPath)
                var existingUri: Uri? = null
                resolver.query(
                    MediaStore.Files.getContentUri("external"),
                    arrayOf(MediaStore.MediaColumns._ID),
                    selection,
                    selectionArgs,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        existingUri = Uri.withAppendedPath(MediaStore.Files.getContentUri("external"), cursor.getLong(0).toString())
                    }
                }
                val uri = existingUri ?: resolver.insert(
                    MediaStore.Files.getContentUri("external"),
                    ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    }
                )
                uri?.let {
                    resolver.openOutputStream(it, "wt")?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    }
                }
                return
            } catch (_: Throwable) {
            }
        }

        try {
            val d = File(appFallbackDir(), subfolder)
            if (!d.exists()) d.mkdirs()
            File(d, fileName).writeText(content)
        } catch (_: Throwable) {
        }
    }

    companion object {
        private const val MAX_HISTORY = 200

        @Volatile
        private var instance: NeuralMemoryStore? = null

        fun getInstance(context: Context): NeuralMemoryStore {
            return instance ?: synchronized(this) {
                instance ?: NeuralMemoryStore(context.applicationContext).also { instance = it }
            }
        }
    }
}
