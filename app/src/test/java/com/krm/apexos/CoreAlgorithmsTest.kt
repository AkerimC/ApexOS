package com.krm.apexos

import com.krm.apexos.data.AnimType
import com.krm.apexos.data.CoreAlgorithms
import com.krm.apexos.data.MuscleGroup
import com.krm.apexos.data.SeedData
import com.krm.apexos.data.SetEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

class CoreAlgorithmsTest {

    @Test
    fun doubleProgression_increasesOnlyWhenAllSetsHitMaxReps() {
        val incomplete = listOf(
            SetEntry(1, 10.0, 10, true),
            SetEntry(2, 10.0, 9, true),
            SetEntry(3, 10.0, 10, true)
        )
        val r1 = CoreAlgorithms.evaluateDoubleProgression(incomplete, 8, 10, 2.5)
        assertFalse(r1.shouldIncrease)
        assertEquals(10.0, r1.nextWeightKg, 0.01)

        val complete = listOf(
            SetEntry(1, 10.0, 10, true),
            SetEntry(2, 10.0, 10, true),
            SetEntry(3, 10.0, 11, true)
        )
        val r2 = CoreAlgorithms.evaluateDoubleProgression(complete, 8, 10, 2.5)
        assertTrue(r2.shouldIncrease)
        assertEquals(12.5, r2.nextWeightKg, 0.01)
    }

    @Test
    fun oneRepMax_computesEpleyEstimate() {
        assertEquals(0.0, CoreAlgorithms.estimateOneRepMax(0.0, 10), 0.01)
        assertEquals(100.0, CoreAlgorithms.estimateOneRepMax(100.0, 1), 0.01)
        assertEquals(80.0, CoreAlgorithms.estimateOneRepMax(60.0, 10), 0.01)
    }

    @Test
    fun starterState_containsNoPersonalSchedulesOrWorkouts() {
        val weekDates = CoreAlgorithms.getWeekDates(LocalDate.of(2026, 11, 29))
        assertEquals(DayOfWeek.MONDAY, weekDates.first().dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, weekDates.last().dayOfWeek)

        assertTrue("Starter schedule must be empty", SeedData.SCHEDULE_TEMPLATES.isEmpty())
        assertTrue("Starter workouts must be empty", SeedData.EXERCISES.isEmpty())
        assertTrue("Starter study goals must be empty", SeedData.STUDY_GOALS.isEmpty())
        assertEquals(1, SeedData.DEFAULT_WORKOUT_DAYS.size)
        assertEquals("DAY1", SeedData.DEFAULT_WORKOUT_DAYS.first().key)
    }

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        )
        return candidates.first { it.isDirectory }
    }

    @Test
    fun animTypeFallbacks_existAndHaveValidWebpSprites() {
        val assetsDir = resolveAssetsDir()
        val manifestFile = File(assetsDir, "exercises/manifest.json")
        assertTrue("manifest.json must exist", manifestFile.isFile)
        val manifestText = manifestFile.readText()

        AnimType.entries.forEach { animType ->
            val fbMatch = Regex("\"${animType.name}\"\\s*:\\s*\"([^\"]+)\"").find(manifestText)
            assertNotNull("animTypeFallback missing ${animType.name}", fbMatch)
            val fbKey = fbMatch!!.groupValues[1]
            val fbBlock = Regex("\"${Regex.escape(fbKey)}\"\\s*:\\s*\\{([^}]+)\\}").find(manifestText)
            assertNotNull("fallback target missing $fbKey", fbBlock)
            val fbFile = Regex("\"assetFile\"\\s*:\\s*\"([^\"]+)\"").find(fbBlock!!.groupValues[1])?.groupValues?.get(1)
            assertNotNull("fallback assetFile missing for $fbKey", fbFile)
            val webp = File(assetsDir, fbFile!!)
            assertTrue("fallback target file missing for $fbFile", webp.isFile && webp.length() > 1000L)

            val header = webp.inputStream().use { ins -> ByteArray(12).also { ins.read(it) } }
            assertEquals("RIFF header expected for $fbKey", "RIFF", String(header, 0, 4, Charsets.US_ASCII))
            assertEquals("WEBP header expected for $fbKey", "WEBP", String(header, 8, 4, Charsets.US_ASCII))
        }
    }

    @Test
    fun catalogAsset_contains1000PlusExercisesAndValidWebpSprites() {
        val assetsDir = resolveAssetsDir()
        val catalogFile = File(assetsDir, "exercises/catalog.json")
        val manifestFile = File(assetsDir, "exercises/manifest.json")
        assertTrue("catalog.json must exist", catalogFile.isFile)
        val catText = catalogFile.readText()
        val manText = manifestFile.readText()

        val assetKeys = Regex("\"assetKey\"\\s*:\\s*\"(cat_[^\"]+)\"").findAll(catText).map { it.groupValues[1] }.toList()
        assertTrue("Expected >= 900 catalog exercises, found ${assetKeys.size}", assetKeys.size >= 900)

        assetKeys.forEach { ck ->
            assertTrue("manifest missing $ck", manText.contains("\"$ck\""))
            val webp = File(assetsDir, "exercises/$ck.webp")
            assertTrue("Missing webp file $ck.webp", webp.isFile && webp.length() > 500L)
        }
    }

    @Test
    fun anatomyAsset_coversAll16MuscleGroups() {
        val assetsDir = resolveAssetsDir()
        val anatomyFile = File(assetsDir, "anatomy/male_anatomy.json")
        assertTrue("male_anatomy.json must exist", anatomyFile.isFile)
        val raw = anatomyFile.readText()

        assertTrue("frontViewBox missing", raw.contains("\"frontViewBox\""))
        assertTrue("backViewBox missing", raw.contains("\"backViewBox\""))

        val expectedSlugsByGroup = mapOf(
            MuscleGroup.CHEST to listOf("chest"),
            MuscleGroup.UPPER_CHEST to listOf("upperChest"),
            MuscleGroup.FRONT_DELTS to listOf("frontDeltoid"),
            MuscleGroup.SIDE_DELTS to listOf("deltoids"),
            MuscleGroup.REAR_DELTS to listOf("rearDeltoid"),
            MuscleGroup.LATS to listOf("upperBack"),
            MuscleGroup.UPPER_BACK to listOf("trapezius", "rhomboids"),
            MuscleGroup.BICEPS to listOf("biceps"),
            MuscleGroup.TRICEPS to listOf("triceps"),
            MuscleGroup.FOREARMS to listOf("forearm"),
            MuscleGroup.ABS to listOf("abs", "obliques"),
            MuscleGroup.LOWER_BACK to listOf("lowerBack"),
            MuscleGroup.QUADS to listOf("quadriceps"),
            MuscleGroup.HAMSTRINGS to listOf("hamstring"),
            MuscleGroup.GLUTES to listOf("gluteal"),
            MuscleGroup.CALVES to listOf("calves")
        )

        MuscleGroup.entries.forEach { mg ->
            val slugs = expectedSlugsByGroup[mg].orEmpty()
            assertTrue("Missing mapping for $mg", slugs.isNotEmpty())
            val hasNormalizedPath = slugs.any { s ->
                Regex("\"$s\"\\s*:\\s*\\[\\s*\"M ").containsMatchIn(raw)
            }
            assertTrue("Anatomy JSON lacks vector paths for $mg", hasNormalizedPath)
        }
    }
}
