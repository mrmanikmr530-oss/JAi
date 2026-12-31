package com.jarvis.assistant.ui.settings

import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.cloudapk.GitHubApiClient
import com.jarvis.assistant.cloudapk.GitHubRepo
import com.jarvis.assistant.cloudapk.SecurePreferences
import com.jarvis.assistant.ui.components.IconBack
import com.jarvis.assistant.ui.components.IconEdit
import com.jarvis.assistant.ui.components.IconRefresh
import com.jarvis.assistant.ui.components.IconTrash
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.bounceClick
import kotlinx.coroutines.launch

@Composable
fun GitHubSettingsScreen(
    onOpenBuilder: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalJarvisPalette.current
    val isDark = palette.isDark
    val scope = rememberCoroutineScope()

    val secPrefs = remember { SecurePreferences(context) }
    val ghClient = remember { GitHubApiClient() }

    val bg = if (isDark) Color(0xFF0A0C12) else Color(0xFFF3F4F6)
    val cardBg = if (isDark) Color(0xFF141923) else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) Color(0xFF263042) else Color(0xFFE5E7EB)
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val accent = Color(0xFF6366F1)
    val greenOk = Color(0xFF10B981)
    val redErr = Color(0xFFEF4444)

    var tokenInput by remember { mutableStateOf(secPrefs.githubToken.orEmpty()) }
    var username by remember { mutableStateOf(secPrefs.githubUsername.orEmpty()) }
    var activeRepo by remember { mutableStateOf(secPrefs.repoName) }
    var jdkVersion by remember { mutableIntStateOf(secPrefs.jdkVersion) }
    var gradleTask by remember { mutableStateOf(secPrefs.gradleTaskOverride) }

    var repos by remember { mutableStateOf<List<GitHubRepo>>(emptyList()) }
    var isLoadingRepos by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Configure your GitHub connection and repositories") }

    var renameTarget by remember { mutableStateOf<GitHubRepo?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<GitHubRepo?>(null) }

    val loadRepos: () -> Unit = {
        val t = secPrefs.githubToken.orEmpty().ifBlank { tokenInput.trim() }
        if (t.isNotBlank()) {
            isLoadingRepos = true
            scope.launch {
                runCatching {
                    ghClient.listRepositories(t)
                }.onSuccess { list ->
                    repos = list
                    statusText = "Loaded ${list.size} repositories"
                }.onFailure { err ->
                    statusText = "Load failed: ${err.localizedMessage}"
                }
                isLoadingRepos = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!secPrefs.githubToken.isNullOrBlank()) loadRepos()
    }

    val verifyToken: () -> Unit = {
        val t = tokenInput.trim()
        if (t.isEmpty()) {
            Toast.makeText(context, "Enter your GitHub PAT token", Toast.LENGTH_SHORT).show()
        } else {
            isVerifying = true
            scope.launch {
                runCatching {
                    ghClient.verifyUser(t)
                }.onSuccess { user ->
                    secPrefs.githubToken = t
                    secPrefs.githubUsername = user.login
                    username = user.login
                    statusText = "Connected as @${user.login}"
                    Toast.makeText(context, "Connected as @${user.login}", Toast.LENGTH_SHORT).show()
                    loadRepos()
                }.onFailure { err ->
                    statusText = "Verify failed: ${err.localizedMessage}"
                }
                isVerifying = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(36.dp).bounceClick { onBack() }, contentAlignment = Alignment.Center) {
                    IconBack(textPrimary, Modifier.size(20.dp))
                }
                Text("GitHub Settings", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .bounceClick { onOpenBuilder() }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text("Open Builder", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = accent)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Token & Defaults Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Account & Build Defaults", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                if (username.isNotBlank()) {
                    Text("@$username", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = greenOk)
                }
            }

            GhField("GitHub PAT Token", tokenInput, { tokenInput = it }, "ghp_xxxxxxxxxxxx", true, textPrimary, textSecondary, cardBorder)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent)
                    .bounceClick { verifyToken() }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Verify & Save Token", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }

            GhField("Default Build Repo", activeRepo, { activeRepo = it; secPrefs.repoName = it }, "cloud-apk-builder", false, textPrimary, textSecondary, cardBorder)
            GhField("Gradle Task Override", gradleTask, { gradleTask = it; secPrefs.gradleTaskOverride = it }, "assembleDebug", false, textPrimary, textSecondary, cardBorder)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("JDK Version", fontSize = 13.sp, color = textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(11, 17, 21).forEach { v ->
                        val active = jdkVersion == v
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent else bg)
                                .border(1.dp, if (active) accent else cardBorder, RoundedCornerShape(10.dp))
                                .bounceClick { jdkVersion = v; secPrefs.jdkVersion = v }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("JDK $v", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (active) Color.White else textPrimary)
                        }
                    }
                }
            }

            Text(statusText, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = textSecondary)
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Repositories Management Section (Select, Rename/Edit, Delete)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("YOUR REPOSITORIES", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textSecondary)
            Box(modifier = Modifier.size(32.dp).bounceClick { loadRepos() }, contentAlignment = Alignment.Center) {
                if (isLoadingRepos) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = accent, strokeWidth = 2.dp)
                } else {
                    IconRefresh(textPrimary, Modifier.size(18.dp))
                }
            }
        }

        if (repos.isEmpty() && !isLoadingRepos) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Verify token to load & manage your GitHub repos", fontSize = 13.sp, color = textSecondary)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                repos.forEach { repo ->
                    val isSelected = repo.name.equals(activeRepo, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(
                                width = if (isSelected) 1.8.dp else 1.dp,
                                color = if (isSelected) accent else cardBorder,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                activeRepo = repo.name
                                secPrefs.repoName = repo.name
                                Toast.makeText(context, "Selected ${repo.name}", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = repo.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) accent else textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${if (repo.isPrivate) "Private" else "Public"} • ${repo.defaultBranch}",
                                fontSize = 11.sp,
                                color = textSecondary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Edit / Rename button
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.14f))
                                    .bounceClick {
                                        renameTarget = repo
                                        renameText = repo.name
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                IconEdit(accent, Modifier.size(16.dp))
                            }
                            // Delete button
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(redErr.copy(alpha = 0.14f))
                                    .bounceClick { deleteTarget = repo },
                                contentAlignment = Alignment.Center
                            ) {
                                IconTrash(redErr, Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    // Rename Repository Dialog
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Repository") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter new name for '${target.name}':", fontSize = 13.sp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, accent, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        BasicTextField(
                            value = renameText,
                            onValueChange = { renameText = it },
                            singleLine = true,
                            textStyle = TextStyle(color = textPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val newName = renameText.trim()
                    val t = secPrefs.githubToken.orEmpty()
                    val owner = secPrefs.githubUsername.orEmpty()
                    if (newName.isNotEmpty() && t.isNotEmpty() && owner.isNotEmpty()) {
                        renameTarget = null
                        scope.launch {
                            runCatching {
                                ghClient.renameRepository(t, owner, target.name, newName)
                            }.onSuccess { updated ->
                                if (activeRepo == target.name) {
                                    activeRepo = updated.name
                                    secPrefs.repoName = updated.name
                                }
                                Toast.makeText(context, "Renamed to ${updated.name}", Toast.LENGTH_SHORT).show()
                                loadRepos()
                            }.onFailure { err ->
                                Toast.makeText(context, "Rename failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Delete Repository Confirmation Dialog
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Repository?") },
            text = { Text("Permanently delete '${target.fullName}' from GitHub? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    val t = secPrefs.githubToken.orEmpty()
                    val owner = secPrefs.githubUsername.orEmpty()
                    deleteTarget = null
                    scope.launch {
                        runCatching {
                            ghClient.deleteRepository(t, owner, target.name)
                        }.onSuccess {
                            Toast.makeText(context, "Deleted ${target.name}", Toast.LENGTH_SHORT).show()
                            loadRepos()
                        }.onFailure { err ->
                            Toast.makeText(context, "Delete failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("Delete", color = redErr) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GhField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    border: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 12.sp, color = textSecondary)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (value.isEmpty()) Text(placeholder, fontSize = 13.sp, color = textSecondary.copy(alpha = 0.6f))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = textPrimary, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                cursorBrush = SolidColor(Color(0xFF6366F1)),
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
