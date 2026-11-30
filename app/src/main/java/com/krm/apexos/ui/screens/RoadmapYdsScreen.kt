package com.krm.apexos.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.krm.apexos.data.AppState
import com.krm.apexos.data.SeedData
import com.krm.apexos.data.ThemePref
import com.krm.apexos.data.YdsPassage
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun RoadmapYdsScreen(
    state: AppState,
    passages: List<YdsPassage>,
    onReviewCard: (String, Int) -> Unit,
    onAddCard: (String, String, String, String) -> Unit,
    onTogglePassageRead: (Int) -> Unit,
    onToggleWeek: (Int) -> Unit,
    onAddRoadmapItem: (String, String, String, String, String?) -> Unit,
    onDeleteRoadmapItem: (Int) -> Unit,
    onUpdateTheme: (ThemePref) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Boolean,
    onResetAll: () -> Unit,
    onOpenTutorial: () -> Unit = {}
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) } // 0=YDS Kart, 1=60 Parça, 2=Çalışma Planı & Yedek
    var showAnswer by remember { mutableStateOf(false) }
    var showAddCard by remember { mutableStateOf(false) }
    var showAddPlanItem by remember { mutableStateOf(false) }
    var copiedTitle by remember { mutableStateOf<String?>(null) }

    // Okuma parçası durumu
    var activePassageIdx by remember { mutableIntStateOf(0) }
    var readTimerSec by remember { mutableIntStateOf(240) }
    var readTimerRunning by remember { mutableStateOf(false) }
    var backupMsg by remember { mutableStateOf("") }

    LaunchedEffect(readTimerRunning) {
        while (readTimerRunning && readTimerSec > 0) {
            delay(1000L)
            readTimerSec -= 1
            if (readTimerSec == 0) readTimerRunning = false
        }
    }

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

    val todayYmd = LocalDate.now().toString()
    val dueCards = state.ydsCards.filter { it.dueYmd <= todayYmd }
    val activeCard = dueCards.firstOrNull() ?: state.ydsCards.firstOrNull()
    val doneWeeks = state.roadmapWeeks.count { it.done }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "YDS & Çalışma Planı",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = onOpenTutorial) {
                Text("Rehber")
            }
        }

        @Suppress("DEPRECATION")
        TabRow(selectedTabIndex = subTab) {
            Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("YDS Kart (${dueCards.size})") })
            Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("Okuma (${state.readPassages.size}/${passages.size})") })
            Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text("Plan ($doneWeeks/${state.roadmapWeeks.size})") })
        }

        when (subTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Okunan Parça", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${state.readPassages.size}/${passages.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                Text("Çevrimdışı akademik arşiv", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Bugünkü Tekrar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${dueCards.size} kart", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.secondary)
                                Text("Toplam: ${state.ydsCards.size} kart", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (activeCard != null) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("SM-2 Kart (${activeCard.category})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    TextButton(onClick = { showAddCard = true }) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("Kart Ekle")
                                    }
                                }
                                Text(activeCard.term, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                                if (showAnswer) {
                                    Text(activeCard.turkish, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                    Text("“${activeCard.example}”", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(1 to "Unuttum", 3 to "Zor", 4 to "İyi", 5 to "Kolay").forEach { (q, lbl) ->
                                            OutlinedButton(
                                                onClick = {
                                                    onReviewCard(activeCard.id, q)
                                                    showAnswer = false
                                                },
                                                modifier = Modifier.weight(1f),
                                                contentPadding = PaddingValues(4.dp)
                                            ) { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                } else {
                                    Button(onClick = { showAnswer = true }) { Text("Anlamını Göster") }
                                }
                            }
                        }
                    }
                }

                item {
                    Text("İngilizce Konuşma Pratik Promptları", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }

                items(SeedData.GEMINI_PROMPTS) { (title, whenStr, prompt) ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(whenStr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("SpeakingPrompt", prompt))
                                copiedTitle = title
                            }) {
                                Text(if (copiedTitle == title) "Kopyalandı ✓" else "Kopyala")
                            }
                        }
                    }
                }
            }

            // 60 Çevrimdışı Akademik Okuma Parçası
            1 -> {
                val passage = passages.getOrNull(activePassageIdx)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (passage != null) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "Parça #${passage.num.toString().padStart(2, '0')}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(onClick = { readTimerRunning = !readTimerRunning }) {
                                                Text("${readTimerSec / 60}:${(readTimerSec % 60).toString().padStart(2, '0')}")
                                            }
                                            Button(onClick = { onTogglePassageRead(passage.num) }) {
                                                Text(if (passage.num in state.readPassages) "Okundu ✓" else "Bitirdim")
                                            }
                                        }
                                    }

                                    Text(passage.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text("${passage.category} • ${passage.wordCount} kelime", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                                    val highlighted = remember(passage.num, passage.keywords) {
                                        buildAnnotatedString {
                                            val text = passage.text
                                            val kwSet = passage.keywords.map { it.lowercase() }.toSet()
                                            val tokens = Regex("([A-Za-z-]+|[^A-Za-z-]+)").findAll(text)
                                            for (m in tokens) {
                                                val tok = m.value
                                                if (tok.lowercase() in kwSet) {
                                                    withStyle(SpanStyle(background = Color(0x55FACC15), fontWeight = FontWeight.Bold)) {
                                                        append(tok)
                                                    }
                                                } else append(tok)
                                            }
                                        }
                                    }
                                    Text(highlighted, style = MaterialTheme.typography.bodyMedium)

                                    if (passage.hardSentences.isNotEmpty()) {
                                        Text("EN → TR Çeviri Ödevi (3 Zor Cümle):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                        passage.hardSentences.forEachIndexed { i, hs ->
                                            Text("${i + 1}. $hs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        TextButton(
                                            enabled = activePassageIdx > 0,
                                            onClick = { activePassageIdx -= 1; readTimerRunning = false; readTimerSec = 240 }
                                        ) { Text("← Önceki Parça") }
                                        TextButton(
                                            enabled = activePassageIdx < passages.lastIndex,
                                            onClick = { activePassageIdx += 1; readTimerRunning = false; readTimerSec = 240 }
                                        ) { Text("Sonraki Parça →") }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Tüm Sıralı Parçalar (Seçmek için dokun)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    items(passages.size) { idx ->
                        val p = passages[idx]
                        val isRead = p.num in state.readPassages
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (idx == activePassageIdx) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.fillMaxWidth().clickable {
                                activePassageIdx = idx
                                readTimerRunning = false
                                readTimerSec = 240
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("#${p.num.toString().padStart(2, '0')} ${p.topic} (${p.category})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                if (isRead) Icon(Icons.Default.CheckCircle, contentDescription = "Okundu", tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Kişisel Çalışma Planı + Tema + JSON Yedek
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        Text("Kişisel Çalışma Hedeflerim", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        FilledTonalButton(onClick = { showAddPlanItem = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Hedef Ekle")
                        }
                    }
                }

                if (state.roadmapWeeks.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Henüz çalışma hedefi eklenmedi.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "'Hedef Ekle' butonuyla kendi haftalık ders, sınav veya proje kilometre taşlarını ekleyebilirsin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(state.roadmapWeeks, key = { it.week }) { w ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (w.done) Color(0xFF10B981) else MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onToggleWeek(w.week) },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    w.dateLabel.ifBlank { "Hedef #${w.week}" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onDeleteRoadmapItem(w.week) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = "Tamamla",
                                        tint = if (w.done) Color(0xFF10B981) else MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                            if (w.milestone != null) {
                                Text("Hedef: ${w.milestone}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)
                            }
                            if (w.embedded.isNotBlank()) Text("Ana Odak: ${w.embedded}", style = MaterialTheme.typography.bodySmall)
                            if (w.aiml.isNotBlank()) Text("İkincil Odak: ${w.aiml}", style = MaterialTheme.typography.bodySmall)
                            if (w.readingPointer.isNotBlank()) Text("Kaynak / Not: ${w.readingPointer}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (showAddCard) {
        var term by remember { mutableStateOf("") }
        var tr by remember { mutableStateOf("") }
        var ex by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCard = false },
            title = { Text("Yeni YDS Kartı") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = term, onValueChange = { term = it }, label = { Text("İngilizce") }, singleLine = true)
                    OutlinedTextField(value = tr, onValueChange = { tr = it }, label = { Text("Türkçe") }, singleLine = true)
                    OutlinedTextField(value = ex, onValueChange = { ex = it }, label = { Text("Örnek Cümle (Opsiyonel)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (term.isNotBlank() && tr.isNotBlank()) {
                        onAddCard(term.trim(), tr.trim(), "kelime", ex.trim())
                    }
                    showAddCard = false
                }) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { showAddCard = false }) { Text("İptal") } }
        )
    }

    if (showAddPlanItem) {
        var title by remember { mutableStateOf("") }
        var mainGoal by remember { mutableStateOf("") }
        var subGoal by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var milestone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddPlanItem = false },
            title = { Text("Yeni Çalışma Hedefi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Dönem / Hafta Başlığı *") }, singleLine = true)
                    OutlinedTextField(value = mainGoal, onValueChange = { mainGoal = it }, label = { Text("Ana Çalışma Hedefi *") })
                    OutlinedTextField(value = subGoal, onValueChange = { subGoal = it }, label = { Text("İkincil Hedef / Ders") })
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Kaynak / Not") })
                    OutlinedTextField(value = milestone, onValueChange = { milestone = it }, label = { Text("Sınav / Teslim Kilometre Taşı") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() && mainGoal.isNotBlank(),
                    onClick = {
                        onAddRoadmapItem(title, mainGoal, subGoal, note, milestone.ifBlank { null })
                        showAddPlanItem = false
                    }
                ) { Text("Ekle") }
            },
            dismissButton = { TextButton(onClick = { showAddPlanItem = false }) { Text("İptal") } }
        )
    }
}
