package com.jarvis.assistant.cloudapk

import android.net.Uri
import org.json.JSONObject

enum class AppTab {
    HOME,
    CODE,
    PREVIEW
}

data class GitHubUser(
    val login: String,
    val name: String,
    val publicRepos: Int,
    val avatarUrl: String
)

data class GitHubRepo(
    val name: String,
    val fullName: String,
    val isPrivate: Boolean,
    val defaultBranch: String,
    val updatedAt: String
)

data class ProjectInfo(
    val uri: Uri,
    val displayName: String,
    val language: String,
    val moduleName: String,
    val gradleVersion: String,
    val agpVersion: String,
    val fileCount: Int,
    val totalSizeBytes: Long
)

enum class BuildStatus {
    SUCCESS,
    FAILED,
    IN_PROGRESS
}

data class BuildRecord(
    val id: String,
    val projectName: String,
    val timestampMillis: Long,
    val status: BuildStatus,
    val apkFileName: String?,
    val apkPath: String?,
    val apkSizeBytes: Long,
    val jdkVersion: Int,
    val errorMessage: String?,
    val runUrl: String?
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("projectName", projectName)
        put("timestampMillis", timestampMillis)
        put("status", status.name)
        put("apkFileName", apkFileName ?: "")
        put("apkPath", apkPath ?: "")
        put("apkSizeBytes", apkSizeBytes)
        put("jdkVersion", jdkVersion)
        put("errorMessage", errorMessage ?: "")
        put("runUrl", runUrl ?: "")
    }

    companion object {
        fun fromJson(obj: JSONObject): BuildRecord = BuildRecord(
            id = obj.optString("id"),
            projectName = obj.optString("projectName"),
            timestampMillis = obj.optLong("timestampMillis"),
            status = runCatching { BuildStatus.valueOf(obj.optString("status")) }
                .getOrDefault(BuildStatus.FAILED),
            apkFileName = obj.optString("apkFileName").ifBlank { null },
            apkPath = obj.optString("apkPath").ifBlank { null },
            apkSizeBytes = obj.optLong("apkSizeBytes", 0L),
            jdkVersion = obj.optInt("jdkVersion", 17),
            errorMessage = obj.optString("errorMessage").ifBlank { null },
            runUrl = obj.optString("runUrl").ifBlank { null }
        )
    }
}

data class ExtractedFile(
    val path: String,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ExtractedFile) return false
        return path == other.path && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = 31 * path.hashCode() + bytes.contentHashCode()
}

data class MainUiState(
    val isDarkMode: Boolean = false,
    val hasToken: Boolean = false,
    val githubUser: GitHubUser? = null,
    val repoName: String = "cloud-apk-builder",
    val repositories: List<GitHubRepo> = emptyList(),
    val isLoadingRepos: Boolean = false,
    val jdkVersion: Int = 17,
    val gradleTaskOverride: String = "",
    val copyToPublicDocuments: Boolean = true,
    val selectedProject: ProjectInfo? = null,
    val isBuilding: Boolean = false,
    val buildStageText: String = "Ready",
    val buildProgress: Float = 0f,
    val activeRunLog: String = "",
    val buildHistory: List<BuildRecord> = emptyList(),
    val statusBanner: String? = null,
    val isBusy: Boolean = false,
    // Code Editor & File Tree
    val projectFiles: Map<String, String> = emptyMap(),
    val openFilePath: String? = null,
    val editorText: String = "",
    val editorDirty: Boolean = false,
    val fileSourceLabel: String = "No project loaded",
    val isLoadingFiles: Boolean = false,
    // Live Preview
    val previewUrl: String = "",
    val previewHtml: String = "",
    val useMobileFrame: Boolean = true,
    val previewStatus: String = "Ready"
)
