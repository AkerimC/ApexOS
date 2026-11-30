package com.krm.apexos.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.krm.apexos.data.AppState
import com.krm.apexos.data.DndFilterMode
import com.krm.apexos.system.DndController
import com.krm.apexos.system.FocusForegroundService
import com.krm.apexos.system.ScheduleAlarmScheduler

@Composable
fun FocusDndScreen(
    focusTitle: String,
    onChangeFocusTitle: (String) -> Unit,
    state: AppState,
    onUpdateSettings: (Boolean?, Boolean?) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val timerState by FocusForegroundService.timerState.collectAsState()

    var dndGranted by remember { mutableStateOf(DndController.isAccessGranted(context)) }
    var durationMin by remember { mutableIntStateOf(50) }
    var selectedMode by remember { mutableStateOf(state.defaultDndMode) }
    var manualMsg by remember { mutableStateOf("") }
    var alarmMsg by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                dndGranted = DndController.isAccessGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val count = ScheduleAlarmScheduler.scheduleNext7Days(context, state.scheduleTemplates)
            alarmMsg = "Önümüzdeki 7 gün için $count bildirim alarmı kuruldu!"
        } else {
            alarmMsg = "Bildirim izni verilmedi. Ayarlardan bildirim iznini açabilirsin."
        }
    }

    fun syncAlarmsWithPermissionCheck() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!ok) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        val count = ScheduleAlarmScheduler.scheduleNext7Days(context, state.scheduleTemplates)
        alarmMsg = "Önümüzdeki 7 gün için $count bildirim alarmı kuruldu!"
    }

    val shownSec = if (timerState.running) timerState.remainingSec else durationMin * 60
    val mm = (shownSec / 60).toString().padStart(2, '0')
    val ss = (shownSec % 60).toString().padStart(2, '0')

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Odak Kalkanı & Sessize Alma",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // Android DND İzin Durumu & Hızlı Kontrol
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, if (dndGranted) Color(0xFF10B981) else Color(0xFFF59E0B))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (dndGranted) "Android Sessize Alma (DND) İzni Aktif ✓"
                                else "Android Sessize Alma İzni Gerekli",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Odak sayacı başlayınca telefonu otomatik sessize alır, bitince sesi açar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!dndGranted) {
                            Button(onClick = { DndController.openPolicySettings(context) }) {
                                Text("İzin Ver")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            val (_, msg) = DndController.applyDnd(context, selectedMode)
                            manualMsg = msg
                        }) { Text("Şimdi Sessize Al") }

                        OutlinedButton(onClick = {
                            val (_, msg) = DndController.applyDnd(context, DndFilterMode.OFF)
                            manualMsg = msg
                        }) { Text("Sesi Geri Aç") }
                    }

                    val banner = manualMsg.ifBlank { timerState.lastMessage }
                    if (banner.isNotBlank()) {
                        Text(banner, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Foreground Service Odak Sayacı
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = if (timerState.running) timerState.title else focusTitle,
                        onValueChange = { if (!timerState.running) onChangeFocusTitle(it) },
                        label = { Text("Odak Görevi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "$mm:$ss",
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(25, 45, 50, 75, 110).forEach { m ->
                            FilterChip(
                                selected = durationMin == m,
                                onClick = { if (!timerState.running) durationMin = m },
                                label = { Text("${m}dk") }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(DndFilterMode.ALARMS, DndFilterMode.NONE, DndFilterMode.PRIORITY).forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { if (!timerState.running) selectedMode = mode },
                                label = { Text(mode.trLabel) }
                            )
                        }
                    }

                    if (!timerState.running) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                FocusForegroundService.start(context, focusTitle, durationMin, selectedMode)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("Odaklan ve Telefonu Sessize Al")
                        }
                    } else {
                        Button(
                            onClick = { FocusForegroundService.stop(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Bitir ve Sesi Geri Aç")
                        }
                    }
                }
            }
        }

        // Ders & Spor Bildirimleri
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ders & Spor Bildirim Alarmları", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Önümüzdeki 7 günün aktif pencerelerini kurar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { syncAlarmsWithPermissionCheck() }) {
                            Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Kur")
                        }
                    }

                    if (alarmMsg.isNotBlank()) {
                        Text(alarmMsg, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Set sonrası otomatik dinlenme sayacı", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = state.autoStartRestTimer, onCheckedChange = { onUpdateSettings(it, null) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Süre bitiminde titreşim", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = state.vibrateOnTimers, onCheckedChange = { onUpdateSettings(null, it) })
                    }
                }
            }
        }

        if (state.focusHistory.isNotEmpty()) {
            item {
                Text("Tamamlanan Odak Oturumları", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(state.focusHistory.take(8), key = { it.id }) { f ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(f.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${f.minutes} dk (${f.dateYmd})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
