package com.jarvis.assistant.ui.chat

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jarvis.assistant.audio.UiSoundPlayer
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.ui.components.IconBack
import com.jarvis.assistant.ui.components.IconMic
import com.jarvis.assistant.ui.components.IconPlus
import com.jarvis.assistant.ui.components.IconRefresh
import com.jarvis.assistant.ui.components.IconSend
import com.jarvis.assistant.ui.components.IconSparkle
import com.jarvis.assistant.ui.components.IconTrash
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.ui.theme.bounceClick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val htmlCode: String? = null,
    val htmlTitle: String = "index.html"
)

data class ChatSession(
    val id: String = System.currentTimeMillis().toString(),
    val title: String,
    val provider: String,
    val model: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage>
)

private data class CanvasPayload(val title: String, val html: String)

private val chatGson = Gson()

private val chatHttpClient = OkHttpClient.Builder()
    .connectTimeout(30, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .build()

@Composable
fun ChatScreen(
    apiKey: String?,
    groqApiKey: String?,
    initialProvider: String = JarvisPreferences.PROVIDER_GROQ,
    initialModel: String = JarvisPreferences.DEFAULT_GROQ_MODEL,
    onChangeProvider: (String) -> Unit = {},
    onChangeModel: (String) -> Unit = {},
    userName: String,
    onOpenDrawer: () -> Unit,
    onOpenVoiceHome: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalJarvisPalette.current
    val isDark = palette.isDark
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val bg = if (isDark) Color(0xFF0A0C12) else Color(0xFFFFFFFF)
    val surface = if (isDark) Color(0xFF151924) else Color(0xFFF3F4F6)
    val cardBorder = if (isDark) Color(0xFF283042) else Color(0xFFE5E7EB)
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val userBubble = if (isDark) Color(0xFF1E293B) else Color(0xFFEFF6FF)
    val accent = Color(0xFF38BDF8)
    val accentIndigo = Color(0xFF6366F1)

    val messages = remember { mutableStateListOf<ChatMessage>() }
    val savedSessions = remember { mutableStateListOf<ChatSession>().apply { addAll(loadChatHistory(context)) } }
    var currentSessionId by remember { mutableStateOf(System.currentTimeMillis().toString()) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    var inputText by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var activeCanvas by remember { mutableStateOf<CanvasPayload?>(null) }

    var provider by remember { mutableStateOf(initialProvider.ifBlank { JarvisPreferences.PROVIDER_GROQ }) }
    var selectedModel by remember {
        mutableStateOf(
            initialModel.ifBlank {
                if (provider == JarvisPreferences.PROVIDER_GROQ) JarvisPreferences.DEFAULT_GROQ_MODEL else JarvisPreferences.DEFAULT_GEMINI_MODEL
            }
        )
    }
    var showModelPicker by remember { mutableStateOf(false) }
    var isLoadingModels by remember { mutableStateOf(false) }
    var availableModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var modelLoadError by remember { mutableStateOf<String?>(null) }

    val persistCurrentSession: () -> Unit = {
        if (messages.isNotEmpty()) {
            val firstUser = messages.firstOrNull { it.isUser }?.text?.trim().orEmpty()
            val title = firstUser.ifBlank { "Chat Session" }.take(38)
            val updated = ChatSession(
                id = currentSessionId,
                title = title,
                provider = provider,
                model = selectedModel,
                updatedAt = System.currentTimeMillis(),
                messages = messages.toList()
            )
            val existingIdx = savedSessions.indexOfFirst { it.id == currentSessionId }
            if (existingIdx >= 0) {
                savedSessions[existingIdx] = updated
            } else {
                savedSessions.add(0, updated)
            }
            savedSessions.sortByDescending { it.updatedAt }
            saveChatHistory(context, savedSessions.toList())
        }
    }

    val startNewChat: () -> Unit = {
        persistCurrentSession()
        messages.clear()
        currentSessionId = System.currentTimeMillis().toString()
        inputText = ""
    }

    val loadModelsFromApi: (String) -> Unit = { targetProvider ->
        val key = if (targetProvider == JarvisPreferences.PROVIDER_GROQ) groqApiKey else apiKey
        if (key.isNullOrBlank()) {
            availableModels = emptyList()
            modelLoadError = "Add ${targetProvider.uppercase()} API Key in Settings to load live working models."
        } else {
            isLoadingModels = true
            modelLoadError = null
            scope.launch {
                val res = if (targetProvider == JarvisPreferences.PROVIDER_GROQ) {
                    fetchGroqModels(key)
                } else {
                    fetchGeminiModels(key)
                }
                res.onSuccess { list ->
                    availableModels = list
                    if (list.isNotEmpty() && selectedModel !in list) {
                        selectedModel = list.first()
                        onChangeModel(selectedModel)
                    }
                    if (list.isEmpty()) {
                        modelLoadError = "No active chat models returned by ${targetProvider.uppercase()}."
                    }
                }.onFailure { err ->
                    availableModels = emptyList()
                    modelLoadError = err.localizedMessage ?: "Failed to load models from API"
                }
                isLoadingModels = false
            }
        }
    }

    // Auto-load real-time working models whenever provider changes or model picker opens
    LaunchedEffect(provider, groqApiKey, apiKey) {
        loadModelsFromApi(provider)
    }
    LaunchedEffect(showModelPicker) {
        if (showModelPicker) loadModelsFromApi(provider)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    val sendPrompt: (String) -> Unit = { raw ->
        val prompt = raw.trim()
        if (prompt.isNotEmpty() && !isSending) {
            val activeKey = if (provider == JarvisPreferences.PROVIDER_GROQ) groqApiKey else apiKey
            if (activeKey.isNullOrBlank()) {
                Toast.makeText(
                    context,
                    "Add your ${provider.uppercase()} API Key in Settings first.",
                    Toast.LENGTH_SHORT
                ).show()
                onOpenSettings()
            } else {
                UiSoundPlayer.playClick()
                messages.add(ChatMessage(isUser = true, text = prompt))
                persistCurrentSession()
                inputText = ""
                isSending = true
                scope.launch {
                    val reply = if (provider == JarvisPreferences.PROVIDER_GROQ) {
                        callGroqChat(activeKey, selectedModel, userName, messages.toList())
                    } else {
                        callGeminiChat(activeKey, selectedModel, userName, messages.toList())
                    }
                    val extracted = extractHtmlBlock(reply)
                    val cleanText = if (extracted != null) {
                        val stripped = reply.replace(Regex("```html[\\s\\S]*?```", RegexOption.IGNORE_CASE), "").trim()
                        stripped.ifEmpty { "আপনার সিঙ্গেল-ফাইল HTML ক্যানভাস তৈরি করা হয়েছে। নিচের Open বাটনে ট্যাপ করে লাইভ প্রিভিউ ও কোড দেখুন।" }
                    } else {
                        reply
                    }

                    var title = "jarvis_app_${System.currentTimeMillis() % 10000}.html"
                    if (extracted != null) {
                        title = inferHtmlTitle(extracted, title)
                        saveHtmlToDocuments(context, title, extracted)
                    }

                    messages.add(ChatMessage(isUser = false, text = cleanText, htmlCode = extracted, htmlTitle = title))
                    persistCurrentSession()
                    isSending = false
                }
            }
        }
    }

    activeCanvas?.let { canvas ->
        HtmlCanvasViewer(
            title = canvas.title,
            html = canvas.html,
            isDark = isDark,
            onSaveAgain = {
                saveHtmlToDocuments(context, canvas.title, canvas.html)
                Toast.makeText(context, "Saved to Documents/Jarvis/Html/${canvas.title}", Toast.LENGTH_SHORT).show()
            },
            onClose = { activeCanvas = null }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .safeDrawingPadding()
            .imePadding()
    ) {
        // TOP BAR: Menu | Live Model Picker (Gemini / Groq) | History | + New | Profile
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).bounceClick { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val st = 2.2.dp.toPx()
                        drawLine(textPrimary, Offset(size.width * 0.72f, size.height * 0.18f), Offset(size.width * 0.28f, size.height * 0.50f), st, StrokeCap.Round)
                        drawLine(textPrimary, Offset(size.width * 0.28f, size.height * 0.50f), Offset(size.width * 0.72f, size.height * 0.82f), st, StrokeCap.Round)
                    }
                }

                // Tappable Model Picker Pill (Groq default / Gemini)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(surface)
                        .border(1.dp, if (provider == JarvisPreferences.PROVIDER_GROQ) accent.copy(alpha = 0.65f) else accentIndigo.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .bounceClick { showModelPicker = true }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = if (provider == JarvisPreferences.PROVIDER_GROQ) "Groq" else "Gemini",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (provider == JarvisPreferences.PROVIDER_GROQ) accent else accentIndigo
                    )
                    Text(
                        text = selectedModel.take(15),
                        fontSize = 11.5.sp,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Canvas(modifier = Modifier.size(10.dp)) {
                        drawLine(textSecondary, Offset(1.dp.toPx(), 3.dp.toPx()), Offset(size.width / 2f, size.height - 2.dp.toPx()), 1.5.dp.toPx(), StrokeCap.Round)
                        drawLine(textSecondary, Offset(size.width / 2f, size.height - 2.dp.toPx()), Offset(size.width - 1.dp.toPx(), 3.dp.toPx()), 1.5.dp.toPx(), StrokeCap.Round)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // History Button (vector clock icon)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(surface)
                        .border(1.dp, cardBorder, CircleShape)
                        .bounceClick { showHistoryDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    IconHistoryClock(color = textPrimary, modifier = Modifier.size(16.dp))
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(surface)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .bounceClick { startNewChat() }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconPlus(textPrimary, Modifier.size(11.dp))
                        Text("New", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                    }
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF6366F1))))
                        .bounceClick { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(userName.take(1).uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        if (messages.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconSparkle(accent, Modifier.size(42.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "What's next, ${userName.split(" ").first()}?",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Normal,
                    color = textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${provider.uppercase()} • $selectedModel",
                    fontSize = 12.sp,
                    color = textSecondary
                )
                Spacer(modifier = Modifier.height(38.dp))

                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(
                        "একটা সুন্দর সিঙ্গেল ফাইল HTML ক্যালকুলেটর বানাও",
                        "মডার্ন ডার্ক পোর্টফোলিও ওয়েবসাইট HTML কোড দাও",
                        "আজকের কাজের একটা সুন্দর লিস্ট বানিয়ে দাও"
                    ).forEach { idea ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(surface)
                                .bounceClick { sendPrompt(idea) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IconSparkle(accent, Modifier.size(14.dp))
                            Text(idea, fontSize = 14.sp, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 315.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (msg.isUser) userBubble else Color.Transparent)
                                .padding(horizontal = if (msg.isUser) 14.dp else 4.dp, vertical = if (msg.isUser) 10.dp else 6.dp)
                        ) {
                            Text(msg.text, fontSize = 15.sp, lineHeight = 22.sp, color = textPrimary)
                        }

                        if (!msg.htmlCode.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(surface)
                                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("HTML CANVAS • ${msg.htmlCode.lines().size} lines", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(msg.htmlTitle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Saved to Documents/Jarvis/Html", fontSize = 11.sp, color = textSecondary)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(accent)
                                        .bounceClick { activeCanvas = CanvasPayload(msg.htmlTitle, msg.htmlCode) }
                                        .padding(horizontal = 18.dp, vertical = 10.dp)
                                ) {
                                    Text("Open", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF060A1E))
                                }
                            }
                        }
                    }
                }
                if (isSending) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                            Text("Thinking with ${provider.uppercase()}...", fontSize = 13.sp, color = textSecondary)
                        }
                    }
                }
            }
        }

        // Bottom pill composer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(if (isDark) Color(0xFF1A202E) else Color.White)
                    .border(1.dp, cardBorder, RoundedCornerShape(30.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.size(32.dp).clip(CircleShape).bounceClick { startNewChat() }, contentAlignment = Alignment.Center) {
                    IconPlus(textSecondary, Modifier.size(18.dp))
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (inputText.isEmpty()) Text("Ask Jarvis or request HTML...", fontSize = 15.sp, color = textSecondary)
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = textPrimary, fontSize = 15.sp),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendPrompt(inputText) }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(surface).bounceClick { onOpenVoiceHome() }, contentAlignment = Alignment.Center) {
                    IconMic(textPrimary, Modifier.size(18.dp))
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (inputText.isNotBlank()) accent else surface)
                        .bounceClick { sendPrompt(inputText) },
                    contentAlignment = Alignment.Center
                ) {
                    IconSend(if (inputText.isNotBlank()) Color(0xFF060A1E) else textSecondary, Modifier.size(18.dp))
                }
            }
        }
    }

    // LIVE MODEL SELECTOR DIALOG (Loads real-time active models from Groq / Gemini!)
    if (showModelPicker) {
        AlertDialog(
            onDismissRequest = { showModelPicker = false },
            title = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Select Live Model", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Box(modifier = Modifier.size(30.dp).bounceClick { loadModelsFromApi(provider) }, contentAlignment = Alignment.Center) {
                        if (isLoadingModels) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                        else IconRefresh(accent, Modifier.size(18.dp))
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // 2 Provider options: Groq (default) | Gemini
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            JarvisPreferences.PROVIDER_GROQ to "Groq",
                            JarvisPreferences.PROVIDER_GEMINI to "Gemini"
                        ).forEach { (id, lbl) ->
                            val active = provider == id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) (if (id == JarvisPreferences.PROVIDER_GROQ) accent else accentIndigo) else surface)
                                    .bounceClick {
                                        provider = id
                                        onChangeProvider(id)
                                        selectedModel = if (id == JarvisPreferences.PROVIDER_GROQ) {
                                            JarvisPreferences.DEFAULT_GROQ_MODEL
                                        } else {
                                            JarvisPreferences.DEFAULT_GEMINI_MODEL
                                        }
                                        onChangeModel(selectedModel)
                                        loadModelsFromApi(id)
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    lbl,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) (if (id == JarvisPreferences.PROVIDER_GROQ) Color(0xFF060A1E) else Color.White) else textPrimary
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isLoadingModels) "Fetching real-time models from ${provider.uppercase()} API..." else "${availableModels.size} live working models available",
                        fontSize = 11.sp,
                        color = textSecondary
                    )

                    modelLoadError?.let { err ->
                        Text(err, fontSize = 11.sp, color = Color(0xFFEF4444))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableModels.forEach { m ->
                            val active = m == selectedModel
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) accent.copy(alpha = 0.16f) else surface)
                                    .border(1.dp, if (active) accent else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable {
                                        UiSoundPlayer.playClick()
                                        selectedModel = m
                                        onChangeModel(m)
                                        showModelPicker = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(m, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, color = if (active) accent else textPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showModelPicker = false }) { Text("Close") }
            }
        )
    }

    // PERSISTENT CHAT HISTORY DIALOG
    if (showHistoryDialog) {
        val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Chat History", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("${savedSessions.size} saved", fontSize = 12.sp, color = textSecondary)
                }
            },
            text = {
                if (savedSessions.isEmpty()) {
                    Text("No saved chats yet. Start chatting with Groq or Gemini and every conversation will be saved here.", fontSize = 13.sp, color = textSecondary)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        savedSessions.forEach { session ->
                            val isCurrent = session.id == currentSessionId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isCurrent) accent.copy(alpha = 0.14f) else surface)
                                    .border(1.dp, if (isCurrent) accent else cardBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        UiSoundPlayer.playClick()
                                        currentSessionId = session.id
                                        messages.clear()
                                        messages.addAll(session.messages)
                                        provider = session.provider
                                        selectedModel = session.model
                                        onChangeProvider(session.provider)
                                        onChangeModel(session.model)
                                        showHistoryDialog = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.title,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "${session.provider.uppercase()} • ${session.messages.size} msgs • ${dateFmt.format(Date(session.updatedAt))}",
                                        fontSize = 11.sp,
                                        color = textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            savedSessions.removeAll { it.id == session.id }
                                            saveChatHistory(context, savedSessions.toList())
                                            if (session.id == currentSessionId) {
                                                messages.clear()
                                                currentSessionId = System.currentTimeMillis().toString()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    IconTrash(Color(0xFFEF4444), Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    startNewChat()
                    showHistoryDialog = false
                }) { Text("New Chat") }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun IconHistoryClock(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.42f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color, radius = r, center = center, style = Stroke(width = 1.8.dp.toPx()))
        drawLine(color, center, Offset(center.x, center.y - r * 0.56f), 1.8.dp.toPx(), StrokeCap.Round)
        drawLine(color, center, Offset(center.x + r * 0.42f, center.y + r * 0.22f), 1.8.dp.toPx(), StrokeCap.Round)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HtmlCanvasViewer(
    title: String,
    html: String,
    isDark: Boolean,
    onSaveAgain: () -> Unit,
    onClose: () -> Unit
) {
    val bg = if (isDark) Color(0xFF0A0C12) else Color(0xFFFFFFFF)
    val surface = if (isDark) Color(0xFF151924) else Color(0xFFF3F4F6)
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val accent = Color(0xFF38BDF8)
    var showCode by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(bg).safeDrawingPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(surface).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.size(32.dp).bounceClick { onClose() }, contentAlignment = Alignment.Center) {
                    IconBack(textPrimary, Modifier.size(18.dp))
                }
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (!showCode) accent else bg).bounceClick { showCode = false }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("Preview", fontSize = 12.sp, color = if (!showCode) Color(0xFF060A1E) else textSecondary, fontWeight = FontWeight.SemiBold)
                }
                Box(modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (showCode) accent else bg).bounceClick { showCode = true }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("Code", fontSize = 12.sp, color = if (showCode) Color(0xFF060A1E) else textSecondary, fontWeight = FontWeight.SemiBold)
                }
                Box(modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(bg).bounceClick { onSaveAgain() }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("Save", fontSize = 12.sp, color = accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (showCode) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0D1117)).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(14.dp)) {
                Text(html, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp, color = Color(0xFFE6EDF3))
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = true
                        webViewClient = WebViewClient()
                        loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                    }
                },
                update = { wv -> wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null) }
            )
        }
    }
}

