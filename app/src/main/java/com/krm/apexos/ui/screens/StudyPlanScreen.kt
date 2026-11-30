package com.krm.apexos.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.krm.apexos.data.AppState
import com.krm.apexos.data.ThemePref
import java.time.LocalDate

@Composable
fun StudyPlanScreen(
    state: AppState,
    onToggleGoal: (Int) -> Unit,
    onAddGoal: (String, String, String, String, String?) -> Unit,
    onDeleteGoal: (Int) -> Unit,
    onUpdateTheme: (ThemePref) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Boolean,
    onResetAll: () -> Unit,
    onOpenTutorial: () -> Unit = {}
) {
    val context = LocalContext.current
    var showAddGoal by remember { mutableStateOf(false) }
    var backupMsg by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onExportJson().toByteArray(Charsets.UTF_8))
                }
                backupMsg = "JSON yedeği kaydedildi!"
            }.onFailure { backupMsg = "Kaydetme hatası: ${it.message}" }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                backupMsg = if (onImportJson(content)) "Yedek başarıyla yüklendi!" else "Geçersiz yedek dosyası."
            }.onFailure { backupMsg = "Okuma hatası: ${it.message}" }
        }
    }

    val doneCount = state.studyGoals.count { it.done }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Plan & Ayarlar",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = onOpenTutorial) {
                Text("Rehber")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Görünüm, Rehber & Çevrimdışı Yedekleme", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThemePref.entries.forEach { tp ->
                                FilterChip(
                                    selected = state.theme == tp,
                                    onClick = { onUpdateTheme(tp) },
                                    label = { Text(tp.trLabel) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { exportLauncher.launch("apexos-yedek-${LocalDate.now()}.json") }) {
                                Text("Dışa Aktar")
                            }
                            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json")) }) {
                                Text("İçe Aktar")
                            }
                            TextButton(onClick = onResetAll) { Text("Sıfırla", color = MaterialTheme.colorScheme.error) }
                        }
                        FilledTonalButton(onClick = onOpenTutorial, modifier = Modifier.fillMaxWidth()) {
                            Text("Uygulama Rehberini (Tutorial) Tekrar Göster")
                        }
                        if (backupMsg.isNotBlank()) {
                            Text(backupMsg, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Çalışma & Günlük Plan Hedefleri", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Tamamlanan: $doneCount / ${state.studyGoals.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(onClick = { showAddGoal = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Hedef Ekle")
                    }
                }
            }

            if (state.studyGoals.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Henüz çalışma hedefi eklenmedi.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "'Hedef Ekle' butonuyla kendi haftalık veya günlük ders, proje, sınav ve alışkanlık hedeflerini ekleyebilirsin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(state.studyGoals, key = { it.id }) { g ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (g.done) Color(0xFF10B981) else MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onToggleGoal(g.id) },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                g.title.ifBlank { "Hedef #${g.id}" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onDeleteGoal(g.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Tamamla",
                                    tint = if (g.done) Color(0xFF10B981) else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                        if (!g.milestone.isNullOrBlank()) {
                            Text("Önemli Tarih: ${g.milestone}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)
                        }
                        if (g.primaryGoal.isNotBlank()) Text("Ana Odak: ${g.primaryGoal}", style = MaterialTheme.typography.bodySmall)
                        if (g.secondaryGoal.isNotBlank()) Text("İkincil Hedef: ${g.secondaryGoal}", style = MaterialTheme.typography.bodySmall)
                        if (g.notes.isNotBlank()) Text("Not: ${g.notes}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    if (showAddGoal) {
        var title by remember { mutableStateOf("") }
        var mainGoal by remember { mutableStateOf("") }
        var subGoal by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var milestone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddGoal = false },
            title = { Text("Yeni Çalışma Hedefi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Dönem / Hafta Başlığı *") }, singleLine = true)
                    OutlinedTextField(value = mainGoal, onValueChange = { mainGoal = it }, label = { Text("Ana Çalışma Hedefi *") })
                    OutlinedTextField(value = subGoal, onValueChange = { subGoal = it }, label = { Text("İkincil Hedef / Ders") })
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Kaynak / Not") })
                    OutlinedTextField(value = milestone, onValueChange = { milestone = it }, label = { Text("Sınav / Teslim Tarihi (Opsiyonel)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() && mainGoal.isNotBlank(),
                    onClick = {
                        onAddGoal(title, mainGoal, subGoal, note, milestone.ifBlank { null })
                        showAddGoal = false
                    }
                ) { Text("Ekle") }
            },
            dismissButton = { TextButton(onClick = { showAddGoal = false }) { Text("İptal") } }
        )
    }
}
