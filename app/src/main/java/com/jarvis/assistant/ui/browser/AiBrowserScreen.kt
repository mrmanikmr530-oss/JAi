package com.jarvis.assistant.ui.browser

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.jarvis.assistant.agents.AgentRole
import com.jarvis.assistant.agents.AgentTownManager
import com.jarvis.assistant.audio.UiSoundPlayer
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.ui.files.AiFileStorage
import com.jarvis.assistant.ui.theme.HudCutButton
import com.jarvis.assistant.ui.theme.HudCutCard
import com.jarvis.assistant.ui.theme.HudShapes
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import org.json.JSONArray
import android.webkit.URLUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun normalizeBrowserUrl(input: String): String {
    val raw = input.trim()
    if (raw.isEmpty()) return "https://www.google.com"
    if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
    if (raw.contains(".") && !raw.contains(" ")) return "https://$raw"
    return "https://www.google.com/search?q=" + URLEncoder.encode(raw, "UTF-8")
}

private fun unescapeJsString(raw: String?): String {
    if (raw == null || raw == "null") return ""
    var s = raw
    if (s.startsWith("\"") && s.endsWith("\"") && s.length >= 2) {
        s = s.substring(1, s.length - 1)
    }
    return s.replace("\\n", "\n")
        .replace("\\r", "")
        .replace("\\t", " ")
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
        .trim()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AiBrowserScreen(
    prefs: JarvisPreferences,
    initialUrl: String = "https://www.google.com",
    onBack: () -> Unit,
    onOpenAgents: () -> Unit = {}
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
    val textPrimary = if (isDark) Color(0xFFECFEFF) else Color(0xFF08202C)
    val textMuted = if (isDark) Color(0xFF8FB4C4) else Color(0xFF4B6D7D)

    val agentManager = remember { AgentTownManager.getInstance(context) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var urlInput by remember { mutableStateOf(initialUrl) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var progress by remember { mutableIntStateOf(0) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var resultTitle by remember { mutableStateOf("") }
    var resultBody by remember { mutableStateOf<String?>(null) }

    val loadUrl: (String) -> Unit = { target ->
        val normalized = normalizeBrowserUrl(target)
        urlInput = normalized
        currentUrl = normalized
        webViewRef?.loadUrl(normalized)
    }

    // Automatically load pasted/typed URLs without pressing Go
    LaunchedEffect(urlInput) {
        val candidate = urlInput.trim()
        if (candidate != currentUrl && (candidate.startsWith("http://") || candidate.startsWith("https://")) && candidate.contains(".")) {
            delay(500L)
            if (urlInput.trim() == candidate && candidate != currentUrl) {
                currentUrl = candidate
                webViewRef?.loadUrl(candidate)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(bgBrush)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("AI BROWSER", fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, color = cyan)
                    Text("Powered by Atlas Agent | Live WebView", fontSize = 10.5.sp, color = textMuted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudCutButton(
                        text = "Agents",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = gold,
                        textColor = gold,
                        onClick = onOpenAgents
                    )
                    HudCutButton(
                        text = "Back",
                        background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                        borderColor = cardBorder,
                        textColor = textPrimary,
                        onClick = onBack
                    )
                }
            }

            // Navigation & Address bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HudCutButton(
                    text = "<",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = cardBorder,
                    textColor = textPrimary,
                    onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() }
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(HudShapes.Button)
                        .background(cardBg)
                        .border(1.dp, cyan.copy(alpha = 0.7f), HudShapes.Button)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    BasicTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        textStyle = TextStyle(color = textPrimary, fontSize = 12.sp),
                        cursorBrush = SolidColor(cyan),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { loadUrl(urlInput) }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                HudCutButton(
                    text = "Go",
                    background = Brush.horizontalGradient(listOf(cyan.copy(alpha = 0.25f), cyan.copy(alpha = 0.1f))),
                    borderColor = cyan,
                    textColor = cyan,
                    onClick = { loadUrl(urlInput) }
                )
                HudCutButton(
                    text = ">",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = cardBorder,
                    textColor = textPrimary,
                    onClick = { if (webViewRef?.canGoForward() == true) webViewRef?.goForward() }
                )
            }

            if (progress in 1..99) {
                Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(cardBorder.copy(alpha = 0.35f))) {
                    Box(modifier = Modifier.fillMaxWidth(progress / 100f).height(3.dp).background(cyan))
                }
            }

            // AI Command Strip
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HudCutButton(
                    text = "Summarize",
                    background = Brush.horizontalGradient(listOf(mint.copy(alpha = 0.2f), mint.copy(alpha = 0.06f))),
                    borderColor = mint,
                    textColor = mint,
                    onClick = {
                        UiSoundPlayer.playClick()
                        val wv = webViewRef ?: return@HudCutButton
                        wv.evaluateJavascript("(function(){ return (document.body && document.body.innerText ? document.body.innerText : '').slice(0, 4000); })()") { raw ->
                            val text = unescapeJsString(raw)
                            if (text.isBlank()) {
                                statusBanner = "Page text is empty or still loading."
                            } else {
                                statusBanner = "Atlas is summarizing page..."
                                agentManager.dispatchTask(
                                    prefs = prefs,
                                    task = "Summarize this webpage ($currentUrl) into clear bullet points:\n\n$text",
                                    targetRole = AgentRole.ATLAS
                                ) { rec ->
                                    statusBanner = if (rec.success) "Summary saved to AgentLogs/${rec.savedFilePath}" else "Summary failed"
                                    resultTitle = "Atlas Summary"
                                    resultBody = rec.output
                                }
                            }
                        }
                    }
                )
                HudCutButton(
                    text = "Read Text",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = cyan,
                    textColor = cyan,
                    onClick = {
                        UiSoundPlayer.playClick()
                        val wv = webViewRef ?: return@HudCutButton
                        wv.evaluateJavascript("(function(){ return (document.body && document.body.innerText ? document.body.innerText : '').slice(0, 6000); })()") { raw ->
                            resultTitle = "Extracted Page Text"
                            resultBody = unescapeJsString(raw).ifBlank { "No readable text found on this page." }
                        }
                    }
                )
                HudCutButton(
                    text = "Links",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = gold,
                    textColor = gold,
                    onClick = {
                        UiSoundPlayer.playClick()
                        val wv = webViewRef ?: return@HudCutButton
                        wv.evaluateJavascript("(function(){ return JSON.stringify(Array.from(document.querySelectorAll('a[href]')).slice(0, 25).map(a => a.innerText.trim().slice(0,40) + ' -> ' + a.href)); })()") { raw ->
                            val unesc = unescapeJsString(raw)
                            val formatted = runCatching {
                                val arr = JSONArray(unesc)
                                (0 until arr.length()).joinToString("\n") { "- " + arr.getString(it) }
                            }.getOrDefault(unesc)
                            resultTitle = "Page Links"
                            resultBody = formatted.ifBlank { "No links found." }
                        }
                    }
                )
                HudCutButton(
                    text = "Save Page",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = cardBorder,
                    textColor = textPrimary,
                    onClick = {
                        UiSoundPlayer.playClick()
                        val wv = webViewRef ?: return@HudCutButton
                        wv.evaluateJavascript("(function(){ return document.documentElement.outerHTML.slice(0, 60000); })()") { raw ->
                            val html = unescapeJsString(raw)
                            val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                            val f = AiFileStorage.saveTextFile(context, "Downloads", "page_$ts.html", html.ifBlank { "<!-- $currentUrl -->" })
                            statusBanner = "Saved to Documents/Jarvis/Downloads/${f.name}"
                        }
                    }
                )
                HudCutButton(
                    text = "Reload",
                    background = Brush.horizontalGradient(listOf(cardBg, cardBg)),
                    borderColor = cardBorder,
                    textColor = textMuted,
                    onClick = { webViewRef?.reload() }
                )
            }

            if (!statusBanner.isNullOrBlank()) {
                HudCutCard(modifier = Modifier.fillMaxWidth(), shape = HudShapes.Chip, background = cyan.copy(alpha = 0.14f), borderColor = cyan) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusBanner.orEmpty(), fontSize = 11.sp, color = textPrimary, modifier = Modifier.weight(1f))
                        Text("X", fontSize = 11.sp, color = cyan, modifier = Modifier.clickable { statusBanner = null }.padding(start = 8.dp))
                    }
                }
            }

            // WebView container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(HudShapes.CardMedium)
                    .border(1.2.dp, cardBorder, HudShapes.CardMedium)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val next = request?.url?.toString() ?: return false
                                    return if (next.startsWith("http://") || next.startsWith("https://")) {
                                        currentUrl = next
                                        urlInput = next
                                        false
                                    } else true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        urlInput = url
                                    }
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
                                val guess = URLUtil.guessFileName(downloadUrl, contentDisposition, mimeType)
                                val safeName = guess.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "download_${System.currentTimeMillis()}" }
                                statusBanner = "Downloading $safeName to AI File Manager..."
                                CoroutineScope(Dispatchers.IO).launch {
                                    runCatching {
                                        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                                            connectTimeout = 20000
                                            readTimeout = 60000
                                            if (!userAgent.isNullOrBlank()) setRequestProperty("User-Agent", userAgent)
                                        }
                                        val dir = File(AiFileStorage.getRootDir(ctx), "Downloads").apply { mkdirs() }
                                        val target = File(dir, safeName)
                                        conn.inputStream.use { inp ->
                                            FileOutputStream(target).use { out -> inp.copyTo(out) }
                                        }
                                        conn.disconnect()
                                        statusBanner = "Saved to Documents/Jarvis/Downloads/${target.name}"
                                    }.onFailure { err ->
                                        statusBanner = "Download failed: ${err.message}"
                                    }
                                }
                            }
                            loadUrl(normalizeBrowserUrl(initialUrl))
                            webViewRef = this
                        }
                    }
                )
            }
        }
    }

    resultBody?.let { body ->
        AlertDialog(
            onDismissRequest = { resultBody = null },
            containerColor = if (isDark) Color(0xFF071722) else Color.White,
            title = { Text(resultTitle, color = cyan, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(modifier = Modifier.fillMaxWidth().height(280.dp).verticalScroll(rememberScrollState())) {
                    Text(body, color = textPrimary, fontSize = 12.5.sp, lineHeight = 18.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val f = AiFileStorage.saveTextFile(context, "Notes", "web_$ts.txt", "$resultTitle\nURL: $currentUrl\n\n$body")
                    statusBanner = "Saved to Notes/${f.name}"
                    resultBody = null
                }) { Text("Save Note", color = mint) }
            },
            dismissButton = {
                TextButton(onClick = { resultBody = null }) { Text("Close", color = textMuted) }
            }
        )
    }
}
