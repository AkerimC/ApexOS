package com.krm.apexos.ui.screens

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.krm.apexos.data.AnimType
import com.krm.apexos.data.CatalogExercise
import com.krm.apexos.data.ExerciseDef
import com.krm.apexos.data.MuscleGroup
import com.krm.apexos.data.WorkoutDayId
import com.krm.apexos.data.WorkoutDayPlan
import com.krm.apexos.ui.components.ExerciseCanvas
import com.krm.apexos.ui.components.ExerciseThumbnail
import com.krm.apexos.ui.components.MuscleMapCanvas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private val EQUIPMENT_FILTERS = listOf(
    "ALL" to "Tüm Ekipman",
    "BARBELL" to "Halter",
    "DUMBBELL" to "Dambıl",
    "CABLE" to "Kablo",
    "MACHINE" to "Makine",
    "SMITH" to "Smith",
    "BODYWEIGHT" to "Vücut Ağırlığı",
    "OTHER" to "Kettlebell / Bant"
)

private fun normalizeSearch(s: String): String = s.lowercase()
    .replace('ğ', 'g').replace('ü', 'u').replace('ş', 's')
    .replace('ı', 'i').replace('ö', 'o').replace('ç', 'c')

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseCatalogDialog(
    catalog: List<CatalogExercise>,
    workoutDays: List<WorkoutDayPlan>,
    activeDayKey: String,
    onAddExerciseToDays: (ExerciseDef, List<String>) -> Unit,
    onOpenCustomCreator: () -> Unit,
    onDeleteUserCatalogItem: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedMuscleFilter by remember { mutableStateOf<MuscleGroup?>(null) }
    var onlyCustom by remember { mutableStateOf(false) }
    var selectedEquipFilter by remember { mutableStateOf("ALL") }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var pickingTargetItem by remember { mutableStateOf<CatalogExercise?>(null) }

    val filtered = remember(catalog, query, selectedMuscleFilter, onlyCustom, selectedEquipFilter) {
        val qNorm = normalizeSearch(query.trim())
        catalog.filter { item ->
            if (onlyCustom && !item.isUserCustom) return@filter false
            if (selectedEquipFilter != "ALL" && item.equipmentCategory != selectedEquipFilter) return@filter false
            if (selectedMuscleFilter != null &&
                selectedMuscleFilter !in item.primaryMuscles &&
                selectedMuscleFilter !in item.secondaryMuscles
            ) return@filter false

            if (qNorm.isNotBlank()) {
                val hay = normalizeSearch("${item.name} ${item.trName} ${item.equipmentTr}")
                val words = qNorm.split(Regex("\\s+")).filter { it.isNotBlank() }
                words.all { it in hay }
            } else true
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tüm Hareket Kütüphanesi", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "${filtered.size} / ${catalog.size} hareket (Çevrimdışı Animasyon + Kas Modeli)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat")
                    }
                }

                // Search + Custom Button
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Temizle")
                                    }
                                }
                            },
                            label = { Text("Ara (ör. bench, leg, kürek, sırt, curl...)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FilledTonalButton(
                        onClick = onOpenCustomCreator,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Özel GIF & Anatomiden Kas Seçerek Hareket Ekle")
                    }

                    // Muscle filter chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedMuscleFilter == null && !onlyCustom,
                            onClick = { selectedMuscleFilter = null; onlyCustom = false },
                            label = { Text("Tümü") }
                        )
                        FilterChip(
                            selected = onlyCustom,
                            onClick = { onlyCustom = !onlyCustom; selectedMuscleFilter = null },
                            label = { Text("Özel Hareketlerim") }
                        )
                        MuscleGroup.entries.forEach { mg ->
                            FilterChip(
                                selected = selectedMuscleFilter == mg,
                                onClick = {
                                    onlyCustom = false
                                    selectedMuscleFilter = if (selectedMuscleFilter == mg) null else mg
                                },
                                label = { Text(mg.trLabel) }
                            )
                        }
                    }

                    // Equipment filter chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EQUIPMENT_FILTERS.forEach { (code, label) ->
                            FilterChip(
                                selected = selectedEquipFilter == code,
                                onClick = { selectedEquipFilter = code },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val isOpen = expandedId == item.id
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedId = if (isOpen) null else item.id },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ExerciseThumbnail(
                                        assetKey = item.assetKey,
                                        customGifPath = item.customGifPath,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.trName.isNotBlank() && !item.trName.equals(item.name, ignoreCase = true)) {
                                            Text(
                                                text = item.trName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "${item.equipmentTr} • ${item.primaryMuscles.joinToString { it.trLabel }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { pickingTargetItem = item },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text("Ekle", style = MaterialTheme.typography.labelMedium)
                                    }
                                }

                                AnimatedVisibility(visible = isOpen) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ExerciseCanvas(
                                            animType = AnimType.BENCH_PRESS,
                                            tempoCue = "İndir 2sn • Sık 1sn • İt 1sn",
                                            assetKey = item.assetKey,
                                            customGifPath = item.customGifPath,
                                            exerciseName = item.name
                                        )
                                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                MuscleMapCanvas(
                                                    primary = item.primaryMuscles,
                                                    secondary = item.secondaryMuscles
                                                )
                                                if (item.formCue.isNotBlank()) {
                                                    Text(
                                                        text = "Form: ${item.formCue}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            if (item.isUserCustom) {
                                                TextButton(onClick = { onDeleteUserCatalogItem(item.id) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.size(4.dp))
                                                    Text("Kütüphaneden Sil", color = MaterialTheme.colorScheme.error)
                                                }
                                            } else {
                                                Spacer(Modifier.width(1.dp))
                                            }
                                            Button(onClick = { pickingTargetItem = item }) {
                                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.size(4.dp))
                                                Text("Programa Ekle")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val selectedItem = pickingTargetItem
    if (selectedItem != null) {
        AddFromCatalogDialog(
            catalogItem = selectedItem,
            workoutDays = workoutDays,
            defaultDayKey = activeDayKey,
            onConfirm = { targetDays, sets, minR, maxR, kg, inc, restSec ->
                val dayEnum = runCatching { WorkoutDayId.valueOf(targetDays.first()) }.getOrDefault(WorkoutDayId.A1)
                val template = ExerciseDef(
                    id = "tpl-${selectedItem.id}",
                    dayId = dayEnum,
                    dayKey = targetDays.first(),
                    order = 1,
                    name = selectedItem.name,
                    targetSets = sets,
                    minReps = minR,
                    maxReps = maxR,
                    defaultWeightKg = kg,
                    incrementKg = inc,
                    defaultRestSec = restSec,
                    primaryMuscles = selectedItem.primaryMuscles,
                    secondaryMuscles = selectedItem.secondaryMuscles,
                    animationType = AnimType.BENCH_PRESS,
                    tempoCue = "İndir 2sn • Tepe 0.5sn • Kaldır 1sn",
                    formCue = selectedItem.formCue.ifBlank { "${selectedItem.equipmentTr} hareketi." },
                    assetKey = selectedItem.assetKey,
                    customGifPath = selectedItem.customGifPath
                )
                onAddExerciseToDays(template, targetDays)
                pickingTargetItem = null
            },
            onDismiss = { pickingTargetItem = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddFromCatalogDialog(
    catalogItem: CatalogExercise,
    workoutDays: List<WorkoutDayPlan>,
    defaultDayKey: String,
    onConfirm: (dayKeys: List<String>, sets: Int, minReps: Int, maxReps: Int, weightKg: Double, incKg: Double, restSec: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedDays by remember { mutableStateOf(setOf(defaultDayKey)) }
    var setsText by remember { mutableStateOf("3") }
    var minRepsText by remember { mutableStateOf("8") }
    var maxRepsText by remember { mutableStateOf("12") }
    var kgText by remember { mutableStateOf(if (catalogItem.equipmentCategory == "BODYWEIGHT") "0" else "20") }
    var incText by remember { mutableStateOf("2.5") }
    var restText by remember { mutableStateOf("90") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Güne Ekle: ${catalogItem.name}", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Hangi günlere eklensin?", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    workoutDays.forEach { d ->
                        val picked = d.key in selectedDays
                        FilterChip(
                            selected = picked,
                            onClick = {
                                selectedDays = if (picked && selectedDays.size > 1) selectedDays - d.key else selectedDays + d.key
                            },
                            label = { Text(d.shortLabel) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = setsText, onValueChange = { setsText = it }, label = { Text("Set") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = minRepsText, onValueChange = { minRepsText = it }, label = { Text("Min Tek") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = maxRepsText, onValueChange = { maxRepsText = it }, label = { Text("Maks Tek") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = kgText, onValueChange = { kgText = it }, label = { Text("Başl. Kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = incText, onValueChange = { incText = it }, label = { Text("Artış Kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = restText, onValueChange = { restText = it }, label = { Text("Dinl. (sn)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedDays.isNotEmpty(),
                onClick = {
                    val minR = (minRepsText.toIntOrNull() ?: 8).coerceIn(1, 50)
                    val maxR = (maxRepsText.toIntOrNull() ?: 12).coerceIn(minR, 60)
                    onConfirm(
                        selectedDays.toList(),
                        (setsText.toIntOrNull() ?: 3).coerceIn(1, 10),
                        minR,
                        maxR,
                        (kgText.toDoubleOrNull() ?: 10.0).coerceAtLeast(0.0),
                        (incText.toDoubleOrNull() ?: 2.5).coerceAtLeast(0.5),
                        (restText.toIntOrNull() ?: 90).coerceIn(15, 300)
                    )
                }
            ) { Text("Seçili Günlere Ekle") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomExerciseEditorDialog(
    existingExercise: ExerciseDef? = null,
    workoutDays: List<WorkoutDayPlan>,
    defaultDayKey: String,
    onSave: (ExerciseDef, CatalogExercise?, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(existingExercise?.name ?: "") }
    var equipTr by remember { mutableStateOf("Özel / Dambıl / Makine") }
    var selectedDays by remember { mutableStateOf(setOf(existingExercise?.dayKey ?: defaultDayKey)) }
    var setsText by remember { mutableStateOf((existingExercise?.targetSets ?: 3).toString()) }
    var minRepsText by remember { mutableStateOf((existingExercise?.minReps ?: 8).toString()) }
    var maxRepsText by remember { mutableStateOf((existingExercise?.maxReps ?: 12).toString()) }
    var kgText by remember { mutableStateOf((existingExercise?.defaultWeightKg ?: 10.0).toString()) }
    var incText by remember { mutableStateOf((existingExercise?.incrementKg ?: 2.5).toString()) }
    var restText by remember { mutableStateOf((existingExercise?.defaultRestSec ?: 90).toString()) }
    var tempo by remember { mutableStateOf(existingExercise?.tempoCue ?: "İndir 2sn • Sık 1sn • Kaldır 1sn") }
    var formCue by remember { mutableStateOf(existingExercise?.formCue ?: "") }

    var primaryMuscles by remember {
        mutableStateOf(existingExercise?.primaryMuscles?.ifEmpty { listOf(MuscleGroup.CHEST) } ?: listOf(MuscleGroup.CHEST))
    }
    var secondaryMuscles by remember {
        mutableStateOf(existingExercise?.secondaryMuscles ?: emptyList())
    }
    var brushPrimary by remember { mutableStateOf(true) }

    var customGifPath by remember { mutableStateOf(existingExercise?.customGifPath) }
    val assetKey = existingExercise?.assetKey
    var gifUrlText by remember { mutableStateOf("") }
    var mediaLoading by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            mediaLoading = true
            mediaError = null
            scope.launch {
                val saved = copyUriToCustomMedia(context, uri)
                mediaLoading = false
                if (saved != null) {
                    customGifPath = saved
                } else {
                    mediaError = "Dosya kopyalanamadı. Lütfen geçerli bir GIF/görsel seçin."
                }
            }
        }
    }

    fun applyMuscleTap(m: MuscleGroup) {
        if (brushPrimary) {
            primaryMuscles = if (m in primaryMuscles) {
                if (primaryMuscles.size > 1) primaryMuscles - m else primaryMuscles
            } else {
                secondaryMuscles = secondaryMuscles - m
                primaryMuscles + m
            }
        } else {
            if (m in primaryMuscles) primaryMuscles = if (primaryMuscles.size > 1) primaryMuscles - m else return
            secondaryMuscles = if (m in secondaryMuscles) secondaryMuscles - m else secondaryMuscles + m
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existingExercise == null) "Özel GIF & Kas Seçimli Hareket" else "Hareketi Düzenle",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Kapat") }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Hareket Adı *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (existingExercise == null) {
                        OutlinedTextField(
                            value = equipTr,
                            onValueChange = { equipTr = it },
                            label = { Text("Ekipman (ör. Dambıl, Kablo, Makine)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text("Hedef Antrenman Günü", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        workoutDays.forEach { d ->
                            val picked = d.key in selectedDays
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedDays = if (existingExercise != null) {
                                        setOf(d.key)
                                    } else {
                                        if (picked && selectedDays.size > 1) selectedDays - d.key else selectedDays + d.key
                                    }
                                },
                                label = { Text(d.shortLabel) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = setsText, onValueChange = { setsText = it }, label = { Text("Set") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = minRepsText, onValueChange = { minRepsText = it }, label = { Text("Min Tek") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = maxRepsText, onValueChange = { maxRepsText = it }, label = { Text("Maks Tek") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = kgText, onValueChange = { kgText = it }, label = { Text("Başl. Kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = incText, onValueChange = { incText = it }, label = { Text("Artış Kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = restText, onValueChange = { restText = it }, label = { Text("Dinl. (sn)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }

                    // Custom GIF section
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Hareket GIF / Görsel Animasyonu", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { picker.launch("image/*") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Telefondan GIF / Görsel Seç")
                                }
                                if (customGifPath != null) {
                                    OutlinedButton(onClick = { customGifPath = null }) {
                                        Text("Temizle")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = gifUrlText,
                                    onValueChange = { gifUrlText = it },
                                    label = { Text("veya GIF / WebP URL yapıştır") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    enabled = !mediaLoading && gifUrlText.isNotBlank(),
                                    onClick = {
                                        mediaLoading = true
                                        mediaError = null
                                        scope.launch {
                                            val downloaded = downloadUrlToCustomMedia(context, gifUrlText.trim())
                                            mediaLoading = false
                                            if (downloaded != null) {
                                                customGifPath = downloaded
                                            } else {
                                                mediaError = "URL indirilemedi (geçerli bir GIF/görsel linki girin)."
                                            }
                                        }
                                    }
                                ) {
                                    Text("İndir")
                                }
                            }
                            if (mediaLoading) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                    Text("GIF hazırlanıyor...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (mediaError != null) {
                                Text(mediaError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            if (customGifPath != null || assetKey != null) {
                                ExerciseCanvas(
                                    animType = existingExercise?.animationType ?: AnimType.BENCH_PRESS,
                                    tempoCue = tempo,
                                    assetKey = assetKey,
                                    customGifPath = customGifPath,
                                    exerciseName = name.ifBlank { "Özel Hareket Önizleme" }
                                )
                            }
                        }
                    }

                    // Interactive Body Muscle Painter
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Çalışan Kasları Seç (Vücuda Dokun veya Alttan Seç)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = brushPrimary,
                                    onClick = { brushPrimary = true },
                                    label = { Text("Kırmızı: Birincil (${primaryMuscles.size})") }
                                )
                                FilterChip(
                                    selected = !brushPrimary,
                                    onClick = { brushPrimary = false },
                                    label = { Text("Sarı: İkincil (${secondaryMuscles.size})") }
                                )
                            }
                            MuscleMapCanvas(
                                primary = primaryMuscles,
                                secondary = secondaryMuscles,
                                onMuscleTapped = ::applyMuscleTap
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                MuscleGroup.entries.forEach { mg ->
                                    val isP = mg in primaryMuscles
                                    val isS = mg in secondaryMuscles
                                    FilterChip(
                                        selected = isP || isS,
                                        onClick = { applyMuscleTap(mg) },
                                        label = {
                                            val tag = when {
                                                isP -> " [1°]"
                                                isS -> " [2°]"
                                                else -> ""
                                            }
                                            Text("${mg.trLabel}$tag")
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = tempo,
                        onValueChange = { tempo = it },
                        label = { Text("Tempo İpucu") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = formCue,
                        onValueChange = { formCue = it },
                        label = { Text("Form / Uygulama Notu") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                }

                // Bottom Save Bar
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text("İptal")
                        }
                        Button(
                            enabled = name.isNotBlank() && selectedDays.isNotEmpty(),
                            modifier = Modifier.weight(1.6f),
                            onClick = {
                                val minR = (minRepsText.toIntOrNull() ?: 8).coerceIn(1, 50)
                                val maxR = (maxRepsText.toIntOrNull() ?: 12).coerceIn(minR, 60)
                                val targetDay = selectedDays.first()
                                val dayEnum = runCatching { WorkoutDayId.valueOf(targetDay) }.getOrDefault(WorkoutDayId.A1)
                                val exId = existingExercise?.id ?: "cust-${System.currentTimeMillis()}"
                                val exDef = ExerciseDef(
                                    id = exId,
                                    dayId = dayEnum,
                                    dayKey = targetDay,
                                    order = existingExercise?.order ?: 99,
                                    name = name.trim(),
                                    targetSets = (setsText.toIntOrNull() ?: 3).coerceIn(1, 10),
                                    minReps = minR,
                                    maxReps = maxR,
                                    defaultWeightKg = (kgText.toDoubleOrNull() ?: 10.0).coerceAtLeast(0.0),
                                    incrementKg = (incText.toDoubleOrNull() ?: 2.5).coerceAtLeast(0.5),
                                    defaultRestSec = (restText.toIntOrNull() ?: 90).coerceIn(15, 300),
                                    primaryMuscles = primaryMuscles,
                                    secondaryMuscles = secondaryMuscles,
                                    animationType = existingExercise?.animationType ?: AnimType.BENCH_PRESS,
                                    tempoCue = tempo.trim(),
                                    formCue = formCue.trim(),
                                    assetKey = existingExercise?.assetKey,
                                    customGifPath = customGifPath
                                )
                                val catalogEntry = if (existingExercise == null) {
                                    CatalogExercise(
                                        id = "ucat-${System.currentTimeMillis()}",
                                        name = name.trim(),
                                        trName = name.trim(),
                                        equipmentCategory = "OTHER",
                                        equipmentTr = equipTr.trim().ifBlank { "Özel" },
                                        primaryMuscles = primaryMuscles,
                                        secondaryMuscles = secondaryMuscles,
                                        assetKey = assetKey,
                                        customGifPath = customGifPath,
                                        formCue = formCue.trim(),
                                        isUserCustom = true
                                    )
                                } else null
                                onSave(exDef, catalogEntry, selectedDays.toList())
                            }
                        ) {
                            Text(if (existingExercise == null) "Oluştur & Ekle" else "Değişiklikleri Kaydet")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkoutDayManagerDialog(
    workoutDays: List<WorkoutDayPlan>,
    programExercises: List<ExerciseDef>,
    onUpsertDay: (WorkoutDayPlan) -> Unit,
    onDeleteDay: (String) -> Unit,
    onMoveDay: (String, Int) -> Unit,
    onResetToDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    var editingDay by remember { mutableStateOf<WorkoutDayPlan?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    val orderedDays = workoutDays.sortedBy { it.order }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Antrenman Günlerini Ayarla", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Kapat") }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(orderedDays, key = { it.key }) { d ->
                        val exCount = programExercises.count { it.dayKey == d.key }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${d.shortLabel} — ${d.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (d.subtitle.isNotBlank()) {
                                        Text(d.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("$exCount hareket", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Row {
                                    IconButton(onClick = { onMoveDay(d.key, -1) }) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Yukarı")
                                    }
                                    IconButton(onClick = { onMoveDay(d.key, +1) }) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Aşağı")
                                    }
                                    IconButton(onClick = { editingDay = d }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Düzenle")
                                    }
                                    if (orderedDays.size > 1) {
                                        IconButton(onClick = { onDeleteDay(d.key) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        FilledTonalButton(
                            onClick = {
                                val nextNum = orderedDays.size + 1
                                editingDay = WorkoutDayPlan(
                                    key = "DAY-${System.currentTimeMillis()}",
                                    shortLabel = "Gün $nextNum",
                                    title = "Yeni Antrenman Günü",
                                    subtitle = "Bölge / Odak açıklaması",
                                    order = orderedDays.size
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Yeni Gün Ekle (Push / Pull / Bacak / Özel)")
                        }
                    }

                    item {
                        if (!confirmReset) {
                            TextButton(onClick = { confirmReset = true }) {
                                Text("Spor Programını Sıfırla", color = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Tüm gün ve hareket listesi temizlenip başlangıç gününe dönsün mü?", style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onResetToDefault(); confirmReset = false }) { Text("Evet, Sıfırla") }
                                        OutlinedButton(onClick = { confirmReset = false }) { Text("Vazgeç") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val dayToEdit = editingDay
    if (dayToEdit != null) {
        var shortLabel by remember(dayToEdit.key) { mutableStateOf(dayToEdit.shortLabel) }
        var title by remember(dayToEdit.key) { mutableStateOf(dayToEdit.title) }
        var subtitle by remember(dayToEdit.key) { mutableStateOf(dayToEdit.subtitle) }

        AlertDialog(
            onDismissRequest = { editingDay = null },
            title = { Text("Antrenman Günü Düzenle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = shortLabel, onValueChange = { shortLabel = it }, label = { Text("Sekme Adı (ör. A1, İtiş, Bacak)") }, singleLine = true)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Gün Başlığı") }, singleLine = true)
                    OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Odak Bölgeleri (ör. Göğüs + Omuz + Triceps)") })
                }
            },
            confirmButton = {
                Button(
                    enabled = shortLabel.isNotBlank() && title.isNotBlank(),
                    onClick = {
                        onUpsertDay(
                            dayToEdit.copy(
                                shortLabel = shortLabel.trim(),
                                title = title.trim(),
                                subtitle = subtitle.trim()
                            )
                        )
                        editingDay = null
                    }
                ) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { editingDay = null }) { Text("İptal") } }
        )
    }
}

private suspend fun copyUriToCustomMedia(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.filesDir, "custom_media").apply { mkdirs() }
        val mime = context.contentResolver.getType(uri)
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase()?.ifBlank { "gif" } ?: "gif"
        val out = File(dir, "cust_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        } ?: return@runCatching null
        if (out.length() > 100L) out.absolutePath else {
            out.delete()
            null
        }
    }.getOrNull()
}

private suspend fun downloadUrlToCustomMedia(context: Context, rawUrl: String): String? = withContext(Dispatchers.IO) {
    runCatching {
        if (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://")) return@runCatching null
        val conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ApexOS-Android/1.0")
        }
        val code = conn.responseCode
        if (code !in 200..299) return@runCatching null
        val contentType = (conn.contentType ?: "").lowercase()
        val ext = when {
            "gif" in contentType || rawUrl.lowercase().contains(".gif") -> "gif"
            "webp" in contentType || rawUrl.lowercase().contains(".webp") -> "webp"
            "png" in contentType || rawUrl.lowercase().contains(".png") -> "png"
            else -> "jpg"
        }
        val dir = File(context.filesDir, "custom_media").apply { mkdirs() }
        val out = File(dir, "url_${System.currentTimeMillis()}.$ext")
        val maxBytes = 15L * 1024L * 1024L
        var total = 0L
        conn.inputStream.use { ins ->
            out.outputStream().use { outs ->
                val buf = ByteArray(16_384)
                while (true) {
                    val read = ins.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        out.delete()
                        return@runCatching null
                    }
                    outs.write(buf, 0, read)
                }
            }
        }
        if (total > 100L) out.absolutePath else {
            out.delete()
            null
        }
    }.getOrNull()
}
