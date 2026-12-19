package com.dimonix.chatlymod

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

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
    var status by remember { mutableStateOf("Готово к работе") }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(topBar = { TopAppBar(title = { Text(appName) }) }) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Твой центр дополнительных возможностей", style = MaterialTheme.typography.headlineSmall)
                Text("Chatly MOD работает отдельно от TikTok и не изменяет его APK, аккаунт или серверы.")
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Название приложения", style = MaterialTheme.typography.titleMedium)
                        Text("Это название отображается внутри Chatly MOD.")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = appName == "Chatly MOD", onClick = {
                                appName = "Chatly MOD"
                                prefs.edit().putString("app_name", appName).apply()
                            })
                            Text("Chatly MOD")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = appName == "TikTok", onClick = {
                                appName = "TikTok"
                                prefs.edit().putString("app_name", appName).apply()
                            })
                            Text("TikTok")
                        }
                    }
                }
                Button(onClick = {
                    val candidates = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
                    val launchIntent = candidates.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }
                    if (launchIntent != null) {
                        context.startActivity(launchIntent)
                        status = "TikTok запущен"
                    } else {
                        status = "TikTok не найден. Установи официальное приложение из Google Play."
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Открыть TikTok") }
                OutlinedButton(onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.tiktok.com/"))
                    context.startActivity(intent)
                }, modifier = Modifier.fillMaxWidth()) { Text("Открыть TikTok в браузере") }
                Text(status, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Важно: выбор «TikTok» меняет только заголовок внутри этого приложения, а не название официального TikTok.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
