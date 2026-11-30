package com.krm.apexos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.krm.apexos.data.ApexRepository
import com.krm.apexos.data.MainSection
import com.krm.apexos.ui.components.OnboardingTutorialDialog
import com.krm.apexos.ui.screens.FocusDndScreen
import com.krm.apexos.ui.screens.PlannerScreen
import com.krm.apexos.ui.screens.RoadmapYdsScreen
import com.krm.apexos.ui.screens.WorkoutScreen
import com.krm.apexos.ui.theme.ApexTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repo = ApexRepository.getInstance(applicationContext)

        setContent {
            val state by repo.state.collectAsState()
            var section by remember { mutableStateOf(MainSection.PLANNER) }
            var selectedWorkoutDayKey by remember {
                mutableStateOf(state.workoutDays.firstOrNull()?.key ?: "DAY1")
            }
            var focusTitle by remember { mutableStateOf("Derin Çalışma / Ders Odağı") }
            var showTutorialManual by remember { mutableStateOf(false) }

            ApexTheme(themePref = state.theme) {
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            MainSection.entries.forEach { sec ->
                                val icon = when (sec) {
                                    MainSection.PLANNER -> Icons.Default.DateRange
                                    MainSection.WORKOUT -> Icons.Default.PlayArrow
                                    MainSection.FOCUS -> Icons.Default.Lock
                                    MainSection.ROADMAP_YDS -> Icons.Default.Info
                                }
                                NavigationBarItem(
                                    selected = section == sec,
                                    onClick = { section = sec },
                                    icon = { Icon(icon, contentDescription = sec.label) },
                                    label = { Text(sec.label) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (section) {
                            MainSection.PLANNER -> PlannerScreen(
                                state = state,
                                onToggleCompleted = repo::toggleWindowCompleted,
                                onUpsertWindow = repo::upsertScheduleItem,
                                onDeleteWindow = repo::deleteScheduleItem,
                                onUpdateBio = repo::updateBioLog,
                                onStartFocusForWindow = { win ->
                                    focusTitle = win.title
                                    section = MainSection.FOCUS
                                },
                                onOpenWorkoutDay = { dayKey ->
                                    selectedWorkoutDayKey = dayKey
                                    section = MainSection.WORKOUT
                                },
                                onOpenTutorial = { showTutorialManual = true }
                            )

                            MainSection.WORKOUT -> WorkoutScreen(
                                selectedDayKey = selectedWorkoutDayKey,
                                onSelectDayKey = { selectedWorkoutDayKey = it },
                                state = state,
                                allExercises = repo.allExercises(state),
                                catalog = repo.fullCatalog(state),
                                onUpdateSet = repo::updateExerciseSet,
                                onAddSet = repo::addSetToExercise,
                                onUpdateNote = repo::updateExerciseNote,
                                onAddExerciseToDays = repo::addExerciseToDays,
                                onUpdateProgramExercise = repo::updateProgramExercise,
                                onRemoveProgramExercise = repo::removeProgramExercise,
                                onMoveProgramExercise = repo::moveProgramExercise,
                                onUpsertUserCatalogExercise = repo::upsertUserCatalogExercise,
                                onDeleteUserCatalogExercise = repo::deleteUserCatalogExercise,
                                onUpsertWorkoutDay = repo::upsertWorkoutDay,
                                onDeleteWorkoutDay = repo::deleteWorkoutDay,
                                onMoveWorkoutDay = repo::moveWorkoutDay,
                                onResetProgram = repo::resetWorkoutProgramToDefault,
                                onFinishWorkout = repo::finishWorkoutSession
                            )

                            MainSection.FOCUS -> FocusDndScreen(
                                focusTitle = focusTitle,
                                onChangeFocusTitle = { focusTitle = it },
                                state = state,
                                onUpdateSettings = { autoRest, vib ->
                                    repo.updateSettings(autoStartRestTimer = autoRest, vibrateOnTimers = vib)
                                }
                            )

                            MainSection.ROADMAP_YDS -> RoadmapYdsScreen(
                                state = state,
                                passages = repo.ydsPassages,
                                onReviewCard = repo::reviewYdsCard,
                                onAddCard = repo::addYdsCard,
                                onTogglePassageRead = repo::togglePassageRead,
                                onToggleWeek = repo::toggleRoadmapWeek,
                                onAddRoadmapItem = repo::addRoadmapItem,
                                onDeleteRoadmapItem = repo::deleteRoadmapItem,
                                onUpdateTheme = { repo.updateSettings(theme = it) },
                                onExportJson = repo::exportJson,
                                onImportJson = repo::importJson,
                                onResetAll = repo::resetAll,
                                onOpenTutorial = { showTutorialManual = true }
                            )
                        }
                    }

                    if (!state.hasCompletedTutorial || showTutorialManual) {
                        OnboardingTutorialDialog(
                            onFinish = {
                                repo.markTutorialCompleted()
                                showTutorialManual = false
                            }
                        )
                    }
                }
            }
        }
    }
}
