package com.krm.apexos.data

object SeedData {

    val DEFAULT_WORKOUT_DAYS: List<WorkoutDayPlan> = listOf(
        WorkoutDayPlan(
            key = "DAY1",
            shortLabel = "Gün 1",
            title = "Antrenman Günü 1",
            subtitle = "Kütüphaneden hareket ekle veya 'Günler' ile kendi programını kur",
            order = 0
        )
    )

    val EXERCISES: List<ExerciseDef> = emptyList()

    val SCHEDULE_TEMPLATES: List<TimeWindowItem> = emptyList()

    val STUDY_GOALS: List<StudyGoalItem> = emptyList()
}
