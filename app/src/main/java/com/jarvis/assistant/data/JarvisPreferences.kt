package com.jarvis.assistant.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages user settings and stores the Gemini API key exclusively in EncryptedSharedPreferences.
 */
class JarvisPreferences(context: Context) {

    private val appContext = context.applicationContext

    private val securePrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            SECURE_PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(SETTINGS_PREFS_NAME, Context.MODE_PRIVATE)

    private val _maskedApiKeyFlow = MutableStateFlow(computeMaskedKey())
    val maskedApiKeyFlow: StateFlow<String> = _maskedApiKeyFlow.asStateFlow()

    private val _hasApiKeyFlow = MutableStateFlow(!getApiKey().isNullOrBlank())
    val hasApiKeyFlow: StateFlow<Boolean> = _hasApiKeyFlow.asStateFlow()

    private val _groqKeyFlow = MutableStateFlow(computeMaskedGroqKey())
    val groqKeyFlow: StateFlow<String> = _groqKeyFlow.asStateFlow()

    private val _chatProviderFlow = MutableStateFlow(getChatProvider())
    val chatProviderFlow: StateFlow<String> = _chatProviderFlow.asStateFlow()

    private val _chatModelFlow = MutableStateFlow(getChatModel())
    val chatModelFlow: StateFlow<String> = _chatModelFlow.asStateFlow()

    private val _voiceFlow = MutableStateFlow(getVoice())
    val voiceFlow: StateFlow<String> = _voiceFlow.asStateFlow()

    private val _wakeWordEnabledFlow = MutableStateFlow(isWakeWordEnabled())
    val wakeWordEnabledFlow: StateFlow<Boolean> = _wakeWordEnabledFlow.asStateFlow()

    private val _isDarkThemeFlow = MutableStateFlow(isDarkTheme())
    val isDarkThemeFlow: StateFlow<Boolean> = _isDarkThemeFlow.asStateFlow()

    private val _wallpaperTypeFlow = MutableStateFlow(getWallpaperType())
    val wallpaperTypeFlow: StateFlow<String> = _wallpaperTypeFlow.asStateFlow()

    private val _wallpaperColorFlow = MutableStateFlow(getWallpaperColor())
    val wallpaperColorFlow: StateFlow<Long> = _wallpaperColorFlow.asStateFlow()

    private val _customWallpaperPathFlow = MutableStateFlow(getCustomWallpaperPath())
    val customWallpaperPathFlow: StateFlow<String> = _customWallpaperPathFlow.asStateFlow()

    private val _selectedCharacterFlow = MutableStateFlow(getSelectedCharacter())
    val selectedCharacterFlow: StateFlow<String> = _selectedCharacterFlow.asStateFlow()

    private val _overlayEnabledFlow = MutableStateFlow(isOverlayEnabled())
    val overlayEnabledFlow: StateFlow<Boolean> = _overlayEnabledFlow.asStateFlow()

    private val _overlaySizeDpFlow = MutableStateFlow(getOverlaySizeDp())
    val overlaySizeDpFlow: StateFlow<Int> = _overlaySizeDpFlow.asStateFlow()

    fun getApiKey(): String? = securePrefs.getString(KEY_API_KEY, null)?.trim()?.ifBlank { null }

