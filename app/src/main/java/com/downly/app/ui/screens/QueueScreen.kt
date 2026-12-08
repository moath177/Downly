package com.downly.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.downly.app.data.local.DownloadTaskEntity
import com.downly.app.data.local.TaskStatus
import com.downly.app.ui.DownlyViewModel
import com.downly.app.ui.components.*
import com.downly.app.ui.theme.LocalDownlyColors

@Composable
fun QueueScreen(vm: DownlyViewModel) {
    val c = LocalDownlyColors.current
    val queue by vm.queue.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("المهام النشطة (${queue.size})", color = c.textSecondary, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("إيقاف الكل", onClick = { vm.pauseAll() })
                SecondaryButton("استئناف الكل", onClick = { vm.resumeAll() })
            }
        }
        ThinDivider()

        if (queue.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("قائمة الانتظار فارغة", color = c.textSecondary, fontSize = 14.sp)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(queue, key = { it.id }) { task ->
                    QueueRow(
                        task = task,
                        onPause = { vm.pauseTask(task.id) },
                        onResume = { vm.resumeTask(task.id) },
                        onCancel = { vm.cancelTask(task.id) }
                    )
                    ThinDivider()
                }
            }
        }
    }
}

@Composable
private fun QueueRow(
    task: DownloadTaskEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit
) {
    val c = LocalDownlyColors.current
    val statusLabel = when (task.status) {
        TaskStatus.QUEUED -> "في الانتظار"
        TaskStatus.DOWNLOADING -> "جارٍ التحميل"
        TaskStatus.PROCESSING -> "معالجة"
        TaskStatus.PAUSED -> "متوقف"
        else -> ""
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(task.title, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${task.qualityLabel}  •  $statusLabel", color = c.textSecondary, fontSize = 11.sp)
            }
            if (task.status == TaskStatus.PAUSED) {
                IconButton(onClick = onResume) { Icon(Icons.Outlined.PlayArrow, "استئناف", tint = c.textPrimary) }
            } else {
                IconButton(onClick = onPause) { Icon(Icons.Outlined.Pause, "إيقاف مؤقت", tint = c.textPrimary) }
            }
            IconButton(onClick = onCancel) { Icon(Icons.Outlined.Close, "إلغاء", tint = c.textSecondary) }
        }

        MinimalProgressBar(progress = task.progress)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${task.progress.toInt()}%", color = c.textPrimary, fontSize = 11.sp)
            val stats = listOf(task.speedText, task.etaText, task.sizeText).filter { it.isNotBlank() }.joinToString("  •  ")
            Text(stats, color = c.textSecondary, fontSize = 11.sp)
        }
    }
}
