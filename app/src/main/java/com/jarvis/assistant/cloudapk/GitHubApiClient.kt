package com.jarvis.assistant.cloudapk

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class GitHubApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val baseUrl = "https://api.github.com"

    private fun Request.Builder.githubHeaders(token: String): Request.Builder = this
        .header("Authorization", "Bearer $token")
        .header("Accept", "application/vnd.github+json")
        .header("X-GitHub-Api-Version", "2022-11-28")
        .header("User-Agent", "CloudApkBuilder-Android")

    suspend fun verifyUser(token: String): GitHubUser = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/user")
            .githubHeaders(token)
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("GitHub auth failed (${res.code}): ${parseErrorMessage(body)}")
            }
            val json = JSONObject(body)
            GitHubUser(
                login = json.getString("login"),
                name = json.optString("name", json.getString("login")),
                publicRepos = json.optInt("public_repos", 0) + json.optInt("total_private_repos", 0),
                avatarUrl = json.optString("avatar_url", "")
            )
        }
    }

    suspend fun listRepositories(token: String): List<GitHubRepo> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/user/repos?per_page=100&sort=updated&affiliation=owner")
            .githubHeaders(token)
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("Could not load repositories (${res.code}): ${parseErrorMessage(body)}")
            }
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        GitHubRepo(
                            name = obj.getString("name"),
                            fullName = obj.getString("full_name"),
                            isPrivate = obj.optBoolean("private", false),
                            defaultBranch = obj.optString("default_branch", "main"),
                            updatedAt = obj.optString("updated_at", "").take(10)
                        )
                    )
                }
            }
        }
    }

    suspend fun getOrCreateRepository(
        token: String,
        owner: String,
        repoName: String,
        isPrivate: Boolean
    ): GitHubRepo = withContext(Dispatchers.IO) {
        val getReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repoName")
            .githubHeaders(token)
            .get()
            .build()

        client.newCall(getReq).execute().use { res ->
            if (res.isSuccessful) {
                val obj = JSONObject(res.body?.string().orEmpty())
                return@withContext GitHubRepo(
                    name = obj.getString("name"),
                    fullName = obj.getString("full_name"),
                    isPrivate = obj.optBoolean("private", false),
                    defaultBranch = obj.optString("default_branch", "main"),
                    updatedAt = obj.optString("updated_at", "").take(10)
                )
            }
        }

        createRepository(token, repoName, isPrivate)
    }

    suspend fun createRepository(
        token: String,
        repoName: String,
        isPrivate: Boolean
    ): GitHubRepo = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("name", repoName)
            put("private", isPrivate)
            put("auto_init", true)
            put("description", "Managed by CloudAPK Builder")
        }

        val req = Request.Builder()
            .url("$baseUrl/user/repos")
            .githubHeaders(token)
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("Create repo failed (${res.code}): ${parseErrorMessage(body)}")
            }
            val obj = JSONObject(body)
            GitHubRepo(
                name = obj.getString("name"),
                fullName = obj.getString("full_name"),
                isPrivate = obj.optBoolean("private", false),
                defaultBranch = obj.optString("default_branch", "main"),
                updatedAt = obj.optString("updated_at", "").take(10)
            )
        }
    }

    suspend fun emptyRepository(
        token: String,
        owner: String,
        repo: String,
        branch: String = "main"
    ) = withContext(Dispatchers.IO) {
        val emptyTreePayload = JSONObject().put("tree", JSONArray())
        val treeReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/git/trees")
            .githubHeaders(token)
            .post(emptyTreePayload.toString().toRequestBody(jsonMedia))
            .build()

        val emptyTreeSha = client.newCall(treeReq).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("Failed to create empty tree (${res.code}): ${parseErrorMessage(body)}")
            }
            JSONObject(body).getString("sha")
        }

        val commitPayload = JSONObject().apply {
            put("message", "Clear repository files via CloudAPK Builder")
            put("tree", emptyTreeSha)
            put("parents", JSONArray())
        }
        val commitReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/git/commits")
            .githubHeaders(token)
            .post(commitPayload.toString().toRequestBody(jsonMedia))
            .build()

        val commitSha = client.newCall(commitReq).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("Failed to create clear commit (${res.code}): ${parseErrorMessage(body)}")
            }
            JSONObject(body).getString("sha")
        }

        val refPayload = JSONObject().apply {
            put("sha", commitSha)
            put("force", true)
        }
        val refReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/git/refs/heads/$branch")
            .githubHeaders(token)
            .patch(refPayload.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(refReq).execute().use { res ->
            if (!res.isSuccessful) {
                val createRefPayload = JSONObject().apply {
                    put("ref", "refs/heads/$branch")
                    put("sha", commitSha)
                }
                val createRefReq = Request.Builder()
                    .url("$baseUrl/repos/$owner/$repo/git/refs")
                    .githubHeaders(token)
                    .post(createRefPayload.toString().toRequestBody(jsonMedia))
                    .build()
                client.newCall(createRefReq).execute().use { cRes ->
                    if (!cRes.isSuccessful) {
                        throw IOException("Failed to reset branch (${cRes.code})")
                    }
                }
            }
        }
    }

    suspend fun uploadFilesInSingleCommit(
        token: String,
        owner: String,
        repo: String,
        branch: String,
        files: List<ExtractedFile>,
        commitMessage: String,
        onProgress: (Float, String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val treeItems = JSONArray()
        val total = files.size.coerceAtLeast(1)

        files.forEachIndexed { index, file ->
            val b64 = Base64.encodeToString(file.bytes, Base64.NO_WRAP)
            val blobPayload = JSONObject().apply {
                put("content", b64)
                put("encoding", "base64")
            }
            val blobReq = Request.Builder()
                .url("$baseUrl/repos/$owner/$repo/git/blobs")
                .githubHeaders(token)
                .post(blobPayload.toString().toRequestBody(jsonMedia))
                .build()

            val blobSha = client.newCall(blobReq).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throw IOException("Upload failed for ${file.path} (${res.code}): ${parseErrorMessage(body)}")
                }
                JSONObject(body).getString("sha")
            }

            treeItems.put(
                JSONObject().apply {
                    put("path", file.path)
                    put("mode", "100644")
                    put("type", "blob")
                    put("sha", blobSha)
                }
            )

            val fraction = (index + 1).toFloat() / total.toFloat()
            onProgress(fraction * 0.45f, "Uploading (${index + 1}/$total): ${file.path.substringAfterLast('/')}")
        }

        val treePayload = JSONObject().put("tree", treeItems)
        val treeReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/git/trees")
            .githubHeaders(token)
            .post(treePayload.toString().toRequestBody(jsonMedia))
            .build()

        val treeSha = client.newCall(treeReq).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("Failed creating Git tree (${res.code}): ${parseErrorMessage(body)}")
            }
            JSONObject(body).getString("sha")
        }

        val commitPayload = JSONObject().apply {
            put("message", commitMessage)
            put("tree", treeSha)
            put("parents", JSONArray())
        }
        val commitReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/git/commits")
            .githubHeaders(token)
            .post(commitPayload.toString().toRequestBody(jsonMedia))
            .build()

        val commitSha = client.newCall(commitReq).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("Failed creating commit (${res.code}): ${parseErrorMessage(body)}")
            }
            JSONObject(body).getString("sha")
        }

        val refPayload = JSONObject().apply {
            put("sha", commitSha)
            put("force", true)
        }
        val refReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/git/refs/heads/$branch")
            .githubHeaders(token)
            .patch(refPayload.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(refReq).execute().use { res ->
            if (!res.isSuccessful) {
                val createRefPayload = JSONObject().apply {
                    put("ref", "refs/heads/$branch")
                    put("sha", commitSha)
                }
                val createReq = Request.Builder()
                    .url("$baseUrl/repos/$owner/$repo/git/refs")
                    .githubHeaders(token)
                    .post(createRefPayload.toString().toRequestBody(jsonMedia))
                    .build()
                client.newCall(createReq).execute().use { cRes ->
                    if (!cRes.isSuccessful) {
                        throw IOException("Failed updating branch ref (${cRes.code})")
                    }
                }
            }
        }
    }

    suspend fun triggerWorkflow(
        token: String,
        owner: String,
        repo: String,
        workflowFileName: String,
        branch: String,
        jdkVersion: Int,
        gradleTask: String
    ) = withContext(Dispatchers.IO) {
        val inputs = JSONObject().apply {
            put("jdk_version", jdkVersion.toString())
            put("gradle_task", gradleTask.ifBlank { "assembleDebug" })
        }
        val payload = JSONObject().apply {
            put("ref", branch)
            put("inputs", inputs)
        }
        val req = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/actions/workflows/$workflowFileName/dispatches")
            .githubHeaders(token)
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                val body = res.body?.string().orEmpty()
                throw IOException("Failed to trigger workflow (${res.code}): ${parseErrorMessage(body)}")
            }
        }
    }

    data class WorkflowRunStatus(
        val runId: Long,
        val status: String,
        val conclusion: String?,
        val htmlUrl: String
    )

    suspend fun getLatestWorkflowRun(
        token: String,
        owner: String,
        repo: String
    ): WorkflowRunStatus? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/actions/runs?per_page=1")
            .githubHeaders(token)
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@withContext null
            val runs = JSONObject(res.body?.string().orEmpty()).optJSONArray("workflow_runs")
                ?: return@withContext null
            if (runs.length() == 0) return@withContext null
            val run = runs.getJSONObject(0)
            WorkflowRunStatus(
                runId = run.getLong("id"),
                status = run.optString("status", "queued"),
                conclusion = if (run.isNull("conclusion")) null else run.optString("conclusion"),
                htmlUrl = run.optString("html_url", "")
            )
        }
    }

    suspend fun downloadArtifactZipToFile(
        token: String,
        owner: String,
        repo: String,
        runId: Long,
        targetFile: java.io.File
    ): java.io.File = withContext(Dispatchers.IO) {
        val listReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/actions/runs/$runId/artifacts")
            .githubHeaders(token)
            .get()
            .build()

        val artifactId = client.newCall(listReq).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("Could not fetch artifacts (${res.code}): ${parseErrorMessage(body)}")
            }
            val arr = JSONObject(body).optJSONArray("artifacts")
                ?: throw IOException("No artifacts found for this build.")
            if (arr.length() == 0) throw IOException("Build succeeded, but no APK artifact was uploaded.")
            arr.getJSONObject(0).getLong("id")
        }

        val dlReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/actions/artifacts/$artifactId/zip")
            .githubHeaders(token)
            .get()
            .build()

        client.newCall(dlReq).execute().use { res ->
            if (!res.isSuccessful) {
                throw IOException("Artifact download failed (${res.code})")
            }
            val body = res.body ?: throw IOException("Downloaded artifact is empty.")
            body.byteStream().use { input ->
                java.io.FileOutputStream(targetFile).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            }
        }
        targetFile
    }


    suspend fun listRepoFilePaths(
        token: String,
        owner: String,
        repo: String,
        branch: String = "main"
    ): List<String> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/git/trees/$branch?recursive=1")
            .githubHeaders(token)
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("Failed to fetch file tree (${res.code}): ${parseErrorMessage(body)}")
            }
            val tree = JSONObject(body).optJSONArray("tree") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until tree.length()) {
                    val item = tree.getJSONObject(i)
                    if (item.optString("type") == "blob") {
                        add(item.getString("path"))
                    }
                }
            }
        }
    }

    suspend fun getFileContent(
        token: String,
        owner: String,
        repo: String,
        filePath: String,
        branch: String = "main"
    ): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/contents/$filePath?ref=$branch")
            .githubHeaders(token)
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("Failed to load $filePath (${res.code}): ${parseErrorMessage(body)}")
            }
            val json = JSONObject(body)
            val encoded = json.optString("content", "").replace("\n", "").replace("\r", "")
            val decoded = Base64.decode(encoded, Base64.DEFAULT)
            String(decoded, Charsets.UTF_8)
        }
    }

    suspend fun updateSingleFile(
        token: String,
        owner: String,
        repo: String,
        filePath: String,
        content: String,
        branch: String = "main",
        commitMessage: String = "Update $filePath via CloudAPK Builder"
    ) = withContext(Dispatchers.IO) {
        var existingSha: String? = null
        val getReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/contents/$filePath?ref=$branch")
            .githubHeaders(token)
            .get()
            .build()
        client.newCall(getReq).execute().use { res ->
            if (res.isSuccessful) {
                existingSha = JSONObject(res.body?.string().orEmpty()).optString("sha").ifBlank { null }
            }
        }

        val payload = JSONObject().apply {
            put("message", commitMessage)
            put("content", Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            put("branch", branch)
            existingSha?.let { put("sha", it) }
        }
        val putReq = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/contents/$filePath")
            .githubHeaders(token)
            .put(payload.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(putReq).execute().use { res ->
            if (!res.isSuccessful) {
                val body = res.body?.string().orEmpty()
                throw IOException("Failed to save $filePath (${res.code}): ${parseErrorMessage(body)}")
            }
        }
    }

    suspend fun deleteRepository(
        token: String,
        owner: String,
        repo: String
    ) = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo")
            .githubHeaders(token)
            .delete()
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful && res.code != 204) {
                val body = res.body?.string().orEmpty()
                val hint = if (res.code == 403) " (Make sure your token has the 'delete_repo' scope)" else ""
                throw IOException("Delete repo failed (${res.code}): ${parseErrorMessage(body)}$hint")
            }
        }
    }

    private fun parseErrorMessage(body: String): String {
        return runCatching { JSONObject(body).optString("message", body) }
            .getOrDefault(body)
            .ifBlank { "Unknown error" }
    }

    suspend fun downloadWorkflowLogsZipToFile(
        token: String,
        owner: String,
        repo: String,
        runId: Long,
        targetFile: java.io.File
    ): java.io.File = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/repos/$owner/$repo/actions/runs/$runId/logs")
            .githubHeaders(token)
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                val body = res.body?.string().orEmpty()
                throw IOException("Failed to download logs (${res.code}): ${parseErrorMessage(body)}")
            }
            val body = res.body ?: throw IOException("Empty logs response")
            targetFile.parentFile?.mkdirs()
            body.byteStream().use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            targetFile
        }
    }


    suspend fun renameRepository(
        token: String,
        owner: String,
        oldName: String,
        newName: String
    ): GitHubRepo = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("name", newName.trim())
        }
        val req = Request.Builder()
            .url("$baseUrl/repos/$owner/$oldName")
            .githubHeaders(token)
            .patch(payload.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("Rename failed (${res.code}): ${parseErrorMessage(body)}")
            }
            val obj = JSONObject(body)
            GitHubRepo(
                name = obj.optString("name", newName),
                fullName = obj.optString("full_name", "$owner/$newName"),
                isPrivate = obj.optBoolean("private", true),
                defaultBranch = obj.optString("default_branch", "main"),
                updatedAt = obj.optString("updated_at", "")
            )
        }
    }

}
