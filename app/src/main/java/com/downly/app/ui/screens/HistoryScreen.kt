package com.downly.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.downly.app.data.local.TaskStatus
import com.downly.app.ui.DownlyViewModel
import com.downly.app.ui.components.*
import com.downly.app.ui.theme.LocalDownlyColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun HistoryScreen(vm: DownlyViewModel, onGoToSettings: () -> Unit) {
    val c = LocalDownlyColors.current
    val context = LocalContext.current
    val history by vm.history.collectAsState()

    var search by remember { mutableStateOf("") }
    var filterIndex by remember { mutableIntStateOf(0) }

    val filtered = remember(history, search, filterIndex) {
        history.filter { item ->
            val matchText = search.isBlank() ||
                item.title.contains(search, true) ||
                item.url.contains(search, true) ||
                item.platform.contains(search, true)
            val matchStatus = when (filterIndex) {
                1 -> item.status == TaskStatus.COMPLETED
                2 -> item.status == TaskStatus.FAILED
                3 -> item.status == TaskStatus.CANCELED
                else -> true
            }
            matchText && matchStatus
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = search, onValueChange = { search = it },
                    placeholder = { Text("بحث في السجل...", color = c.textSecondary, fontSize = 13.sp) },
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                SecondaryButton("مسح الكل", onClick = { vm.clearHistory() })
            }
            SegmentedToggle(
                options = listOf("الكل", "مكتمل", "فشل", "ملغى"),
                selectedIndex = filterIndex,
                onSelect = { filterIndex = it }
            )
        }
        ThinDivider()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filtered, key = { it.id }) { item ->
                val (dotColor, statusText) = when (item.status) {
                    TaskStatus.COMPLETED -> c.dotSuccess to "● مكتمل"
                    TaskStatus.FAILED -> c.dotError to "● فشل"
                    else -> c.dotCanceled to "● ملغى"
                }
                val date = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(item.updatedAt))

                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(item.title, color = c.textPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(statusText, color = dotColor, fontSize = 11.sp)
                        Text(item.qualityLabel, color = c.textSecondary, fontSize = 11.sp)
                        if (item.sizeText.isNotBlank()) Text(item.sizeText, color = c.textSecondary, fontSize = 11.sp)
                        Text(date, color = c.textSecondary, fontSize = 11.sp)
                    }
                    if (item.errorMessage.isNotBlank()) {
                        Text(item.errorMessage, color = c.dotError, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (item.status == TaskStatus.COMPLETED && item.outputFilePath.isNotBlank()) {
                            ActionLink("فتح") {
                                runCatching {
                                    val file = File(item.outputFilePath)
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val mime = if (file.extension in listOf("mp3", "m4a", "opus", "wav")) "audio/*" else "video/*"
                                    val i = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, mime)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(i)
                                }
                            }
                        }
                        if (item.status == TaskStatus.FAILED || item.status == TaskStatus.CANCELED) {
                            ActionLink("إعادة المحاولة") { vm.resumeTask(item.id) }
                        }
                        if (item.errorHint in listOf("cookies", "proxy", "engine")) {
                            ActionLink("الإعدادات") { onGoToSettings() }
                        }
                        ActionLink("حذف") { vm.deleteHistoryItem(item.id) }
                    }
                }
                ThinDivider()
            }
        }
    }
}

@Composable
private fun ActionLink(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        color = LocalDownlyColors.current.textPrimary,
        fontSize = 12.sp,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 2.dp)
    )
}