private suspend fun fetchGeminiModels(apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
    runCatching {
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey")
            .get().build()
        chatHttpClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty()
                throw IllegalStateException(msg.ifBlank { "HTTP ${res.code}" })
            }
            val arr = JSONObject(body).optJSONArray("models") ?: JSONArray()
            val list = mutableListOf<String>()
            val excluded = listOf("embedding", "aqa", "imagen", "veo", "tts", "audio", "live", "gemini-1.0", "gemini-2.0-flash")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val methods = obj.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
                val rawName = obj.optString("name", "").removePrefix("models/")
                val lower = rawName.lowercase()
                if (rawName.isNotBlank() && methods.contains("generateContent") && lower.contains("gemini") && excluded.none { lower.contains(it) }) {
                    list.add(rawName)
                }
            }
            list.sortedDescending()
        }
    }
}

private suspend fun fetchGroqModels(groqKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
    runCatching {
        val req = Request.Builder()
            .url("https://api.groq.com/openai/v1/models")
            .header("Authorization", "Bearer $groqKey")
            .get().build()
        chatHttpClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty()
                throw IllegalStateException(msg.ifBlank { "HTTP ${res.code}" })
            }
            val arr = JSONObject(body).optJSONArray("data") ?: JSONArray()
            val list = mutableListOf<String>()
            val excluded = listOf("whisper", "tts", "guard", "prompt-guard", "embed", "audio", "playai", "orpheus")
            for (i in 0 until arr.length()) {
                val id = arr.getJSONObject(i).optString("id", "")
                val lower = id.lowercase()
                if (id.isNotBlank() && excluded.none { lower.contains(it) }) {
                    list.add(id)
                }
            }
            list.sorted()
        }
    }
}

