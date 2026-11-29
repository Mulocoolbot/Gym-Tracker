package com.mulocoolbot.gymtracker.blackbox

import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.mulocoolbot.gymtracker.data.auth.AuthEntryMode
import com.mulocoolbot.gymtracker.data.auth.AuthSession
import com.mulocoolbot.gymtracker.data.auth.SessionPreferences
import com.mulocoolbot.gymtracker.data.backup.GymBackupManager
import com.mulocoolbot.gymtracker.data.local.ExerciseHistoryEntity
import com.mulocoolbot.gymtracker.data.local.UserProfileEntity
import com.mulocoolbot.gymtracker.data.local.WorkoutPlanEntity
import com.mulocoolbot.gymtracker.data.local.WorkoutSessionEntity
import com.mulocoolbot.gymtracker.data.local.WorkoutSetEntity
import com.mulocoolbot.gymtracker.data.repository.GymRepository
import com.mulocoolbot.gymtracker.platform.AuthBridge
import com.mulocoolbot.gymtracker.platform.LiveIslandActionDispatcher
import com.mulocoolbot.gymtracker.platform.LiveIslandActionHandler
import com.mulocoolbot.gymtracker.platform.configureGymDatabaseBuilder
import com.mulocoolbot.gymtracker.platform.createAuthPreferencesDataStore
import com.mulocoolbot.gymtracker.platform.createLiveIslandController
import com.mulocoolbot.gymtracker.platform.createTestDatabaseBuilder
import com.mulocoolbot.gymtracker.platform.createTestDatabasePath
import com.mulocoolbot.gymtracker.platform.createTestPreferencesPath
import com.mulocoolbot.gymtracker.platform.writeRawBytesToPath
import com.mulocoolbot.gymtracker.timer.RestTimerController
import com.mulocoolbot.gymtracker.timer.WorkoutLiveIslandState
import com.mulocoolbot.gymtracker.timer.reconcileAt
import com.mulocoolbot.gymtracker.ui.auth.AppStartDestination
import com.mulocoolbot.gymtracker.ui.auth.AuthOnboardingViewModel
import com.mulocoolbot.gymtracker.ui.home.HomeViewModel
import com.mulocoolbot.gymtracker.ui.intro.MFitOpeningIntroTimeline
import com.mulocoolbot.gymtracker.ui.navigation.BottomNavTab
import com.mulocoolbot.gymtracker.ui.plan.WorkoutPlanViewModel
import com.mulocoolbot.gymtracker.ui.stats.HeatmapOrientation
import com.mulocoolbot.gymtracker.ui.stats.MuscleRegion
import com.mulocoolbot.gymtracker.ui.stats.StatsUiState
import com.mulocoolbot.gymtracker.ui.stats.StatsViewModel
import com.mulocoolbot.gymtracker.ui.tutorial.MFitTutorialSteps
import com.mulocoolbot.gymtracker.ui.tutorial.TutorialController
import com.mulocoolbot.gymtracker.ui.tutorial.TutorialPreviewData
import com.mulocoolbot.gymtracker.ui.tutorial.computeTutorialConnector
import com.mulocoolbot.gymtracker.ui.tutorial.computeTutorialOverlayLayout
import com.mulocoolbot.gymtracker.ui.workout.WorkoutUiState
import com.mulocoolbot.gymtracker.ui.workout.WorkoutViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class Sprint15BlackBoxTestSuite {

    private lateinit var testDispatcher: TestDispatcher

    private val stubAuthBridge = object : AuthBridge {
        override val isCloudAuthConfigured: Boolean = false
        override val isGoogleSignInSupported: Boolean = false
        override fun syncEmailCredentials(email: String, password: String, isRegister: Boolean) = Unit
        override suspend fun deliverOtp(email: String, otpCode: String) = Unit
    }

    @BeforeTest
    fun setUp() {
        testDispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        LiveIslandActionDispatcher.bind(null)
        RestTimerController.instance.dismissOrSkip()
        Dispatchers.resetMain()
    }

    @Test
    fun tc_s15_01_cold_start_clean_install_and_post_intro_routing() = runTest(testDispatcher) {
        assertEquals(2850L, MFitOpeningIntroTimeline.TOTAL_DURATION_MS)
        assertEquals(0f, MFitOpeningIntroTimeline.computeGravityDropProgress(0L, 120L, 420L))
        assertEquals(1f, MFitOpeningIntroTimeline.computeGravityDropProgress(420L, 120L, 420L))
        assertTrue(MFitOpeningIntroTimeline.computeImpactSquash(530L, 420L) > 0f)
        assertEquals(1f, MFitOpeningIntroTimeline.computeRodProgress(1300L))
        assertEquals(1f, MFitOpeningIntroTimeline.computeTextRevealProgress(2250L))

        val dbPath = createTestDatabasePath("s15_01_clean_install.db")
        val prefsPath = createTestPreferencesPath("s15_01_clean_install.preferences_pb")
        val db = configureGymDatabaseBuilder(
            createTestDatabaseBuilder(dbPath),
            queryContext = StandardTestDispatcher(testDispatcher.scheduler)
        )
        val viewModelStore = ViewModelStore()
        try {
            val dataStore = createAuthPreferencesDataStore { prefsPath }
            val sessionPrefs = SessionPreferences(dataStore)
            val repository = GymRepository(dao = db.gymDao(), sessionPreferences = sessionPrefs)

            val authVm = ViewModelProvider.create(
                store = viewModelStore,
                factory = viewModelFactory {
                    initializer { AuthOnboardingViewModel(repository = repository, authBridge = stubAuthBridge) }
                }
            )["s15_01_auth", AuthOnboardingViewModel::class]

            val openingState = authVm.uiState.first { !it.isLoading }
            assertTrue(openingState.isOpeningPlaying)

            authVm.onOpeningAnimationFinished()
            val welcomeState = authVm.uiState.first { !it.isOpeningPlaying }
            assertEquals(AppStartDestination.WELCOME, welcomeState.destination)

            authVm.onBeginFromWelcome()
            val signInState = authVm.uiState.first { it.destination == AppStartDestination.SIGN_IN }
            assertEquals(AppStartDestination.SIGN_IN, signInState.destination)

            authVm.requestEmailOtp("clean.install@mfit.app", currentMillis = 1_700_000_000_000L)
            val otp = authVm.lastGeneratedOtpCode
            assertNotNull(otp)
            assertEquals(6, otp.length)

            authVm.verifyEmailOtp(otp, currentMillis = 1_700_000_010_000L)
            val profileSetupState = authVm.uiState.first { it.destination == AppStartDestination.PROFILE_SETUP }
            assertTrue(profileSetupState.authSession.isAuthenticated)

            authVm.onSubmitProfile(
                name = "Rama",
                birthDateMillis = 946684800000L,
                weightKgInput = "74",
                heightCmInput = "176"
            )
            val mainHomeState = authVm.uiState.first {
                it.destination == AppStartDestination.MAIN_HOME && it.userProfile != null
            }
            assertNotNull(mainHomeState.userProfile)
            assertTrue(mainHomeState.authSession.isProfileCompleted)
            assertTrue(mainHomeState.authSession.shouldShowTutorial)

            val timer = RestTimerController()
            val homeVm = ViewModelProvider.create(viewModelStore, HomeViewModel.factory(repository))[HomeViewModel::class]
            val planVm = ViewModelProvider.create(viewModelStore, WorkoutPlanViewModel.factory(repository))[WorkoutPlanViewModel::class]
            val workoutVm = ViewModelProvider.create(viewModelStore, WorkoutViewModel.factory(repository, timer))[WorkoutViewModel::class]
            val statsVm = ViewModelProvider.create(viewModelStore, StatsViewModel.factory(repository))[StatsViewModel::class]

            assertNotNull(homeVm.uiState.first())
            assertNotNull(planVm.uiState.first())
            assertNotNull(workoutVm.uiState.first())
            assertNotNull(statsVm.uiState.first())
        } finally {
            viewModelStore.clear()
            testDispatcher.scheduler.runCurrent()
            db.close()
        }
    }

    @Test
    fun tc_s15_02_relaunch_and_legacy_v200_upgrade_without_db_or_datastore_crash() = runTest(testDispatcher) {
        val dbPath = createTestDatabasePath("s15_02_legacy_v200.db")
        val legacyConn = BundledSQLiteDriver().open(dbPath)
        try {
            legacyConn.execSQL("PRAGMA user_version = 1")
            legacyConn.execSQL(
                "CREATE TABLE IF NOT EXISTS `user_profile` (`uid` TEXT NOT NULL, `name` TEXT NOT NULL, `birthDateMillis` INTEGER NOT NULL, `heightCm` REAL NOT NULL, `weightKg` REAL NOT NULL, `currentStreak` INTEGER NOT NULL, `consecutiveMissed` INTEGER NOT NULL, `lastWorkoutEpochDay` INTEGER, `isGoogleLinked` INTEGER NOT NULL, `isEmailLinked` INTEGER NOT NULL, PRIMARY KEY(`uid`))"
            )
            legacyConn.execSQL(
                "CREATE TABLE IF NOT EXISTS `workout_plan` (`dayOfWeek` INTEGER NOT NULL, `isRestDay` INTEGER NOT NULL, `planName` TEXT NOT NULL, PRIMARY KEY(`dayOfWeek`))"
            )
            legacyConn.execSQL(
                "CREATE TABLE IF NOT EXISTS `exercise_history` (`normalizedName` TEXT NOT NULL, `muscleGroup` TEXT NOT NULL, `lastUsedMillis` INTEGER NOT NULL, PRIMARY KEY(`normalizedName`))"
            )
            legacyConn.execSQL(
                "CREATE TABLE IF NOT EXISTS `workout_session` (`sessionId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dateEpochDay` INTEGER NOT NULL, `planName` TEXT NOT NULL, `startTimeMillis` INTEGER NOT NULL, `endTimeMillis` INTEGER, `caloriesBurned` INTEGER NOT NULL)"
            )
            legacyConn.execSQL(
                "CREATE TABLE IF NOT EXISTS `workout_set` (`setId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` INTEGER NOT NULL, `exerciseName` TEXT NOT NULL, `setType` TEXT NOT NULL, `setOrder` INTEGER NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, `e1rm` REAL NOT NULL, `timestampMillis` INTEGER NOT NULL, FOREIGN KEY(`sessionId`) REFERENCES `workout_session`(`sessionId`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            legacyConn.execSQL(
                "INSERT INTO `user_profile` VALUES ('legacy-v200', 'Sinta', 946684800000, 165.0, 58.0, 6, 0, 20000, 0, 1)"
            )
            legacyConn.execSQL("INSERT INTO `workout_plan` VALUES (1, 0, 'Upper Body')")
            legacyConn.execSQL(
                "INSERT INTO `workout_session` VALUES (10, 20000, 'Upper Body', 1700000000000, 1700003600000, 240)"
            )
        } finally {
            legacyConn.close()
        }

        val prefsPath = createTestPreferencesPath("s15_02_relaunch.preferences_pb")
        val initialStore = createAuthPreferencesDataStore { prefsPath }
        val duplicateStore = createAuthPreferencesDataStore { prefsPath }
        assertSame(initialStore, duplicateStore)

        val legacySessionPrefs = SessionPreferences(initialStore)
        legacySessionPrefs.signInWithEmail("sinta@mfit.app", AuthEntryMode.SIGN_IN)
        legacySessionPrefs.markProfileCompleted(true)
        legacySessionPrefs.markTutorialCompleted()

        val corruptPath = createTestPreferencesPath("s15_02_corrupt.preferences_pb")
        writeRawBytesToPath(corruptPath, byteArrayOf(0xAA.toByte(), 0x00, 0xFE.toByte(), 0x19))
        val recoveredStore = createAuthPreferencesDataStore { corruptPath }
        val recoveredSession = SessionPreferences(recoveredStore).authSessionFlow.first()
        assertFalse(recoveredSession.isAuthenticated)

        val migratedDb = configureGymDatabaseBuilder(
            createTestDatabaseBuilder(dbPath),
            queryContext = StandardTestDispatcher(testDispatcher.scheduler)
        )
        val viewModelStore = ViewModelStore()
        try {
            val migratedProfile = migratedDb.gymDao().getUserProfile()
            assertNotNull(migratedProfile)
            assertEquals("Sinta", migratedProfile.name)
            assertTrue(migratedDb.gymDao().getWorkoutPlans().any { it.dayOfWeek == 1 && it.planName == "Upper Body" })

            val relaunchStore = createAuthPreferencesDataStore { prefsPath }
            assertSame(initialStore, relaunchStore)
            val relaunchRepo = GymRepository(
                dao = migratedDb.gymDao(),
                sessionPreferences = SessionPreferences(relaunchStore)
            )
            val relaunchAuthVm = ViewModelProvider.create(
                store = viewModelStore,
                factory = viewModelFactory {
                    initializer { AuthOnboardingViewModel(repository = relaunchRepo, authBridge = stubAuthBridge) }
                }
            )["s15_02_relaunch", AuthOnboardingViewModel::class]

            relaunchAuthVm.onOpeningAnimationFinished()
            val relaunchedState = relaunchAuthVm.uiState.first {
                !it.isLoading && !it.isOpeningPlaying && it.userProfile != null
            }
            assertEquals(AppStartDestination.MAIN_HOME, relaunchedState.destination)
            assertEquals("Sinta", relaunchedState.userProfile?.name)
        } finally {
            viewModelStore.clear()
            testDispatcher.scheduler.runCurrent()
            migratedDb.close()
        }
    }

    @Test
    fun tc_s15_03_release_r8_room_datastore_and_json_backup_roundtrip() = runTest(testDispatcher) {
        val sourceDbPath = createTestDatabasePath("s15_03_source.db")
        val targetDbPath = createTestDatabasePath("s15_03_target.db")
        val sourcePrefsPath = createTestPreferencesPath("s15_03_source.preferences_pb")
        val targetPrefsPath = createTestPreferencesPath("s15_03_target.preferences_pb")

        val sourceDb = configureGymDatabaseBuilder(
            createTestDatabaseBuilder(sourceDbPath),
            queryContext = StandardTestDispatcher(testDispatcher.scheduler)
        )
        val targetDb = configureGymDatabaseBuilder(
            createTestDatabaseBuilder(targetDbPath),
            queryContext = StandardTestDispatcher(testDispatcher.scheduler)
        )
        try {
            val sourceDao = sourceDb.gymDao()
            sourceDao.upsertUserProfile(
                UserProfileEntity(
                    uid = "r8-u1",
                    name = "Dimas",
                    birthDateMillis = 946684800000L,
                    heightCm = 178.0,
                    weightKg = 76.5,
                    currentStreak = 3,
                    consecutiveMissed = 0,
                    lastWorkoutEpochDay = 20_849L,
                    isGoogleLinked = false,
                    isEmailLinked = true
                )
            )
            sourceDao.upsertWorkoutPlans(
                listOf(
                    WorkoutPlanEntity(dayOfWeek = 1, isRestDay = false, planName = "Push Day"),
                    WorkoutPlanEntity(dayOfWeek = 3, isRestDay = false, planName = "Pull Day")
                )
            )
            sourceDao.upsertExerciseHistory(
                ExerciseHistoryEntity(
                    normalizedName = "Bench Press",
                    muscleGroup = "CHEST",
                    lastUsedMillis = 1_700_000_000_000L
                )
            )
            val sessionId = sourceDao.insertSession(
                WorkoutSessionEntity(
                    dateEpochDay = 20_849L,
                    planName = "Push Day",
                    startTimeMillis = 1_700_000_000_000L,
                    endTimeMillis = 1_700_003_600_000L,
                    caloriesBurned = 265
                )
            )
            sourceDao.insertSet(
                WorkoutSetEntity(
                    sessionId = sessionId,
                    exerciseName = "Bench Press",
                    setType = "NORMAL",
                    setOrder = 1,
                    weightKg = 80.0,
                    reps = 8,
                    e1rm = 101.3,
                    timestampMillis = 1_700_000_600_000L
                )
            )

            val sourceRepo = GymRepository(
                dao = sourceDao,
                sessionPreferences = SessionPreferences(createAuthPreferencesDataStore { sourcePrefsPath })
            )
            val exportedJson = sourceRepo.exportBackupJson()
            assertTrue(exportedJson.contains("Dimas"))
            assertTrue(exportedJson.contains("Bench Press"))

            val parsedPayload = GymBackupManager.validateBackupJson(exportedJson)
            assertNotNull(parsedPayload)
            assertEquals(1, parsedPayload.schemaVersion)
            assertEquals(1, parsedPayload.workoutSessions.size)
            assertEquals(1, parsedPayload.workoutSets.size)

            val targetRepo = GymRepository(
                dao = targetDb.gymDao(),
                sessionPreferences = SessionPreferences(createAuthPreferencesDataStore { targetPrefsPath })
            )
            assertTrue(targetRepo.importBackupJson(exportedJson))

            val restoredProfile = targetDb.gymDao().getUserProfile()
            assertNotNull(restoredProfile)
            assertEquals("Dimas", restoredProfile.name)
            assertEquals(2, targetDb.gymDao().getWorkoutPlans().size)
            assertEquals(1, targetDb.gymDao().getExerciseHistory().size)
            assertEquals(1, targetDb.gymDao().getAllSets().size)
        } finally {
            testDispatcher.scheduler.runCurrent()
            sourceDb.close()
            targetDb.close()
        }
    }

    @Test
    fun tc_s15_04_ios_and_shared_startup_paths_and_live_island_lifecycle() = runTest(testDispatcher) {
        val dbPath = createTestDatabasePath("s15_04_ios_shared.db")
        val prefsPath = createTestPreferencesPath("s15_04_ios_shared.preferences_pb")
        val db = configureGymDatabaseBuilder(
            createTestDatabaseBuilder(dbPath),
            queryContext = StandardTestDispatcher(testDispatcher.scheduler)
        )
        val viewModelStore = ViewModelStore()
        try {
            val store1 = createAuthPreferencesDataStore { prefsPath }
            val store2 = createAuthPreferencesDataStore { prefsPath }
            assertSame(store1, store2)

            val repository = GymRepository(
                dao = db.gymDao(),
                sessionPreferences = SessionPreferences(store1)
            )
            val authVm = ViewModelProvider.create(
                store = viewModelStore,
                factory = viewModelFactory {
                    initializer { AuthOnboardingViewModel(repository = repository, authBridge = stubAuthBridge) }
                }
            )["s15_04_auth", AuthOnboardingViewModel::class]

            authVm.onOpeningAnimationFinished()
            assertEquals(AppStartDestination.WELCOME, authVm.uiState.first { !it.isOpeningPlaying }.destination)

            authVm.onContinueOffline()
            val offlineProfileStep = authVm.uiState.first {
                it.authSession.isOfflineMode && it.destination == AppStartDestination.PROFILE_SETUP
            }
            assertTrue(offlineProfileStep.authSession.isOfflineMode)

            authVm.onSubmitProfile(
                name = "iOS Offline User",
                birthDateMillis = 946684800000L,
                weightKgInput = "70",
                heightCmInput = "175"
            )
            val homeState = authVm.uiState.first {
                it.destination == AppStartDestination.MAIN_HOME && it.userProfile != null
            }
            assertEquals("iOS Offline User", homeState.userProfile?.name)

            var stopTimerCalled = false
            var stopWorkoutCalled = false
            LiveIslandActionDispatcher.bind(
                object : LiveIslandActionHandler {
                    override fun onStopRestTimerFromIsland() {
                        stopTimerCalled = true
                    }

                    override fun onStopWorkoutFromIsland() {
                        stopWorkoutCalled = true
                    }
                }
            )

            val island = createLiveIslandController()
            island.syncState(WorkoutLiveIslandState.Inactive)
            island.syncState(WorkoutLiveIslandState.WorkoutOngoing(label = "Push Day"))

            val restState = WorkoutLiveIslandState.RestTimerActive(
                endEpochMs = 2_000_000L,
                totalSeconds = 120
            )
            island.syncState(restState)
            val expiredState = restState.reconcileAt(nowEpochMs = 2_000_500L)
            assertTrue(expiredState is WorkoutLiveIslandState.WorkoutOngoing)
            island.syncState(expiredState)

            LiveIslandActionDispatcher.onStopRestTimerFromIsland()
            LiveIslandActionDispatcher.onStopWorkoutFromIsland()
            assertTrue(stopTimerCalled)
            assertTrue(stopWorkoutCalled)

            island.syncState(WorkoutLiveIslandState.Inactive)
        } finally {
            viewModelStore.clear()
            testDispatcher.scheduler.runCurrent()
            db.close()
        }
    }

    @Test
    fun tc_s15_05_core_features_regression_tutorial_workout_timer_island_and_heatmap() = runTest(testDispatcher) {
        assertEquals(10, MFitTutorialSteps.size)
        val zeroFrame = computeTutorialOverlayLayout(
            containerWidth = 0f,
            containerHeight = 0f,
            targetRect = Rect(40f, 300f, 500f, 450f),
            cardHeightPx = 516f,
            topSafeInsetPx = 120f,
            bottomSafeInsetPx = 64f,
            padPx = 18f,
            maxCornerPx = 84f,
            connectorGapPx = 60f,
            edgeMarginPx = 42f,
            cardHorizontalMarginPx = 60f,
            cardAnchorInsetPx = 84f,
            minConnectorGapPx = 12f
        )
        assertFalse(zeroFrame.hasSpotlight)

        val narrowConnector = computeTutorialConnector(
            spotlightRect = Rect(10f, 100f, 110f, 200f),
            hasSpotlight = true,
            placeCardBelow = true,
            cardTopPx = 220f,
            cardHeightPx = 200f,
            cardLeftPx = 60f,
            cardRightPx = 61f,
            cardAnchorInsetPx = 84f,
            minConnectorGapPx = 12f
        )
        assertEquals(60.5f, narrowConnector.cardAnchor.x)

        val tutorialController = TutorialController(MFitTutorialSteps)
        val activeSession = AuthSession(
            uid = "u15",
            isEmailLinked = true,
            isProfileCompleted = true,
            shouldShowTutorial = true,
            hasCompletedTutorial = false
        )
        assertTrue(tutorialController.resolveUiState(activeSession).showNextButton)
        repeat(MFitTutorialSteps.lastIndex) { tutorialController.onNext() }
        val finalTutorialUi = tutorialController.resolveUiState(activeSession)
        assertTrue(finalTutorialUi.showDoneButton)
        assertTrue(TutorialPreviewData.resolveStatsUiState(StatsUiState(), finalTutorialUi).hasStatisticsData)

        var tutorialDonePersisted = false
        var finalNavTab: BottomNavTab? = null
        tutorialController.onDone(
            onPersistCompleted = { tutorialDonePersisted = true },
            onNavigateHome = { finalNavTab = BottomNavTab.HOME }
        )
        assertTrue(tutorialDonePersisted)
        assertEquals(BottomNavTab.HOME, finalNavTab)
        assertFalse(tutorialController.resolveUiState(activeSession).isActive)

        val dbPath = createTestDatabasePath("s15_05_regression.db")
        val prefsPath = createTestPreferencesPath("s15_05_regression.preferences_pb")
        val db = configureGymDatabaseBuilder(
            createTestDatabaseBuilder(dbPath),
            queryContext = StandardTestDispatcher(testDispatcher.scheduler)
        )
        val viewModelStore = ViewModelStore()
        try {
            val repo = GymRepository(
                dao = db.gymDao(),
                sessionPreferences = SessionPreferences(createAuthPreferencesDataStore { prefsPath })
            )
            repo.saveWeeklyWorkoutPlan((0..6).associateWith { "Push Day" })

            val timer = RestTimerController()
            val island = createLiveIslandController()
            val workoutVm = ViewModelProvider.create(
                store = viewModelStore,
                factory = viewModelFactory {
                    initializer {
                        WorkoutViewModel(repository = repo, timerController = timer, todayEpochDay = 20_850L)
                    }
                }
            )[WorkoutViewModel::class]
            val statsVm = ViewModelProvider.create(viewModelStore, StatsViewModel.factory(repo))[StatsViewModel::class]

            workoutVm.startWorkout(currentMillis = 1_700_000_000_000L)
            assertTrue(workoutVm.uiState.first { it.isWorkoutActive }.isWorkoutActive)
            island.syncState(workoutVm.liveIslandState.first())

            workoutVm.updateExerciseInput("Bench Press")
            workoutVm.selectMuscleGroup("CHEST")
            workoutVm.selectSetType(WorkoutUiState.SET_TYPE_NORMAL)
            workoutVm.updateWeightInput("80")
            workoutVm.updateRepsInput("8")

            var triggeredDurationMs = 0L
            workoutVm.addSet { durationMs, _ -> triggeredDurationMs = durationMs }
            assertEquals(120_000L, triggeredDurationMs)
            assertEquals(1, workoutVm.uiState.first { it.activeSessionSets.size == 1 }.activeSessionSets.size)
            assertTrue(workoutVm.liveIslandState.first { it is WorkoutLiveIslandState.RestTimerActive } is WorkoutLiveIslandState.RestTimerActive)

            var adjustedSeconds = 0
            workoutVm.adjustRestTimer(15) { delta -> adjustedSeconds = delta }
            assertEquals(15, adjustedSeconds)

            var timerStopped = false
            workoutVm.onStopRestTimerFromIsland { timerStopped = true }
            assertTrue(timerStopped)
            assertTrue(workoutVm.liveIslandState.first { it is WorkoutLiveIslandState.WorkoutOngoing } is WorkoutLiveIslandState.WorkoutOngoing)

            workoutVm.confirmFinishWorkout()
            island.syncState(WorkoutLiveIslandState.Inactive)
            assertFalse(workoutVm.uiState.first { !it.isWorkoutActive }.isWorkoutActive)

            val persistedSets = db.gymDao().observeAllSets().first { it.isNotEmpty() }
            assertEquals(1, persistedSets.size)
            assertEquals("Bench Press", persistedSets.first().exerciseName)

            val populatedStats = statsVm.uiState.first { it.hasStatisticsData }
            assertTrue((populatedStats.muscleVolumes["CHEST"]?.weeklySets ?: 0) >= 1)
            assertTrue(MuscleRegion.CHEST in populatedStats.trainedMuscles)

            statsVm.switchHeatmapOrientation(HeatmapOrientation.BACK)
            statsVm.selectMuscleRegion("TRICEPS")
            val backHeatmapState = statsVm.uiState.first {
                it.heatmapOrientation == HeatmapOrientation.BACK && it.selectedMuscleId == "TRICEPS"
            }
            assertEquals(HeatmapOrientation.BACK, backHeatmapState.heatmapOrientation)
            assertEquals("TRICEPS", backHeatmapState.selectedMuscleId)
        } finally {
            viewModelStore.clear()
            testDispatcher.scheduler.runCurrent()
            db.close()
        }
    }
}
