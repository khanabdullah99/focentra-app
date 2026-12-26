package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Scaffold
import com.example.ui.components.DockNavItem
import com.example.ui.components.FocentraFloatingDock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.FocentraViewModel
import com.example.ui.FocentraViewModelFactory
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.AppSelectionScreen
import com.example.ui.screens.BlockingSchedulesScreen
import com.example.ui.screens.DailyGoalsScreen
import com.example.ui.screens.DistractionJournalScreen
import com.example.ui.screens.ExamPrepScreen
import com.example.ui.screens.FocusCoachScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.FocusShieldScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.LearnTubeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.PrivacyPermissionsScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.ScrollStopScreen
import com.example.ui.screens.FocentraSplashScreen
import com.example.ui.screens.SoundAnimationSettingsScreen
import com.example.ui.screens.StudyArenaScreen
import com.example.ui.screens.SubjectsScreen
import com.example.ui.components.AchievementUnlockOverlay
import com.example.ui.components.DailyGoalCompleteOverlay
import com.example.ui.components.FocentraMotionConfig
import com.example.ui.components.LocalFocentraMotionConfig
import com.example.ui.components.LocalImeVisible
import com.example.ui.components.StreakMilestoneOverlay
import com.example.ui.theme.FocentraTheme
import com.example.ui.theme.FocentraThemeTokens
import androidx.compose.runtime.CompositionLocalProvider

class MainActivity : ComponentActivity() {
    private val pendingOpenTab = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FocentraApp
        val factory = FocentraViewModelFactory(
            app,
            app.container.repository,
            app.container.sessionManager,
            app.container.ambientSoundEngine,
            app.container.soundManager
        )
        pendingOpenTab.value = intent?.getStringExtra("open_tab")

        setContent {
            val vm: FocentraViewModel = viewModel(factory = factory)
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val openTab by pendingOpenTab
            val view = LocalView.current

            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !prefs.darkModeEnabled
                controller.isAppearanceLightNavigationBars = !prefs.darkModeEnabled
            }

