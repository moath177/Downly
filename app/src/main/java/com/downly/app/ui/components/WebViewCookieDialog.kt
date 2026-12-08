package com.downly.app.ui.components

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.downly.app.ui.theme.LocalDownlyColors
import java.io.File

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewCookieDialog(
    initialUrl: String = "https://accounts.google.com/ServiceLogin?service=youtube",
    onDismiss: () -> Unit,
    onCookiesSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val c = LocalDownlyColors.current
    var currentUrl by remember { mutableStateOf(initialUrl) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SecondaryButton("إلغاء", onClick = onDismiss)
                PrimaryButton("حفظ الكوكيز", onClick = {
                    val file = exportNetscapeCookies(context.filesDir, listOf(
                        "https://www.youtube.com",
                        "https://www.instagram.com",
                        "https://www.facebook.com",
                        "https://x.com",
                        "https://www.tiktok.com",
                        currentUrl
                    ))
                    onCookiesSaved(file.absolutePath)
                })
            }
            ThinDivider()
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                            }
                        }
                        loadUrl(initialUrl)
                    }
                }
            )
        }
    }
}

private fun exportNetscapeCookies(filesDir: File, urls: List<String>): File {
    val cm = CookieManager.getInstance()
    val outFile = File(filesDir, "cookies.txt")
    val sb = StringBuilder("# Netscape HTTP Cookie File\n")
    val seen = mutableSetOf<String>()

    urls.forEach { url ->
        val host = android.net.Uri.parse(url).host ?: return@forEach
        val domain = if (host.startsWith("www.")) host.removePrefix("www.") else host
        val raw = cm.getCookie(url) ?: return@forEach
        raw.split(";").forEach { pair ->
            val parts = pair.trim().split("=", limit = 2)
            if (parts.size == 2) {
                val key = "$domain:${parts[0]}"
                if (seen.add(key)) {
                    sb.append(".$domain\tTRUE\t/\tTRUE\t2147483647\t${parts[0]}\t${parts[1]}\n")
                }
            }
        }
    }
    outFile.writeText(sb.toString())
    return outFile
}
