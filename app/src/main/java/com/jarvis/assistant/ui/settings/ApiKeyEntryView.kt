package com.jarvis.assistant.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.components.IconBack
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.bounceClick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val keyTestClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .build()

@Composable
fun ApiKeyEntryView(
    initialKey: String,
    isGroq: Boolean = false,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onCancel: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val isDark = LocalJarvisPalette.current.isDark
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF141B44), Color(0xFF0C1230), Color(0xFF060A1E)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF6F7FF), Color(0xFFEEF0FF), Color(0xFFE7EBFF)))
    }
    val cardBg = if (isDark) Color(0xB3121A3E) else Color(0xF5FFFFFF)
    val cardBorder = if (isDark) Color(0x555E7CE2) else Color(0xFFD8DDF5)
    val cyanNeon = if (isDark) Color(0xFF38BDF8) else Color(0xFF6C5CE7)
    val cyanBright = if (isDark) Color(0xFF7DD3FC) else Color(0xFF4F46E5)
    val textPrimary = if (isDark) Color(0xFFF1F5FF) else Color(0xFF111827)
    val textMuted = if (isDark) Color(0xFF94A6D6) else Color(0xFF64748B)

    var draft by remember { mutableStateOf(initialKey) }
    var testOk by remember { mutableStateOf<Boolean?>(null) }
    var testStatus by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }

    val pageTitle = if (isGroq) "Groq API Key" else "Gemini API Key"
    val hintText = if (isGroq) "Paste gsk_... key from console.groq.com" else "Paste AIza... key from aistudio.google.com"
    val infoText = if (isGroq) {
        "Connect your Groq API key from console.groq.com for ultra-fast live chat & coding. Stored securely with AES-256 encryption."
    } else {
        "Connect your Google Gemini API key for live voice assistant, chat, and HTML canvas generation. Stored securely with AES-256 encryption."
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
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x99121A3E))
                        .border(1.2.dp, cyanNeon.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .bounceClick { onCancel() },
                    contentAlignment = Alignment.Center
                ) {
                    IconBack(cyanBright, Modifier.size(18.dp))
                }
                Text(
                    text = pageTitle,
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary
                )
                Spacer(modifier = Modifier.size(40.dp))
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = infoText,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = textMuted
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xCC0A1026))
                        .border(1.2.dp, if (testOk == true) Color(0xFF22C55E) else if (testOk == false) Color(0xFFEF4444) else cardBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 15.dp)
                ) {
                    if (draft.isEmpty()) {
                        Text(text = hintText, fontSize = 13.sp, color = Color(0xFF64748B))
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = {
                            draft = it.trim()
                            testStatus = null
                            testOk = null
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        textStyle = TextStyle(color = textPrimary, fontSize = 14.sp, fontFamily = FontFamily.Monospace),
                        cursorBrush = SolidColor(cyanNeon),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KeyActionChip(
                        label = "Paste",
                        borderColor = cardBorder,
                        textColor = textPrimary,
                        modifier = Modifier.weight(1f)
                    ) {
                        val clipText = clipboard.getText()?.text?.trim()
                        if (!clipText.isNullOrEmpty()) {
                            draft = clipText
                            testStatus = null
                            testOk = null
                        }
                    }

                    KeyActionChip(
                        label = "Clear",
                        borderColor = Color(0x66EF4444),
                        textColor = Color(0xFFFCA5A5),
                        modifier = Modifier.weight(1f)
                    ) {
                        draft = ""
                        testStatus = null
                        testOk = null
                        onClear()
                    }

                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x3338BDF8))
                            .border(1.2.dp, cyanNeon, RoundedCornerShape(12.dp))
                            .bounceClick {
                                if (testing) return@bounceClick
                                if (draft.isBlank()) {
                                    testOk = false
                                    testStatus = "Please paste an API key first."
                                    return@bounceClick
                                }
                                testing = true
                                testStatus = null
                                testOk = null
                                scope.launch {
                                    val result = if (isGroq) testGroqApiKey(draft) else testGeminiApiKey(draft)
                                    result.onSuccess { count ->
                                        testOk = true
                                        testStatus = "Connected successfully ($count active models found)"
                                    }.onFailure { err ->
                                        testOk = false
                                        testStatus = "Failed: ${err.localizedMessage ?: "Invalid key or network error"}"
                                    }
                                    testing = false
                                }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (testing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = cyanBright)
                        } else {
                            Text("Test Key", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cyanBright)
                        }
                    }
                }

                testStatus?.let { status ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (testOk == true) Color(0x2622C55E) else Color(0x26EF4444))
                            .border(1.dp, if (testOk == true) Color(0x8822C55E) else Color(0x88EF4444), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = status,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (testOk == true) Color(0xFF86EFAC) else Color(0xFFFCA5A5)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x66121A3E))
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .bounceClick { onCancel() }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textMuted)
                }
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), Color(0xFF3B82F6))))
                        .bounceClick { onSave(draft) }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Save API Key", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun KeyActionChip(
    label: String,
    borderColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x660A1026))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = textColor)
    }
}

private suspend fun testGroqApiKey(key: String): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
        val req = Request.Builder()
            .url("https://api.groq.com/openai/v1/models")
            .header("Authorization", "Bearer $key")
            .get()
            .build()
        keyTestClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty()
                throw IllegalStateException(msg.ifBlank { "HTTP ${res.code}" })
            }
            val arr = JSONObject(body).optJSONArray("data") ?: JSONArray()
            var chatCount = 0
            for (i in 0 until arr.length()) {
                val id = arr.getJSONObject(i).optString("id", "").lowercase()
                if (id.isNotBlank() && !id.contains("whisper") && !id.contains("tts") && !id.contains("guard") && !id.contains("embed")) {
                    chatCount++
                }
            }
            chatCount
        }
    }
}

private suspend fun testGeminiApiKey(key: String): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?key=$key")
            .get()
            .build()
        keyTestClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty()
                throw IllegalStateException(msg.ifBlank { "HTTP ${res.code}" })
            }
            val arr = JSONObject(body).optJSONArray("models") ?: JSONArray()
            var count = 0
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val methods = obj.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
                val rawName = obj.optString("name", "").removePrefix("models/")
                if (rawName.contains("gemini") && methods.contains("generateContent")) {
                    count++
                }
            }
            count
        }
    }
}
