package com.downly.app

import android.Manifest
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.downly.app.ui.DownlyViewModel
import com.downly.app.ui.components.ThinDivider
import com.downly.app.ui.screens.*
import com.downly.app.ui.theme.DownlyTheme
import com.downly.app.ui.theme.LocalDownlyColors

class MainActivity : ComponentActivity() {

    private var clipboardDetectedUrl by mutableStateOf<String?>(null)
    private var lastDismissedClipboard by mutableStateOf<String?>(null)

    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val sharedUrl = if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        } else ""

        setContent {
            val vm: DownlyViewModel = viewModel()
            val settings by vm.settings.collectAsState()
            val queue by vm.queue.collectAsState()

            var activeTab by remember { mutableIntStateOf(0) }
            var pendingFetchUrl by remember { mutableStateOf(sharedUrl) }

            DownlyTheme(darkTheme = settings.darkMode) {
                val c = LocalDownlyColors.current
                Scaffold(
                    containerColor = c.bg,
                    topBar = {
                        Column(modifier = Modifier.background(c.surface)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Downly", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                IconButton(onClick = { vm.toggleDarkMode() }) {
                                    Icon(
                                        if (settings.darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                        contentDescription = "تبديل المظهر",
                                        tint = c.textPrimary
                                    )
                                }
                            }
                            ThinDivider()

                            val detected = clipboardDetectedUrl
                            if (settings.clipboardMonitor && detected != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(c.field)
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        "رابط منسوخ: $detected",
                                        color = c.textSecondary, fontSize = 12.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        "جلب",
                                        color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable {
                                            pendingFetchUrl = detected
                                            activeTab = 0
                                            lastDismissedClipboard = detected
                                            clipboardDetectedUrl = null
                                        }
                                    )
                                    Text(
                                        "✕",
                                        color = c.textSecondary, fontSize = 13.sp,
                                        modifier = Modifier.clickable {
                                            lastDismissedClipboard = detected
                                            clipboardDetectedUrl = null
                                        }
                                    )
                                }
                                ThinDivider()
                            }
                        }
                    },
                    bottomBar = {
                        Column {
                            ThinDivider()
                            NavigationBar(containerColor = c.surface, tonalElevation = 0.dp) {
                                val items = listOf(
                                    Triple("تحميل جديد", Icons.Outlined.AddCircleOutline, 0),
                                    Triple("الانتظار (${queue.size})", Icons.Outlined.Download, 1),
                                    Triple("السجل", Icons.Outlined.History, 2),
                                    Triple("الإعدادات", Icons.Outlined.Settings, 3)
                                )
                                items.forEach { (label, icon, idx) ->
                                    NavigationBarItem(
                                        selected = activeTab == idx,
                                        onClick = { activeTab = idx },
                                        icon = { Icon(icon, label) },
                                        label = { Text(label, fontSize = 11.sp) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = c.textPrimary,
                                            selectedTextColor = c.textPrimary,
                                            unselectedIconColor = c.textSecondary,
                                            unselectedTextColor = c.textSecondary,
                                            indicatorColor = c.border
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        when (activeTab) {
                            0 -> NewDownloadScreen(vm, initialSharedUrl = pendingFetchUrl, onGoToQueue = { activeTab = 1 })
                            1 -> QueueScreen(vm)
                            2 -> HistoryScreen(vm, onGoToSettings = { activeTab = 3 })
                            3 -> SettingsScreen(vm)
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            val cm = getSystemService(ClipboardManager::class.java)
            val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
            if (!text.isNullOrBlank() && text.startsWith("http") && text != lastDismissedClipboard) {
                clipboardDetectedUrl = text
            }
        }
    }
}
