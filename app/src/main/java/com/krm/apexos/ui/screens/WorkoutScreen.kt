package com.krm.apexos.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krm.apexos.data.AppState
import com.krm.apexos.data.CatalogExercise
import com.krm.apexos.data.CoreAlgorithms
import com.krm.apexos.data.ExerciseDef
import com.krm.apexos.data.ExerciseDraft
import com.krm.apexos.data.SeedData
import com.krm.apexos.data.WorkoutDayPlan
import com.krm.apexos.ui.components.ExerciseCanvas
import com.krm.apexos.ui.components.ExerciseThumbnail
import com.krm.apexos.ui.components.MuscleMapCanvas
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun WorkoutScreen(
    selectedDayKey: String,
    onSelectDayKey: (String) -> Unit,
    state: AppState,
    allExercises: List<ExerciseDef>,
    catalog: List<CatalogExercise>,
    onUpdateSet: (String, String, Int, Double?, Int?, Boolean?) -> Unit,
    onAddSet: (String, String) -> Unit,
    onUpdateNote: (String, String, String) -> Unit,
    onAddExerciseToDays: (ExerciseDef, List<String>) -> Unit,
    onUpdateProgramExercise: (ExerciseDef) -> Unit,
    onRemoveProgramExercise: (String) -> Unit,
    onMoveProgramExercise: (String, String, Int) -> Unit,
    onUpsertUserCatalogExercise: (CatalogExercise) -> Unit,
    onDeleteUserCatalogExercise: (String) -> Unit,
    onUpsertWorkoutDay: (WorkoutDayPlan) -> Unit,
    onDeleteWorkoutDay: (String) -> Unit,
    onMoveWorkoutDay: (String, Int) -> Unit,
    onResetProgram: () -> Unit,
    onFinishWorkout: (String, Int) -> Unit
) {
    val context = LocalContext.current
    val days = state.workoutDays.ifEmpty { SeedData.DEFAULT_WORKOUT_DAYS }.sortedBy { it.order }
    val activeDay = days.firstOrNull { it.key == selectedDayKey } ?: days.first()
    val activeDayIdx = days.indexOfFirst { it.key == activeDay.key }.coerceAtLeast(0)

    var expandedExId by remember { mutableStateOf<String?>(null) }
    var restSeconds by remember { mutableIntStateOf(0) }
    var restRunning by remember { mutableStateOf(false) }
    val sessionStartMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showHeatmap by remember { mutableStateOf(false) }
    var showCatalog by remember { mutableStateOf(false) }
    var showDayManager by remember { mutableStateOf(false) }
    var showCustomCreator by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<ExerciseDef?>(null) }
    var savedMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(restRunning) {
        while (restRunning && restSeconds > 0) {
            delay(1000L)
            restSeconds -= 1
            if (restSeconds == 0) {
                restRunning = false
                if (state.vibrateOnTimers) {
                    runCatching {
                        @Suppress("DEPRECATION")
                        val v = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                        v?.vibrate(android.os.VibrationEffect.createOneShot(250, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                    }
                }
            }
        }
    }

    val dayExercises = allExercises.filter { it.dayKey == activeDay.key }.sortedBy { it.order }
    val dayDraft = state.activeDraftsByDay[activeDay.key] ?: emptyMap()
    var doneSets = 0
    var totalSets = 0
    var totalVol = 0.0
    dayExercises.forEach { ex ->
        val dr = dayDraft[ex.id]
        dr?.sets?.forEach { st ->
            totalSets++
            if (st.completed) {
                doneSets++
                totalVol += st.weightKg * st.reps
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Spor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(
                    onClick = { showCatalog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Kütüphane")
                }
                OutlinedButton(
                    onClick = { showDayManager = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Günler")
                }
                OutlinedButton(
                    onClick = { showHeatmap = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) { Text("Kas Hacmi") }
            }
        }

        if (restRunning || restSeconds > 0) {
            Surface(color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Dinlenme: ${restSeconds / 60}:${(restSeconds % 60).toString().padStart(2, '0')}",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { restSeconds = max(0, restSeconds - 15) }) {
                            Text("-15s", color = MaterialTheme.colorScheme.onPrimary)
                        }
                        TextButton(onClick = { restSeconds += 15 }) {
                            Text("+15s", color = MaterialTheme.colorScheme.onPrimary)
                        }
                        TextButton(onClick = { restRunning = false; restSeconds = 0 }) {
                            Text("Atla", color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
        }

        if (days.size <= 4) {
            @Suppress("DEPRECATION")
            TabRow(selectedTabIndex = activeDayIdx) {
                days.forEach { d ->
                    Tab(
                        selected = activeDay.key == d.key,
                        onClick = { onSelectDayKey(d.key) },
                        text = { Text(d.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        } else {
            @Suppress("DEPRECATION")
            ScrollableTabRow(selectedTabIndex = activeDayIdx, edgePadding = 12.dp) {
                days.forEach { d ->
                    Tab(
                        selected = activeDay.key == d.key,
                        onClick = { onSelectDayKey(d.key) },
                        text = { Text(d.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(activeDay.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (activeDay.subtitle.isNotBlank()) {
                            Text(activeDay.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "Tamamlanan Set: $doneSets/$totalSets • Hacim: ${totalVol.roundToInt()} kg",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (dayExercises.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Bu günde henüz hareket yok.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("1.049+ hareketlik kütüphaneden ekleyebilir veya özel GIF ile kendi hareketini oluşturabilirsin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = { showCatalog = true }) { Text("Kütüphaneden Hareket Ekle") }
                        }
                    }
                }
            }

            items(dayExercises, key = { it.id }) { ex ->
                val draft = dayDraft[ex.id] ?: ExerciseDraft(emptyList(), "")
                val isOpen = expandedExId == ex.id
                val prevDraft = state.workoutHistory.firstOrNull { it.exercises.containsKey(ex.id) }?.exercises?.get(ex.id)
                val prog = CoreAlgorithms.evaluateDoubleProgression(draft.sets, ex.minReps, ex.maxReps, ex.incrementKg)
                val best1Rm = draft.sets.maxOfOrNull { CoreAlgorithms.estimateOneRepMax(it.weightKg, it.reps) } ?: 0.0

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedExId = if (isOpen) null else ex.id },
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExerciseThumbnail(
                                assetKey = ex.assetKey,
                                customGifPath = ex.customGifPath,
                                modifier = Modifier.size(50.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${ex.order}. ${ex.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${ex.targetSets}×${ex.minReps}–${ex.maxReps} • ${ex.primaryMuscles.joinToString { it.trLabel }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (prog.shouldIncrease) {
                                    Text(
                                        "↑ +${ex.incrementKg} kg Artış Hazır!",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF10B981),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (isOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = "Detay"
                            )
                        }

                        AnimatedVisibility(visible = isOpen) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ExerciseCanvas(
                                    animType = ex.animationType,
                                    tempoCue = ex.tempoCue,
                                    assetKey = ex.assetKey,
                                    customGifPath = ex.customGifPath,
                                    exerciseName = ex.name
                                )
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MuscleMapCanvas(primary = ex.primaryMuscles, secondary = ex.secondaryMuscles)
                                        if (ex.formCue.isNotBlank()) {
                                            Text("Form: ${ex.formCue}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(prog.reason, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                    Text("1RM: $best1Rm kg", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }

                                // Set Satırları
                                draft.sets.forEach { s ->
                                    val prevSet = prevDraft?.sets?.firstOrNull { it.setIndex == s.setIndex }
                                    var kgText by remember(s.setIndex, ex.id) { mutableStateOf(s.weightKg.toString()) }
                                    var repText by remember(s.setIndex, ex.id) { mutableStateOf(s.reps.toString()) }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("#${s.setIndex}", modifier = Modifier.weight(0.6f), fontWeight = FontWeight.Bold)
                                        Text(
                                            text = if (prevSet != null) "${prevSet.weightKg}×${prevSet.reps}" else "—",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1.2f)
                                        )
                                        OutlinedTextField(
                                            value = kgText,
                                            onValueChange = {
                                                kgText = it
                                                it.toDoubleOrNull()?.let { v -> onUpdateSet(activeDay.key, ex.id, s.setIndex, v, null, null) }
                                            },
                                            label = { Text("Kg") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1.5f)
                                        )
                                        OutlinedTextField(
                                            value = repText,
                                            onValueChange = {
                                                repText = it
                                                it.toIntOrNull()?.let { v -> onUpdateSet(activeDay.key, ex.id, s.setIndex, null, v, null) }
                                            },
                                            label = { Text("Tek") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1.3f)
                                        )
                                        IconButton(onClick = {
                                            val nextDone = !s.completed
                                            onUpdateSet(activeDay.key, ex.id, s.setIndex, null, null, nextDone)
                                            if (nextDone && state.autoStartRestTimer) {
                                                restSeconds = ex.defaultRestSec
                                                restRunning = true
                                            }
                                        }) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "Seti Onayla",
                                                tint = if (s.completed) Color(0xFF10B981) else MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                }

                                TextButton(onClick = { onAddSet(activeDay.key, ex.id) }) { Text("+ Ek Set Ekle") }

                                OutlinedTextField(
                                    value = draft.note,
                                    onValueChange = { onUpdateNote(activeDay.key, ex.id, it) },
                                    label = { Text("Hareket Notu (Sehpa açısı, his, ağırlık)") },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                // Program Düzenleme Araçları
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row {
                                        IconButton(onClick = { onMoveProgramExercise(activeDay.key, ex.id, -1) }) {
                                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Yukarı Taşı")
                                        }
                                        IconButton(onClick = { onMoveProgramExercise(activeDay.key, ex.id, +1) }) {
                                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Aşağı Taşı")
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(onClick = { editingExercise = ex }) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("Düzenle")
                                        }
                                        TextButton(onClick = { onRemoveProgramExercise(ex.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("Kaldır", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(onClick = { showCatalog = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Kütüphaneden Ekle")
                        }
                        OutlinedButton(onClick = { showCustomCreator = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Özel GIF Ekle")
                        }
                    }
                    Button(
                        onClick = {
                            val mins = max(15, ((System.currentTimeMillis() - sessionStartMs) / 60000L).toInt())
                            onFinishWorkout(activeDay.key, mins)
                            savedMsg = "${activeDay.shortLabel} seansı kaydedildi (${totalVol.roundToInt()} kg hacim)!"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Antrenmanı Bitir & Kaydet")
                    }
                }
            }

            if (savedMsg != null) {
                item {
                    Text(savedMsg!!, color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                }
            }

            if (state.workoutHistory.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Son Antrenmanlar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            state.workoutHistory.take(5).forEach { h ->
                                Text(
                                    "• ${h.dateYmd} — Gün ${h.dayLabel}: ${h.totalVolumeKg} kg (${h.durationMin} dk)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHeatmap) {
        val weekly = CoreAlgorithms.computeWeeklyMuscleSets(state.workoutHistory, allExercises, LocalDate.now(), catalog)
        AlertDialog(
            onDismissRequest = { showHeatmap = false },
            title = { Text("Son 7 Gün Kas Hacmi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MuscleMapCanvas(weeklySets = weekly)
                    Text(
                        weekly.entries.filter { it.value > 0 }.joinToString(" • ") { "${it.key.trLabel}: ${it.value}" }.ifBlank {
                            "Henüz kayıtlı set yok. İlk antrenmanını bitirince burada görünecek!"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = { Button(onClick = { showHeatmap = false }) { Text("Kapat") } }
        )
    }

    if (showCatalog) {
        ExerciseCatalogDialog(
            catalog = catalog,
            workoutDays = days,
            activeDayKey = activeDay.key,
            onAddExerciseToDays = onAddExerciseToDays,
            onOpenCustomCreator = {
                showCatalog = false
                showCustomCreator = true
            },
            onDeleteUserCatalogItem = onDeleteUserCatalogExercise,
            onDismiss = { showCatalog = false }
        )
    }

    if (showDayManager) {
        WorkoutDayManagerDialog(
            workoutDays = days,
            programExercises = allExercises,
            onUpsertDay = onUpsertWorkoutDay,
            onDeleteDay = { dk ->
                onDeleteWorkoutDay(dk)
                if (activeDay.key == dk) {
                    days.firstOrNull { it.key != dk }?.let { onSelectDayKey(it.key) }
                }
            },
            onMoveDay = onMoveWorkoutDay,
            onResetToDefault = onResetProgram,
            onDismiss = { showDayManager = false }
        )
    }

    if (showCustomCreator) {
        CustomExerciseEditorDialog(
            existingExercise = null,
            workoutDays = days,
            defaultDayKey = activeDay.key,
            onSave = { templateEx, catEntry, targetDays ->
                if (catEntry != null) onUpsertUserCatalogExercise(catEntry)
                onAddExerciseToDays(templateEx, targetDays)
                showCustomCreator = false
            },
            onDismiss = { showCustomCreator = false }
        )
    }

    val exToEdit = editingExercise
    if (exToEdit != null) {
        CustomExerciseEditorDialog(
            existingExercise = exToEdit,
            workoutDays = days,
            defaultDayKey = exToEdit.dayKey,
            onSave = { updatedEx, _, _ ->
                onUpdateProgramExercise(updatedEx)
                editingExercise = null
            },
            onDismiss = { editingExercise = null }
        )
    }
}
