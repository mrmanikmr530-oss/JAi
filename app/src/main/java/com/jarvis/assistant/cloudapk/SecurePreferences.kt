package com.jarvis.assistant.cloudapk

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecurePreferences(context: Context) {

    private val appPrefs: SharedPreferences =
        context.getSharedPreferences("cloud_apk_settings", Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE_PROVIDER
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val encrypted = Base64.encodeToString(cipher.doFinal(plainText.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$iv:$encrypted"
    }

    private fun decrypt(payload: String): String? {
        val parts = payload.split(":")
        if (parts.size != 2) return null
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    var githubToken: String?
        get() {
            val raw = appPrefs.getString(KEY_TOKEN_ENC, null) ?: return null
            return runCatching { decrypt(raw) }.getOrNull()?.takeIf { it.isNotBlank() }
        }
        set(value) {
            appPrefs.edit().apply {
                if (value.isNullOrBlank()) {
                    remove(KEY_TOKEN_ENC)
                } else {
                    runCatching { encrypt(value.trim()) }
                        .onSuccess { putString(KEY_TOKEN_ENC, it) }
                }
            }.apply()
        }

    var githubUsername: String?
        get() = appPrefs.getString(KEY_USERNAME, null)?.takeIf { it.isNotBlank() }
        set(value) {
            appPrefs.edit().putString(KEY_USERNAME, value ?: "").apply()
        }

    var repoName: String
        get() = appPrefs.getString(KEY_REPO_NAME, "cloud-apk-builder") ?: "cloud-apk-builder"
        set(value) {
            appPrefs.edit().putString(KEY_REPO_NAME, value.trim()).apply()
        }

    var jdkVersion: Int
        get() = appPrefs.getInt(KEY_JDK_VERSION, 17)
        set(value) {
            appPrefs.edit().putInt(KEY_JDK_VERSION, value).apply()
        }

    var gradleTaskOverride: String
        get() = appPrefs.getString(KEY_GRADLE_TASK, "") ?: ""
        set(value) {
            appPrefs.edit().putString(KEY_GRADLE_TASK, value.trim()).apply()
        }

    var copyToPublicDocuments: Boolean
        get() = appPrefs.getBoolean(KEY_COPY_PUBLIC_DOCS, true)
        set(value) {
            appPrefs.edit().putBoolean(KEY_COPY_PUBLIC_DOCS, value).apply()
        }

    var isDarkMode: Boolean
        get() = appPrefs.getBoolean(KEY_DARK_MODE, false)
        set(value) {
            appPrefs.edit().putBoolean(KEY_DARK_MODE, value).apply()
        }

    fun getBuildHistory(): List<BuildRecord> {
        val raw = appPrefs.getString(KEY_BUILD_HISTORY, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    add(BuildRecord.fromJson(arr.getJSONObject(i)))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveBuildHistory(records: List<BuildRecord>) {
        val arr = JSONArray()
        records.take(50).forEach { arr.put(it.toJson()) }
        appPrefs.edit().putString(KEY_BUILD_HISTORY, arr.toString()).apply()
    }

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "cloud_apk_builder_master_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private const val KEY_TOKEN_ENC = "github_pat_token_enc"
        private const val KEY_USERNAME = "github_username"
        private const val KEY_REPO_NAME = "build_repo_name"
        private const val KEY_JDK_VERSION = "jdk_version"
        private const val KEY_GRADLE_TASK = "gradle_task_override"
        private const val KEY_COPY_PUBLIC_DOCS = "copy_public_docs"
        private const val KEY_DARK_MODE = "dark_mode_enabled"
        private const val KEY_BUILD_HISTORY = "build_history_json"
    }
}
