package com.jarvis.assistant.cloudapk

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

object ProjectInspector {

    suspend fun inspectZip(context: Context, uri: Uri): ProjectInfo = withContext(Dispatchers.IO) {
        val fileName = queryDisplayName(context, uri).removeSuffix(".zip")
        var fileCount = 0
        var totalSize = 0L
        var hasKotlin = false
        var gradleVersion = "Auto"
        var agpVersion = "Auto"
        var moduleName = ":app"

        val cr = context.contentResolver
        cr.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && !shouldIgnore(entry.name)) {
                        fileCount++
                        val data = readEntryBytes(zis)
                        totalSize += data.size

                        val lower = entry.name.lowercase()
                        if (lower.endsWith(".kt") || lower.endsWith(".kts")) {
                            hasKotlin = true
                        }
                        if (lower.endsWith("gradle-wrapper.properties")) {
                            val text = data.toString(Charsets.UTF_8)
                            Regex("gradle-([0-9.]+)-").find(text)?.groupValues?.getOrNull(1)?.let {
                                gradleVersion = it
                            }
                        }
                        if (lower.endsWith("build.gradle") || lower.endsWith("build.gradle.kts")) {
                            val text = data.toString(Charsets.UTF_8)
                            Regex("com\\.android\\.application['\"]?\\s*(?:version\\s*['\"]|:\\s*)([0-9.]+)")
                                .find(text)?.groupValues?.getOrNull(1)?.let {
                                    agpVersion = it
                                }
                            Regex("com\\.android\\.tools\\.build:gradle:([0-9.]+)")
                                .find(text)?.groupValues?.getOrNull(1)?.let {
                                    agpVersion = it
                                }
                        }
                        if (lower.endsWith("settings.gradle") || lower.endsWith("settings.gradle.kts")) {
                            val text = data.toString(Charsets.UTF_8)
                            Regex("include\\s*\\(?['\"](:[a-zA-Z0-9_-]+)['\"]")
                                .find(text)?.groupValues?.getOrNull(1)?.let {
                                    moduleName = it
                                }
                        }
                    }
                    entry = zis.nextEntry
                }
            }
        } ?: error("Unable to open selected ZIP file.")

        ProjectInfo(
            uri = uri,
            displayName = fileName,
            language = if (hasKotlin) "Kotlin" else "Java",
            moduleName = moduleName,
            gradleVersion = gradleVersion,
            agpVersion = agpVersion,
            fileCount = fileCount,
            totalSizeBytes = totalSize
        )
    }

    suspend fun extractZipFiles(context: Context, uri: Uri): List<ExtractedFile> =
        withContext(Dispatchers.IO) {
            val rawFiles = mutableListOf<ExtractedFile>()
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val normalized = entry.name.replace("\\", "/").trimStart('/')
                        if (!entry.isDirectory && normalized.isNotBlank() && !shouldIgnore(normalized)) {
                            rawFiles.add(ExtractedFile(normalized, readEntryBytes(zis)))
                        }
                        entry = zis.nextEntry
                    }
                }
            } ?: error("Could not read ZIP file.")

            // Strip common wrapping root folder if all files share it
            val firstSegments = rawFiles.mapNotNull { it.path.substringBefore('/', missingDelimiterValue = "").ifBlank { null } }.distinct()
            val allHaveSlash = rawFiles.all { it.path.contains('/') }
            if (allHaveSlash && firstSegments.size == 1) {
                val prefix = firstSegments.first() + "/"
                rawFiles.map { it.copy(path = it.path.removePrefix(prefix)) }
            } else {
                rawFiles
            }
        }

    private fun shouldIgnore(path: String): Boolean {
        val lower = path.lowercase()
        return lower.contains("__macosx/") ||
            lower.endsWith(".ds_store") ||
            lower.startsWith(".git/") ||
            lower.contains("/.git/") ||
            lower.contains("/build/") ||
            lower.startsWith("build/") ||
            lower.contains("/.gradle/") ||
            lower.startsWith(".gradle/")
    }

    private fun readEntryBytes(zis: ZipInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var count: Int
        while (zis.read(buffer).also { count = it } != -1) {
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx) ?: "Project.zip"
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Project.zip"
    }
}
