package com.jarvis.assistant.ui.files

import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.audio.UiSoundPlayer
import com.jarvis.assistant.ui.theme.HudCutButton
import com.jarvis.assistant.ui.theme.HudCutCard
import com.jarvis.assistant.ui.theme.HudShapes
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.bounceClick
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AiFileStorage {
    private val defaultFolders = listOf("Projects", "Downloads", "Html", "Notes", "AgentLogs", "Exports")

    fun getRootDir(context: Context): File {
        val publicDocs = runCatching {
            val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            File(base, "Jarvis")
        }.getOrNull()

        val target = if (publicDocs != null && (publicDocs.exists() || publicDocs.mkdirs())) {
            publicDocs
        } else {
            val fallback = File(context.getExternalFilesDir(null) ?: context.filesDir, "Jarvis")
            fallback.mkdirs()
            fallback
        }

        defaultFolders.forEach { name ->
            runCatching { File(target, name).mkdirs() }
        }
        return target
    }

    fun getInternalStorageRoot(): File {
        return Environment.getExternalStorageDirectory()
    }

    fun saveTextFile(context: Context, subFolder: String, fileName: String, content: String): File {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "file_${System.currentTimeMillis()}.txt" }
        val dir = File(getRootDir(context), subFolder).apply { mkdirs() }
        val file = File(dir, safeName)
        runCatching {
            file.writeText(content, Charsets.UTF_8)
        }.onFailure {
            val appFallback = File(context.filesDir, "Jarvis/$subFolder").apply { mkdirs() }
            val fallbackFile = File(appFallback, safeName)
            fallbackFile.writeText(content, Charsets.UTF_8)
            return fallbackFile
        }
        return file
    }

    fun readFileSummary(file: File, maxChars: Int = 2000): String {
        if (!file.exists() || file.isDirectory) return ""
        return runCatching {
            val text = file.readText(Charsets.UTF_8)
            if (text.length > maxChars) text.take(maxChars) + "\n... [truncated]" else text
        }.getOrDefault("[Binary or unreadable file]")
    }

    fun listWorkspaceSummary(context: Context): String {
        val root = getRootDir(context)
        val lines = mutableListOf<String>()
        root.listFiles()?.sortedBy { it.name.lowercase() }?.forEach { f ->
            if (f.isDirectory) {
                val count = f.listFiles()?.size ?: 0
                lines.add("[DIR] ${f.name}/ ($count items)")
            } else {
                lines.add("[FILE] ${f.name} (${formatSize(f.length())})")
            }
        }
        return if (lines.isEmpty()) "Workspace is empty." else lines.joinToString("\n")
    }

    fun formatSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun getStorageStats(dir: File): Pair<Long, Long> {
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            val total = stat.totalBytes
            val free = stat.availableBytes
            (total - free) to total
        }.getOrDefault(0L to 1L)
    }
}

