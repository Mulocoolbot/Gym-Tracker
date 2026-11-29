package com.mulocoolbot.gymtracker.bugfix

import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.mulocoolbot.gymtracker.data.auth.AuthEntryMode
import com.mulocoolbot.gymtracker.data.auth.SessionPreferences
import com.mulocoolbot.gymtracker.data.local.WorkoutPlanEntity
import com.mulocoolbot.gymtracker.data.local.WorkoutSessionEntity
import com.mulocoolbot.gymtracker.data.local.WorkoutSetEntity
import com.mulocoolbot.gymtracker.data.repository.GymRepository
import com.mulocoolbot.gymtracker.platform.AuthBridge
import com.mulocoolbot.gymtracker.platform.configureGymDatabaseBuilder
import com.mulocoolbot.gymtracker.platform.createAuthPreferencesDataStore
import com.mulocoolbot.gymtracker.platform.createLiveIslandController
import com.mulocoolbot.gymtracker.platform.createTestDatabaseBuilder
import com.mulocoolbot.gymtracker.platform.createTestDatabasePath
import com.mulocoolbot.gymtracker.platform.createTestPreferencesPath
import com.mulocoolbot.gymtracker.platform.writeRawBytesToPath
import com.mulocoolbot.gymtracker.timer.RestTimerController
import com.mulocoolbot.gymtracker.timer.WorkoutLiveIslandState
import com.mulocoolbot.gymtracker.ui.auth.AppStartDestination
import com.mulocoolbot.gymtracker.ui.auth.AuthOnboardingViewModel
import com.mulocoolbot.gymtracker.ui.home.HomeViewModel
import com.mulocoolbot.gymtracker.ui.navigation.BottomNavTab
import com.mulocoolbot.gymtracker.ui.plan.WorkoutPlanViewModel
import com.mulocoolbot.gymtracker.ui.stats.StatsViewModel
import com.mulocoolbot.gymtracker.ui.tutorial.MFitTutorialSteps
import com.mulocoolbot.gymtracker.ui.tutorial.TutorialController
import com.mulocoolbot.gymtracker.ui.tutorial.computeTutorialConnector
import com.mulocoolbot.gymtracker.ui.tutorial.computeTutorialOverlayLayout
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class StartupAndPostIntroCrashReproductionTest {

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
        RestTimerController.instance.dismissOrSkip()
        Dispatchers.resetMain()
    }

    @Test
    fun repeatedDataStoreInitOnSamePath_returnsSingletonAndRecoversCorruptFile() = runTest(testDispatcher) {
        val sharedPath = createTestPreferencesPath("singleton_prefs.preferences_pb")
        val firstStore = createAuthPreferencesDataStore { sharedPath }
        val secondStore = createAuthPreferencesDataStore { sharedPath }
        assertSame(firstStore, secondStore)

        val prefsA = SessionPreferences(firstStore)
        val prefsB = SessionPreferences(secondStore)
        listOf(
            async { prefsA.signInWithEmail("alex@mfit.app", AuthEntryMode.SIGN_IN) },
            async { prefsB.updateRestTimerDurations(45, 90, 150) }
        ).awaitAll()

        val session = prefsB.authSessionFlow.first()
        assertTrue(session.isAuthenticated)
        assertEquals("alex@mfit.app", session.userEmail)
        val restPrefs = prefsA.restTimerPreferencesFlow.first()
        assertEquals(90, restPrefs.normalSeconds)

        val corruptPath = createTestPreferencesPath("corrupt_prefs.preferences_pb")
        writeRawBytesToPath(corruptPath, byteArrayOf(0xFF.toByte(), 0x00, 0x7F, 0x13))
        val recoveredStore = createAuthPreferencesDataStore { corruptPath }
        val recoveredPrefs = SessionPreferences(recoveredStore)
        val recoveredSession = recoveredPrefs.authSessionFlow.first()
        assertFalse(recoveredSession.isAuthenticated)
        assertFalse(recoveredSession.isProfileCompleted)
    }

    @Test
    fun roomKmpInitAndLegacyV1Migration_readsAndWritesWithoutIntegrityCrash() = runTest(testDispatcher) {
        val dbPath = createTestDatabasePath("legacy_v1_upgrade.db")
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
                "INSERT INTO `user_profile` VALUES ('legacy-u1', 'Budi', 946684800000, 175.0, 72.0, 4, 0, 20000, 0, 1)"
            )
            legacyConn.execSQL(
                "INSERT INTO `workout_plan` VALUES (1, 0, 'Push Day')"
            )
        } finally {
            legacyConn.close()
        }

        val db = configureGymDatabaseBuilder(
            createTestDatabaseBuilder(dbPath),
            queryContext = StandardTestDispatcher(testDispatcher.scheduler)
        )
        try {
            val dao = db.gymDao()
            val migratedProfile = dao.getUserProfile()
            assertNotNull(migratedProfile)
            assertEquals("Budi", migratedProfile.name)
            assertEquals(4, migratedProfile.currentStreak)

            val plans = dao.getWorkoutPlans()
            assertTrue(plans.any { it.dayOfWeek == 1 && it.planName == "Push Day" })

            val sessionId = dao.insertSession(
                WorkoutSessionEntity(
                    dateEpochDay = 20_001L,
                    planName = "Push Day",
                    startTimeMillis = 1_000L,
                    endTimeMillis = 601_000L,
                    caloriesBurned = 180
                )
            )
            assertTrue(sessionId > 0L)
            dao.insertSet(
                WorkoutSetEntity(
                    sessionId = sessionId,
                    exerciseName = "Bench Press",
                    setType = "NORMAL",
                    setOrder = 1,
                    weightKg = 80.0,
                    reps = 8,
                    e1rm = 101.3,
                    timestampMillis = 2_000L
                )
            )
            val persistedSets = dao.getAllSets()
            assertEquals(1, persistedSets.size)
            assertEquals("Bench Press", persistedSets.first().exerciseName)
        } finally {
            testDispatcher.scheduler.runCurrent()
            db.close()
        }
    }

    @Test
    fun postIntroTransition_introToAuthToMainHome_andReopenDirectToMainHome() = runTest(testDispatcher) {
        val dbPath = createTestDatabasePath("startup_flow.db")
        val prefsPath = createTestPreferencesPath("startup_flow.preferences_pb")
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
                    initializer {
                        AuthOnboardingViewModel(repository = repository, authBridge = stubAuthBridge)
                    }
                }
            )["auth_initial", AuthOnboardingViewModel::class]
            val initial = authVm.uiState.first { !it.isLoading }
            assertTrue(initial.isOpeningPlaying)

            authVm.onOpeningAnimationFinished()
            val afterIntro = authVm.uiState.first { !it.isOpeningPlaying }
            assertEquals(AppStartDestination.WELCOME, afterIntro.destination)

            authVm.onBeginFromWelcome()
            val signInState = authVm.uiState.first { it.destination == AppStartDestination.SIGN_IN }
            assertEquals(AppStartDestination.SIGN_IN, signInState.destination)

            authVm.onGoogleAuthenticated("mfit.user@gmail.com")
            val afterSignIn = authVm.uiState.first {
                it.authSession.isAuthenticated && it.destination == AppStartDestination.PROFILE_SETUP
            }
            assertTrue(afterSignIn.authSession.shouldShowTutorial)

            authVm.onSubmitProfile(
                name = "Rama",
                birthDateMillis = 946684800000L,
                weightKgInput = "74",
                heightCmInput = "176"
            )
            val mainHome = authVm.uiState.first {
                it.destination == AppStartDestination.MAIN_HOME && it.userProfile != null
            }
            assertNotNull(mainHome.userProfile)
            assertTrue(mainHome.authSession.shouldShowTutorial)

            val timer = RestTimerController()
            val homeVm = ViewModelProvider.create(viewModelStore, HomeViewModel.factory(repository))[HomeViewModel::class]
            val planVm = ViewModelProvider.create(viewModelStore, WorkoutPlanViewModel.factory(repository))[WorkoutPlanViewModel::class]
            val workoutVm = ViewModelProvider.create(viewModelStore, WorkoutViewModel.factory(repository, timer))[WorkoutViewModel::class]
            val statsVm = ViewModelProvider.create(viewModelStore, StatsViewModel.factory(repository))[StatsViewModel::class]

            assertNotNull(homeVm.uiState.first())
            assertNotNull(planVm.uiState.first())
            assertNotNull(workoutVm.uiState.first())
            assertNotNull(statsVm.uiState.first())

            val reopenVm = ViewModelProvider.create(
                store = viewModelStore,
                factory = viewModelFactory {
                    initializer {
                        AuthOnboardingViewModel(repository = repository, authBridge = stubAuthBridge)
                    }
                }
            )["auth_reopen", AuthOnboardingViewModel::class]
            reopenVm.onOpeningAnimationFinished()
            val reopened = reopenVm.uiState.first {
                !it.isLoading && !it.isOpeningPlaying && it.userProfile != null
            }
            assertEquals(AppStartDestination.MAIN_HOME, reopened.destination)
        } finally {
            viewModelStore.clear()
            testDispatcher.scheduler.runCurrent()
            db.close()
        }
    }

    @Test
    fun tutorialZeroSizeFirstFrameAndFullLifecycle_plusLiveIslandTransitions_doNotCrash() = runTest(testDispatcher) {
        val layoutWithNullTarget = computeTutorialOverlayLayout(
            containerWidth = 0f,
            containerHeight = 0f,
            targetRect = null,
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
        assertFalse(layoutWithNullTarget.hasSpotlight)
        assertFalse(layoutWithNullTarget.showConnector)

        val layoutWithZeroContainerAndTarget = computeTutorialOverlayLayout(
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
        assertFalse(layoutWithZeroContainerAndTarget.hasSpotlight)
        assertFalse(layoutWithZeroContainerAndTarget.showConnector)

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

        val activeLayout = computeTutorialOverlayLayout(
            containerWidth = 1080f,
            containerHeight = 2400f,
            targetRect = Rect(60f, 320f, 1020f, 620f),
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
        assertTrue(activeLayout.hasSpotlight)

        val controller = TutorialController(MFitTutorialSteps)
        repeat(MFitTutorialSteps.lastIndex) {
            controller.onNext()
        }
        assertTrue(controller.resolveUiState(
            com.mulocoolbot.gymtracker.data.auth.AuthSession(
                uid = "u1",
                isEmailLinked = true,
                isProfileCompleted = true,
                shouldShowTutorial = true,
                hasCompletedTutorial = false
            )
        ).showDoneButton)

        var persisted = false
        var navigatedTab: BottomNavTab? = null
        controller.onDone(
            onPersistCompleted = { persisted = true },
            onNavigateHome = { navigatedTab = BottomNavTab.HOME }
        )
        assertTrue(persisted)
        assertEquals(BottomNavTab.HOME, navigatedTab)

        val dbPath = createTestDatabasePath("live_island_flow.db")
        val prefsPath = createTestPreferencesPath("live_island_flow.preferences_pb")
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
            repo.saveWeeklyWorkoutPlan(mapOf(1 to "Push Day"))
            val timer = RestTimerController()
            val workoutVm = ViewModelProvider.create(
                store = viewModelStore,
                factory = WorkoutViewModel.factory(repo, timer)
            )[WorkoutViewModel::class]
            val island = createLiveIslandController()

            island.syncState(WorkoutLiveIslandState.Inactive)
            workoutVm.startWorkout()
            island.syncState(workoutVm.liveIslandState.first())

            workoutVm.updateExerciseInput("Incline Press")
            workoutVm.updateWeightInput("50")
            workoutVm.updateRepsInput("10")
            workoutVm.addSet()
            island.syncState(workoutVm.liveIslandState.first())

            workoutVm.onStopWorkoutFromIsland("Push Day") {}
            island.syncState(WorkoutLiveIslandState.Inactive)
            assertFalse(workoutVm.uiState.value.isWorkoutActive)
            val savedSessions = db.gymDao().observeAllSessions().first { it.isNotEmpty() }
            assertEquals("Push Day", savedSessions.first().planName)
        } finally {
            viewModelStore.clear()
            testDispatcher.scheduler.runCurrent()
            db.close()
        }
    }
}
