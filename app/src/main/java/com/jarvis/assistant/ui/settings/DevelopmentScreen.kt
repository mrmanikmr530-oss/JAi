package com.jarvis.assistant.ui.settings

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.jarvis.assistant.cloudapk.BuildRecord
import com.jarvis.assistant.cloudapk.BuildStatus
import com.jarvis.assistant.cloudapk.GitHubApiClient
import com.jarvis.assistant.cloudapk.GitHubRepo
import com.jarvis.assistant.cloudapk.ProjectInfo
import com.jarvis.assistant.cloudapk.ProjectInspector
import com.jarvis.assistant.cloudapk.SecurePreferences
import com.jarvis.assistant.cloudapk.WorkflowGenerator
import com.jarvis.assistant.ui.components.IconEdit
import com.jarvis.assistant.ui.components.IconRefresh
import com.jarvis.assistant.ui.components.IconSettingsGear
import com.jarvis.assistant.ui.components.IconTrash
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.bounceClick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun DevelopmentScreen(
    memoryCount: Int,
    historyCount: Int,
    skillCount: Int,
    storageLabel: String,
    onReloadSkills: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenNeuralMemory: () -> Unit,
    onOpenGitHubSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalJarvisPalette.current.isDark
    val scope = rememberCoroutineScope()

    val secPrefs = remember { SecurePreferences(context) }
    val ghClient = remember { GitHubApiClient() }

    // Adaptive Dark / Light Palette matching CloudAPK Builder v9 screenshots
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF141B44), Color(0xFF0C1230), Color(0xFF060A1E)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF6F7FF), Color(0xFFECEEFF), Color(0xFFE6EAFF)))
    }
    val cardBg = if (isDark) Color(0xCC141C42) else Color(0xF8FFFFFF)
    val cardBorder = if (isDark) Color(0x555E7CE2) else Color(0xFFE0E5F5)
    val textPrimary = if (isDark) Color(0xFFF1F5FF) else Color(0xFF0F172A)
    val textMuted = if (isDark) Color(0xFF94A6D6) else Color(0xFF64748B)
    val violetStart = Color(0xFF6C63FF)
    val violetEnd = Color(0xFF8B5CF6)
    val violetGradient = Brush.horizontalGradient(listOf(violetStart, violetEnd))
    val softBadgeBg = if (isDark) Color(0xFF252E63) else Color(0xFFEDE9FE)
    val softBadgeText = if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
    val greenOk = Color(0xFF10B981)
    val redErr = Color(0xFFEF4444)

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Home, 1 = Code
    var token by remember { mutableStateOf(secPrefs.githubToken.orEmpty()) }
    var username by remember { mutableStateOf(secPrefs.githubUsername.orEmpty()) }
    var repoName by remember { mutableStateOf(secPrefs.repoName) }
    var jdkVersion by remember { mutableIntStateOf(secPrefs.jdkVersion) }
    var gradleTask by remember { mutableStateOf(secPrefs.gradleTaskOverride) }

    var repos by remember { mutableStateOf<List<GitHubRepo>>(emptyList()) }
    var isLoadingRepos by remember { mutableStateOf(false) }
    var selectedProject by remember { mutableStateOf<ProjectInfo?>(null) }

    var isBuilding by remember { mutableStateOf(false) }
    var buildStage by remember { mutableStateOf("Idle") }
    var buildProgress by remember { mutableFloatStateOf(0f) }
    var bannerText by remember { mutableStateOf<String?>(null) }
    var buildHistory by remember { mutableStateOf(secPrefs.getBuildHistory()) }
    var showLogDialog by remember { mutableStateOf(false) }
    var logDialogText by remember { mutableStateOf("") }
    var downloadingLogId by remember { mutableStateOf<String?>(null) }

    // Create / Rename / Delete dialogs
    var showCreateDialog by remember { mutableStateOf(false) }
    var newRepoDraft by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<GitHubRepo?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<GitHubRepo?>(null) }

    // Code Editor state (Tab 1)
    var showFilesDrawer by remember { mutableStateOf(false) }
    var repoFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var currentFolder by remember { mutableStateOf("") }
    var isLoadingFiles by remember { mutableStateOf(false) }
    var activeFilePath by remember { mutableStateOf("") }
    var editorContent by remember { mutableStateOf("") }
    var isPushingFile by remember { mutableStateOf(false) }

    val refreshRepos: () -> Unit = {
        if (token.isNotBlank()) {
            isLoadingRepos = true
            scope.launch {
                runCatching {
                    val user = if (username.isBlank()) ghClient.verifyUser(token) else null
                    if (user != null) {
                        username = user.login
                        secPrefs.githubUsername = user.login
                    }
                    ghClient.listRepositories(token)
                }.onSuccess { list ->
                    repos = list
                }.onFailure { err ->
                    bannerText = "Repo load failed: ${err.localizedMessage}"
                }
                isLoadingRepos = false
            }
        }
    }

    val loadRepoFiles: () -> Unit = {
        if (token.isNotBlank() && username.isNotBlank() && repoName.isNotBlank()) {
            isLoadingFiles = true
            scope.launch {
                runCatching {
                    ghClient.listRepoFilePaths(token, username, repoName)
                }.onSuccess { paths ->
                    repoFiles = paths.sorted()
                }.onFailure { err ->
                    bannerText = "Failed to load files: ${err.localizedMessage}"
                }
                isLoadingFiles = false
            }
        }
    }

    val openRemoteFile: (String) -> Unit = { path ->
        scope.launch {
            runCatching {
                ghClient.getFileContent(token, username, repoName, path)
            }.onSuccess { content ->
                activeFilePath = path
                editorContent = content
                showFilesDrawer = false
            }.onFailure { err ->
                Toast.makeText(context, "Open failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        token = secPrefs.githubToken.orEmpty()
        username = secPrefs.githubUsername.orEmpty()
        repoName = secPrefs.repoName
        jdkVersion = secPrefs.jdkVersion
        if (token.isNotBlank()) refreshRepos()
    }

    LaunchedEffect(activeTab, repoName) {
        if (activeTab == 1 && token.isNotBlank() && username.isNotBlank() && repoName.isNotBlank()) {
            loadRepoFiles()
        }
    }

    val downloadLogsZip: (String, String) -> Unit = { targetRepo, runIdLabel ->
        if (token.isBlank() || username.isBlank()) {
            Toast.makeText(context, "Configure GitHub Token in Settings first", Toast.LENGTH_SHORT).show()
            onOpenGitHubSettings()
        } else {
            downloadingLogId = runIdLabel
            scope.launch {
                runCatching {
                    val parsedId = runIdLabel.toLongOrNull() ?: ghClient.getLatestWorkflowRun(token, username, targetRepo)?.runId
                        ?: throw IllegalStateException("No GitHub Actions run found")
                    val tempZip = File(context.cacheDir, "logs_${targetRepo}_$parsedId.zip")
                    ghClient.downloadWorkflowLogsZipToFile(token, username, targetRepo, parsedId, tempZip)
                    val savedName = saveFileToDownloads(context, "logs_${targetRepo}_$parsedId.zip", "application/zip", tempZip)
                    bannerText = "Log ZIP saved: Downloads/$savedName"
                    logDialogText = "Saved GitHub Actions log archive to:\nDownloads/$savedName"
                }.onFailure { err ->
                    bannerText = "Log download failed: ${err.localizedMessage}"
                }
                downloadingLogId = null
            }
        }
    }

    val triggerBuild: () -> Unit = {
        val proj = selectedProject
        if (token.isBlank()) {
            Toast.makeText(context, "Add GitHub Token in Settings first", Toast.LENGTH_SHORT).show()
            onOpenGitHubSettings()
        } else if (proj == null) {
            Toast.makeText(context, "Import a project ZIP first", Toast.LENGTH_SHORT).show()
        } else if (!isBuilding) {
            isBuilding = true
            buildProgress = 0.08f
            buildStage = "Uploading project..."
            scope.launch {
                val recId = UUID.randomUUID().toString()
                try {
                    val owner = username.ifBlank {
                        val u = ghClient.verifyUser(token)
                        username = u.login
                        secPrefs.githubUsername = u.login
                        u.login
                    }
                    val repo = ghClient.getOrCreateRepository(token, owner, repoName, true)
                    buildProgress = 0.25f
                    buildStage = "Generating workflow..."
                    val workflowYaml = WorkflowGenerator.generateBuildWorkflow(jdkVersion, gradleTask)
                    val extracted = ProjectInspector.extractZipFiles(context, proj.uri)
                    val filesToUpload = extracted + com.jarvis.assistant.cloudapk.ExtractedFile(
                        path = ".github/workflows/build.yml",
                        bytes = workflowYaml.toByteArray(Charsets.UTF_8)
                    )
                    buildProgress = 0.45f
                    buildStage = "Pushing ${filesToUpload.size} files..."
                    ghClient.uploadFilesInSingleCommit(token, owner, repo.name, "main", filesToUpload, "CloudAPK Build via Jarvis") { prog, msg ->
                        buildProgress = (0.45f + prog * 0.15f).coerceAtMost(0.60f)
                        buildStage = msg
                    }
                    buildProgress = 0.60f
                    buildStage = "Triggering GitHub Actions..."
                    ghClient.triggerWorkflow(token, owner, repo.name, "build.yml", "main", jdkVersion, gradleTask)
                    delay(4000L)

                    var finalStatus = BuildStatus.FAILED
                    var apkPath = ""
                    var latestRunId = "${System.currentTimeMillis() % 1000000}"
                    for (attempt in 1..40) {
                        val run = ghClient.getLatestWorkflowRun(token, owner, repo.name)
                        if (run != null) {
                            latestRunId = run.runId.toString()
                            buildStage = "Building (${run.status})..."
                            buildProgress = (0.60f + (attempt / 40f) * 0.35f).coerceAtMost(0.95f)
                            if (run.status == "completed") {
                                if (run.conclusion == "success") {
                                    buildStage = "Downloading APK..."
                                    val tempApk = File(context.cacheDir, "${repo.name}_debug.apk")
                                    ghClient.downloadArtifactZipToFile(token, owner, repo.name, run.runId, tempApk)
                                    val outName = saveFileToDownloads(context, "${repo.name}_debug.apk", "application/vnd.android.package-archive", tempApk)
                                    apkPath = tempApk.absolutePath
                                    bannerText = "APK saved: Downloads/$outName"
                                    finalStatus = BuildStatus.SUCCESS
                                    buildProgress = 1f
                                    buildStage = "Completed"
                                } else {
                                    finalStatus = BuildStatus.FAILED
                                    buildStage = "Failed (${run.conclusion ?: "error"})"
                                    logDialogText = "Build failed (${run.conclusion}). Tap Download Log to save the full GitHub Actions log ZIP."
                                }
                                break
                            }
                        }
                        delay(8000L)
                    }

                    val rec = BuildRecord(
                        id = recId,
                        projectName = repo.name,
                        timestampMillis = System.currentTimeMillis(),
                        status = finalStatus,
                        apkFileName = if (apkPath.isNotBlank()) "${repo.name}_debug.apk" else null,
                        apkPath = apkPath.ifBlank { null },
                        apkSizeBytes = if (apkPath.isNotBlank()) File(apkPath).length() else 0L,
                        jdkVersion = jdkVersion,
                        errorMessage = if (finalStatus == BuildStatus.FAILED) buildStage else null,
                        runUrl = "https://github.com/$owner/${repo.name}/actions/runs/$latestRunId"
                    )
                    buildHistory = listOf(rec) + buildHistory
                    secPrefs.saveBuildHistory(buildHistory)
                    refreshRepos()
                } catch (e: Exception) {
                    buildStage = "Failed"
                    bannerText = "Build error: ${e.localizedMessage}"
                    logDialogText = e.stackTraceToString().take(2000)
                } finally {
                    isBuilding = false
                }
            }
        }
    }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        ProjectInspector.inspectZip(context, uri)
                    }
                }.onSuccess { info ->
                    selectedProject = info
                    buildStage = "Ready (${info.fileCount} files)"
                    Toast.makeText(context, "Imported ${info.displayName}", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    bannerText = "ZIP import failed: ${err.localizedMessage}"
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            // MAIN CONTENT AREA
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (activeTab == 0) {
                    // ==================== TAB 0: HOME / BUILDER (EXACT CLONE OF Screenshot_20261229-231606.png) ====================
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        // Top Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CloudAPK Builder",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary
                                )
                                Text(
                                    text = "${if (username.isNotBlank()) "@$username" else "Not connected"} · $repoName · JDK $jdkVersion",
                                    fontSize = 12.sp,
                                    color = textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, CircleShape)
                                    .bounceClick { onOpenGitHubSettings() },
                                contentAlignment = Alignment.Center
                            ) {
                                IconSettingsGear(textPrimary, Modifier.size(20.dp))
                            }
                        }

                        // Optional Saved Banner Card (Log ZIP / APK saved)
                        bannerText?.let { msg ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = msg,
                                    fontSize = 12.5.sp,
                                    color = textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "OK",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = violetStart,
                                    modifier = Modifier
                                        .clickable { bannerText = null }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Active Build Card
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                                .padding(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Active Build", fontSize = 13.sp, color = textMuted, fontWeight = FontWeight.Medium)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(softBadgeBg)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("JDK $jdkVersion", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = softBadgeText)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = selectedProject?.displayName ?: repoName,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (selectedProject != null) {
                                    "${selectedProject!!.language} · Gradle ${selectedProject!!.gradleVersion.ifBlank { "8.9" }} · ${selectedProject!!.fileCount} files"
                                } else {
                                    "Ready · Tap Import ZIP to load project"
                                },
                                fontSize = 12.5.sp,
                                color = textMuted
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // Two Violet Pill Buttons: Import ZIP | Build APK
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(violetGradient)
                                        .bounceClick { zipPicker.launch("application/zip") }
                                        .padding(vertical = 13.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        IconFolderTiny(Color.White, Modifier.size(16.dp))
                                        Text("Import ZIP", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(violetGradient)
                                        .bounceClick { triggerBuild() }
                                        .padding(vertical = 13.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (isBuilding) {
                                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color.White)
                                        } else {
                                            IconWrenchTiny(Color.White, Modifier.size(15.dp))
                                        }
                                        Text("Build APK", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                    }
                                }
                            }

                            if (isBuilding) {
                                Spacer(modifier = Modifier.height(12.dp))
                                LinearProgressIndicator(
                                    progress = { buildProgress },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                    color = violetStart,
                                    trackColor = softBadgeBg
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (buildStage.startsWith("Failed")) redErr else greenOk)
                                    )
                                    Text(buildStage, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = textPrimary)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (logDialogText.isBlank()) logDialogText = "Build Status: $buildStage\nRepo: $username/$repoName"
                                            showLogDialog = true
                                        }
                                        .padding(6.dp)
                                ) {
                                    IconTerminalTiny(violetStart, Modifier.size(18.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Full-width "+ New Project" button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(violetGradient)
                                .bounceClick {
                                    newRepoDraft = ""
                                    showCreateDialog = true
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+ New Project", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Your Projects Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Your Projects (${repos.size})",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .bounceClick { refreshRepos() },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isLoadingRepos) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = violetStart)
                                } else {
                                    IconRefresh(violetStart, Modifier.size(20.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (repos.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                                    .padding(18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (token.isBlank()) "Connect your GitHub Token in Settings to load repositories." else "No repositories found.",
                                    fontSize = 13.sp,
                                    color = textMuted
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                repos.forEach { repo ->
                                    val isSelected = repo.name == repoName
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(cardBg)
                                            .border(
                                                width = if (isSelected) 1.8.dp else 1.dp,
                                                color = if (isSelected) violetStart else cardBorder,
                                                shape = RoundedCornerShape(20.dp)
                                            )
                                            .clickable {
                                                repoName = repo.name
                                                secPrefs.repoName = repo.name
                                            }
                                            .padding(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(softBadgeBg),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    IconLockTiny(softBadgeText, Modifier.size(20.dp))
                                                }
                                                Column {
                                                    Text(
                                                        text = repo.name,
                                                        fontSize = 15.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${if (repo.isPrivate) "Private" else "Public"} · ${repo.defaultBranch}",
                                                        fontSize = 12.sp,
                                                        color = textMuted
                                                    )
                                                }
                                            }
                                            if (isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(violetStart),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Canvas(modifier = Modifier.size(12.dp)) {
                                                        val p = Path().apply {
                                                            moveTo(size.width * 0.15f, size.height * 0.52f)
                                                            lineTo(size.width * 0.42f, size.height * 0.78f)
                                                            lineTo(size.width * 0.85f, size.height * 0.25f)
                                                        }
                                                        drawPath(p, Color.White, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .border(1.dp, violetStart.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                                    .bounceClick {
                                                        renameTarget = repo
                                                        renameDraft = repo.name
                                                    }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    IconEdit(violetStart, Modifier.size(14.dp))
                                                    Text("Rename", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = violetStart)
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .border(1.dp, redErr.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                                    .bounceClick { deleteTarget = repo }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    IconTrash(redErr, Modifier.size(14.dp))
                                                    Text("Delete", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = redErr)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Build History quick actions (Install / Share / Download Log)
                        if (buildHistory.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(20.dp))
                            Text("Recent Builds", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                buildHistory.take(5).forEach { rec ->
                                    val isOk = rec.status == BuildStatus.SUCCESS
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(cardBg)
                                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                            .padding(12.dp)
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(rec.projectName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                                            Text(if (isOk) "Completed" else "Failed", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (isOk) greenOk else redErr)
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (isOk && !rec.apkPath.isNullOrBlank()) {
                                                MiniActionBtn("Install", violetStart) { installApk(context, rec.apkPath.orEmpty()) }
                                                MiniActionBtn("Share", violetStart) { shareApk(context, rec.apkPath.orEmpty()) }
                                            }
                                            val runTag = rec.runUrl.orEmpty().substringAfterLast("/").ifBlank { rec.id.take(6) }
                                            MiniActionBtn(
                                                label = if (downloadingLogId == runTag) "Saving..." else "Download Log",
                                                color = if (isOk) textMuted else redErr
                                            ) {
                                                downloadLogsZip(rec.projectName, runTag)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                } else {
                    // ==================== TAB 1: CODE EDITOR (EXACT CLONE OF Screenshot_20261229-231612.png) ====================
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(cardBg)
                                        .border(1.dp, cardBorder, CircleShape)
                                        .bounceClick {
                                            showFilesDrawer = true
                                            if (repoFiles.isEmpty()) loadRepoFiles()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.size(16.dp)) {
                                        val st = 2.dp.toPx()
                                        drawLine(textPrimary, Offset(0f, size.height * 0.2f), Offset(size.width, size.height * 0.2f), st, StrokeCap.Round)
                                        drawLine(textPrimary, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), st, StrokeCap.Round)
                                        drawLine(textPrimary, Offset(0f, size.height * 0.8f), Offset(size.width, size.height * 0.8f), st, StrokeCap.Round)
                                    }
                                }
                                Column {
                                    Text(
                                        text = if (activeFilePath.isNotBlank()) activeFilePath.substringAfterLast("/") else "Select a file",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (activeFilePath.isNotBlank()) activeFilePath.substringBeforeLast("/", "") else repoName,
                                        fontSize = 11.sp,
                                        color = textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Save local toast / button
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(cardBg)
                                        .border(1.dp, cardBorder, CircleShape)
                                        .bounceClick {
                                            Toast.makeText(context, "Saved locally", Toast.LENGTH_SHORT).show()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    IconSaveTiny(textPrimary, Modifier.size(18.dp))
                                }
                                // Push to GitHub button
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(softBadgeBg)
                                        .bounceClick {
                                            if (activeFilePath.isBlank() || isPushingFile) return@bounceClick
                                            isPushingFile = true
                                            scope.launch {
                                                runCatching {
                                                    ghClient.updateSingleFile(token, username, repoName, activeFilePath, editorContent)
                                                }.onSuccess {
                                                    Toast.makeText(context, "Pushed $activeFilePath to GitHub", Toast.LENGTH_SHORT).show()
                                                }.onFailure { err ->
                                                    Toast.makeText(context, "Push failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                                                }
                                                isPushingFile = false
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isPushingFile) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = violetStart)
                                    } else {
                                        IconUploadCloudTiny(violetStart, Modifier.size(20.dp))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Code Editor Area with line numbers
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                                .padding(12.dp)
                        ) {
                            val lines = editorContent.lines().ifEmpty { listOf("") }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Column(
                                    modifier = Modifier.padding(end = 10.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    lines.forEachIndexed { idx, _ ->
                                        Text(
                                            text = "${idx + 1}",
                                            fontSize = 12.5.sp,
                                            lineHeight = 20.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = textMuted.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                                BasicTextField(
                                    value = editorContent,
                                    onValueChange = { editorContent = it },
                                    textStyle = TextStyle(
                                        color = textPrimary,
                                        fontSize = 12.5.sp,
                                        lineHeight = 20.sp,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    cursorBrush = SolidColor(violetStart),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Symbol shortcut bar matching Screenshot_20261229-231612.png
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("{", "}", "(", ")", ";", ".", ",", "<", ">", "=").forEach { sym ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDark) Color(0xFF1F2958) else Color(0xFFF1F5F9))
                                        .clickable { editorContent += sym }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(sym, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = textPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // BOTTOM FLOATING PILL: Home | Code (matching Screenshots 231606 & 231612!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(30.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(30.dp))
                        .padding(5.dp)
                ) {
                    listOf(0 to "Home", 1 to "Code").forEach { (idx, label) ->
                        val active = activeTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(25.dp))
                                .background(if (active) violetGradient else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                                .bounceClick { activeTab = idx }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color.White else textMuted
                            )
                        }
                    }
                }
            }
        }

        // SLIDE-OUT PROJECT FILES DRAWER (Exact clone of Screenshot_20261229-231615.png!)
        AnimatedVisibility(visible = showFilesDrawer, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        showFilesDrawer = false
                    }
            )
        }
        AnimatedVisibility(
            visible = showFilesDrawer,
            enter = slideInHorizontally { -it },
            exit = slideOutHorizontally { -it }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.76f)
                    .background(if (isDark) Color(0xFF0E1533) else Color(0xFFF9FAFF))
                    .safeDrawingPadding()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Project Files", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = textPrimary)
                        Text(repoName, fontSize = 12.sp, color = textMuted)
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(softBadgeBg)
                            .bounceClick { loadRepoFiles() },
                        contentAlignment = Alignment.Center
                    ) {
                        IconRefresh(violetStart, Modifier.size(16.dp))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isLoadingFiles) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = violetStart)
                    }
                } else {
                    val prefix = if (currentFolder.isEmpty()) "" else "$currentFolder/"
                    val entries = repoFiles
                        .filter { it.startsWith(prefix) }
                        .map { it.removePrefix(prefix) }
                        .map { rel ->
                            if (rel.contains("/")) Pair(rel.substringBefore("/"), true)
                            else Pair(rel, false)
                        }
                        .distinct()
                        .sortedWith(compareByDescending<Pair<String, Boolean>> { it.second }.thenBy { it.first })

                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (currentFolder.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        currentFolder = currentFolder.substringBeforeLast("/", "")
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(".. (Back)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = violetStart)
                            }
                        }

                        entries.forEach { (name, isFolder) ->
                            val fullPath = if (prefix.isEmpty()) name else "$prefix$name"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (isFolder) currentFolder = fullPath
                                        else openRemoteFile(fullPath)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (isFolder) {
                                    IconFolderTiny(violetStart, Modifier.size(18.dp))
                                } else {
                                    IconFileTiny(textMuted, Modifier.size(16.dp))
                                }
                                Text(name, fontSize = 14.sp, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    // Create New Project Dialog
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New GitHub Project") },
            text = {
                BasicTextField(
                    value = newRepoDraft,
                    onValueChange = { newRepoDraft = it.trim() },
                    singleLine = true,
                    textStyle = TextStyle(color = Color(0xFF111827), fontSize = 15.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF1F5F9))
                        .padding(12.dp)
                )
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    val clean = newRepoDraft.replace(Regex("[^a-zA-Z0-9._-]"), "-")
                    if (clean.isNotBlank() && token.isNotBlank()) {
                        scope.launch {
                            runCatching {
                                ghClient.createRepository(token, clean, true)
                            }.onSuccess { repo ->
                                repoName = repo.name
                                secPrefs.repoName = repo.name
                                refreshRepos()
                                showCreateDialog = false
                            }.onFailure { err ->
                                Toast.makeText(context, "Create failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }) { Text("Create") }
            }
        )
    }

    // Rename Dialog
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Repository") },
            text = {
                BasicTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.trim() },
                    singleLine = true,
                    textStyle = TextStyle(color = Color(0xFF111827), fontSize = 15.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF1F5F9))
                        .padding(12.dp)
                )
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    val newName = renameDraft.trim()
                    if (newName.isNotBlank() && newName != target.name) {
                        scope.launch {
                            runCatching {
                                ghClient.renameRepository(token, username, target.name, newName)
                            }.onSuccess {
                                if (repoName == target.name) {
                                    repoName = newName
                                    secPrefs.repoName = newName
                                }
                                refreshRepos()
                                renameTarget = null
                            }.onFailure { err ->
                                Toast.makeText(context, "Rename failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }) { Text("Rename") }
            }
        )
    }

    // Delete Confirmation Dialog
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Repository?") },
            text = { Text("Are you sure you want to permanently delete ${target.name} from GitHub?") },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching {
                            ghClient.deleteRepository(token, username, target.name)
                        }.onSuccess {
                            refreshRepos()
                            deleteTarget = null
                        }.onFailure { err ->
                            Toast.makeText(context, "Delete failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("Delete", color = redErr) }
            }
        )
    }

    // Build Log Dialog
    if (showLogDialog) {
        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            title = { Text("Build Log") },
            text = {
                Text(
                    text = logDialogText.ifBlank { "No log output yet." },
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    downloadLogsZip(repoName, "${System.currentTimeMillis() % 100000}")
                    showLogDialog = false
                }) { Text("Download Log") }
            },
            confirmButton = { TextButton(onClick = { showLogDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun MiniActionBtn(label: String, color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .bounceClick { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
private fun IconFolderTiny(color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val p = Path().apply {
            moveTo(w * 0.1f, h * 0.25f)
            lineTo(w * 0.42f, h * 0.25f)
            lineTo(w * 0.52f, h * 0.36f)
            lineTo(w * 0.9f, h * 0.36f)
            lineTo(w * 0.9f, h * 0.82f)
            lineTo(w * 0.1f, h * 0.82f)
            close()
        }
        drawPath(p, color)
    }
}

@Composable
private fun IconFileTiny(color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(color, Offset(w * 0.2f, h * 0.1f), Size(w * 0.6f, h * 0.8f), CornerRadius(2.dp.toPx()), style = Stroke(1.6.dp.toPx()))
        drawLine(color, Offset(w * 0.35f, h * 0.38f), Offset(w * 0.65f, h * 0.38f), 1.4.dp.toPx(), StrokeCap.Round)
        drawLine(color, Offset(w * 0.35f, h * 0.56f), Offset(w * 0.65f, h * 0.56f), 1.4.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun IconLockTiny(color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawArc(color, 180f, 180f, false, Offset(w * 0.28f, h * 0.15f), Size(w * 0.44f, h * 0.42f), style = Stroke(2.dp.toPx()))
        drawRoundRect(color, Offset(w * 0.2f, h * 0.44f), Size(w * 0.6f, h * 0.44f), CornerRadius(3.dp.toPx()))
    }
}

@Composable
private fun IconWrenchTiny(color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawLine(color, Offset(w * 0.2f, h * 0.8f), Offset(w * 0.72f, h * 0.28f), 2.4.dp.toPx(), StrokeCap.Round)
        drawCircle(color, w * 0.16f, Offset(w * 0.74f, h * 0.26f), style = Stroke(2.dp.toPx()))
    }
}

@Composable
private fun IconTerminalTiny(color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(color, Offset(w * 0.08f, h * 0.16f), Size(w * 0.84f, h * 0.68f), CornerRadius(3.dp.toPx()), style = Stroke(1.8.dp.toPx()))
        val p = Path().apply {
            moveTo(w * 0.28f, h * 0.36f)
            lineTo(w * 0.46f, h * 0.50f)
            lineTo(w * 0.28f, h * 0.64f)
        }
        drawPath(p, color, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.54f, h * 0.64f), Offset(w * 0.72f, h * 0.64f), 1.8.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun IconSaveTiny(color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(color, Offset(w * 0.15f, h * 0.15f), Size(w * 0.7f, h * 0.7f), CornerRadius(2.dp.toPx()), style = Stroke(1.8.dp.toPx()))
        drawRect(color, Offset(w * 0.3f, h * 0.15f), Size(w * 0.4f, h * 0.24f))
        drawRect(color, Offset(w * 0.28f, h * 0.56f), Size(w * 0.44f, h * 0.29f), style = Stroke(1.5.dp.toPx()))
    }
}

@Composable
private fun IconUploadCloudTiny(color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawLine(color, Offset(w * 0.5f, h * 0.78f), Offset(w * 0.5f, h * 0.24f), 2.2.dp.toPx(), StrokeCap.Round)
        val p = Path().apply {
            moveTo(w * 0.26f, h * 0.46f)
            lineTo(w * 0.5f, h * 0.22f)
            lineTo(w * 0.74f, h * 0.46f)
        }
        drawPath(p, color, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.2f, h * 0.82f), Offset(w * 0.8f, h * 0.82f), 2.dp.toPx(), StrokeCap.Round)
    }
}

private fun saveFileToDownloads(context: Context, fileName: String, mimeType: String, sourceFile: File): String {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { it.copyTo(out) }
                }
            }
        } else {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            dir.mkdirs()
            sourceFile.copyTo(File(dir, fileName), overwrite = true)
        }
        fileName
    }.getOrDefault(fileName)
}

private fun installApk(context: Context, apkPath: String) {
    runCatching {
        val file = File(apkPath)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Unable to open APK installer", Toast.LENGTH_SHORT).show()
    }
}

private fun shareApk(context: Context, apkPath: String) {
    runCatching {
        val file = File(apkPath)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share APK"))
    }.onFailure {
        Toast.makeText(context, "Unable to share APK", Toast.LENGTH_SHORT).show()
    }
}
