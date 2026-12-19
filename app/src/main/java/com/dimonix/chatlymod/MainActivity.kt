package com.dimonix.chatlymod

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import org.json.JSONArray

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChatlyModScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ChatlyModScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("chatly_mod", 0) }
    var appName by remember { mutableStateOf(prefs.getString("app_name", "Chatly MOD") ?: "Chatly MOD") }
    var urlInput by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Добавь публичную ссылку на TikTok-видео.") }
    var feedMode by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }

    fun loadSaved(key: String): List<String> {
        val array = try { JSONArray(prefs.getString(key, "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
        return (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }.distinct()
    }
    val videos = remember { mutableStateListOf<String>().apply { addAll(loadSaved("videos")) } }
    val favorites = remember { mutableStateListOf<String>().apply { addAll(loadSaved("favorites")) } }
    val history = remember { mutableStateListOf<String>().apply { addAll(loadSaved("history")) } }

    fun persist(key: String, items: List<String>) {
        val array = JSONArray()
        items.forEach { array.put(it) }
        prefs.edit().putString(key, array.toString()).apply()
    }
    fun extractVideoId(raw: String): String? {
        val value = raw.trim()
        val uri = try { Uri.parse(value) } catch (_: Exception) { return null }
        val host = uri.host?.lowercase() ?: return null
        if (uri.scheme != "https" || !(host == "tiktok.com" || host.endsWith(".tiktok.com"))) return null
        return Regex("/video/(\\d+)").find(uri.path.orEmpty())?.groupValues?.getOrNull(1)
    }
    fun addVideo(raw: String): String? {
        val id = extractVideoId(raw) ?: return null
        val canonical = "https://www.tiktok.com/video/$id"
        if (!videos.contains(canonical)) {
            videos.add(0, canonical)
            persist("videos", videos)
        }
        status = "Ролик добавлен в твою ленту."
        return canonical
    }
    fun recordView(url: String) {
        history.remove(url)
        history.add(0, url)
        while (history.size > 100) history.removeAt(history.lastIndex)
        persist("history", history)
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (feedMode) "Chatly • Видео" else appName) },
                    navigationIcon = {
                        if (feedMode) TextButton(onClick = { feedMode = false }) { Text("Назад") }
                    },
                    actions = {
                        if (feedMode && videos.isNotEmpty()) {
                            TextButton(onClick = {
                                val current = videos.firstOrNull()
                                if (current != null && !favorites.contains(current)) {
                                    favorites.add(0, current)
                                    persist("favorites", favorites)
                                    status = "Добавлено в избранное."
                                }
                            }) { Text("☆ Сохранить") }
                        }
                    }
                )
            }
        ) { padding ->
            if (feedMode) {
                val feed = videos.toList()
                if (feed.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                        Text("Лента пока пустая. Добавь публичные ссылки на видео.")
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { feed.size })
                    val scope = rememberCoroutineScope()
                    LaunchedEffect(pagerState.currentPage, feed) {
                        feed.getOrNull(pagerState.currentPage)?.let { recordView(it) }
                    }
                    Column(Modifier.fillMaxSize().padding(padding)) {
                        Text(
                            "Свайпай вверх или вниз • ${pagerState.currentPage + 1} / ${feed.size}",
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium
                        )
                        VerticalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val video = feed[page]
                            val id = extractVideoId(video)
                            Box(Modifier.fillMaxSize()) {
                                if (id != null) {
                                    TikTokEmbed(videoId = id, modifier = Modifier.fillMaxSize())
                                } else {
                                    Text("Не удалось распознать ролик.", modifier = Modifier.align(Alignment.Center))
                                }
                                Column(
                                    Modifier.align(Alignment.BottomEnd).padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    FilledTonalButton(onClick = {
                                        if (!favorites.contains(video)) {
                                            favorites.add(0, video)
                                            persist("favorites", favorites)
                                            status = "Добавлено в избранное."
                                        }
                                    }) { Text(if (favorites.contains(video)) "♥ В избранном" else "♡ В избранное") }
                                    FilledTonalButton(onClick = {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(video)))
                                    }) { Text("Открыть в TikTok") }
                                    FilledTonalButton(onClick = {
                                        scope.launch {
                                            if (pagerState.currentPage < feed.lastIndex) pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                        }
                                    }) { Text("Следующее видео ↓") }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Настоящие публичные видео TikTok", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Публичные ролики открываются через официальный TikTok Embed. Доступность зависит от TikTok и настроек автора.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Полная ссылка на видео TikTok") },
                        singleLine = true
                    )
                    Button(onClick = {
                        val canonical = addVideo(urlInput)
                        if (canonical == null) {
                            status = "Не получилось распознать ссылку. Нужна полная ссылка вида tiktok.com/@автор/video/ID."
                        } else {
                            urlInput = ""
                            feedMode = true
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Добавить видео") }
                    Button(
                        onClick = { feedMode = true },
                        enabled = videos.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("▶ Смотреть вертикальную ленту (${videos.size})") }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Мои видео") })
                        FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Избранное") })
                        FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("История") })
                        FilterChip(selected = tab == 3, onClick = { tab = 3 }, label = { Text("Настройки") })
                    }
                    if (tab == 3) {
                        Text("Название внутри Chatly MOD", style = MaterialTheme.typography.titleMedium)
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
                        Text("Это приложение-компаньон: оно не изменяет APK оригинального TikTok.", style = MaterialTheme.typography.bodySmall)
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
                            label = { Text("Поиск по ссылкам") },
                            singleLine = true
                        )
                        val filtered = source.filter { it.contains(search.trim(), ignoreCase = true) }
                        Text("Видео: ${filtered.size}", style = MaterialTheme.typography.titleMedium)
                        if (filtered.isEmpty()) {
                            Text("Здесь пока пусто.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filtered, key = { it }) { video ->
                                    Card {
                                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                            Text(video, style = MaterialTheme.typography.bodySmall)
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                TextButton(onClick = {
                                                    if (!videos.contains(video)) {
                                                        videos.add(0, video)
                                                        persist("videos", videos)
                                                    }
                                                    feedMode = true
                                                }) { Text("Смотреть в ленте") }
                                                TextButton(onClick = {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(video)))
                                                }) { Text("TikTok") }
                                                if (tab == 1) TextButton(onClick = {
                                                    favorites.remove(video)
                                                    persist("favorites", favorites)
                                                }) { Text("Убрать") }
                                                if (tab == 0) TextButton(onClick = {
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
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun TikTokEmbed(videoId: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            WebView(viewContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadsImagesAutomatically = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.userAgentString = settings.userAgentString
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                loadUrl("https://www.tiktok.com/embed/v2/$videoId")
            }
        },
        update = { view ->
            val target = "https://www.tiktok.com/embed/v2/$videoId"
            if (view.url != target) view.loadUrl(target)
        }
    )
}
