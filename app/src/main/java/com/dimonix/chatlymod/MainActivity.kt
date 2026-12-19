package com.dimonix.chatlymod

import android.content.Intent
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChatlyModScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatlyModScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("chatly_mod", 0) }
    var appName by remember { mutableStateOf(prefs.getString("app_name", "Chatly MOD") ?: "Chatly MOD") }
    var urlInput by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Добавь публичную ссылку на TikTok-видео.") }
    var selectedVideo by remember { mutableStateOf<String?>(null) }
    val videos = remember {
        mutableStateListOf<String>().apply {
            val saved = try { JSONArray(prefs.getString("videos", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
            for (i in 0 until saved.length()) add(saved.optString(i))
        }
    }
    fun saveVideos() {
        val array = JSONArray()
        videos.forEach { array.put(it) }
        prefs.edit().putString("videos", array.toString()).apply()
    }
    fun extractVideoId(raw: String): String? {
        val value = raw.trim()
        if (!value.startsWith("https://www.tiktok.com/") && !value.startsWith("https://vm.tiktok.com/") && !value.startsWith("https://vt.tiktok.com/")) return null
        return Regex("/video/(\\d+)").find(value)?.groupValues?.getOrNull(1)
    }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(topBar = {
            TopAppBar(title = { Text(if (selectedVideo == null) appName else "Просмотр видео") },
                navigationIcon = { if (selectedVideo != null) TextButton(onClick = { selectedVideo = null }) { Text("Назад") } })
        }) { padding ->
            if (selectedVideo != null) {
                AndroidView(modifier = Modifier.fillMaxSize().padding(padding),
                    factory = { viewContext -> WebView(viewContext).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webChromeClient = WebChromeClient()
                        webViewClient = WebViewClient()
                        loadUrl("https://www.tiktok.com/embed/v2/$selectedVideo")
                    } },
                    update = { it.loadUrl("https://www.tiktok.com/embed/v2/$selectedVideo") })
            } else {
                Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Твоя подборка TikTok", style = MaterialTheme.typography.headlineSmall)
                    Text("Добавляй публичные ссылки на ролики — они сохранятся на устройстве.")
                    OutlinedTextField(value = urlInput, onValueChange = { urlInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Ссылка на TikTok-видео") }, singleLine = true)
                    Button(onClick = {
                        val id = extractVideoId(urlInput)
                        if (id == null) status = "Не удалось распознать ссылку. Вставь полную ссылку на видео TikTok."
                        else {
                            val canonical = "https://www.tiktok.com/video/$id"
                            if (!videos.contains(canonical)) { videos.add(0, canonical); saveVideos() }
                            urlInput = ""
                            status = "Видео добавлено в твою подборку."
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Добавить видео") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { appName = "Chatly MOD"; prefs.edit().putString("app_name", appName).apply() }, modifier = Modifier.weight(1f)) { Text("Chatly MOD") }
                        OutlinedButton(onClick = { appName = "TikTok"; prefs.edit().putString("app_name", appName).apply() }, modifier = Modifier.weight(1f)) { Text("Название: TikTok") }
                    }
                    Button(onClick = {
                        val candidates = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
                        val launchIntent = candidates.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }
                        if (launchIntent != null) context.startActivity(launchIntent) else status = "Официальное приложение TikTok не найдено."
                    }, modifier = Modifier.fillMaxWidth()) { Text("Открыть официальный TikTok") }
                    Text(status, style = MaterialTheme.typography.bodySmall)
                    Text("Мои видео (${videos.size})", style = MaterialTheme.typography.titleMedium)
                    if (videos.isEmpty()) Text("Здесь появятся добавленные тобой видео.")
                    else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(videos.toList()) { video ->
                            Card { Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(video, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { selectedVideo = extractVideoId(video) }) { Text("Смотреть здесь") }
                                    TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(video))) }) { Text("Открыть TikTok") }
                                    TextButton(onClick = { videos.remove(video); saveVideos() }) { Text("Удалить") }
                                }
                            } }
                        }
                    }
                    Text("Воспроизведение зависит от доступности официального TikTok Embed. Приватные и удалённые ролики недоступны.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}