            // Refresh usage stats & permission state whenever user returns from Settings
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val obs = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        vm.refreshPermissionsAndUsage()
                        vm.reconcileTimerState()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            FocentraTheme(darkTheme = prefs.darkModeEnabled) {
                var showSplash by remember { mutableStateOf(true) }
                val destKey = when {
                    showSplash -> "splash"
                    !prefs.onboardingCompleted -> "onboarding"
                    else -> "main"
                }
                Crossfade(
                    targetState = destKey,
                    animationSpec = tween(durationMillis = 320),
                    label = "root_destination"
                ) { target ->
                    when (target) {
                        "splash" -> FocentraSplashScreen(onFinished = { showSplash = false })
                        "onboarding" -> OnboardingScreen(
                            onComplete = { nick, cat, grade, board, exam, subjects, dailyMins, sessMins, wake, school, coach, window, examDate ->
                                vm.completeOnboarding(
                                    nickname = nick,
                                    studentCategory = cat,
                                    classOrGrade = grade,
                                    board = board,
                                    examType = exam,
                                    selectedSubjects = subjects,
                                    dailyGoalMinutes = dailyMins,
                                    sessionMinutes = sessMins,
                                    wakeUp = wake,
                                    schoolTiming = school,
                                    coachingTiming = coach,
                                    studyWindow = window,
                                    examDateMillis = examDate
                                )
                            }
                        )
                        else -> FocentraMainShell(
                            vm = vm,
                            pendingTab = openTab,
                            onTabHandled = { pendingOpenTab.value = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("open_tab")?.let { pendingOpenTab.value = it }
    }
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val mainTabs = listOf(
    BottomNavTab(FocentraRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavTab(FocentraRoutes.PLANNER, "Planner", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_planner"),
    BottomNavTab(FocentraRoutes.FOCUS, "Focus", Icons.Filled.Timer, Icons.Outlined.Timer, "nav_focus"),
    BottomNavTab(FocentraRoutes.ARENA, "Arena", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_arena"),
    BottomNavTab(FocentraRoutes.INSIGHTS, "Insights", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_insights")
)

@Composable
private fun FocentraMainShell(
    vm: FocentraViewModel,
    pendingTab: String?,
    onTabHandled: () -> Unit
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: FocentraRoutes.HOME
    val topLevelRoutes = mainTabs.map { it.route }.toSet()
    val showBottomBar = currentRoute in topLevelRoutes

    val navigateTo: (String) -> Unit = { route ->
        if (route in topLevelRoutes) {
            navController.navigate(route) {
                popUpTo(FocentraRoutes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val pendingGoal by vm.pendingDailyGoalCelebration.collectAsStateWithLifecycle()
    val pendingStreak by vm.pendingStreakCelebration.collectAsStateWithLifecycle()
    val pendingAchievement by vm.pendingAchievementCelebration.collectAsStateWithLifecycle()

    val motionConfig = remember(
        prefs.animationsEnabled,
        prefs.reducedMotion,
        prefs.celebrationEffectsEnabled,
        prefs.confettiEnabled
    ) {
        FocentraMotionConfig(
            animationsEnabled = prefs.animationsEnabled,
            reducedMotion = prefs.reducedMotion,
            celebrationEffectsEnabled = prefs.celebrationEffectsEnabled,
            confettiEnabled = prefs.confettiEnabled
        )
    }

    LaunchedEffect(pendingTab) {
        when (pendingTab) {
            "focus" -> {
                navigateTo(FocentraRoutes.FOCUS)
                onTabHandled()
            }
            "planner" -> {
                navigateTo(FocentraRoutes.PLANNER)
                onTabHandled()
            }
            "insights" -> {
                navigateTo(FocentraRoutes.INSIGHTS)
                onTabHandled()
            }
            "achievements" -> {
                navigateTo(FocentraRoutes.ACHIEVEMENTS)
                onTabHandled()
            }
            null -> Unit
            else -> onTabHandled()
        }
    }

    val ext = FocentraThemeTokens.colors
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    CompositionLocalProvider(
        LocalFocentraMotionConfig provides motionConfig,
        LocalImeVisible provides imeVisible
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = ext.bgBottom,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showBottomBar && !imeVisible) {
                        FocentraFloatingDock(
                            leftItems = listOf(
                                DockNavItem(FocentraRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
                                DockNavItem(FocentraRoutes.PLANNER, "Planner", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_planner")
                            ),
                            rightItems = listOf(
                                DockNavItem(FocentraRoutes.ARENA, "Arena", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_arena"),
                                DockNavItem(FocentraRoutes.INSIGHTS, "Insights", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_insights")
                            ),
                            centerItem = DockNavItem(FocentraRoutes.FOCUS, "Focus", Icons.Filled.Timer, Icons.Outlined.Timer, "nav_focus"),
                            currentRoute = currentRoute,
                            onSelect = navigateTo
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .statusBarsPadding()
                        .imePadding()
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = FocentraRoutes.HOME,
                        enterTransition = { fadeIn(animationSpec = tween(motionConfig.durationMs(200))) },
                        exitTransition = { fadeOut(animationSpec = tween(motionConfig.durationMs(160))) },
                        popEnterTransition = { fadeIn(animationSpec = tween(motionConfig.durationMs(200))) },
                        popExitTransition = { fadeOut(animationSpec = tween(motionConfig.durationMs(160))) }
                    ) {
                        composable(FocentraRoutes.HOME) { HomeScreen(vm, navigateTo) }
                        composable(FocentraRoutes.PLANNER) { PlannerScreen(vm, navigateTo) }
                        composable(FocentraRoutes.FOCUS) { FocusScreen(vm, navigateTo) }
                        composable(FocentraRoutes.ARENA) { StudyArenaScreen(vm, navigateTo) }
                        composable(FocentraRoutes.INSIGHTS) { InsightsScreen(vm, navigateTo) }

                        composable(FocentraRoutes.FOCUS_SHIELD) {
                            FocusShieldScreen(vm, onBack = { navController.popBackStack() }, onNavigate = navigateTo)
                        }
                        composable(FocentraRoutes.APP_SELECTION) {
                            AppSelectionScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(FocentraRoutes.BLOCKING_SCHEDULES) {
                            BlockingSchedulesScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(FocentraRoutes.SCROLL_STOP) {
                            ScrollStopScreen(vm, onBack = { navController.popBackStack() }, onNavigate = navigateTo)
                        }
                        composable(FocentraRoutes.LEARN_TUBE) {
                            LearnTubeScreen(vm, onBack = { navController.popBackStack() }, onNavigate = navigateTo)
                        }
                        composable(FocentraRoutes.SUBJECTS) {
                            SubjectsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(FocentraRoutes.DISTRACTION_JOURNAL) {
                            DistractionJournalScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(FocentraRoutes.FOCUS_COACH) {
                            FocusCoachScreen(vm, onBack = { navController.popBackStack() }, onNavigate = navigateTo)
                        }
                        composable(FocentraRoutes.EXAM_PREP) {
                            ExamPrepScreen(vm, onBack = { navController.popBackStack() }, onNavigate = navigateTo)
                        }
                        composable(FocentraRoutes.ACHIEVEMENTS) {
                            AchievementsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(FocentraRoutes.DAILY_GOALS) {
                            DailyGoalsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(FocentraRoutes.PROFILE_SETTINGS) {
                            ProfileSettingsScreen(vm, onBack = { navController.popBackStack() }, onNavigate = navigateTo)
                        }
                        composable(FocentraRoutes.PRIVACY_PERMISSIONS) {
                            PrivacyPermissionsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(FocentraRoutes.NOTIFICATIONS) {
                            NotificationsScreen(vm, onBack = { navController.popBackStack() })
                        }
                        composable(FocentraRoutes.SOUND_ANIMATIONS) {
                            SoundAnimationSettingsScreen(vm, onBack = { navController.popBackStack() })
                        }
                    }
                }
            }

            // Global celebration overlays (respecting reduced motion & celebration toggles)
            pendingGoal?.let { (studiedMins, goalMins, sessCount) ->
                DailyGoalCompleteOverlay(
                    studiedMinutes = studiedMins,
                    goalMinutes = goalMins,
                    sessionsCompleted = sessCount,
                    onDismiss = { vm.dismissDailyGoalCelebration() }
                )
            } ?: pendingStreak?.let { (milestoneDays, bestStreak) ->
                StreakMilestoneOverlay(
                    milestoneDays = milestoneDays,
                    bestStreak = bestStreak,
                    onDismiss = { vm.dismissStreakCelebration() }
                )
            } ?: pendingAchievement?.let { ach ->
                AchievementUnlockOverlay(
                    achievement = ach,
                    onDismiss = { vm.dismissAchievementCelebration() },
                    onViewCenter = {
                        vm.dismissAchievementCelebration()
                        navigateTo(FocentraRoutes.ACHIEVEMENTS)
                    }
                )
            }
        }
    }
}
