package com.krm.apexos.data

enum class MainSection(val label: String) {
    PLANNER("Takvim"),
    WORKOUT("Spor"),
    FOCUS("Odak/Sessiz"),
    ROADMAP_YDS("YDS & Plan")
}

enum class PlannerMode(val label: String) {
    DAILY("Günlük"),
    WEEKLY("Haftalık"),
    MONTHLY("Aylık")
}

enum class WorkoutDayId(val title: String, val subtitle: String) {
    A1("Antrenman Günü 1", ""),
    B1("Antrenman Günü 2", ""),
    A2("Antrenman Günü 3", ""),
    B2("Antrenman Günü 4", "")
}

enum class MuscleGroup(val trLabel: String) {
    CHEST("Göğüs"),
    UPPER_CHEST("Üst Göğüs"),
    FRONT_DELTS("Ön Omuz"),
    SIDE_DELTS("Yan Omuz"),
    REAR_DELTS("Arka Omuz"),
    LATS("Kanat (Lats)"),
    UPPER_BACK("Orta Sırt / Trapez"),
    BICEPS("Biceps"),
    TRICEPS("Triceps"),
    FOREARMS("Ön Kol"),
    ABS("Karın (Core)"),
    LOWER_BACK("Bel / Erektor"),
    QUADS("Ön Bacak (Quads)"),
    HAMSTRINGS("Arka Bacak"),
    GLUTES("Kalça (Glutes)"),
    CALVES("Baldır")
}

enum class AnimType {
    LEG_PRESS,
    BENCH_PRESS,
    INCLINE_PRESS,
    LEG_EXTENSION,
    LATERAL_RAISE,
    TRICEPS_PUSHDOWN,
    RDL,
    LAT_PULLDOWN,
    SEATED_ROW,
    LEG_CURL,
    FACE_PULL,
    BICEPS_CURL,
    SPLIT_SQUAT,
    SHOULDER_PRESS,
    PEC_FLY,
    OVERHEAD_TRICEPS,
    CHEST_ROW,
    CALF_RAISE,
    REVERSE_FLY,
    HAMMER_CURL
}

enum class WindowCategory(val trLabel: String) {
    CLASS("Üniversite Dersi"),
    ENGINEERING("Çalışma Penceresi"),
    YDS("YDS & İngilizce"),
    WORKOUT("Spor Salonu"),
    MEAL("Öğün Çapası"),
    MILESTONE("Sınav / Rezervasyon")
}

enum class DndFilterMode(val trLabel: String) {
    OFF("Normal Ses"),
    ALARMS("Sadece Alarmlar"),
    PRIORITY("Öncelikli Kişiler"),
    NONE("Tam Sessiz")
}

enum class ThemePref(val trLabel: String) {
    SYSTEM("Sistem"),
    DARK("Karanlık"),
    LIGHT("Aydınlık")
}

data class WorkoutDayPlan(
    val key: String,
    val shortLabel: String,
    val title: String,
    val subtitle: String = "",
    val order: Int = 0
)

data class CatalogExercise(
    val id: String,
    val name: String,
    val trName: String,
    val equipmentCategory: String,
    val equipmentTr: String,
    val primaryMuscles: List<MuscleGroup>,
    val secondaryMuscles: List<MuscleGroup>,
    val assetKey: String? = null,
    val customGifPath: String? = null,
    val formCue: String = "",
    val isUserCustom: Boolean = false
)

data class TimeWindowItem(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val category: WindowCategory,
    val startTime: String,
    val endTime: String,
    val weekday: Int? = null, // 1=Mon .. 7=Sun (java.time.DayOfWeek.value)
    val specificDate: String? = null, // yyyy-MM-dd
    val notifyEnabled: Boolean = true,
    val notifyLeadMinutes: Int = 10,
    val autoDnd: Boolean = false,
    val dndMode: DndFilterMode = DndFilterMode.ALARMS,
    val workoutDayId: WorkoutDayId? = null,
    val workoutDayKey: String? = workoutDayId?.name
)

data class ExerciseDef(
    val id: String,
    val dayId: WorkoutDayId = WorkoutDayId.A1,
    val order: Int,
    val name: String,
    val targetSets: Int,
    val minReps: Int,
    val maxReps: Int,
    val defaultWeightKg: Double,
    val incrementKg: Double,
    val defaultRestSec: Int,
    val primaryMuscles: List<MuscleGroup>,
    val secondaryMuscles: List<MuscleGroup>,
    val animationType: AnimType,
    val tempoCue: String,
    val formCue: String,
    val assetKey: String? = null,
    val dayKey: String = dayId.name,
    val customGifPath: String? = null
)

data class SetEntry(
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val completed: Boolean
)

data class ExerciseDraft(
    val sets: List<SetEntry>,
    val note: String
)

data class WorkoutSessionLog(
    val id: String,
    val dateYmd: String,
    val dayId: WorkoutDayId = WorkoutDayId.A1,
    val durationMin: Int,
    val totalVolumeKg: Int,
    val exercises: Map<String, ExerciseDraft>,
    val dayKey: String = dayId.name,
    val dayLabel: String = dayId.name
)

data class DailyBioLog(
    val waterMl: Int = 0,
    val proteinG: Int = 0,
    val creatineTaken: Boolean = false
)

data class YdsFlashcard(
    val id: String,
    val term: String,
    val turkish: String,
    val category: String,
    val example: String,
    val intervalDays: Int = 0,
    val easeFactor: Double = 2.5,
    val repetitions: Int = 0,
    val dueYmd: String = "2026-11-29"
)

data class YdsPassage(
    val num: Int,
    val weekHint: Int,
    val category: String,
    val topic: String,
    val wordCount: Int,
    val url: String,
    val keywords: List<String>,
    val text: String,
    val hardSentences: List<String>
)

data class RoadmapWeekItem(
    val week: Int,
    val phase: Int,
    val dateLabel: String,
    val embedded: String,
    val aiml: String,
    val cs: String,
    val readingPointer: String,
    val milestone: String? = null,
    val done: Boolean = false
)

data class FocusSessionLog(
    val id: String,
    val dateYmd: String,
    val title: String,
    val minutes: Int,
    val dndMode: DndFilterMode
)

data class AppState(
    val theme: ThemePref = ThemePref.SYSTEM,
    val defaultDndMode: DndFilterMode = DndFilterMode.ALARMS,
    val autoStartRestTimer: Boolean = true,
    val vibrateOnTimers: Boolean = true,
    val hasCompletedTutorial: Boolean = false,
    val scheduleTemplates: List<TimeWindowItem> = emptyList(),
    val completedWindowsByDate: Map<String, Map<String, Boolean>> = emptyMap(),
    val customExercises: List<ExerciseDef> = emptyList(),
    val activeDrafts: Map<WorkoutDayId, Map<String, ExerciseDraft>> = emptyMap(),
    val workoutHistory: List<WorkoutSessionLog> = emptyList(),
    val bioLogsByDate: Map<String, DailyBioLog> = emptyMap(),
    val ydsCards: List<YdsFlashcard> = emptyList(),
    val readPassages: Set<Int> = emptySet(),
    val roadmapWeeks: List<RoadmapWeekItem> = emptyList(),
    val focusHistory: List<FocusSessionLog> = emptyList(),
    val workoutDays: List<WorkoutDayPlan> = emptyList(),
    val programExercises: List<ExerciseDef> = emptyList(),
    val userCatalogExercises: List<CatalogExercise> = emptyList(),
    val activeDraftsByDay: Map<String, Map<String, ExerciseDraft>> = emptyMap()
)
