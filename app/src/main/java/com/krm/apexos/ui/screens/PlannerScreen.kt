package com.krm.apexos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krm.apexos.data.AppState
import com.krm.apexos.data.CoreAlgorithms
import com.krm.apexos.data.DailyBioLog
import com.krm.apexos.data.DndFilterMode
import com.krm.apexos.data.PlannerMode
import com.krm.apexos.data.TimeWindowItem
import com.krm.apexos.data.WindowCategory
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

private val DAYS_TR = listOf("", "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
private val DAYS_SHORT = listOf("", "Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
private val MONTHS_TR = listOf(
    "", "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
    "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
)

@Composable
fun PlannerScreen(
    state: AppState,
    onToggleCompleted: (String, String) -> Unit,
    onUpsertWindow: (TimeWindowItem) -> Unit,
    onDeleteWindow: (String) -> Unit,
    onUpdateBio: (String, Int, Int, Boolean) -> Unit,
    onStartFocusForWindow: (TimeWindowItem) -> Unit,
    onOpenWorkoutDay: (String) -> Unit,
    onOpenTutorial: () -> Unit = {}
) {
    val today = LocalDate.now()
    var mode by remember { mutableStateOf(PlannerMode.DAILY) }
    var selectedDate by remember { mutableStateOf(today) }
    var monthCursor by remember { mutableStateOf(YearMonth.from(today)) }
    var editingItem by remember { mutableStateOf<TimeWindowItem?>(null) }

    fun itemsForDate(date: LocalDate): List<TimeWindowItem> {
        val ymd = date.toString()
        val wd = date.dayOfWeek.value
        return state.scheduleTemplates
            .filter { if (it.specificDate != null) it.specificDate == ymd else it.weekday == wd }
            .sortedBy { it.startTime }
    }

    val selectedYmd = selectedDate.toString()
    val dayItems = itemsForDate(selectedDate)
    val doneMap = state.completedWindowsByDate[selectedYmd] ?: emptyMap()
    val bio = state.bioLogsByDate[selectedYmd] ?: DailyBioLog()

    val nowTime = LocalTime.now()
    val cutoff = LocalTime.of(15, 0)
    val caffeineText = if (nowTime.isBefore(cutoff)) {
        val mins = java.time.Duration.between(nowTime, cutoff).toMinutes()
        "Kafein kesmeye ${mins / 60}sa ${mins % 60}dk"
    } else {
        "15:00 geçti — Gece sporu/uyku için kafein alma"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Esnek Takvim",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onOpenTutorial) {
                    Text("Rehber")
                }
                FilledTonalButton(
                    onClick = {
                        editingItem = TimeWindowItem(
                            id = "custom-${System.currentTimeMillis()}",
                            title = "",
                            subtitle = "",
                            category = WindowCategory.ENGINEERING,
                            startTime = "14:00",
                            endTime = "17:00",
                            specificDate = selectedYmd
                        )
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Ekle")
                }
            }
        }

        TabRow(selectedTabIndex = mode.ordinal) {
            PlannerMode.entries.forEach { m ->
                Tab(
                    selected = mode == m,
                    onClick = { mode = m },
                    text = { Text(m.label) }
                )
            }
        }

        when (mode) {
            PlannerMode.DAILY -> {
                val doneCount = dayItems.count { doneMap[it.id] == true }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Tarih Seçici
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { selectedDate = selectedDate.minusDays(1) }) { Text("← Önceki") }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "${selectedDate.dayOfMonth} ${MONTHS_TR[selectedDate.monthValue]} • ${DAYS_TR[selectedDate.dayOfWeek.value]}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Tamamlanan: $doneCount/${dayItems.size}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { selectedDate = selectedDate.plusDays(1) }) { Text("Sonraki →") }
                            }
                        }
                    }

                    // Biyolojik Çapa & Kafein/Protein/Su
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = caffeineText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFF59E0B),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AssistChip(
                                        onClick = { onUpdateBio(selectedYmd, 500, 0, false) },
                                        label = { Text("Su ${bio.waterMl}ml +") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    AssistChip(
                                        onClick = { onUpdateBio(selectedYmd, 0, 25, false) },
                                        label = { Text("Prot ${bio.proteinG}g +") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    AssistChip(
                                        onClick = { onUpdateBio(selectedYmd, 0, 0, true) },
                                        label = { Text(if (bio.creatineTaken) "Kreatin ✓" else "Kreatin 5g") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Günlük Esnek Pencere Kartları
                    if (dayItems.isEmpty()) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("Bu günde planlı pencere yok.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "'+ Ekle' butonuyla kendi ders, çalışma, öğün veya spor pencerelerini tek günlük ya da haftalık tekrarlı ekleyebilirsin.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    items(dayItems, key = { it.id }) { item ->
                        val isDone = doneMap[item.id] == true
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (isDone) Color(0xFF10B981) else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { onToggleCompleted(selectedYmd, item.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Tamamla",
                                            tint = if (isDone) Color(0xFF10B981) else MaterialTheme.colorScheme.outline
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { editingItem = item }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${item.startTime} – ${item.endTime}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = item.category.trLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        if (item.subtitle.isNotBlank()) {
                                            Text(
                                                text = item.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistChip(
                                        onClick = { onUpsertWindow(item.copy(notifyEnabled = !item.notifyEnabled)) },
                                        leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(if (item.notifyEnabled) "${item.notifyLeadMinutes}dk önce" else "Kapalı") }
                                    )
                                    AssistChip(
                                        onClick = { onStartFocusForWindow(item) },
                                        label = { Text("Odak & Sessize Al") }
                                    )
                                    val linkedKey = item.workoutDayKey ?: item.workoutDayId?.name
                                    if (linkedKey != null) {
                                        val linkedLabel = state.workoutDays.firstOrNull { it.key == linkedKey }?.shortLabel ?: linkedKey
                                        AssistChip(
                                            onClick = { onOpenWorkoutDay(linkedKey) },
                                            label = { Text("Gün $linkedLabel") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            PlannerMode.WEEKLY -> {
                val weekDates = CoreAlgorithms.getWeekDates(selectedDate)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(weekDates) { d ->
                        val items = itemsForDate(d)
                        val isToday = d == today
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedDate = d
                                mode = PlannerMode.DAILY
                            }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${DAYS_TR[d.dayOfWeek.value]} (${d.dayOfMonth} ${MONTHS_TR[d.monthValue]})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                items.forEach { it ->
                                    Text(
                                        "• ${it.startTime} ${it.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PlannerMode.MONTHLY -> {
                val cells = CoreAlgorithms.getMonthGrid(monthCursor)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { monthCursor = monthCursor.minusMonths(1) }) { Text("← Önceki") }
                        Text(
                            "${MONTHS_TR[monthCursor.monthValue]} ${monthCursor.year}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = { monthCursor = monthCursor.plusMonths(1) }) { Text("Sonraki →") }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        (1..7).forEach { idx ->
                            Text(
                                text = DAYS_SHORT[idx],
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }

                    cells.chunked(7).forEach { weekRow ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            weekRow.forEach { cell ->
                                val items = itemsForDate(cell.date)
                                val hasGym = items.any { it.category == WindowCategory.WORKOUT }
                                val hasClass = items.any { it.category == WindowCategory.CLASS }
                                val hasMile = items.any { it.category == WindowCategory.MILESTONE }
                                val isSel = cell.date == selectedDate

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (cell.date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .clickable {
                                            selectedDate = cell.date
                                            mode = PlannerMode.DAILY
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = cell.date.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = when {
                                                isSel -> MaterialTheme.colorScheme.onPrimary
                                                cell.inCurrentMonth -> MaterialTheme.colorScheme.onSurface
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            }
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            if (hasClass) Box(Modifier.size(5.dp).padding(0.dp)) { Surface(Modifier.fillMaxSize(), shape = CircleShape, color = Color(0xFFA855F7)) {} }
                                            if (hasGym) Box(Modifier.size(5.dp)) { Surface(Modifier.fillMaxSize(), shape = CircleShape, color = Color(0xFFEF4444)) {} }
                                            if (hasMile) Box(Modifier.size(5.dp)) { Surface(Modifier.fillMaxSize(), shape = CircleShape, color = Color(0xFF10B981)) {} }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        "Mor: Ders • Kırmızı: Spor • Yeşil: YDS/Sınav/Özel (Güne dokunup detaya git)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // Ekle / Düzenle Diyaloğu
    val itemToEdit = editingItem
    if (itemToEdit != null) {
        var title by remember(itemToEdit.id) { mutableStateOf(itemToEdit.title) }
        var subtitle by remember(itemToEdit.id) { mutableStateOf(itemToEdit.subtitle) }
        var start by remember(itemToEdit.id) { mutableStateOf(itemToEdit.startTime) }
        var end by remember(itemToEdit.id) { mutableStateOf(itemToEdit.endTime) }
        var notify by remember(itemToEdit.id) { mutableStateOf(itemToEdit.notifyEnabled) }
        var autoDnd by remember(itemToEdit.id) { mutableStateOf(itemToEdit.autoDnd) }
        var category by remember(itemToEdit.id) { mutableStateOf(itemToEdit.category) }
        var dayKeyLink by remember(itemToEdit.id) { mutableStateOf(itemToEdit.workoutDayKey ?: itemToEdit.workoutDayId?.name) }
        var repeatWeekly by remember(itemToEdit.id) { mutableStateOf(itemToEdit.weekday != null) }

        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("Esnek Pencere Düzenle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Başlık") }, singleLine = true)
                    OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Açıklama") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("Başlangıç (SS:DD)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("Bitiş (SS:DD)") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !repeatWeekly,
                            onClick = { repeatWeekly = false },
                            label = { Text("Tek Gün ($selectedYmd)") }
                        )
                        FilterChip(
                            selected = repeatWeekly,
                            onClick = { repeatWeekly = true },
                            label = { Text("Her ${DAYS_TR[selectedDate.dayOfWeek.value]}") }
                        )
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WindowCategory.entries.forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.trLabel) })
                        }
                    }
                    if (category == WindowCategory.WORKOUT) {
                        val wDays = state.workoutDays.sortedBy { it.order }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            wDays.forEach { d ->
                                FilterChip(
                                    selected = dayKeyLink == d.key,
                                    onClick = { dayKeyLink = if (dayKeyLink == d.key) null else d.key },
                                    label = { Text("Gün ${d.shortLabel}") }
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = notify, onCheckedChange = { notify = it })
                        Text("Bildirim Gönder", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.size(8.dp))
                        Checkbox(checked = autoDnd, onCheckedChange = { autoDnd = it })
                        Text("Otomatik DND", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onUpsertWindow(
                            itemToEdit.copy(
                                title = title.trim(),
                                subtitle = subtitle.trim(),
                                category = category,
                                startTime = start.trim(),
                                endTime = end.trim(),
                                weekday = if (repeatWeekly) selectedDate.dayOfWeek.value else null,
                                specificDate = if (repeatWeekly) null else (itemToEdit.specificDate ?: selectedYmd),
                                notifyEnabled = notify,
                                autoDnd = autoDnd,
                                workoutDayKey = if (category == WindowCategory.WORKOUT) dayKeyLink else null,
                                workoutDayId = if (category == WindowCategory.WORKOUT && dayKeyLink != null) {
                                    runCatching { com.krm.apexos.data.WorkoutDayId.valueOf(dayKeyLink!!) }.getOrNull()
                                } else null,
                                dndMode = if (autoDnd && itemToEdit.dndMode == DndFilterMode.OFF) DndFilterMode.ALARMS else itemToEdit.dndMode
                            )
                        )
                    }
                    editingItem = null
                }) { Text("Kaydet") }
            },
            dismissButton = {
                Row {
                    if (state.scheduleTemplates.any { it.id == itemToEdit.id }) {
                        IconButton(onClick = {
                            onDeleteWindow(itemToEdit.id)
                            editingItem = null
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { editingItem = null }) { Text("İptal") }
                }
            }
        )
    }
}
