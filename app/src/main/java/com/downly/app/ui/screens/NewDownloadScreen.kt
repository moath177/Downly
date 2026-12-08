package com.downly.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.downly.app.engine.defaultQualities
import com.downly.app.ui.DownlyViewModel
import com.downly.app.ui.components.*
import com.downly.app.ui.theme.LocalDownlyColors

@Composable
fun NewDownloadScreen(
    vm: DownlyViewModel,
    initialSharedUrl: String = "",
    onGoToQueue: () -> Unit
) {
    val c = LocalDownlyColors.current
    val clipboard = LocalClipboardManager.current
    val settings by vm.settings.collectAsState()
    val preview by vm.preview.collectAsState()
    val isFetching by vm.isFetching.collectAsState()
    val fetchError by vm.fetchError.collectAsState()

    var mode by remember { mutableIntStateOf(0) }
    var singleUrl by remember { mutableStateOf(initialSharedUrl) }
    var batchUrls by remember { mutableStateOf("") }

    val qualities = preview?.qualities ?: defaultQualities()
    var selectedQuality by remember(preview) { mutableStateOf(qualities.first()) }
    var qualityMenuExpanded by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }

    var advancedExpanded by remember { mutableStateOf(false) }
    var enableSubs by remember { mutableStateOf(false) }
    var subLangs by remember(settings.defaultSubLangs) { mutableStateOf(settings.defaultSubLangs) }
    var embedSubs by remember(settings.defaultEmbedSubs) { mutableStateOf(settings.defaultEmbedSubs) }
    var trimStart by remember { mutableStateOf("") }
    var trimEnd by remember { mutableStateOf("") }
    var cookieOverride by remember { mutableStateOf("DEFAULT") }

    LaunchedEffect(initialSharedUrl) {
        if (initialSharedUrl.startsWith("http")) {
            singleUrl = initialSharedUrl
            vm.fetchUrl(initialSharedUrl)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SegmentedToggle(
            options = listOf("رابط واحد", "روابط متعددة (Batch)"),
            selectedIndex = mode,
            onSelect = { mode = it }
        )

        if (mode == 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = singleUrl,
                    onValueChange = { singleUrl = it },
                    placeholder = { Text("الصق رابط الفيديو أو القائمة...", color = c.textSecondary, fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = c.field, unfocusedContainerColor = c.field,
                        focusedBorderColor = c.accent, unfocusedBorderColor = c.border
                    )
                )
                IconButton(
                    onClick = {
                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                        if (pasted.startsWith("http")) {
                            singleUrl = pasted
                            vm.fetchUrl(pasted)
                        }
                    },
                    modifier = Modifier.border(1.dp, c.border, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = "لصق", tint = c.textPrimary)
                }
                PrimaryButton(
                    text = if (isFetching) "..." else "جلب",
                    enabled = !isFetching && singleUrl.startsWith("http"),
                    onClick = { vm.fetchUrl(singleUrl) }
                )
            }

            if (isFetching) MinimalProgressBar(progress = 55f)
            fetchError?.let { Text(it, color = c.dotError, fontSize = 12.sp) }

            preview?.let { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, c.border, RoundedCornerShape(8.dp))
                        .background(c.surface, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AsyncImage(
                        model = p.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(120.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.field)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(p.title, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${p.platform} • ${p.uploader}", color = c.textSecondary, fontSize = 11.sp, maxLines = 1)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (p.durationText.isNotBlank()) Text(p.durationText, color = c.textSecondary, fontSize = 11.sp)
                            if (p.isPlaylist) {
                                Text(
                                    "تحديد الفيديوهات",
                                    color = c.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .border(1.dp, c.border, RoundedCornerShape(4.dp))
                                        .clickable { showPlaylistSheet = true }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = batchUrls,
                onValueChange = { batchUrls = it },
                placeholder = { Text("ضع كل رابط في سطر مستقل...", color = c.textSecondary, fontSize = 13.sp) },
                minLines = 5,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.field, unfocusedContainerColor = c.field,
                    focusedBorderColor = c.accent, unfocusedBorderColor = c.border
                )
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("الجودة والصيغة", color = c.textSecondary, fontSize = 12.sp)
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, c.border, RoundedCornerShape(8.dp))
                        .background(c.field, RoundedCornerShape(8.dp))
                        .clickable { qualityMenuExpanded = true }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val label = if (selectedQuality.approxSize.isNotBlank())
                        "${selectedQuality.label} (~${selectedQuality.approxSize})"
                    else selectedQuality.label
                    Text(label, color = c.textPrimary, fontSize = 13.sp)
                    Icon(Icons.Outlined.KeyboardArrowDown, null, tint = c.textSecondary)
                }
                DropdownMenu(
                    expanded = qualityMenuExpanded,
                    onDismissRequest = { qualityMenuExpanded = false },
                    modifier = Modifier.background(c.surface)
                ) {
                    qualities.forEach { q ->
                        DropdownMenuItem(
                            text = {
                                val t = if (q.approxSize.isNotBlank()) "${q.label} (~${q.approxSize})" else q.label
                                Text(t, color = c.textPrimary, fontSize = 13.sp)
                            },
                            onClick = { selectedQuality = q; qualityMenuExpanded = false }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, c.border, RoundedCornerShape(8.dp))
                .background(c.surface, RoundedCornerShape(8.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("مجلد الحفظ", color = c.textSecondary, fontSize = 12.sp)
            Text(settings.outputDir.substringAfterLast("/"), color = c.textPrimary, fontSize = 12.sp)
        }

        Column(modifier = Modifier.border(1.dp, c.border, RoundedCornerShape(8.dp))) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { advancedExpanded = !advancedExpanded }
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("خيارات متقدمة (الترجمات، القص، Cookies)", color = c.textPrimary, fontSize = 13.sp)
                Icon(
                    if (advancedExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    null, tint = c.textSecondary
                )
            }
            AnimatedVisibility(visible = advancedExpanded) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThinDivider()
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("تحميل الترجمات (Subtitles)", color = c.textPrimary, fontSize = 13.sp)
                        Switch(checked = enableSubs, onCheckedChange = { enableSubs = it })
                    }
                    if (enableSubs) {
                        OutlinedTextField(
                            value = subLangs, onValueChange = { subLangs = it },
                            label = { Text("اللغات (مثل ar,en)", fontSize = 12.sp) },
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("دمج الترجمة داخل الفيديو", color = c.textPrimary, fontSize = 13.sp)
                            Switch(checked = embedSubs, onCheckedChange = { embedSubs = it })
                        }
                    }

                    Text("قص جزء من الفيديو (Trim)", color = c.textSecondary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = trimStart, onValueChange = { trimStart = it },
                            placeholder = { Text("من 00:00", fontSize = 12.sp) },
                            singleLine = true, modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = trimEnd, onValueChange = { trimEnd = it },
                            placeholder = { Text("إلى 00:00", fontSize = 12.sp) },
                            singleLine = true, modifier = Modifier.weight(1f)
                        )
                    }

                    Text("استثناء Cookies لهذا التحميل", color = c.textSecondary, fontSize = 12.sp)
                    SegmentedToggle(
                        options = listOf("الافتراضي", "بدون", "ملف مخصص"),
                        selectedIndex = when (cookieOverride) { "NONE" -> 1; "CUSTOM" -> 2; else -> 0 },
                        onSelect = { cookieOverride = when (it) { 1 -> "NONE"; 2 -> "CUSTOM"; else -> "DEFAULT" } }
                    )
                }
            }
        }

        PrimaryButton(
            text = if (mode == 0) "بدء التحميل" else "إضافة الروابط إلى قائمة الانتظار",
            modifier = Modifier.fillMaxWidth(),
            enabled = if (mode == 0) singleUrl.startsWith("http") else batchUrls.isNotBlank(),
            onClick = {
                if (mode == 0) {
                    val p = preview
                    if (p?.isPlaylist == true) {
                        showPlaylistSheet = true
                    } else {
                        vm.enqueueSingle(
                            url = singleUrl,
                            title = p?.title ?: singleUrl,
                            platform = p?.platform ?: "",
                            thumbnail = p?.thumbnailUrl ?: "",
                            quality = selectedQuality,
                            outputDir = settings.outputDir,
                            subtitles = enableSubs,
                            subLangs = subLangs,
                            embedSubs = embedSubs,
                            trimStart = trimStart,
                            trimEnd = trimEnd,
                            cookieMode = cookieOverride,
                            cookiePath = settings.cookieFilePath
                        )
                        onGoToQueue()
                    }
                } else {
                    vm.enqueueBatch(batchUrls.lines(), selectedQuality, settings.outputDir)
                    batchUrls = ""
                    onGoToQueue()
                }
            }
        )
    }

    if (showPlaylistSheet && preview != null) {
        PlaylistBottomSheet(
            entries = preview!!.playlistEntries,
            onDismiss = { showPlaylistSheet = false },
            onConfirm = { chosen ->
                vm.enqueueBatch(chosen.map { it.url }, selectedQuality, settings.outputDir)
                showPlaylistSheet = false
                onGoToQueue()
            }
        )
    }
}