private suspend fun callGeminiChat(
    apiKey: String,
    model: String,
    userName: String,
    history: List<ChatMessage>
): String = withContext(Dispatchers.IO) {
    runCatching {
        val contents = JSONArray()
        history.takeLast(14).forEach { msg ->
            contents.put(JSONObject().put("role", if (msg.isUser) "user" else "model").put("parts", JSONArray().put(JSONObject().put("text", msg.text))))
        }
        val sysText = """You are Jarvis, personal AI assistant for $userName. Reply warmly in the user's language (Bengali or English). When asked for a web app, calculator, game, or HTML page, ALWAYS output a complete single-file HTML document inside ```html ... ```."""
        val payload = JSONObject().apply {
            put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sysText))))
            put("contents", contents)
        }
        val cleanModel = model.removePrefix("models/").ifBlank { JarvisPreferences.DEFAULT_GEMINI_MODEL }
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$apiKey")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        chatHttpClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty().ifBlank { "HTTP ${res.code}" }
                return@withContext "Error: $msg"
            }
            JSONObject(body).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")?.takeIf { it.isNotBlank() } ?: "No response."
        }
    }.getOrElse { "Network error: ${it.localizedMessage}" }
}

private suspend fun callGroqChat(
    groqKey: String,
    model: String,
    userName: String,
    history: List<ChatMessage>
): String = withContext(Dispatchers.IO) {
    runCatching {
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", "You are Jarvis, personal AI assistant for $userName. Reply warmly in the user's language (Bengali or English). When asked for HTML code or web apps, ALWAYS output a complete single-file HTML document inside ```html ... ```."))
        history.takeLast(14).forEach { msg ->
            messages.put(JSONObject().put("role", if (msg.isUser) "user" else "assistant").put("content", msg.text))
        }
        val payload = JSONObject().apply {
            put("model", model.ifBlank { JarvisPreferences.DEFAULT_GROQ_MODEL })
            put("messages", messages)
        }
        val req = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .header("Authorization", "Bearer $groqKey")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        chatHttpClient.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty().ifBlank { "HTTP ${res.code}" }
                return@withContext "Error: $msg"
            }
            JSONObject(body).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.takeIf { it.isNotBlank() } ?: "No response."
        }
    }.getOrElse { "Network error: ${it.localizedMessage}" }
}

