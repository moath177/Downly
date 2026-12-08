package com.downly.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.downly.app.ui.DownlyViewModel
import com.downly.app.ui.components.*
import com.downly.app.ui.theme.LocalDownlyColors
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun SettingsScreen(vm: DownlyViewModel) {
    val c = LocalDownlyColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsState()
    val engineStatus by vm.engineStatus.collectAsState()

    var speedLimit by remember(settings.speedLimit) { mutableStateOf(settings.speedLimit) }
    var proxyUrl by remember(settings.proxyUrl) { mutableStateOf(settings.proxyUrl) }
    var subLangs by remember(settings.defaultSubLangs) { mutableStateOf(settings.defaultSubLangs) }
    var showWebViewCookies by remember { mutableStateOf(false) }

    val cookieFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val dest = File(context.filesDir, "imported_cookies.txt")
            context.contentResolver.openInputStream(it)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            scope.launch { vm.settingsStore.setCookiePath(dest.absolutePath) }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionTitle("عام")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("الوضع الداكن", color = c.textPrimary, fontSize = 14.sp)
            Switch(checked = settings.darkMode, onCheckedChange = { scope.launch { vm.settingsStore.setDarkMode(it) } })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("مراقبة الحافظة تلقائياً", color = c.textPrimary, fontSize = 14.sp)
            Switch(checked = settings.clipboardMonitor, onCheckedChange = { scope.launch { vm.settingsStore.setClipboardMonitor(it) } })
        }
        Text("مجلد الحفظ الافتراضي: ${settings.outputDir}", color = c.textSecondary, fontSize = 12.sp)
        ThinDivider()

        SectionTitle("التحميلات والشبكة")
        Text("أقصى عدد للتحميلات المتزامنة: ${settings.maxConcurrent}", color = c.textPrimary, fontSize = 13.sp)
        Slider(
            value = settings.maxConcurrent.toFloat(),
            onValueChange = { scope.launch { vm.settingsStore.setMaxConcurrent(it.toInt()) } },
            valueRange = 1f..6f, steps = 4
        )
        OutlinedTextField(
            value = speedLimit,
            onValueChange = { speedLimit = it; scope.launch { vm.settingsStore.setSpeedLimit(it) } },
            label = { Text("سقف السرعة (مثل 2M أو 500K)", fontSize = 12.sp) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = proxyUrl,
            onValueChange = { proxyUrl = it; scope.launch { vm.settingsStore.setProxyUrl(it) } },
            label = { Text("البروكسي (http:// أو socks5://)", fontSize = 12.sp) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        ThinDivider()

        SectionTitle("Cookies وتسجيل الدخول")
        Text(
            if (settings.cookieFilePath.isBlank()) "لا يوجد ملف Cookies محدد" else "الملف الحالي: ${File(settings.cookieFilePath).name}",
            color = c.textSecondary, fontSize = 12.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(
                text = "استيراد cookies.txt",
                onClick = { cookieFilePicker.launch(arrayOf("text/plain", "*/*")) }
            )
            SecondaryButton(
                text = "تسجيل دخول مدمج",
                onClick = { showWebViewCookies = true }
            )
        }
        ThinDivider()

        SectionTitle("الترجمات الافتراضية")
        OutlinedTextField(
            value = subLangs,
            onValueChange = { subLangs = it; scope.launch { vm.settingsStore.setDefaultSubLangs(it) } },
            label = { Text("اللغات الافتراضية (مثل ar,en)", fontSize = 12.sp) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("دمج الترجمة افتراضياً", color = c.textPrimary, fontSize = 14.sp)
            Switch(checked = settings.defaultEmbedSubs, onCheckedChange = { scope.launch { vm.settingsStore.setDefaultEmbedSubs(it) } })
        }
        ThinDivider()

        SectionTitle("المحرك")
        val version = remember { runCatching { YoutubeDL.getInstance().version(context) ?: "مدمج" }.getOrDefault("مدمج") }
        Text("إصدار yt-dlp: $version  •  FFmpeg: مدمج", color = c.textSecondary, fontSize = 12.sp)
        if (engineStatus.isNotBlank()) Text(engineStatus, color = c.textPrimary, fontSize = 12.sp)
        PrimaryButton("تحديث yt-dlp الآن", onClick = { vm.updateYoutubeDl() })
    }

    if (showWebViewCookies) {
        WebViewCookieDialog(
            onDismiss = { showWebViewCookies = false },
            onCookiesSaved = { path ->
                scope.launch { vm.settingsStore.setCookiePath(path) }
                showWebViewCookies = false
            }
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, color = LocalDownlyColors.current.textSecondary, fontSize = 12.sp)
}