    fun setApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) {
            clearApiKey()
            return
        }
        securePrefs.edit().putString(KEY_API_KEY, cleaned).apply()
        refreshKeyFlows()
    }

    fun clearApiKey() {
        securePrefs.edit().remove(KEY_API_KEY).apply()
        refreshKeyFlows()
    }

    fun getGroqApiKey(): String? = securePrefs.getString(KEY_GROQ_API_KEY, null)?.trim()?.ifBlank { null }

    fun setGroqApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) {
            clearGroqApiKey()
            return
        }
        securePrefs.edit().putString(KEY_GROQ_API_KEY, cleaned).apply()
        _groqKeyFlow.value = computeMaskedGroqKey()
    }

    fun clearGroqApiKey() {
        securePrefs.edit().remove(KEY_GROQ_API_KEY).apply()
        _groqKeyFlow.value = "not set"
    }

    private fun computeMaskedGroqKey(): String {
        val key = getGroqApiKey() ?: return "not set"
        return if (key.length <= 4) "........" else "........" + key.takeLast(4)
    }

    fun getChatProvider(): String = prefs.getString(KEY_CHAT_PROVIDER, PROVIDER_GROQ) ?: PROVIDER_GROQ

    fun setChatProvider(provider: String) {
        val safe = if (provider == PROVIDER_GROQ) PROVIDER_GROQ else PROVIDER_GEMINI
        prefs.edit().putString(KEY_CHAT_PROVIDER, safe).apply()
        _chatProviderFlow.value = safe
    }

    fun getChatModel(): String = prefs.getString(KEY_CHAT_MODEL, DEFAULT_GROQ_MODEL) ?: DEFAULT_GROQ_MODEL

    fun setChatModel(model: String) {
        val cleaned = model.trim()
        if (cleaned.isNotEmpty()) {
            prefs.edit().putString(KEY_CHAT_MODEL, cleaned).apply()
            _chatModelFlow.value = cleaned
        }
    }

    fun getVoice(): String {
        val saved = prefs.getString(KEY_VOICE, JarvisConstants.DEFAULT_VOICE)
        return if (saved != null && saved in JarvisConstants.ALL_VOICES) {
            saved
        } else {
            JarvisConstants.DEFAULT_VOICE
        }
    }

    fun setVoice(voiceName: String) {
        if (voiceName !in JarvisConstants.ALL_VOICES) return
        prefs.edit().putString(KEY_VOICE, voiceName).apply()
        _voiceFlow.value = voiceName
    }

    fun isWakeWordEnabled(): Boolean = prefs.getBoolean(KEY_WAKE_WORD, false)

    fun setWakeWordEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAKE_WORD, enabled).apply()
        _wakeWordEnabledFlow.value = enabled
    }

    fun isDarkTheme(): Boolean = prefs.getBoolean(KEY_DARK_THEME, true)

    fun setDarkTheme(isDark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, isDark).apply()
        _isDarkThemeFlow.value = isDark
    }

    // Wallpaper preferences: color | custom_image
    fun getWallpaperType(): String {
        val saved = prefs.getString(KEY_WALLPAPER_TYPE, WALLPAPER_COLOR) ?: WALLPAPER_COLOR
        return if (saved == WALLPAPER_CUSTOM_IMAGE) WALLPAPER_CUSTOM_IMAGE else WALLPAPER_COLOR
    }

    fun setWallpaperType(type: String) {
        val safeType = if (type == WALLPAPER_CUSTOM_IMAGE) WALLPAPER_CUSTOM_IMAGE else WALLPAPER_COLOR
        prefs.edit().putString(KEY_WALLPAPER_TYPE, safeType).apply()
        _wallpaperTypeFlow.value = safeType
    }

    fun getWallpaperColor(): Long = prefs.getLong(KEY_WALLPAPER_COLOR, 0xFF060002L)

    fun setWallpaperColor(argb: Long) {
        prefs.edit().putLong(KEY_WALLPAPER_COLOR, argb).apply()
        _wallpaperColorFlow.value = argb
    }

    fun getCustomWallpaperPath(): String = prefs.getString(KEY_CUSTOM_WALLPAPER_PATH, "") ?: ""

    fun setCustomWallpaperPath(path: String) {
        prefs.edit().putString(KEY_CUSTOM_WALLPAPER_PATH, path).apply()
        _customWallpaperPathFlow.value = path
    }

    fun getSelectedCharacter(): String {
        val saved = prefs.getString(KEY_SELECTED_CHARACTER, CHARACTER_NOVA) ?: CHARACTER_NOVA
        return if (saved in ALL_CHARACTERS) saved else CHARACTER_NOVA
    }

    fun setSelectedCharacter(characterId: String) {
        val safe = if (characterId in ALL_CHARACTERS) characterId else CHARACTER_NOVA
        prefs.edit().putString(KEY_SELECTED_CHARACTER, safe).apply()
        _selectedCharacterFlow.value = safe
    }

    // Overlay floating eye bubble preferences
    fun isOverlayEnabled(): Boolean = prefs.getBoolean(KEY_OVERLAY_ENABLED, false)

    fun setOverlayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OVERLAY_ENABLED, enabled).apply()
        _overlayEnabledFlow.value = enabled
    }

    fun getOverlaySizeDp(): Int = prefs.getInt(KEY_OVERLAY_SIZE_DP, 88).coerceIn(60, 140)

    fun setOverlaySizeDp(sizeDp: Int) {
        val clamped = sizeDp.coerceIn(60, 140)
        prefs.edit().putInt(KEY_OVERLAY_SIZE_DP, clamped).apply()
        _overlaySizeDpFlow.value = clamped
    }

    fun getUserName(): String = prefs.getString(KEY_USER_NAME, "Maruf Hossain")?.trim().orEmpty().ifBlank { "Maruf Hossain" }

    fun getLanguage(): String = prefs.getString(KEY_LANGUAGE, "auto")?.trim().orEmpty().ifBlank { "auto" }

    fun hasShownBatteryPrompt(): Boolean = prefs.getBoolean(KEY_BATTERY_PROMPT_SHOWN, false)

    fun markBatteryPromptShown() {
        prefs.edit().putBoolean(KEY_BATTERY_PROMPT_SHOWN, true).apply()
    }

    private fun refreshKeyFlows() {
        _maskedApiKeyFlow.value = computeMaskedKey()
        _hasApiKeyFlow.value = !getApiKey().isNullOrBlank()
    }

    private fun computeMaskedKey(): String {
        val key = getApiKey() ?: return "not set"
        return if (key.length <= 4) {
            "........"
        } else {
            "........" + key.takeLast(4)
        }
    }

    companion object {
        private const val SECURE_PREFS_NAME = "jarvis_secure_prefs"
        private const val SETTINGS_PREFS_NAME = "jarvis_settings"
        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_GROQ_API_KEY = "groq_api_key"
        private const val KEY_CHAT_PROVIDER = "chat_provider"
        private const val KEY_CHAT_MODEL = "chat_model"
        private const val KEY_VOICE = "selected_voice"
        private const val KEY_WAKE_WORD = "wake_word_enabled"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_WALLPAPER_TYPE = "wallpaper_type"
        private const val KEY_WALLPAPER_COLOR = "wallpaper_color"
        private const val KEY_CUSTOM_WALLPAPER_PATH = "custom_wallpaper_path"
        private const val KEY_SELECTED_CHARACTER = "selected_character"
        private const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        private const val KEY_OVERLAY_SIZE_DP = "overlay_size_dp"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_BATTERY_PROMPT_SHOWN = "battery_prompt_shown"

        const val WALLPAPER_COLOR = "color"
        const val WALLPAPER_CUSTOM_IMAGE = "custom_image"
        const val CHARACTER_NOVA = "nova"
        const val CHARACTER_ARIA = "aria"
        const val CHARACTER_SORA = "sora"
        val ALL_CHARACTERS = setOf(CHARACTER_NOVA, CHARACTER_ARIA, CHARACTER_SORA)
        const val PROVIDER_GEMINI = "gemini"
        const val PROVIDER_GROQ = "groq"
        const val DEFAULT_GEMINI_MODEL = "gemini-3.8-flash"
        const val DEFAULT_GROQ_MODEL = "llama-3.3-70b-versatile"
    }
}