private fun historyFile(context: Context): File = File(context.filesDir, "chat_history.json")

private fun loadChatHistory(context: Context): List<ChatSession> {
    return runCatching {
        val file = historyFile(context)
        if (!file.exists()) return emptyList()
        val type = object : TypeToken<List<ChatSession>>() {}.type
        chatGson.fromJson<List<ChatSession>>(file.readText(Charsets.UTF_8), type).orEmpty()
    }.getOrDefault(emptyList())
}

private fun saveChatHistory(context: Context, sessions: List<ChatSession>) {
    runCatching {
        historyFile(context).writeText(chatGson.toJson(sessions.take(50)), Charsets.UTF_8)
    }
}

private fun extractHtmlBlock(text: String): String? =
    Regex("```html\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE).find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }

private fun inferHtmlTitle(html: String, fallback: String): String {
    val raw = Regex("<title>(.*?)</title>", RegexOption.IGNORE_CASE).find(html)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    if (raw.isEmpty()) return fallback
    val slug = raw.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(28)
    return if (slug.isNotEmpty()) "$slug.html" else fallback
}

private fun saveHtmlToDocuments(context: Context, fileName: String, content: String) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/html")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/Jarvis/Html")
            }
            val uri = context.contentResolver.insert(MediaStore.Files.getContentUri("external"), values)
            if (uri != null) context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "Jarvis/Html")
            dir.mkdirs()
            File(dir, fileName).writeText(content, Charsets.UTF_8)
        }
    }
}
