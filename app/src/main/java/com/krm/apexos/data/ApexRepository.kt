package com.krm.apexos.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

class ApexRepository private constructor(private val appContext: Context) {

    private val stateFile = File(appContext.filesDir, "apexos_state_v1.json")
    private val _state = MutableStateFlow(loadOrInitState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    val ydsPassages: List<YdsPassage> by lazy { loadPassagesFromAssets() }
    val builtInCatalog: List<CatalogExercise> by lazy { loadCatalogFromAssets() }

    fun fullCatalog(s: AppState = _state.value): List<CatalogExercise> =
        s.userCatalogExercises + builtInCatalog

    private fun draftForExercise(ex: ExerciseDef): ExerciseDraft = ExerciseDraft(
        sets = (1..ex.targetSets).map { idx -> SetEntry(idx, ex.defaultWeightKg, ex.minReps, false) },
        note = ""
    )

    private fun buildInitialDraftsByDay(exercises: List<ExerciseDef>): Map<String, Map<String, ExerciseDraft>> {
        val grouped = exercises.groupBy { it.dayKey }
        return grouped.mapValues { (_, list) ->
            list.associate { ex -> ex.id to draftForExercise(ex) }
        }
    }

    private fun createDefaultState(): AppState = AppState(
        scheduleTemplates = SeedData.SCHEDULE_TEMPLATES,
        workoutDays = SeedData.DEFAULT_WORKOUT_DAYS,
        programExercises = SeedData.EXERCISES,
        activeDraftsByDay = buildInitialDraftsByDay(SeedData.EXERCISES),
        ydsCards = SeedData.YDS_CARDS,
        roadmapWeeks = SeedData.ROADMAP_WEEKS
    )

    private fun loadPassagesFromAssets(): List<YdsPassage> {
        return runCatching {
            val jsonStr = appContext.assets.open("yds_passages.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(jsonStr)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val kwArr = obj.optJSONArray("keywords") ?: JSONArray()
                val hsArr = obj.optJSONArray("hard_sentences") ?: JSONArray()
                YdsPassage(
                    num = obj.getInt("num"),
                    weekHint = obj.getInt("week_hint"),
                    category = obj.getString("category"),
                    topic = obj.getString("topic"),
                    wordCount = obj.getInt("word_count"),
                    url = obj.getString("url"),
                    keywords = (0 until kwArr.length()).map { kwArr.getString(it) },
                    text = obj.getString("text"),
                    hardSentences = (0 until hsArr.length()).map { hsArr.getString(it) }
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun loadCatalogFromAssets(): List<CatalogExercise> {
        return runCatching {
            val raw = appContext.assets.open("exercises/catalog.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(raw)
            ArrayList<CatalogExercise>(arr.length()).apply {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val pm = o.optJSONArray("primaryMuscles") ?: JSONArray()
                    val sm = o.optJSONArray("secondaryMuscles") ?: JSONArray()
                    add(
                        CatalogExercise(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            trName = o.optString("trName", ""),
                            equipmentCategory = o.optString("equipmentCategory", "OTHER"),
                            equipmentTr = o.optString("equipmentTr", ""),
                            primaryMuscles = (0 until pm.length()).mapNotNull { runCatching { MuscleGroup.valueOf(pm.getString(it)) }.getOrNull() },
                            secondaryMuscles = (0 until sm.length()).mapNotNull { runCatching { MuscleGroup.valueOf(sm.getString(it)) }.getOrNull() },
                            assetKey = o.optString("assetKey", "").ifBlank { null },
                            customGifPath = null,
                            formCue = o.optString("formCue", ""),
                            isUserCustom = false
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun loadOrInitState(): AppState {
        if (!stateFile.exists()) return createDefaultState()
        return runCatching {
            decodeState(stateFile.readText())
        }.getOrElse { createDefaultState() }
    }

    private fun persist(newState: AppState) {
        runCatching {
            val tmp = File(appContext.filesDir, "apexos_state_v1.json.tmp")
            tmp.writeText(encodeState(newState))
            tmp.renameTo(stateFile)
        }
    }

    private fun mutate(transform: (AppState) -> AppState) {
        _state.update { cur ->
            val next = transform(cur)
            persist(next)
            next
        }
    }

    fun allExercises(s: AppState = _state.value): List<ExerciseDef> =
        s.programExercises.sortedBy { it.order }

    fun markTutorialCompleted() {
        mutate { s -> if (s.hasCompletedTutorial) s else s.copy(hasCompletedTutorial = true) }
    }

    fun toggleWindowCompleted(ymd: String, itemId: String) {
        mutate { s ->
            val dayMap = s.completedWindowsByDate[ymd]?.toMutableMap() ?: mutableMapOf()
            dayMap[itemId] = !(dayMap[itemId] ?: false)
            s.copy(completedWindowsByDate = s.completedWindowsByDate + (ymd to dayMap))
        }
    }

    fun upsertScheduleItem(item: TimeWindowItem) {
        mutate { s ->
            val exists = s.scheduleTemplates.any { it.id == item.id }
            val nextList = if (exists) {
                s.scheduleTemplates.map { if (it.id == item.id) item else it }
            } else {
                s.scheduleTemplates + item
            }
            s.copy(scheduleTemplates = nextList)
        }
    }

    fun deleteScheduleItem(id: String) {
        mutate { s ->
            s.copy(scheduleTemplates = s.scheduleTemplates.filterNot { it.id == id })
        }
    }

    fun updateBioLog(ymd: String, waterDelta: Int = 0, proteinDelta: Int = 0, toggleCreatine: Boolean = false) {
        mutate { s ->
            val cur = s.bioLogsByDate[ymd] ?: DailyBioLog()
            val updated = cur.copy(
                waterMl = (cur.waterMl + waterDelta).coerceAtLeast(0),
                proteinG = (cur.proteinG + proteinDelta).coerceAtLeast(0),
                creatineTaken = if (toggleCreatine) !cur.creatineTaken else cur.creatineTaken
            )
            s.copy(bioLogsByDate = s.bioLogsByDate + (ymd to updated))
        }
    }

    // ==================== WORKOUT DAYS & PROGRAM CRUD ====================

    fun upsertWorkoutDay(day: WorkoutDayPlan) {
        mutate { s ->
            val current = s.workoutDays.sortedBy { it.order }
            val exists = current.any { it.key == day.key }
            val updated = if (exists) {
                current.map { if (it.key == day.key) day else it }
            } else {
                current + day.copy(order = (current.maxOfOrNull { it.order } ?: -1) + 1)
            }
            s.copy(workoutDays = updated.sortedBy { it.order }.mapIndexed { idx, d -> d.copy(order = idx) })
        }
    }

    fun deleteWorkoutDay(dayKey: String) {
        mutate { s ->
            if (s.workoutDays.size <= 1) return@mutate s
            val remainingDays = s.workoutDays.filterNot { it.key == dayKey }
                .sortedBy { it.order }
                .mapIndexed { idx, d -> d.copy(order = idx) }
            val remainingExercises = s.programExercises.filterNot { it.dayKey == dayKey }
            val remainingDrafts = s.activeDraftsByDay - dayKey
            s.copy(
                workoutDays = remainingDays,
                programExercises = remainingExercises,
                activeDraftsByDay = remainingDrafts
            )
        }
    }

    fun moveWorkoutDay(dayKey: String, delta: Int) {
        mutate { s ->
            val ordered = s.workoutDays.sortedBy { it.order }.toMutableList()
            val idx = ordered.indexOfFirst { it.key == dayKey }
            val targetIdx = idx + delta
            if (idx !in ordered.indices || targetIdx !in ordered.indices) return@mutate s
            val tmp = ordered[idx]
            ordered[idx] = ordered[targetIdx]
            ordered[targetIdx] = tmp
            s.copy(workoutDays = ordered.mapIndexed { i, d -> d.copy(order = i) })
        }
    }

    fun addExerciseToDays(template: ExerciseDef, dayKeys: List<String>) {
        if (dayKeys.isEmpty()) return
        mutate { s ->
            var nextExercises = s.programExercises
            val nextDrafts = s.activeDraftsByDay.toMutableMap()
            val stamp = System.currentTimeMillis()
            dayKeys.distinct().forEachIndexed { idx, dk ->
                val dayExs = nextExercises.filter { it.dayKey == dk }
                val nextOrder = (dayExs.maxOfOrNull { it.order } ?: 0) + 1
                val newId = "px-${stamp}-${idx}-${dk.lowercase()}"
                val enumFallback = runCatching { WorkoutDayId.valueOf(dk) }.getOrDefault(WorkoutDayId.A1)
                val inserted = template.copy(
                    id = newId,
                    dayId = enumFallback,
                    dayKey = dk,
                    order = nextOrder
                )
                nextExercises = nextExercises + inserted
                val dayMap = (nextDrafts[dk] ?: emptyMap()).toMutableMap()
                dayMap[inserted.id] = draftForExercise(inserted)
                nextDrafts[dk] = dayMap
            }
            s.copy(programExercises = nextExercises, activeDraftsByDay = nextDrafts)
        }
    }

    fun updateProgramExercise(updated: ExerciseDef) {
        mutate { s ->
            val old = s.programExercises.firstOrNull { it.id == updated.id }
            val oldDay = old?.dayKey ?: updated.dayKey
            val newDay = updated.dayKey
            val nextDrafts = s.activeDraftsByDay.toMutableMap()

            // Move or adjust draft set count if targetSets changed
            val oldDraft = nextDrafts[oldDay]?.get(updated.id) ?: draftForExercise(updated)
            val resizedSets = if (oldDraft.sets.size < updated.targetSets) {
                val extra = ((oldDraft.sets.size + 1)..updated.targetSets).map { idx ->
                    SetEntry(idx, updated.defaultWeightKg, updated.minReps, false)
                }
                oldDraft.sets + extra
            } else {
                oldDraft.sets
            }
            val updatedDraft = oldDraft.copy(sets = resizedSets)

            if (oldDay != newDay) {
                nextDrafts[oldDay] = (nextDrafts[oldDay] ?: emptyMap()) - updated.id
            }
            val destMap = (nextDrafts[newDay] ?: emptyMap()).toMutableMap()
            destMap[updated.id] = updatedDraft
            nextDrafts[newDay] = destMap

            val nextOrder = if (oldDay != newDay) {
                (s.programExercises.filter { it.dayKey == newDay }.maxOfOrNull { it.order } ?: 0) + 1
            } else updated.order

            val finalEx = updated.copy(
                dayId = runCatching { WorkoutDayId.valueOf(newDay) }.getOrDefault(WorkoutDayId.A1),
                order = nextOrder
            )
            val exists = s.programExercises.any { it.id == finalEx.id }
            val nextList = if (exists) {
                s.programExercises.map { if (it.id == finalEx.id) finalEx else it }
            } else {
                s.programExercises + finalEx
            }
            s.copy(programExercises = nextList, activeDraftsByDay = nextDrafts)
        }
    }

    fun removeProgramExercise(exId: String) {
        mutate { s ->
            val ex = s.programExercises.firstOrNull { it.id == exId }
            val dk = ex?.dayKey
            val nextDrafts = if (dk != null) {
                val m = (s.activeDraftsByDay[dk] ?: emptyMap()) - exId
                s.activeDraftsByDay + (dk to m)
            } else s.activeDraftsByDay
            s.copy(
                programExercises = s.programExercises.filterNot { it.id == exId },
                activeDraftsByDay = nextDrafts
            )
        }
    }

    fun moveProgramExercise(dayKey: String, exId: String, delta: Int) {
        mutate { s ->
            val dayExs = s.programExercises.filter { it.dayKey == dayKey }.sortedBy { it.order }.toMutableList()
            val idx = dayExs.indexOfFirst { it.id == exId }
            val targetIdx = idx + delta
            if (idx !in dayExs.indices || targetIdx !in dayExs.indices) return@mutate s
            val tmp = dayExs[idx]
            dayExs[idx] = dayExs[targetIdx]
            dayExs[targetIdx] = tmp
            val reindexed = dayExs.mapIndexed { i, e -> e.copy(order = i + 1) }.associateBy { it.id }
            s.copy(programExercises = s.programExercises.map { reindexed[it.id] ?: it })
        }
    }

    fun upsertUserCatalogExercise(catEx: CatalogExercise) {
        mutate { s ->
            val exists = s.userCatalogExercises.any { it.id == catEx.id }
            val next = if (exists) {
                s.userCatalogExercises.map { if (it.id == catEx.id) catEx else it }
            } else {
                listOf(catEx.copy(isUserCustom = true)) + s.userCatalogExercises
            }
            s.copy(userCatalogExercises = next)
        }
    }

    fun deleteUserCatalogExercise(id: String) {
        mutate { s ->
            s.copy(userCatalogExercises = s.userCatalogExercises.filterNot { it.id == id })
        }
    }

    fun resetWorkoutProgramToDefault() {
        mutate { s ->
            s.copy(
                workoutDays = SeedData.DEFAULT_WORKOUT_DAYS,
                programExercises = SeedData.EXERCISES,
                activeDraftsByDay = buildInitialDraftsByDay(SeedData.EXERCISES)
            )
        }
    }

    // ==================== ACTIVE WORKOUT LOGGING ====================

    fun updateExerciseSet(dayKey: String, exId: String, setIndex: Int, weightKg: Double? = null, reps: Int? = null, completed: Boolean? = null) {
        mutate { s ->
            val dayDraft = (s.activeDraftsByDay[dayKey] ?: emptyMap()).toMutableMap()
            val exDef = s.programExercises.firstOrNull { it.id == exId }
            val exDraft = dayDraft[exId] ?: exDef?.let { draftForExercise(it) } ?: return@mutate s
            val newSets = exDraft.sets.map { st ->
                if (st.setIndex == setIndex) {
                    st.copy(
                        weightKg = weightKg ?: st.weightKg,
                        reps = reps ?: st.reps,
                        completed = completed ?: st.completed
                    )
                } else st
            }
            dayDraft[exId] = exDraft.copy(sets = newSets)
            s.copy(activeDraftsByDay = s.activeDraftsByDay + (dayKey to dayDraft))
        }
    }

    fun addSetToExercise(dayKey: String, exId: String) {
        mutate { s ->
            val dayDraft = (s.activeDraftsByDay[dayKey] ?: emptyMap()).toMutableMap()
            val exDef = s.programExercises.firstOrNull { it.id == exId }
            val exDraft = dayDraft[exId] ?: exDef?.let { draftForExercise(it) } ?: return@mutate s
            val last = exDraft.sets.lastOrNull()
            val nextSet = SetEntry(
                setIndex = exDraft.sets.size + 1,
                weightKg = last?.weightKg ?: 10.0,
                reps = last?.reps ?: 10,
                completed = false
            )
            dayDraft[exId] = exDraft.copy(sets = exDraft.sets + nextSet)
            s.copy(activeDraftsByDay = s.activeDraftsByDay + (dayKey to dayDraft))
        }
    }

    fun updateExerciseNote(dayKey: String, exId: String, note: String) {
        mutate { s ->
            val dayDraft = (s.activeDraftsByDay[dayKey] ?: emptyMap()).toMutableMap()
            val exDef = s.programExercises.firstOrNull { it.id == exId }
            val exDraft = dayDraft[exId] ?: exDef?.let { draftForExercise(it) } ?: return@mutate s
            dayDraft[exId] = exDraft.copy(note = note)
            s.copy(activeDraftsByDay = s.activeDraftsByDay + (dayKey to dayDraft))
        }
    }

    fun finishWorkoutSession(dayKey: String, durationMin: Int) {
        val todayYmd = LocalDate.now().toString()
        mutate { s ->
            val dayDraft = s.activeDraftsByDay[dayKey] ?: emptyMap()
            val dayPlan = s.workoutDays.firstOrNull { it.key == dayKey }
            var vol = 0.0
            val recorded = mutableMapOf<String, ExerciseDraft>()
            val resetDraft = mutableMapOf<String, ExerciseDraft>()

            for ((exId, dr) in dayDraft) {
                recorded[exId] = dr.copy(sets = dr.sets.map { it.copy() })
                dr.sets.filter { it.completed }.forEach { vol += it.weightKg * it.reps }
                resetDraft[exId] = dr.copy(sets = dr.sets.map { it.copy(completed = false) })
            }

            val enumFallback = runCatching { WorkoutDayId.valueOf(dayKey) }.getOrDefault(WorkoutDayId.A1)
            val log = WorkoutSessionLog(
                id = "wo-${System.currentTimeMillis()}",
                dateYmd = todayYmd,
                dayId = enumFallback,
                dayKey = dayKey,
                dayLabel = dayPlan?.shortLabel ?: dayKey,
                durationMin = durationMin,
                totalVolumeKg = vol.roundToInt(),
                exercises = recorded
            )
            s.copy(
                workoutHistory = listOf(log) + s.workoutHistory,
                activeDraftsByDay = s.activeDraftsByDay + (dayKey to resetDraft)
            )
        }
    }

    // ==================== YDS & ROADMAP & FOCUS ====================

    fun reviewYdsCard(cardId: String, quality: Int) {
        val today = LocalDate.now()
        mutate { s ->
            s.copy(ydsCards = s.ydsCards.map { if (it.id == cardId) CoreAlgorithms.gradeSm2Card(it, quality, today) else it })
        }
    }

    fun addYdsCard(term: String, turkish: String, category: String, example: String) {
        val card = YdsFlashcard(
            id = "y-${System.currentTimeMillis()}",
            term = term,
            turkish = turkish,
            category = category,
            example = example.ifBlank { "$term — kendi örnek cümleni ekle." },
            dueYmd = LocalDate.now().toString()
        )
        mutate { s -> s.copy(ydsCards = listOf(card) + s.ydsCards) }
    }

    fun togglePassageRead(num: Int) {
        mutate { s ->
            val next = if (num in s.readPassages) s.readPassages - num else s.readPassages + num
            s.copy(readPassages = next)
        }
    }

    fun toggleRoadmapWeek(weekNum: Int) {
        mutate { s ->
            s.copy(roadmapWeeks = s.roadmapWeeks.map { if (it.week == weekNum) it.copy(done = !it.done) else it })
        }
    }

    fun addRoadmapItem(title: String, primaryGoal: String, secondaryGoal: String, notes: String, milestone: String? = null) {
        mutate { s ->
            val nextWeek = (s.roadmapWeeks.maxOfOrNull { it.week } ?: 0) + 1
            val item = RoadmapWeekItem(
                week = nextWeek,
                phase = 1,
                dateLabel = title.trim().ifBlank { "Hafta $nextWeek" },
                embedded = primaryGoal.trim(),
                aiml = secondaryGoal.trim(),
                cs = notes.trim(),
                readingPointer = notes.trim(),
                milestone = milestone?.trim()?.ifBlank { null },
                done = false
            )
            s.copy(roadmapWeeks = s.roadmapWeeks + item)
        }
    }

    fun deleteRoadmapItem(weekNum: Int) {
        mutate { s ->
            s.copy(roadmapWeeks = s.roadmapWeeks.filterNot { it.week == weekNum })
        }
    }

    fun logFocusSession(title: String, minutes: Int, dndMode: DndFilterMode) {
        val log = FocusSessionLog(
            id = "foc-${System.currentTimeMillis()}",
            dateYmd = LocalDate.now().toString(),
            title = title,
            minutes = minutes,
            dndMode = dndMode
        )
        mutate { s -> s.copy(focusHistory = listOf(log) + s.focusHistory) }
    }

    fun updateSettings(
        theme: ThemePref? = null,
        defaultDndMode: DndFilterMode? = null,
        autoStartRestTimer: Boolean? = null,
        vibrateOnTimers: Boolean? = null
    ) {
        mutate { s ->
            s.copy(
                theme = theme ?: s.theme,
                defaultDndMode = defaultDndMode ?: s.defaultDndMode,
                autoStartRestTimer = autoStartRestTimer ?: s.autoStartRestTimer,
                vibrateOnTimers = vibrateOnTimers ?: s.vibrateOnTimers
            )
        }
    }

    fun exportJson(): String = encodeState(_state.value)

    fun importJson(raw: String): Boolean {
        return runCatching {
            val decoded = decodeState(raw)
            _state.value = decoded
            persist(decoded)
            true
        }.getOrElse { false }
    }

    fun resetAll() {
        val fresh = createDefaultState()
        _state.value = fresh
        persist(fresh)
    }

    // ==================== JSON SERIALIZATION (ZERO EXTERNAL LIBS) ====================

    private fun encodeExercise(ex: ExerciseDef): JSONObject = JSONObject().apply {
        put("id", ex.id)
        put("dayId", ex.dayId.name)
        put("dayKey", ex.dayKey)
        put("order", ex.order)
        put("name", ex.name)
        put("targetSets", ex.targetSets)
        put("minReps", ex.minReps)
        put("maxReps", ex.maxReps)
        put("defaultWeightKg", ex.defaultWeightKg)
        put("incrementKg", ex.incrementKg)
        put("defaultRestSec", ex.defaultRestSec)
        put("primaryMuscles", JSONArray(ex.primaryMuscles.map { it.name }))
        put("secondaryMuscles", JSONArray(ex.secondaryMuscles.map { it.name }))
        put("animationType", ex.animationType.name)
        put("tempoCue", ex.tempoCue)
        put("formCue", ex.formCue)
        if (ex.assetKey != null) put("assetKey", ex.assetKey)
        if (ex.customGifPath != null) put("customGifPath", ex.customGifPath)
    }

    private fun decodeExercise(o: JSONObject): ExerciseDef {
        val pm = o.optJSONArray("primaryMuscles") ?: JSONArray()
        val sm = o.optJSONArray("secondaryMuscles") ?: JSONArray()
        val rawDayKey = o.optString("dayKey", "").ifBlank { o.optString("dayId", "A1") }
        val dayEnum = runCatching { WorkoutDayId.valueOf(o.optString("dayId", rawDayKey)) }.getOrDefault(WorkoutDayId.A1)
        return ExerciseDef(
            id = o.getString("id"),
            dayId = dayEnum,
            dayKey = rawDayKey,
            order = o.getInt("order"),
            name = o.getString("name"),
            targetSets = o.getInt("targetSets"),
            minReps = o.getInt("minReps"),
            maxReps = o.getInt("maxReps"),
            defaultWeightKg = o.getDouble("defaultWeightKg"),
            incrementKg = o.getDouble("incrementKg"),
            defaultRestSec = o.getInt("defaultRestSec"),
            primaryMuscles = (0 until pm.length()).mapNotNull { runCatching { MuscleGroup.valueOf(pm.getString(it)) }.getOrNull() },
            secondaryMuscles = (0 until sm.length()).mapNotNull { runCatching { MuscleGroup.valueOf(sm.getString(it)) }.getOrNull() },
            animationType = runCatching { AnimType.valueOf(o.optString("animationType", "BENCH_PRESS")) }.getOrDefault(AnimType.BENCH_PRESS),
            tempoCue = o.optString("tempoCue", "İndir 2sn • Sık 1sn • İt 1sn"),
            formCue = o.optString("formCue", ""),
            assetKey = o.optString("assetKey", "").ifBlank { null },
            customGifPath = o.optString("customGifPath", "").ifBlank { null }
        )
    }

    private fun encodeState(s: AppState): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("theme", s.theme.name)
        root.put("defaultDndMode", s.defaultDndMode.name)
        root.put("autoStartRestTimer", s.autoStartRestTimer)
        root.put("vibrateOnTimers", s.vibrateOnTimers)
        root.put("hasCompletedTutorial", s.hasCompletedTutorial)

        root.put("scheduleTemplates", JSONArray().apply {
            s.scheduleTemplates.forEach { put(encodeWindow(it)) }
        })

        root.put("completedWindowsByDate", JSONObject().apply {
            s.completedWindowsByDate.forEach { (ymd, map) ->
                put(ymd, JSONObject().apply { map.forEach { (id, v) -> put(id, v) } })
            }
        })

        root.put("workoutDays", JSONArray().apply {
            s.workoutDays.sortedBy { it.order }.forEach { d ->
                put(JSONObject().apply {
                    put("key", d.key)
                    put("shortLabel", d.shortLabel)
                    put("title", d.title)
                    put("subtitle", d.subtitle)
                    put("order", d.order)
                })
            }
        })

        root.put("programExercises", JSONArray().apply {
            s.programExercises.forEach { put(encodeExercise(it)) }
        })

        root.put("userCatalogExercises", JSONArray().apply {
            s.userCatalogExercises.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("trName", c.trName)
                    put("equipmentCategory", c.equipmentCategory)
                    put("equipmentTr", c.equipmentTr)
                    put("primaryMuscles", JSONArray(c.primaryMuscles.map { it.name }))
                    put("secondaryMuscles", JSONArray(c.secondaryMuscles.map { it.name }))
                    if (c.assetKey != null) put("assetKey", c.assetKey)
                    if (c.customGifPath != null) put("customGifPath", c.customGifPath)
                    put("formCue", c.formCue)
                })
            }
        })

        root.put("activeDraftsByDay", JSONObject().apply {
            s.activeDraftsByDay.forEach { (dayKey, exMap) ->
                put(dayKey, JSONObject().apply {
                    exMap.forEach { (exId, dr) -> put(exId, encodeDraft(dr)) }
                })
            }
        })

        root.put("workoutHistory", JSONArray().apply {
            s.workoutHistory.forEach { wo ->
                put(JSONObject().apply {
                    put("id", wo.id)
                    put("dateYmd", wo.dateYmd)
                    put("dayId", wo.dayId.name)
                    put("dayKey", wo.dayKey)
                    put("dayLabel", wo.dayLabel)
                    put("durationMin", wo.durationMin)
                    put("totalVolumeKg", wo.totalVolumeKg)
                    put("exercises", JSONObject().apply {
                        wo.exercises.forEach { (k, v) -> put(k, encodeDraft(v)) }
                    })
                })
            }
        })

        root.put("bioLogsByDate", JSONObject().apply {
            s.bioLogsByDate.forEach { (ymd, b) ->
                put(ymd, JSONObject().apply {
                    put("waterMl", b.waterMl)
                    put("proteinG", b.proteinG)
                    put("creatineTaken", b.creatineTaken)
                })
            }
        })

        root.put("ydsCards", JSONArray().apply {
            s.ydsCards.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("term", c.term)
                    put("turkish", c.turkish)
                    put("category", c.category)
                    put("example", c.example)
                    put("intervalDays", c.intervalDays)
                    put("easeFactor", c.easeFactor)
                    put("repetitions", c.repetitions)
                    put("dueYmd", c.dueYmd)
                })
            }
        })

        root.put("readPassages", JSONArray(s.readPassages.toList()))
        root.put("roadmapWeeks", JSONArray().apply {
            s.roadmapWeeks.forEach { w ->
                put(JSONObject().apply {
                    put("week", w.week)
                    put("phase", w.phase)
                    put("dateLabel", w.dateLabel)
                    put("embedded", w.embedded)
                    put("aiml", w.aiml)
                    put("cs", w.cs)
                    put("readingPointer", w.readingPointer)
                    if (w.milestone != null) put("milestone", w.milestone)
                    put("done", w.done)
                })
            }
        })
        root.put("focusHistory", JSONArray().apply {
            s.focusHistory.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("dateYmd", f.dateYmd)
                    put("title", f.title)
                    put("minutes", f.minutes)
                    put("dndMode", f.dndMode.name)
                })
            }
        })
        return root.toString()
    }

    private fun encodeWindow(w: TimeWindowItem): JSONObject = JSONObject().apply {
        put("id", w.id)
        put("title", w.title)
        put("subtitle", w.subtitle)
        put("category", w.category.name)
        put("startTime", w.startTime)
        put("endTime", w.endTime)
        if (w.weekday != null) put("weekday", w.weekday)
        if (w.specificDate != null) put("specificDate", w.specificDate)
        put("notifyEnabled", w.notifyEnabled)
        put("notifyLeadMinutes", w.notifyLeadMinutes)
        put("autoDnd", w.autoDnd)
        put("dndMode", w.dndMode.name)
        if (w.workoutDayId != null) put("workoutDayId", w.workoutDayId.name)
        if (w.workoutDayKey != null) put("workoutDayKey", w.workoutDayKey)
    }

    private fun encodeDraft(d: ExerciseDraft): JSONObject = JSONObject().apply {
        put("note", d.note)
        put("sets", JSONArray().apply {
            d.sets.forEach { st ->
                put(JSONObject().apply {
                    put("setIndex", st.setIndex)
                    put("weightKg", st.weightKg)
                    put("reps", st.reps)
                    put("completed", st.completed)
                })
            }
        })
    }

    private fun decodeState(raw: String): AppState {
        val root = JSONObject(raw)
        val base = createDefaultState()

        val templatesArr = root.optJSONArray("scheduleTemplates")
        val templates = if (templatesArr != null) {
            (0 until templatesArr.length()).map { decodeWindow(templatesArr.getJSONObject(it)) }
        } else base.scheduleTemplates

        val compObj = root.optJSONObject("completedWindowsByDate")
        val completedMap = mutableMapOf<String, Map<String, Boolean>>()
        if (compObj != null) {
            compObj.keys().forEach { ymd ->
                val inner = compObj.getJSONObject(ymd)
                val innerMap = mutableMapOf<String, Boolean>()
                inner.keys().forEach { id -> innerMap[id] = inner.getBoolean(id) }
                completedMap[ymd] = innerMap
            }
        }

        val daysArr = root.optJSONArray("workoutDays")
        val workoutDays = if (daysArr != null && daysArr.length() > 0) {
            (0 until daysArr.length()).map { i ->
                val d = daysArr.getJSONObject(i)
                WorkoutDayPlan(
                    key = d.getString("key"),
                    shortLabel = d.getString("shortLabel"),
                    title = d.getString("title"),
                    subtitle = d.optString("subtitle", ""),
                    order = d.optInt("order", i)
                )
            }.sortedBy { it.order }
        } else base.workoutDays

        val customExArr = root.optJSONArray("customExercises") ?: JSONArray()
        val legacyCustomEx = (0 until customExArr.length()).map { decodeExercise(customExArr.getJSONObject(it)) }

        val progArr = root.optJSONArray("programExercises")
        val programExercises = if (progArr != null) {
            (0 until progArr.length()).map { decodeExercise(progArr.getJSONObject(it)) }
        } else {
            SeedData.EXERCISES + legacyCustomEx
        }

        val uCatArr = root.optJSONArray("userCatalogExercises") ?: JSONArray()
        val userCatalog = (0 until uCatArr.length()).map { i ->
            val o = uCatArr.getJSONObject(i)
            val pm = o.optJSONArray("primaryMuscles") ?: JSONArray()
            val sm = o.optJSONArray("secondaryMuscles") ?: JSONArray()
            CatalogExercise(
                id = o.getString("id"),
                name = o.getString("name"),
                trName = o.optString("trName", ""),
                equipmentCategory = o.optString("equipmentCategory", "OTHER"),
                equipmentTr = o.optString("equipmentTr", ""),
                primaryMuscles = (0 until pm.length()).mapNotNull { runCatching { MuscleGroup.valueOf(pm.getString(it)) }.getOrNull() },
                secondaryMuscles = (0 until sm.length()).mapNotNull { runCatching { MuscleGroup.valueOf(sm.getString(it)) }.getOrNull() },
                assetKey = o.optString("assetKey", "").ifBlank { null },
                customGifPath = o.optString("customGifPath", "").ifBlank { null },
                formCue = o.optString("formCue", ""),
                isUserCustom = true
            )
        }

        val draftsByDay = buildInitialDraftsByDay(programExercises).toMutableMap()
        val legacyDraftsObj = root.optJSONObject("activeDrafts")
        val newDraftsObj = root.optJSONObject("activeDraftsByDay") ?: legacyDraftsObj
        if (newDraftsObj != null) {
            newDraftsObj.keys().forEach { dk ->
                val dayObj = newDraftsObj.optJSONObject(dk) ?: return@forEach
                val map = (draftsByDay[dk] ?: emptyMap()).toMutableMap()
                dayObj.keys().forEach { exId ->
                    map[exId] = decodeDraft(dayObj.getJSONObject(exId))
                }
                draftsByDay[dk] = map
            }
        }

        val histArr = root.optJSONArray("workoutHistory") ?: JSONArray()
        val history = (0 until histArr.length()).map { i ->
            val o = histArr.getJSONObject(i)
            val exObj = o.getJSONObject("exercises")
            val exMap = mutableMapOf<String, ExerciseDraft>()
            exObj.keys().forEach { k -> exMap[k] = decodeDraft(exObj.getJSONObject(k)) }
            val dk = o.optString("dayKey", "").ifBlank { o.optString("dayId", "A1") }
            WorkoutSessionLog(
                id = o.getString("id"),
                dateYmd = o.getString("dateYmd"),
                dayId = runCatching { WorkoutDayId.valueOf(o.optString("dayId", dk)) }.getOrDefault(WorkoutDayId.A1),
                dayKey = dk,
                dayLabel = o.optString("dayLabel", dk),
                durationMin = o.getInt("durationMin"),
                totalVolumeKg = o.getInt("totalVolumeKg"),
                exercises = exMap
            )
        }

        val bioObj = root.optJSONObject("bioLogsByDate")
        val bioMap = mutableMapOf<String, DailyBioLog>()
        if (bioObj != null) {
            bioObj.keys().forEach { ymd ->
                val b = bioObj.getJSONObject(ymd)
                bioMap[ymd] = DailyBioLog(b.optInt("waterMl"), b.optInt("proteinG"), b.optBoolean("creatineTaken"))
            }
        }

        val cardsArr = root.optJSONArray("ydsCards")
        val cards = if (cardsArr != null) {
            (0 until cardsArr.length()).map { i ->
                val c = cardsArr.getJSONObject(i)
                YdsFlashcard(
                    id = c.getString("id"),
                    term = c.getString("term"),
                    turkish = c.getString("turkish"),
                    category = c.getString("category"),
                    example = c.getString("example"),
                    intervalDays = c.optInt("intervalDays"),
                    easeFactor = c.optDouble("easeFactor", 2.5),
                    repetitions = c.optInt("repetitions"),
                    dueYmd = c.optString("dueYmd", "2026-11-29")
                )
            }
        } else base.ydsCards

        val readArr = root.optJSONArray("readPassages") ?: JSONArray()
        val readSet = (0 until readArr.length()).map { readArr.getInt(it) }.toSet()

        val roadmapArr = root.optJSONArray("roadmapWeeks")
        val weeks = if (roadmapArr != null) {
            (0 until roadmapArr.length()).map { i ->
                val w = roadmapArr.getJSONObject(i)
                RoadmapWeekItem(
                    week = w.getInt("week"),
                    phase = w.optInt("phase", 1),
                    dateLabel = w.optString("dateLabel", ""),
                    embedded = w.optString("embedded", ""),
                    aiml = w.optString("aiml", ""),
                    cs = w.optString("cs", ""),
                    readingPointer = w.optString("readingPointer", ""),
                    milestone = w.optString("milestone", "").ifBlank { null },
                    done = w.optBoolean("done", false)
                )
            }
        } else {
            val doneWeeksArr = root.optJSONArray("doneWeeks") ?: JSONArray()
            val doneWeekSet = (0 until doneWeeksArr.length()).map { doneWeeksArr.getInt(it) }.toSet()
            SeedData.ROADMAP_WEEKS.map { it.copy(done = it.week in doneWeekSet) }
        }

        val focArr = root.optJSONArray("focusHistory") ?: JSONArray()
        val focusList = (0 until focArr.length()).map { i ->
            val f = focArr.getJSONObject(i)
            FocusSessionLog(
                id = f.getString("id"),
                dateYmd = f.getString("dateYmd"),
                title = f.getString("title"),
                minutes = f.getInt("minutes"),
                dndMode = runCatching { DndFilterMode.valueOf(f.getString("dndMode")) }.getOrDefault(DndFilterMode.ALARMS)
            )
        }

        return AppState(
            theme = runCatching { ThemePref.valueOf(root.optString("theme", "SYSTEM")) }.getOrDefault(ThemePref.SYSTEM),
            defaultDndMode = runCatching { DndFilterMode.valueOf(root.optString("defaultDndMode", "ALARMS")) }.getOrDefault(DndFilterMode.ALARMS),
            autoStartRestTimer = root.optBoolean("autoStartRestTimer", true),
            vibrateOnTimers = root.optBoolean("vibrateOnTimers", true),
            hasCompletedTutorial = root.optBoolean("hasCompletedTutorial", false),
            scheduleTemplates = templates,
            completedWindowsByDate = completedMap,
            customExercises = legacyCustomEx,
            workoutDays = workoutDays,
            programExercises = programExercises,
            userCatalogExercises = userCatalog,
            activeDraftsByDay = draftsByDay,
            workoutHistory = history,
            bioLogsByDate = bioMap,
            ydsCards = cards,
            readPassages = readSet,
            roadmapWeeks = weeks,
            focusHistory = focusList
        )
    }

    private fun decodeWindow(o: JSONObject): TimeWindowItem {
        val rawId = if (o.has("workoutDayId")) runCatching { WorkoutDayId.valueOf(o.getString("workoutDayId")) }.getOrNull() else null
        val rawKey = o.optString("workoutDayKey", "").ifBlank { rawId?.name }
        return TimeWindowItem(
            id = o.getString("id"),
            title = o.getString("title"),
            subtitle = o.optString("subtitle", ""),
            category = WindowCategory.valueOf(o.getString("category")),
            startTime = o.getString("startTime"),
            endTime = o.getString("endTime"),
            weekday = if (o.has("weekday")) o.getInt("weekday") else null,
            specificDate = if (o.has("specificDate")) o.getString("specificDate") else null,
            notifyEnabled = o.optBoolean("notifyEnabled", true),
            notifyLeadMinutes = o.optInt("notifyLeadMinutes", 10),
            autoDnd = o.optBoolean("autoDnd", false),
            dndMode = runCatching { DndFilterMode.valueOf(o.optString("dndMode", "ALARMS")) }.getOrDefault(DndFilterMode.ALARMS),
            workoutDayId = rawId,
            workoutDayKey = rawKey
        )
    }

    private fun decodeDraft(o: JSONObject): ExerciseDraft {
        val arr = o.getJSONArray("sets")
        val sets = (0 until arr.length()).map { i ->
            val st = arr.getJSONObject(i)
            SetEntry(st.getInt("setIndex"), st.getDouble("weightKg"), st.getInt("reps"), st.getBoolean("completed"))
        }
        return ExerciseDraft(sets = sets, note = o.optString("note", ""))
    }

    companion object {
        @Volatile
        private var INSTANCE: ApexRepository? = null

        fun getInstance(context: Context): ApexRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ApexRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
