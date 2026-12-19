package com.dimonix.chatlymod

import android.content.Intent
import android.net.Uri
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
    var search by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Добавь публичную ссылку на TikTok-видео.") }
    var selectedVideo by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableIntStateOf(0) }

    val videos = remember {
        mutableStateListOf<String>().apply {
            val saved = try { JSONArray(prefs.getString("videos", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
            for (i in 0 until saved.length()) {
                val item = saved.optString(i)
                if (item.isNotBlank() && !contains(item)) add(item)
            }
        }
    }
    val favorites = remember {
        mutableStateListOf<String>().apply {
            val saved = try { JSONArray(prefs.getString("favorites", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
            for (i in 0 until saved.length()) {
                val item = saved.optString(i)
                if (item.isNotBlank() && !contains(item)) add(item)
            }
        }
    }
    val history = remember {
        mutableStateListOf<String>().apply {
            val saved = try { JSONArray(prefs.getString("history", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
            for (i in 0 until saved.length()) {
                val item = saved.optString(i)
                if (item.isNotBlank() && !contains(item)) add(item)
            }
        }
    }

    fun persist(key: String, items: List<String>) {
        val array = JSONArray()
        items.forEach { array.put(it) }
        prefs.edit().putString(key, array.toString()).apply()
    }
    fun extractVideoId(raw: String): String? {
        val value = raw.trim()
        if (!value.startsWith("https://www.tiktok.com/") &&
            !value.startsWith("https://m.tiktok.com/") &&
            !value.startsWith("https://vm.tiktok.com/") &&
            !value.startsWith("https://vt.tiktok.com/")) return null
        return Regex("/video/(\\d+)").find(value)?.groupValues?.getOrNull(1)
    }
    fun openVideo(url: String) {
        val id = extractVideoId(url)
        if (id == null) {
            status = "Для просмотра внутри приложения нужна полная ссылка вида tiktok.com/@.../video/ID."
            return
        }
        selectedVideo = id
        history.remove(url)
        history.add(0, url)
        while (history.size > 50) history.removeAt(history.lastIndex)
        persist("history", history)
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(topBar = {
            TopAppBar(
                title = { Text(if (selectedVideo == null) appName else "TikTok • просмотр") },
                navigationIcon = {
                    if (selectedVideo != null) {
                        TextButton(onClick = { selectedVideo = null }) { Text("Назад") }
                    }
                },
                actions = {
                    if (selectedVideo != null) {
                        TextButton(onClick = {
                            val canonical = "https://www.tiktok.com/video/$selectedVideo"
                            if (!favorites.contains(canonical)) {
                                favorites.add(0, canonical)
                                persist("favorites", favorites)
                            }
                            status = "Добавлено в избранное."
                        }) { Text("☆ В избранное") }
                    }
                }
            )
        }) { padding ->
            if (selectedVideo != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    factory = { viewContext ->
                        WebView(viewContext).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadsImagesAutomatically = true
                            webChromeClient = WebChromeClient()
                            webViewClient = WebViewClient()
                            loadUrl("https://www.tiktok.com/embed/v2/$selectedVideo")
                        }
                    }
                )
            } else {
                Column(
                    Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Настоящие публичные ролики TikTok", style = MaterialTheme.typography.titleLarge)
                    Text("Ролики загружаются через официальный TikTok Embed. Доступность зависит от настроек автора и самого TikTok.", style = MaterialTheme.typography.bodySmall)

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Полная ссылка на видео TikTok") },
                        singleLine = true
                    )
                    Button(onClick = {
                        val id = extractVideoId(urlInput)
                        if (id == null) {
                            status = "Ссылка не распознана. Открой «Поделиться» в TikTok и скопируй полную ссылку на ролик."
                        } else {
                            val canonical = "https://www.tiktok.com/video/$id"
                            if (!videos.contains(canonical)) {
                                videos.add(0, canonical)
                                persist("videos", videos)
                            }
                            urlInput = ""
                            status = "Ролик добавлен в ленту."
                            openVideo(canonical)
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Добавить и смотреть") }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Лента") })
                        FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Избранное") })
                        FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("История") })
                        FilterChip(selected = tab == 3, onClick = { tab = 3 }, label = { Text("Настройки") })
                    }

                    if (tab == 3) {
                        Text("Название приложения внутри Chatly MOD", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                appName = "Chatly MOD"
                                prefs.edit().putString("app_name", appName).apply()
                            }, modifier = Modifier.weight(1f)) { Text("Chatly MOD") }
                            OutlinedButton(onClick = {
                                appName = "TikTok"
                                prefs.edit().putString("app_name", appName).apply()
                            }, modifier = Modifier.weight(1f)) { Text("TikTok") }
                        }
                        Button(onClick = {
                            val candidates = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
                            val launchIntent = candidates.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }
                            if (launchIntent != null) context.startActivity(launchIntent)
                            else status = "Официальное приложение TikTok не найдено."
                        }, modifier = Modifier.fillMaxWidth()) { Text("Открыть оригинальный TikTok") }
                        Text("Имя меняется только внутри Chatly MOD и не переименовывает официальное приложение.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val source = when (tab) {
                            1 -> favorites.toList()
                            2 -> history.toList()
                            else -> videos.toList()
                        }
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Поиск по ссылкам в списке") },
                            singleLine = true
                        )
                        val filtered = source.filter { it.contains(search.trim(), ignoreCase = true) }
                        Text(
                            when (tab) {
                                1 -> "Избранное • ${favorites.size}"
                                2 -> "История • ${history.size}"
                                else -> "Лента • ${videos.size}"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (filtered.isEmpty()) {
                            Text(if (source.isEmpty()) "Пока пусто. Добавь ссылку на публичный ролик." else "Ничего не найдено.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filtered, key = { it }) { video ->
                                    Card {
                                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                            Text(video, style = MaterialTheme.typography.bodySmall)
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                TextButton(onClick = { openVideo(video) }) { Text("Смотреть") }
                                                TextButton(onClick = {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(video)))
                                                }) { Text("В TikTok") }
                                                if (tab == 1) {
                                                    TextButton(onClick = {
                                                        favorites.remove(video)
                                                        persist("favorites", favorites)
                                                    }) { Text("Убрать") }
                                                } else if (tab == 0) {
                                                    TextButton(onClick = {
                                                        if (!favorites.contains(video)) favorites.add(0, video)
                                                        persist("favorites", favorites)
                                                        status = "Добавлено в избранное."
                                                    }) { Text("☆") }
                                                    TextButton(onClick = {
                                                        videos.remove(video)
                                                        persist("videos", videos)
                                                    }) { Text("Удалить") }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
