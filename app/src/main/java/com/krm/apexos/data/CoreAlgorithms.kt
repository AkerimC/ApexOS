package com.krm.apexos.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.roundToInt

data class ProgressionEvaluation(
    val shouldIncrease: Boolean,
    val nextWeightKg: Double,
    val reason: String
)

data class MonthGridCell(
    val date: LocalDate,
    val inCurrentMonth: Boolean
)

object CoreAlgorithms {

    fun estimateOneRepMax(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weightKg
        return ((weightKg * (1.0 + reps / 30.0)) * 10.0).roundToInt() / 10.0
    }

    fun evaluateDoubleProgression(
        sets: List<SetEntry>,
        minReps: Int,
        maxReps: Int,
        incrementKg: Double
    ): ProgressionEvaluation {
        val done = sets.filter { it.completed }
        if (sets.isEmpty() || done.size < sets.size) {
            return ProgressionEvaluation(
                shouldIncrease = false,
                nextWeightKg = sets.firstOrNull()?.weightKg ?: 0.0,
                reason = "Hedef $minReps–$maxReps tekrar aralığında tüm setleri tamamla."
            )
        }

        val topWeight = done.maxOf { it.weightKg }
        val allHitMax = done.all { it.reps >= maxReps }
        if (allHitMax) {
            val nextKg = ((topWeight + incrementKg) * 100.0).roundToInt() / 100.0
            return ProgressionEvaluation(
                shouldIncrease = true,
                nextWeightKg = nextKg,
                reason = "Tüm setler $maxReps+! Sonraki seans +$incrementKg kg ($nextKg kg) ile $minReps tekrara çık."
            )
        }

        val minDone = done.minOf { it.reps }
        return ProgressionEvaluation(
            shouldIncrease = false,
            nextWeightKg = topWeight,
            reason = "Kilo sabit ($topWeight kg). En düşük set $minDone tekrar; tüm setleri $maxReps yap."
        )
    }

    fun computeWeeklyMuscleSets(
        history: List<WorkoutSessionLog>,
        allExercises: List<ExerciseDef>,
        today: LocalDate,
        catalog: List<CatalogExercise> = emptyList()
    ): Map<MuscleGroup, Double> {
        val result = MuscleGroup.entries.associateWith { 0.0 }.toMutableMap()
        val exMap = allExercises.associateBy { it.id }
        val catMap = catalog.associateBy { it.id }
        val cutoff = today.minusDays(6)

        for (session in history) {
            val sDate = runCatching { LocalDate.parse(session.dateYmd) }.getOrNull() ?: continue
            if (sDate.isBefore(cutoff) || sDate.isAfter(today)) continue

            for ((exId, draft) in session.exercises) {
                val doneCount = draft.sets.count { it.completed }.toDouble()
                if (doneCount <= 0.0) continue
                val def = exMap[exId]
                val primary = def?.primaryMuscles ?: catMap[exId]?.primaryMuscles ?: emptyList()
                val secondary = def?.secondaryMuscles ?: catMap[exId]?.secondaryMuscles ?: emptyList()
                primary.forEach { m -> result[m] = (result[m] ?: 0.0) + doneCount }
                secondary.forEach { m -> result[m] = (result[m] ?: 0.0) + doneCount * 0.5 }
            }
        }
        return result
    }

    /** SM-2 Aralıklı Tekrar: quality = 1 (Unuttum), 3 (Zor), 4 (İyi), 5 (Çok Kolay) */
    fun gradeSm2Card(card: YdsFlashcard, quality: Int, today: LocalDate): YdsFlashcard {
        var reps = card.repetitions
        var interval = card.intervalDays

        if (quality < 3) {
            reps = 0
            interval = 1
        } else {
            interval = when (reps) {
                0 -> 1
                1 -> 4
                else -> (interval * card.easeFactor).roundToInt().coerceAtLeast(1)
            }
            reps += 1
        }

        val delta = 0.1 - (5 - quality) * (0.08 + (5 - quality) * 0.02)
        val newEase = (max(1.3, card.easeFactor + delta) * 100.0).roundToInt() / 100.0

        return card.copy(
            intervalDays = interval,
            easeFactor = newEase,
            repetitions = reps,
            dueYmd = today.plusDays(interval.toLong()).toString()
        )
    }

    fun getWeekDates(anchor: LocalDate): List<LocalDate> {
        val monday = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0L..6L).map { monday.plusDays(it) }
    }

    fun getMonthGrid(ym: YearMonth): List<MonthGridCell> {
        val first = ym.atDay(1)
        val leading = first.dayOfWeek.value - 1 // Monday=0 .. Sunday=6
        val start = first.minusDays(leading.toLong())
        return (0L..41L).map { offset ->
            val d = start.plusDays(offset)
            MonthGridCell(date = d, inCurrentMonth = d.month == ym.month && d.year == ym.year)
        }
    }
}