@Composable
fun AiFileManagerScreen(
    onBack: () -> Unit,
    onAskBossWithFile: (String) -> Unit = {}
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

    val aiRoot = remember { AiFileStorage.getRootDir(context) }
    val internalRoot = remember { AiFileStorage.getInternalStorageRoot() }
    var useInternalRoot by remember { mutableStateOf(false) }
    var currentDir by remember { mutableStateOf(aiRoot) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var newNameInput by remember { mutableStateOf("") }

    var editingFile by remember { mutableStateOf<File?>(null) }
    var editingText by remember { mutableStateOf("") }

    var renamingFile by remember { mutableStateOf<File?>(null) }
    var renameInput by remember { mutableStateOf("") }

    var deletingFile by remember { mutableStateOf<File?>(null) }

    val files = remember(currentDir, refreshTick, searchQuery) {
        val list = runCatching { currentDir.listFiles()?.toList() ?: emptyList() }.getOrDefault(emptyList())
        val filtered = if (searchQuery.isBlank()) list else list.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
        filtered.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
    }

    val (usedBytes, totalBytes) = remember(currentDir, refreshTick) {
        AiFileStorage.getStorageStats(if (currentDir.exists()) currentDir else aiRoot)
    }
    val usedFraction = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    LaunchedEffect(useInternalRoot) {
        currentDir = if (useInternalRoot) internalRoot else aiRoot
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
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI FILE MANAGER", fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, color = cyan)
                    Text(
                        text = if (useInternalRoot) "Internal Storage" else "Documents/Jarvis",
                        fontSize = 11.5.sp,
                        color = textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HudCutButton(
                    text = "Back",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = cardBorder,
                    textColor = textPrimary,
                    onClick = onBack
                )
            }

            HudCutCard(modifier = Modifier.fillMaxWidth(), shape = HudShapes.CardMedium, background = cardBg, borderColor = cardBorder) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Storage", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                        Text(
                            "${AiFileStorage.formatSize(usedBytes)} / ${AiFileStorage.formatSize(totalBytes)}",
                            fontSize = 11.sp,
                            color = cyan
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(HudShapes.Chip).background(cardBorder.copy(alpha = 0.4f))) {
                        Box(modifier = Modifier.fillMaxWidth(usedFraction).height(6.dp).background(cyan))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HudCutButton(
                            text = "AI Workspace",
                            background = Brush.horizontalGradient(
                                if (!useInternalRoot) listOf(cyan.copy(alpha = 0.25f), cyan.copy(alpha = 0.10f))
                                else listOf(cardBg, cardBg)
                            ),
                            borderColor = if (!useInternalRoot) cyan else cardBorder,
                            textColor = if (!useInternalRoot) cyan else textMuted,
                            modifier = Modifier.weight(1f),
                            onClick = { useInternalRoot = false }
                        )
                        HudCutButton(
                            text = "Internal Root",
                            background = Brush.horizontalGradient(
                                if (useInternalRoot) listOf(gold.copy(alpha = 0.25f), gold.copy(alpha = 0.10f))
                                else listOf(cardBg, cardBg)
                            ),
                            borderColor = if (useInternalRoot) gold else cardBorder,
                            textColor = if (useInternalRoot) gold else textMuted,
                            modifier = Modifier.weight(1f),
                            onClick = { useInternalRoot = true }
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(HudShapes.Button)
                        .background(cardBg)
                        .border(1.dp, cardBorder, HudShapes.Button)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    if (searchQuery.isEmpty()) {
                        Text("Search files...", fontSize = 12.5.sp, color = textMuted)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = textPrimary, fontSize = 12.5.sp),
                        cursorBrush = SolidColor(cyan),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                HudCutButton(
                    text = "+ Dir",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = gold,
                    textColor = gold,
                    onClick = { newNameInput = ""; showNewFolderDialog = true }
                )
                HudCutButton(
                    text = "+ File",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = mint,
                    textColor = mint,
                    onClick = { newNameInput = "note.txt"; showNewFileDialog = true }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val relPath = currentDir.absolutePath
                Text(
                    text = if (relPath.length > 40) "..." + relPath.takeLast(38) else relPath,
                    fontSize = 10.5.sp,
                    color = textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (currentDir.parentFile != null && currentDir.absolutePath != aiRoot.absolutePath && currentDir.absolutePath != internalRoot.absolutePath) {
                    Text(
                        text = "Up ^",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cyan,
                        modifier = Modifier.clickable { currentDir = currentDir.parentFile ?: currentDir }.padding(start = 8.dp)
                    )
                }
            }

            if (!statusBanner.isNullOrBlank()) {
                HudCutCard(modifier = Modifier.fillMaxWidth(), shape = HudShapes.Chip, background = mint.copy(alpha = 0.14f), borderColor = mint) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusBanner.orEmpty(), fontSize = 11.5.sp, color = textPrimary, modifier = Modifier.weight(1f))
                        Text("Dismiss", fontSize = 11.sp, color = mint, modifier = Modifier.clickable { statusBanner = null })
                    }
                }
            }

            if (files.isEmpty()) {
                HudCutCard(modifier = Modifier.fillMaxWidth().weight(1f), shape = HudShapes.CardLarge, background = cardBg, borderColor = cardBorder) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Folder is empty", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                            Text("Tap + Dir or + File, or let an AI agent create files here.", fontSize = 11.5.sp, color = textMuted)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(files, key = { it.absolutePath }) { file ->
                        HudCutCard(
                            modifier = Modifier.fillMaxWidth().bounceClick {
                                UiSoundPlayer.playClick()
                                if (file.isDirectory) {
                                    currentDir = file
                                    searchQuery = ""
                                } else {
                                    editingFile = file
                                    editingText = AiFileStorage.readFileSummary(file, 40000)
                                }
                            },
                            shape = HudShapes.CardMedium,
                            background = cardBg,
                            borderColor = if (file.isDirectory) gold.copy(alpha = 0.55f) else cardBorder
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(HudShapes.IconBox)
                                        .background((if (file.isDirectory) gold else cyan).copy(alpha = 0.14f))
                                        .border(0.9.dp, (if (file.isDirectory) gold else cyan).copy(alpha = 0.7f), HudShapes.IconBox),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.size(16.dp)) {
                                        val w = size.width; val h = size.height
                                        if (file.isDirectory) {
                                            val p = Path().apply {
                                                moveTo(0f, h * 0.25f); lineTo(w * 0.38f, h * 0.25f)
                                                lineTo(w * 0.50f, h * 0.40f); lineTo(w, h * 0.40f)
                                                lineTo(w, h * 0.90f); lineTo(0f, h * 0.90f); close()
                                            }
                                            drawPath(p, gold, style = Stroke(1.6.dp.toPx()))
                                        } else {
                                            drawRect(cyan, Offset(w * 0.18f, h * 0.10f), Size(w * 0.64f, h * 0.80f), style = Stroke(1.5.dp.toPx()))
                                            drawLine(cyan, Offset(w * 0.30f, h * 0.35f), Offset(w * 0.70f, h * 0.35f), 1.2.dp.toPx())
                                            drawLine(cyan, Offset(w * 0.30f, h * 0.55f), Offset(w * 0.70f, h * 0.55f), 1.2.dp.toPx())
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val meta = if (file.isDirectory) {
                                        val c = file.listFiles()?.size ?: 0
                                        "$c items | ${dateFmt.format(Date(file.lastModified()))}"
                                    } else {
                                        "${AiFileStorage.formatSize(file.length())} | ${dateFmt.format(Date(file.lastModified()))}"
                                    }
                                    Text(meta, fontSize = 11.sp, color = textMuted)
                                }
                                Text(
                                    text = "Edit",
                                    fontSize = 11.sp,
                                    color = cyan,
                                    modifier = Modifier.clickable {
                                        renamingFile = file
                                        renameInput = file.name
                                    }.padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                                Text(
                                    text = "Del",
                                    fontSize = 11.sp,
                                    color = danger,
                                    modifier = Modifier.clickable { deletingFile = file }.padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = if (isDark) Color(0xFF071722) else Color.White,
            title = { Text("Create Folder", color = textPrimary) },
            text = {
                OutlinedTextField(
                    value = newNameInput,
                    onValueChange = { newNameInput = it },
                    label = { Text("Folder name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = newNameInput.trim()
                    if (clean.isNotEmpty()) {
                        val ok = runCatching { File(currentDir, clean).mkdirs() }.getOrDefault(false)
                        statusBanner = if (ok) "Created folder: $clean" else "Could not create folder"
                        refreshTick++
                    }
                    showNewFolderDialog = false
                }) { Text("Create", color = cyan) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel", color = textMuted) }
            }
        )
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            containerColor = if (isDark) Color(0xFF071722) else Color.White,
            title = { Text("Create File", color = textPrimary) },
            text = {
                OutlinedTextField(
                    value = newNameInput,
                    onValueChange = { newNameInput = it },
                    label = { Text("File name (e.g. plan.txt)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = newNameInput.trim()
                    if (clean.isNotEmpty()) {
                        val target = File(currentDir, clean)
                        runCatching {
                            target.writeText("", Charsets.UTF_8)
                            editingFile = target
                            editingText = ""
                            refreshTick++
                        }.onFailure {
                            statusBanner = "Write failed: ${it.message}"
                        }
                    }
                    showNewFileDialog = false
                }) { Text("Create", color = mint) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel", color = textMuted) }
            }
        )
    }

    editingFile?.let { file ->
        AlertDialog(
            onDismissRequest = { editingFile = null },
            containerColor = if (isDark) Color(0xFF071722) else Color.White,
            title = {
                Text(file.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = cyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(HudShapes.CardMedium)
                            .background(if (isDark) Color(0xFF02090F) else Color(0xFFF1F5F9))
                            .border(1.dp, cardBorder, HudShapes.CardMedium)
                            .padding(10.dp)
                    ) {
                        BasicTextField(
                            value = editingText,
                            onValueChange = { editingText = it },
                            textStyle = TextStyle(color = textPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                            cursorBrush = SolidColor(cyan),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    TextButton(onClick = {
                        val prompt = "Analyze this file '${file.name}':\n${editingText.take(2500)}"
                        editingFile = null
                        onAskBossWithFile(prompt)
                    }) {
                        Text("Send to Boss Agent", color = gold, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { file.writeText(editingText, Charsets.UTF_8) }
                        .onSuccess { statusBanner = "Saved ${file.name}"; refreshTick++ }
                        .onFailure { statusBanner = "Save failed: ${it.message}" }
                    editingFile = null
                }) { Text("Save", color = mint) }
            },
            dismissButton = {
                TextButton(onClick = { editingFile = null }) { Text("Close", color = textMuted) }
            }
        )
    }

    renamingFile?.let { file ->
        AlertDialog(
            onDismissRequest = { renamingFile = null },
            containerColor = if (isDark) Color(0xFF071722) else Color.White,
            title = { Text("Rename", color = textPrimary) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("New name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = renameInput.trim()
                    if (clean.isNotEmpty()) {
                        val target = File(file.parentFile, clean)
                        val ok = runCatching { file.renameTo(target) }.getOrDefault(false)
                        statusBanner = if (ok) "Renamed to $clean" else "Rename failed"
                        refreshTick++
                    }
                    renamingFile = null
                }) { Text("Rename", color = cyan) }
            },
            dismissButton = {
                TextButton(onClick = { renamingFile = null }) { Text("Cancel", color = textMuted) }
            }
        )
    }

    deletingFile?.let { file ->
        AlertDialog(
            onDismissRequest = { deletingFile = null },
            containerColor = if (isDark) Color(0xFF071722) else Color.White,
            title = { Text("Delete ${file.name}?", color = danger) },
            text = { Text("This will permanently remove it from storage.", color = textMuted, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    val ok = runCatching { file.deleteRecursively() }.getOrDefault(false)
                    statusBanner = if (ok) "Deleted ${file.name}" else "Delete failed"
                    refreshTick++
                    deletingFile = null
                }) { Text("Delete", color = danger) }
            },
            dismissButton = {
                TextButton(onClick = { deletingFile = null }) { Text("Cancel", color = textMuted) }
            }
        )
    }
}
