package com.downly.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.downly.app.engine.PlaylistEntry
import com.downly.app.ui.theme.LocalDownlyColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistBottomSheet(
    entries: List<PlaylistEntry>,
    onDismiss: () -> Unit,
    onConfirm: (List<PlaylistEntry>) -> Unit
) {
    val c = LocalDownlyColors.current
    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(entries.map { it.id }.toSet()) }

    val filtered = remember(query, entries) {
        if (query.isBlank()) entries
        else entries.filter { it.title.contains(query, ignoreCase = true) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text("عناصر قائمة التشغيل (${selectedIds.size}/${entries.size})", color = c.textPrimary, fontSize = 15.sp)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("بحث في القائمة...", color = c.textSecondary) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("تحديد الكل", onClick = { selectedIds = entries.map { it.id }.toSet() })
                SecondaryButton("إلغاء التحديد", onClick = { selectedIds = emptySet() })
            }
            Spacer(Modifier.height(8.dp))
            ThinDivider()
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                items(filtered, key = { it.id }) { entry ->
                    val checked = entry.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIds = if (checked) selectedIds - entry.id else selectedIds + entry.id
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = {
                            selectedIds = if (it) selectedIds + entry.id else selectedIds - entry.id
                        })
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(entry.title, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                            if (entry.durationText.isNotBlank()) {
                                Text(entry.durationText, color = c.textSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                    ThinDivider()
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "إضافة المحدد (${selectedIds.size}) إلى قائمة الانتظار",
                enabled = selectedIds.isNotEmpty(),
                onClick = { onConfirm(entries.filter { it.id in selectedIds }) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}
