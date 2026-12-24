package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AchievementEntity
import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.ChapterEntity
import com.example.data.local.CustomBlockListEntity
import com.example.data.local.DistractionLogEntity
import com.example.data.local.ExamProfileEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.PersistedTimerState
import com.example.data.local.SavedStudyVideoEntity
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyRoomEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserPreferences
import com.example.data.repository.FocentraRepository
import com.example.domain.CoachMessage
import com.example.domain.FocusCoachEngine
import com.example.domain.FocusSessionManager
import com.example.domain.GoalBreakdownStep
import com.example.domain.PlannerEngine
import com.example.domain.PlannerGeneratorConfig
import com.example.domain.StudyProgressCalculator
import com.example.domain.TimeUtils
import com.example.domain.TimerCalculator
import com.example.services.AmbientSoundEngine
import com.example.services.FocentraAlarmSound
import com.example.services.FocentraHaptic
import com.example.services.FocentraScrollStopService
import com.example.services.FocentraSfx
import com.example.services.FocentraSoundManager
import com.example.domain.StreakMilestoneUtils
import com.example.domain.YouTubeLinkType
import com.example.domain.YouTubeStudyEngine
import com.example.services.FocusTimerService
import com.example.services.InstalledAppInfo
import com.example.services.InstalledAppsHelper
import com.example.services.PermissionHelper
import com.example.services.ReminderScheduler
import com.example.services.ShieldServiceHealth
import com.example.services.AppUsageItem
import com.example.services.UsageAnalyticsBundle
import com.example.services.UsageStatsHelper
import com.example.services.UsageStatsReport
import com.example.widget.FocentraWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CompletedSessionSummary(
    val sessionId: Long,
    val subjectName: String,
    val taskTitle: String = "",
    val mode: String = "COUNTDOWN",
    val plannedDurationSeconds: Int = 0,
    val durationSeconds: Int,
    val startedAtMillis: Long = 0L,
    val endedAtMillis: Long = 0L,
    val xpEarned: Int,
    val completedFull: Boolean
)

data class LiveTimerDisplay(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val mode: String = "COUNTDOWN",
    val blockingMode: String = "NORMAL",
    val subjectName: String = "General",
    val chapterName: String = "",
    val taskTitle: String = "",
    val elapsedSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val targetSeconds: Int = 2700,
    val progress: Float = 0f,
    val pomodoroPhase: String = "FOCUS",
    val completedPomodoroCycles: Int = 0,
    val pomodoroCyclesBeforeLong: Int = 4,
    val pomodoroAutoTransition: Boolean = true,
    val focusShieldEnabled: Boolean = true,
    val breakPauseRemainingSec: Int = 0
)

class FocentraViewModel(
    application: Application,
    private val repo: FocentraRepository,
    private val sessionManager: FocusSessionManager,
    private val soundEngine: AmbientSoundEngine,
    private val soundManager: FocentraSoundManager
) : AndroidViewModel(application) {

    val preferences: StateFlow<UserPreferences> = repo.userPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val persistedTimer: StateFlow<com.example.data.local.PersistedTimerState> = repo.timerState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.example.data.local.PersistedTimerState())

    val subjects: StateFlow<List<SubjectEntity>> = repo.subjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chapters: StateFlow<List<ChapterEntity>> = repo.chapters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<StudyTaskEntity>> = repo.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scheduleBlocks: StateFlow<List<ScheduleBlockEntity>> = repo.scheduleBlocks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val focusSessions: StateFlow<List<FocusSessionEntity>> = repo.focusSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedAppRules: StateFlow<List<BlockedAppRuleEntity>> = repo.blockedAppRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customBlockLists: StateFlow<List<CustomBlockListEntity>> = repo.customBlockLists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockingSchedules: StateFlow<List<BlockingScheduleEntity>> = repo.blockingSchedules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val distractionLogs: StateFlow<List<DistractionLogEntity>> = repo.distractionLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val examProfiles: StateFlow<List<ExamProfileEntity>> = repo.examProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedVideos: StateFlow<List<SavedStudyVideoEntity>> = repo.savedVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studyRooms: StateFlow<List<StudyRoomEntity>> = repo.studyRooms
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val achievements: StateFlow<List<AchievementEntity>> = repo.achievements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _timerDisplay = MutableStateFlow(LiveTimerDisplay())
    val timerDisplay: StateFlow<LiveTimerDisplay> = _timerDisplay.asStateFlow()

    private val _completedSummary = MutableStateFlow<CompletedSessionSummary?>(null)
    val completedSummary: StateFlow<CompletedSessionSummary?> = _completedSummary.asStateFlow()

    private val _usageReport = MutableStateFlow(UsageStatsReport(false, 0, 0, 0, emptyList()))
    val usageReport: StateFlow<UsageStatsReport> = _usageReport.asStateFlow()

    private val _analyticsUsage = MutableStateFlow(UsageAnalyticsBundle())
    val analyticsUsage: StateFlow<UsageAnalyticsBundle> = _analyticsUsage.asStateFlow()

    private var lastUsageFetchMillis: Long = 0L
    private var lastUsageAccessState: Boolean = false

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _permissionStatus = MutableStateFlow(Triple(false, false, false))
    val permissionStatus: StateFlow<Triple<Boolean, Boolean, Boolean>> = _permissionStatus.asStateFlow()

    private val _batteryOptimizationIgnored = MutableStateFlow(false)
    val batteryOptimizationIgnored: StateFlow<Boolean> = _batteryOptimizationIgnored.asStateFlow()

    val serviceHealth: StateFlow<ShieldServiceHealth> = FocentraScrollStopService.healthState

    private val coachPrefs = getApplication<Application>().getSharedPreferences("focentra_coach_prefs", android.content.Context.MODE_PRIVATE)

    private val _coachMessages = MutableStateFlow(
        FocusCoachEngine.deserializeHistory(coachPrefs.getString("chat_history_json", null))
    )
    val coachMessages: StateFlow<List<CoachMessage>> = _coachMessages.asStateFlow()

    private val _exportedJson = MutableStateFlow<String?>(null)
    val exportedJson: StateFlow<String?> = _exportedJson.asStateFlow()

    private val _activeSound = MutableStateFlow("OFF")
    val activeSound: StateFlow<String> = _activeSound.asStateFlow()

    // Celebration overlay queues (backed by persisted DB/DataStore flags to never repeat)
    private val _pendingAchievementCelebration = MutableStateFlow<AchievementEntity?>(null)
    val pendingAchievementCelebration: StateFlow<AchievementEntity?> = _pendingAchievementCelebration.asStateFlow()

    private val _pendingStreakCelebration = MutableStateFlow<Pair<Int, Int>?>(null) // (milestoneDays, bestStreak)
    val pendingStreakCelebration: StateFlow<Pair<Int, Int>?> = _pendingStreakCelebration.asStateFlow()

    private val _pendingDailyGoalCelebration = MutableStateFlow<Triple<Int, Int, Int>?>(null) // (studiedMins, goalMins, sessions)
    val pendingDailyGoalCelebration: StateFlow<Triple<Int, Int, Int>?> = _pendingDailyGoalCelebration.asStateFlow()

    private var timerLoopJob: Job? = null
    private var currentPersistedTimer = PersistedTimerState()
    private var isTimerUiVisible: Boolean = true
    private var lastWarningSessionKey: String = ""

    init {
        viewModelScope.launch {
            repo.userPreferences.collect { p ->
                soundManager.updatePreferences(p)
            }
        }
        viewModelScope.launch {
            repo.seedAchievementsIfEmpty()
            reconcileTimerState()
            repo.timerState.collect { st ->
                currentPersistedTimer = st
                recalcTimerTick(st)
                updateTickerLoopState(st)
            }
        }
        refreshPermissionsAndUsage()
        loadInstalledApps()
        ReminderScheduler.syncAllAsync(application)
    }

    fun setTimerUiVisible(visible: Boolean) {
        isTimerUiVisible = visible
        if (visible) {
            reconcileTimerState()
            recalcTimerTick(currentPersistedTimer)
        }
        updateTickerLoopState(currentPersistedTimer)
    }

    fun reconcileTimerState() {
        viewModelScope.launch {
            val result = sessionManager.reconcileExpired()
            result.completedOutcome?.let { outcome ->
                FocusTimerService.stop(getApplication())
                soundEngine.stop()
                _activeSound.value = "OFF"
                FocentraWidgetProvider.refreshWidgets(getApplication())
                ReminderScheduler.syncAllAsync(getApplication())
                _completedSummary.value = CompletedSessionSummary(
                    sessionId = outcome.sessionId,
                    subjectName = outcome.subjectName,
                    taskTitle = outcome.taskTitle,
                    mode = outcome.mode,
                    plannedDurationSeconds = outcome.plannedDurationSeconds,
                    durationSeconds = outcome.durationSeconds,
                    startedAtMillis = outcome.startedAtMillis,
                    endedAtMillis = outcome.endedAtMillis,
                    xpEarned = outcome.xpEarned,
                    completedFull = outcome.completedFull
                )
                if (outcome.completedFull) {
                    val prefs = repo.userPreferences.first()
                    soundManager.playFocusCompleteAlarm(prefs, sessionKey = "session_${outcome.sessionId}_${outcome.durationSeconds}")
                    checkAndQueueCelebrations()
                }
            }
            if (result.advancedPomodoroState != null) {
                FocentraWidgetProvider.refreshWidgets(getApplication())
                ReminderScheduler.syncAllAsync(getApplication())
            }
        }
    }

    fun refreshPermissionsAndUsage(force: Boolean = false) {
        val ctx = getApplication<Application>()
        val hasUsage = PermissionHelper.hasUsageAccess(ctx)
        _permissionStatus.value = Triple(
            hasUsage,
            PermissionHelper.isAccessibilityServiceEnabled(ctx),
            PermissionHelper.hasNotificationPermission(ctx)
        )
        _batteryOptimizationIgnored.value = PermissionHelper.isIgnoringBatteryOptimizations(ctx)

        val now = System.currentTimeMillis()
        val accessChanged = hasUsage != lastUsageAccessState
        val isStale = (now - lastUsageFetchMillis) >= 60_000L
        if (!force && !accessChanged && !isStale && lastUsageFetchMillis > 0L) {
            return
        }
        lastUsageAccessState = hasUsage
        lastUsageFetchMillis = now

        if (!hasUsage) {
            _usageReport.value = UsageStatsReport(false, 0, 0, 0, emptyList(), 0)
            _analyticsUsage.value = UsageAnalyticsBundle(hasAccess = false, fetchedAtMillis = now)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val bundle = UsageStatsHelper.queryAnalyticsBundle(ctx, now)
            _analyticsUsage.value = bundle
            _usageReport.value = UsageStatsReport(
                hasAccess = bundle.hasAccess,
                totalMinutesToday = bundle.todayTotalMinutes,
                socialMinutesToday = bundle.todayApps.filter { it.category == "SOCIAL" }.sumOf { it.totalMinutes },
                entertainmentMinutesToday = bundle.todayApps.filter { it.category == "ENTERTAINMENT" }.sumOf { it.totalMinutes },
                gamingMinutesToday = bundle.todayApps.filter { it.category == "GAMES" }.sumOf { it.totalMinutes },
                apps = bundle.todayApps.map {
                    AppUsageItem(it.packageName, it.appLabel, it.totalMinutes, it.category)
                }
            )
        }
    }

    fun loadInstalledApps() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val apps = InstalledAppsHelper.getLaunchableApps(ctx)
            _installedApps.value = apps
        }
    }

    // --- Onboarding & Profile ---
    fun completeOnboarding(
        nickname: String,
        studentCategory: String,
        classOrGrade: String,
        board: String,
        examType: String,
        selectedSubjects: List<String>,
        dailyGoalMinutes: Int,
        sessionMinutes: Int,
        wakeUp: String,
        schoolTiming: String,
        coachingTiming: String,
        studyWindow: String,
        examDateMillis: Long
    ) {
        viewModelScope.launch {
            repo.prefs.updatePreferences { p ->
                p.copy(
                    onboardingCompleted = true,
                    nickname = nickname.trim().ifBlank { "Student" },
                    studentCategory = studentCategory,
                    classOrGrade = classOrGrade,
                    boardOrCurriculum = board,
                    examType = examType,
                    dailyGoalMinutes = dailyGoalMinutes.coerceIn(30, 720),
                    weeklyGoalMinutes = (dailyGoalMinutes * 6).coerceIn(180, 4320),
                    preferredSessionMinutes = sessionMinutes.coerceIn(15, 120),
                    wakeUpTime = wakeUp,
                    schoolTiming = schoolTiming,
                    coachingTiming = coachingTiming,
                    preferredStudyWindow = studyWindow,
                    upcomingExamDateMillis = examDateMillis
                )
            }
            val existingNames = repo.subjects.first().map { it.name.lowercase() }.toSet()
            val palette = com.example.ui.theme.SubjectColors
            selectedSubjects.forEachIndexed { idx, name ->
                val clean = name.trim()
                if (clean.isNotEmpty() && clean.lowercase() !in existingNames) {
                    repo.addSubject(clean, palette[idx % palette.size], 5, if (idx < 2) 3 else 2)
                }
            }
            if (examDateMillis > System.currentTimeMillis()) {
                repo.addExam(ExamProfileEntity(name = examType.ifBlank { "Upcoming Exam" }, boardOrType = board, examDateMillis = examDateMillis))
            }
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch {
            repo.prefs.updatePreferences(transform)
            FocentraWidgetProvider.refreshWidgets(getApplication())
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    // --- Focus Timer (Single-Flight via FocusSessionManager) ---
    fun startFocusSession(
        mode: String,
        blockingMode: String,
        subjectId: Long?,
        subjectName: String,
        taskId: Long?,
        taskTitle: String,
        durationMinutes: Int,
        shortBreakMinutes: Int? = null,
        longBreakMinutes: Int? = null,
        cyclesBeforeLong: Int? = null,
        autoTransition: Boolean? = null,
        focusShieldEnabled: Boolean = true,
        chapterId: Long? = null,
        chapterName: String = ""
    ) {
        viewModelScope.launch {
            _completedSummary.value = null
            val started = sessionManager.startSession(
                mode = mode,
                blockingMode = blockingMode,
                subjectId = subjectId,
                subjectName = subjectName,
                taskId = taskId,
                taskTitle = taskTitle,
                durationMinutes = durationMinutes,
                shortBreakMinutes = shortBreakMinutes,
                longBreakMinutes = longBreakMinutes,
                cyclesBeforeLong = cyclesBeforeLong,
                autoTransition = autoTransition,
                focusShieldEnabled = focusShieldEnabled,
                chapterId = chapterId,
                chapterName = chapterName
            )
            if (mode != "STOPWATCH" && started.targetEndAtMillis > 0L) {
                ReminderScheduler.scheduleTimerCompleteAlarm(
                    getApplication(),
                    started.targetEndAtMillis,
                    started.startedAtMillis
                )
            }
            FocusTimerService.start(getApplication())
            soundManager.resetAlarmSessionGuard()
            lastWarningSessionKey = ""
            val currentPrefs = preferences.value
            soundManager.playSfx(FocentraSfx.FOCUS_START, currentPrefs)
            soundManager.performHaptic(FocentraHaptic.START, currentPrefs)
            val soundPref = currentPrefs.ambientSoundType
            if (soundPref != "OFF") {
                _activeSound.value = soundPref
                soundEngine.play(soundPref, currentPrefs.soundVolume)
            }
        }
    }

    fun togglePauseTimer(flexibleBreakMinutes: Int = 0) {
        viewModelScope.launch {
            val updated = sessionManager.togglePause(flexibleBreakMinutes) ?: return@launch
            if (updated.isPaused) {
                soundEngine.stop()
                ReminderScheduler.cancelTimerCompleteAlarm(getApplication())
            } else {
                if (updated.mode != "STOPWATCH" && updated.targetEndAtMillis > 0L) {
                    ReminderScheduler.scheduleTimerCompleteAlarm(
                        getApplication(),
                        updated.targetEndAtMillis,
                        updated.startedAtMillis
                    )
                }
                if (_activeSound.value != "OFF") {
                    soundEngine.play(_activeSound.value, preferences.value.soundVolume)
                }
            }
            FocentraWidgetProvider.refreshWidgets(getApplication())
        }
    }

    fun finishFocusSession(completedFull: Boolean) {
        viewModelScope.launch {
            ReminderScheduler.cancelTimerCompleteAlarm(getApplication())
            val outcome = sessionManager.finishSession(completedFull)
            FocusTimerService.stop(getApplication())
            soundEngine.stop()
            _activeSound.value = "OFF"
            FocentraWidgetProvider.refreshWidgets(getApplication())
            ReminderScheduler.syncAllAsync(getApplication())

            if (outcome != null) {
                _completedSummary.value = CompletedSessionSummary(
                    sessionId = outcome.sessionId,
                    subjectName = outcome.subjectName,
                    taskTitle = outcome.taskTitle,
                    mode = outcome.mode,
                    plannedDurationSeconds = outcome.plannedDurationSeconds,
                    durationSeconds = outcome.durationSeconds,
                    startedAtMillis = outcome.startedAtMillis,
                    endedAtMillis = outcome.endedAtMillis,
                    xpEarned = outcome.xpEarned,
                    completedFull = outcome.completedFull
                )
                val p = repo.userPreferences.first()
                if (outcome.completedFull) {
                    soundManager.playFocusCompleteAlarm(p, sessionKey = "session_${outcome.sessionId}_${outcome.durationSeconds}")
                }
                checkAndQueueCelebrations()
            }
        }
    }

    fun skipPomodoroPhase() {
        viewModelScope.launch {
            val next = sessionManager.skipPomodoroPhase() ?: return@launch
            if (!next.isPaused && next.targetEndAtMillis > 0L) {
                ReminderScheduler.scheduleTimerCompleteAlarm(
                    getApplication(),
                    next.targetEndAtMillis,
                    next.startedAtMillis
                )
            } else {
                ReminderScheduler.cancelTimerCompleteAlarm(getApplication())
            }
            FocentraWidgetProvider.refreshWidgets(getApplication())
        }
    }

    private fun advancePomodoroPhase() {
        viewModelScope.launch {
            val next = sessionManager.advancePomodoroPhase()
            if (next != null) {
                if (!next.isPaused && next.targetEndAtMillis > 0L) {
                    ReminderScheduler.scheduleTimerCompleteAlarm(
                        getApplication(),
                        next.targetEndAtMillis,
                        next.startedAtMillis
                    )
                } else {
                    ReminderScheduler.cancelTimerCompleteAlarm(getApplication())
                }
                FocentraWidgetProvider.refreshWidgets(getApplication())
                ReminderScheduler.syncAllAsync(getApplication())
                val isBreak = next.pomodoroPhase != "FOCUS"
                soundManager.playSfx(
                    if (isBreak) FocentraSfx.BREAK_START else FocentraSfx.BREAK_COMPLETE,
                    preferences.value
                )
                checkAndQueueCelebrations()
            }
        }
    }

    fun submitReflection(sessionId: Long, completedTarget: Boolean, rating: Int, note: String) {
        viewModelScope.launch {
            repo.updateSessionReflection(sessionId, completedTarget, rating, note)
            _completedSummary.value = null
        }
    }

    fun dismissCompletedSummary() {
        _completedSummary.value = null
    }

    fun setAmbientSound(type: String) {
        _activeSound.value = type
        if (type == "OFF") {
            soundEngine.stop()
        } else {
            soundEngine.play(type, preferences.value.soundVolume)
        }
        viewModelScope.launch {
            repo.prefs.updatePreferences { it.copy(ambientSoundType = type) }
        }
    }

    fun setSoundVolume(vol: Float) {
        soundEngine.setVolume(vol)
        viewModelScope.launch {
            repo.prefs.updatePreferences { it.copy(soundVolume = vol) }
        }
    }

    // --- Sound Effects, Alarm Previews, Haptics & Celebration Queue ---
    fun playUiTap() {
        soundManager.playSfx(FocentraSfx.BUTTON_TAP, preferences.value)
        soundManager.performHaptic(FocentraHaptic.TAP, preferences.value)
    }

    fun previewSfx(sfx: FocentraSfx) {
        soundManager.previewSfx(sfx)
    }

    fun previewAlarm(sound: FocentraAlarmSound) {
        soundManager.previewAlarm(sound)
    }

    fun stopAlarm() {
        soundManager.stopAlarm()
        com.example.services.NotificationHelper.cancelFocusAlarmNotification(getApplication())
    }

    fun checkAndQueueCelebrations() {
        viewModelScope.launch {
            val prefs = repo.userPreferences.first()
            if (!prefs.celebrationEffectsEnabled || !prefs.animationsEnabled) return@launch

            val allSessions = repo.focusSessions.first()
            val todayKey = TimeUtils.todayKey()
            val todaySessions = allSessions.filter {
                (it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) }) == todayKey
            }
            val todayMinutes = todaySessions.sumOf { it.actualDurationSeconds } / 60
            val goalMinutes = prefs.dailyGoalMinutes.coerceAtLeast(15)

            // 1. Daily Goal celebration (once per day when genuinely met)
            if (todayMinutes >= goalMinutes && prefs.lastDailyGoalCelebratedDayKey != todayKey) {
                repo.prefs.updatePreferences { it.copy(lastDailyGoalCelebratedDayKey = todayKey) }
                if (_pendingDailyGoalCelebration.value == null) {
                    _pendingDailyGoalCelebration.value = Triple(todayMinutes, goalMinutes, todaySessions.size)
                    soundManager.playSfx(FocentraSfx.DAILY_GOAL, prefs)
                    soundManager.performHaptic(FocentraHaptic.MILESTONE, prefs)
                }
                return@launch
            }

            // 2. Streak milestone celebration (3, 7, 14, 30, 50, 100 days — once per milestone)
            val (currentStreak, bestStreak) = TimeUtils.computeStreaks(allSessions, prefs.restDaysMask)
            val reachedMilestone = StreakMilestoneUtils.milestoneReached(currentStreak)
            if (reachedMilestone != null && reachedMilestone > prefs.lastCelebratedStreakMilestone) {
                repo.prefs.updatePreferences {
                    it.copy(
                        lastCelebratedStreakMilestone = reachedMilestone,
                        lastStreakDayKeyCelebrated = todayKey
                    )
                }
                if (_pendingStreakCelebration.value == null) {
                    _pendingStreakCelebration.value = reachedMilestone to bestStreak
                    soundManager.playSfx(FocentraSfx.STREAK_MILESTONE, prefs)
                    soundManager.performHaptic(FocentraHaptic.MILESTONE, prefs)
                }
                return@launch
            }

            // 3. Unseen newly unlocked achievement celebration
            if (_pendingAchievementCelebration.value == null) {
                val unseen = repo.getUnseenUnlockedAchievements()
                val next = unseen.firstOrNull()
                if (next != null) {
                    _pendingAchievementCelebration.value = next
                    soundManager.playSfx(FocentraSfx.ACHIEVEMENT_UNLOCK, prefs)
                    soundManager.performHaptic(FocentraHaptic.MILESTONE, prefs)
                }
            }
        }
    }

    fun dismissDailyGoalCelebration() {
        _pendingDailyGoalCelebration.value = null
        checkAndQueueCelebrations()
    }

    fun dismissStreakCelebration() {
        _pendingStreakCelebration.value = null
        checkAndQueueCelebrations()
    }

    fun dismissAchievementCelebration() {
        val current = _pendingAchievementCelebration.value
        _pendingAchievementCelebration.value = null
        if (current != null) {
            soundManager.playSfx(FocentraSfx.BADGE_COLLECT, preferences.value)
            viewModelScope.launch {
                repo.markAchievementCelebrationViewed(current.code)
                checkAndQueueCelebrations()
            }
        }
    }

    fun startBreakFromSummary(breakMinutes: Int) {
        val subjectName = _completedSummary.value?.subjectName ?: "Break"
        _completedSummary.value = null
        stopAlarm()
        startFocusSession(
            mode = "COUNTDOWN",
            blockingMode = "FLEXIBLE",
            subjectId = null,
            subjectName = if (subjectName.isBlank()) "Rest Break" else "Break • $subjectName",
            taskId = null,
            taskTitle = "Short Break",
            durationMinutes = breakMinutes.coerceIn(5, 30),
            focusShieldEnabled = false
        )
    }

    private fun updateTickerLoopState(st: PersistedTimerState) {
        val shouldTick = st.isActive && isTimerUiVisible && (!st.isPaused || st.breakResumeAtMillis > 0L)
        if (shouldTick) {
            startTickerLoop()
        } else {
            stopTickerLoop()
        }
    }

    private fun startTickerLoop() {
        if (timerLoopJob?.isActive == true) return
        timerLoopJob = viewModelScope.launch {
            while (isActive) {
                recalcTimerTick(currentPersistedTimer)
                delay(1000L)
            }
        }
    }

    private fun stopTickerLoop() {
        timerLoopJob?.cancel()
        timerLoopJob = null
    }

    private fun recalcTimerTick(st: PersistedTimerState) {
        if (!st.isActive) {
            _timerDisplay.value = LiveTimerDisplay(isActive = false)
            return
        }
        val now = System.currentTimeMillis()
        // Auto-resume Flexible mode pause
        if (st.isPaused && st.breakResumeAtMillis > 0L && now >= st.breakResumeAtMillis) {
            togglePauseTimer()
            return
        }

        val snap = TimerCalculator.computeSnapshot(st, now)
        _timerDisplay.value = LiveTimerDisplay(
            isActive = true,
            isPaused = st.isPaused,
            mode = st.mode,
            blockingMode = st.blockingMode,
            subjectName = st.subjectName,
            chapterName = st.chapterName,
            taskTitle = st.taskTitle,
            elapsedSeconds = snap.elapsedSeconds,
            remainingSeconds = snap.remainingSeconds,
            targetSeconds = if (st.mode == "STOPWATCH") 3600 else st.targetDurationSeconds,
            progress = snap.progress,
            pomodoroPhase = st.pomodoroPhase,
            completedPomodoroCycles = st.completedPomodoroCycles,
            pomodoroCyclesBeforeLong = st.pomodoroCyclesBeforeLong,
            pomodoroAutoTransition = st.pomodoroAutoTransition,
            focusShieldEnabled = st.focusShieldEnabled,
            breakPauseRemainingSec = snap.breakPauseRemainingSec
        )

        // Single-shot pre-finish warning chime
        val p = preferences.value
        if (p.timerWarningEnabled && !st.isPaused && st.mode != "STOPWATCH" && st.pomodoroPhase == "FOCUS") {
            val warnSec = p.timerWarningMinutes.coerceIn(1, 30) * 60
            val sessionKey = "${st.startedAtMillis}_${warnSec}"
            if (st.targetDurationSeconds > warnSec + 30 && snap.remainingSeconds in 1..warnSec && lastWarningSessionKey != sessionKey) {
                lastWarningSessionKey = sessionKey
                soundManager.playSfx(FocentraSfx.TIMER_WARNING, p)
                soundManager.performHaptic(FocentraHaptic.TAP, p)
            }
        }

        if (snap.isExpired) {
            if (st.mode == "POMODORO") {
                advancePomodoroPhase()
            } else {
                finishFocusSession(completedFull = true)
            }
        }
    }

    // --- Subjects, Chapters, Tasks, Timetable ---
    fun addSubject(
        name: String,
        colorHex: Long,
        targetHours: Int,
        priority: Int,
        iconKey: String = "book"
    ) {
        viewModelScope.launch { repo.addSubject(name, colorHex, targetHours, priority, iconKey) }
    }

    fun updateSubject(subject: SubjectEntity) {
        viewModelScope.launch { repo.updateSubject(subject) }
    }

    fun deleteSubject(subject: SubjectEntity) {
        viewModelScope.launch { repo.deleteSubject(subject) }
    }

    fun addChapter(
        subjectId: Long,
        name: String,
        difficulty: Int,
        estMinutes: Int,
        priority: Int = 2,
        completionPercent: Int = 0,
        notes: String = ""
    ) {
        viewModelScope.launch {
            repo.addChapter(subjectId, name, difficulty, estMinutes, priority, completionPercent, notes)
        }
    }

    fun updateChapter(chapter: ChapterEntity) {
        viewModelScope.launch { repo.updateChapter(chapter) }
    }

    fun cycleChapterStatus(chapter: ChapterEntity) {
        val next = when (chapter.status) {
            "NOT_STARTED" -> "LEARNING"
            "LEARNING" -> "REVISED"
            "REVISED" -> "PRACTICED"
            "PRACTICED" -> "MASTERED"
            else -> "NOT_STARTED"
        }
        val nextPct = StudyProgressCalculator.defaultCompletionForStatus(next)
        viewModelScope.launch {
            repo.updateChapter(chapter.copy(status = next, completionPercent = nextPct))
        }
    }

    fun deleteChapter(chapter: ChapterEntity) {
        viewModelScope.launch { repo.deleteChapter(chapter) }
    }

    fun addTask(
        title: String,
        subjectName: String,
        subjectId: Long?,
        description: String,
        estMinutes: Int,
        priority: String,
        category: String,
        chapterId: Long? = null,
        deadlineMillis: Long? = null
    ) {
        viewModelScope.launch {
            repo.addTask(
                StudyTaskEntity(
                    title = title.trim(),
                    subjectId = subjectId,
                    subjectName = subjectName.ifBlank { "General" },
                    chapterId = chapterId,
                    description = description.trim(),
                    estimatedMinutes = estMinutes.coerceIn(5, 600),
                    priority = priority,
                    category = category,
                    deadlineMillis = deadlineMillis
                )
            )
        }
    }

    fun updateTask(task: StudyTaskEntity) {
        viewModelScope.launch { repo.updateTask(task) }
    }

    fun rescheduleTask(task: StudyTaskEntity, newDeadlineMillis: Long?) {
        val newStatus = when {
            task.status == "COMPLETED" -> "COMPLETED"
            newDeadlineMillis != null -> "RESCHEDULED"
            else -> "NOT_STARTED"
        }
        viewModelScope.launch {
            repo.updateTask(task.copy(deadlineMillis = newDeadlineMillis, status = newStatus))
        }
    }

    fun updateTaskStatus(task: StudyTaskEntity, newStatus: String) {
        viewModelScope.launch { repo.updateTask(task.copy(status = newStatus)) }
    }

    fun deleteTask(task: StudyTaskEntity) {
        viewModelScope.launch { repo.deleteTask(task) }
    }

    fun addScheduleBlock(title: String, subjectName: String, hour: Int, minute: Int, durationMin: Int, dayOfWeek: Int) {
        val repeatRule = if (dayOfWeek in 1..7) "WEEKLY" else "DAILY"
        val mask = if (dayOfWeek in 1..7) (1 shl (dayOfWeek - 1)) else 0b1111111
        viewModelScope.launch {
            repo.addScheduleBlock(
                ScheduleBlockEntity(
                    title = title.trim(),
                    subjectName = subjectName.ifBlank { "General" },
                    dayOfWeek = dayOfWeek,
                    startHour = hour,
                    startMinute = minute,
                    durationMinutes = durationMin.coerceIn(15, 240),
                    repeatRule = repeatRule,
                    repeatDaysMask = mask,
                    slotType = TimeUtils.slotTypeForHour(hour)
                )
            )
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun saveScheduleBlock(block: ScheduleBlockEntity) {
        viewModelScope.launch {
            val normalized = block.copy(
                title = block.title.trim().ifBlank {
                    buildString {
                        append(block.subjectName.ifBlank { "Study" })
                        if (block.chapterName.isNotBlank()) append(": ${block.chapterName}")
                    }
                },
                subjectName = block.subjectName.trim().ifBlank { "General" },
                chapterName = block.chapterName.trim(),
                taskTitle = block.taskTitle.trim(),
                notes = block.notes.trim(),
                startHour = block.startHour.coerceIn(0, 23),
                startMinute = block.startMinute.coerceIn(0, 59),
                durationMinutes = block.durationMinutes.coerceIn(15, 240),
                slotType = TimeUtils.slotTypeForHour(block.startHour.coerceIn(0, 23))
            )
            if (normalized.id > 0L) {
                repo.updateScheduleBlock(normalized)
            } else {
                repo.addScheduleBlock(normalized)
            }
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun toggleScheduleBlockCompleteToday(block: ScheduleBlockEntity) {
        val today = PlannerEngine.todayKey()
        viewModelScope.launch { repo.toggleScheduleBlockCompleteOnDate(block, today) }
    }

    fun toggleScheduleBlockCompleteOnDate(block: ScheduleBlockEntity, dateKey: String) {
        viewModelScope.launch {
            repo.toggleScheduleBlockCompleteOnDate(block, dateKey)
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun rescheduleScheduleOccurrence(
        block: ScheduleBlockEntity,
        fromDateKey: String,
        toDateKey: String,
        newStartHour: Int,
        newStartMinute: Int,
        newDurationMinutes: Int
    ) {
        viewModelScope.launch {
            repo.rescheduleScheduleOccurrence(block, fromDateKey, toDateKey, newStartHour, newStartMinute, newDurationMinutes)
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun deleteScheduleBlock(block: ScheduleBlockEntity) {
        viewModelScope.launch {
            repo.deleteScheduleBlock(block)
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun generateSmartTimetable(dailyAvailableMinutes: Int, startHour: Int) {
        viewModelScope.launch {
            val prefs = preferences.value
            val blocks = FocusCoachEngine.generateSmartTimetable(
                subjects = subjects.value,
                chapters = chapters.value,
                dailyAvailableMinutes = dailyAvailableMinutes,
                sessionMinutes = prefs.preferredSessionMinutes,
                breakMinutes = prefs.shortBreakMinutes,
                startHour = startHour
            )
            repo.replaceScheduleWithGenerated(blocks)
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun generateAdvancedTimetable(config: PlannerGeneratorConfig) {
        viewModelScope.launch {
            val summary = PlannerEngine.generateWeeklyTimetable(
                subjects = subjects.value,
                chapters = chapters.value,
                tasks = tasks.value,
                exams = examProfiles.value,
                config = config
            )
            repo.replaceScheduleWithGenerated(summary.blocks)
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun startFocusFromSchedule(block: ScheduleBlockEntity) {
        val label = when {
            block.taskTitle.isNotBlank() -> block.taskTitle
            else -> block.title
        }
        startFocusSession(
            mode = "COUNTDOWN",
            blockingMode = "NORMAL",
            subjectId = block.subjectId,
            subjectName = block.subjectName,
            chapterId = block.chapterId,
            chapterName = block.chapterName,
            taskId = block.taskId,
            taskTitle = label,
            durationMinutes = block.durationMinutes.coerceIn(15, 240)
        )
    }

    // --- Focus Shield & Blocking Schedules ---
    fun toggleAppBlocked(app: InstalledAppInfo, blocked: Boolean, existing: BlockedAppRuleEntity?) {
        viewModelScope.launch {
            repo.upsertAppRule(
                (existing ?: BlockedAppRuleEntity(app.packageName, app.label, app.category))
                    .copy(isBlockedDuringFocus = blocked)
            )
        }
    }

    fun updateAppDailyLimit(rule: BlockedAppRuleEntity, limitMinutes: Int) {
        viewModelScope.launch { repo.upsertAppRule(rule.copy(dailyLimitMinutes = limitMinutes.coerceAtLeast(0))) }
    }

    fun toggleCategoryBlocked(category: String, blocked: Boolean) {
        viewModelScope.launch {
            val currentMap = blockedAppRules.value.associateBy { it.packageName }
            val appsInCat = installedApps.value.filter { it.category == category }
            val updates = appsInCat.map { app ->
                (currentMap[app.packageName] ?: BlockedAppRuleEntity(app.packageName, app.label, app.category))
                    .copy(isBlockedDuringFocus = blocked)
            }
            if (updates.isNotEmpty()) repo.upsertAppRules(updates)
        }
    }

    fun setMultipleAppsBlocked(
        packages: Collection<String>,
        blocked: Boolean,
        appsInfo: List<InstalledAppInfo> = installedApps.value
    ) {
        if (packages.isEmpty()) return
        viewModelScope.launch {
            val pkgSet = packages.toSet()
            val currentMap = blockedAppRules.value.associateBy { it.packageName }
            val infoMap = appsInfo.associateBy { it.packageName }
            val updates = pkgSet.map { pkg ->
                val existing = currentMap[pkg]
                val info = infoMap[pkg]
                (existing ?: BlockedAppRuleEntity(
                    packageName = pkg,
                    appLabel = info?.label ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                    category = info?.category ?: "OTHER"
                )).copy(isBlockedDuringFocus = blocked)
            }
            repo.upsertAppRules(updates)
        }
    }

    fun saveCustomBlockList(list: CustomBlockListEntity) {
        viewModelScope.launch { repo.saveCustomBlockList(list) }
    }

    fun deleteCustomBlockList(list: CustomBlockListEntity) {
        viewModelScope.launch {
            repo.deleteCustomBlockList(list)
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun applyCustomBlockListToFocus(list: CustomBlockListEntity) {
        val packages = com.example.domain.FocusShieldEngine.parsePackagesCsv(list.packagesCsv)
        setMultipleAppsBlocked(packages, blocked = true)
    }

    fun addBlockingSchedule(title: String, startHour: Int, endHour: Int, daysMask: Int) {
        saveBlockingSchedule(
            BlockingScheduleEntity(
                title = title.trim().ifBlank { "Focus Block" },
                startHour = startHour.coerceIn(0, 23),
                startMinute = 0,
                endHour = endHour.coerceIn(0, 23),
                endMinute = 0,
                daysMask = daysMask,
                isEnabled = true
            )
        )
    }

    fun saveBlockingSchedule(schedule: BlockingScheduleEntity) {
        viewModelScope.launch {
            val normalized = schedule.copy(
                title = schedule.title.trim().ifBlank { "Focus Block" },
                startHour = schedule.startHour.coerceIn(0, 23),
                startMinute = schedule.startMinute.coerceIn(0, 59),
                endHour = schedule.endHour.coerceIn(0, 23),
                endMinute = schedule.endMinute.coerceIn(0, 59),
                daysMask = if (schedule.daysMask and 0b1111111 == 0) 0b1111111 else (schedule.daysMask and 0b1111111)
            )
            if (normalized.id > 0L) {
                repo.updateBlockingSchedule(normalized)
            } else {
                repo.addBlockingSchedule(normalized)
            }
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun toggleBlockingSchedule(schedule: BlockingScheduleEntity, enabled: Boolean) {
        viewModelScope.launch {
            repo.updateBlockingSchedule(schedule.copy(isEnabled = enabled))
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun toggleBlockingSchedulePaused(schedule: BlockingScheduleEntity) {
        viewModelScope.launch {
            repo.updateBlockingSchedule(schedule.copy(temporarilyPaused = !schedule.temporarilyPaused))
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun deleteBlockingSchedule(schedule: BlockingScheduleEntity) {
        viewModelScope.launch {
            repo.deleteBlockingSchedule(schedule)
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    // --- Distraction Journal ---
    fun logDistraction(reason: String, note: String) {
        viewModelScope.launch { repo.logDistraction(reason, note) }
    }

    fun deleteDistraction(log: DistractionLogEntity) {
        viewModelScope.launch { repo.deleteDistraction(log) }
    }

    // --- Study Coach (Zero-Cost Local Rule Engine) ---
    fun sendCoachMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        val userMsg = CoachMessage(now, true, clean, now)
        val reply = FocusCoachEngine.respondToPromptRich(
            userQuery = clean,
            subjects = subjects.value,
            chapters = chapters.value,
            tasks = tasks.value,
            sessions = focusSessions.value,
            schedule = scheduleBlocks.value,
            distractions = distractionLogs.value,
            exams = examProfiles.value,
            prefs = preferences.value,
            nowMillis = now
        )
        val botMsg = CoachMessage(
            id = now + 1L,
            isUser = false,
            text = reply.text,
            timestampMillis = now + 1L,
            category = reply.category,
            quickActions = reply.quickActions
        )
        val updated = (_coachMessages.value + userMsg + botMsg).takeLast(80)
        _coachMessages.value = updated
        persistCoachMessages(updated)
    }

    fun clearCoachChat() {
        val reset = listOf(FocusCoachEngine.welcomeMessage())
        _coachMessages.value = reset
        persistCoachMessages(reset)
    }

    private fun persistCoachMessages(messages: List<CoachMessage>) {
        val json = FocusCoachEngine.serializeHistory(messages)
        coachPrefs.edit().putString("chat_history_json", json).apply()
    }

    fun saveCoachBreakdownTasks(steps: List<GoalBreakdownStep>, onSaved: (Int) -> Unit = {}) {
        val selected = steps.filter { it.selected && it.title.isNotBlank() }
        if (selected.isEmpty()) {
            onSaved(0)
            return
        }
        viewModelScope.launch {
            val subjectMap = subjects.value.associateBy { it.name.lowercase() }
            selected.forEach { step ->
                val matchedSub = subjectMap[step.subjectName.lowercase()]
                repo.addTask(
                    StudyTaskEntity(
                        title = step.title.trim(),
                        subjectId = matchedSub?.id,
                        subjectName = matchedSub?.name ?: step.subjectName.ifBlank { "General" },
                        description = step.notes.trim(),
                        estimatedMinutes = step.estimatedMinutes.coerceIn(5, 600),
                        priority = step.priority,
                        category = step.phase,
                        status = "NOT_STARTED"
                    )
                )
            }
            onSaved(selected.size)
        }
    }

    // --- Exams ---
    fun addExam(
        name: String,
        board: String,
        dateMillis: Long,
        targetHours: Int,
        subjectsCsv: String = "",
        revisionTargetCount: Int = 5,
        practiceTargetCount: Int = 10,
        notes: String = ""
    ) {
        viewModelScope.launch {
            repo.addExam(
                ExamProfileEntity(
                    name = name.trim(),
                    boardOrType = board.trim(),
                    examDateMillis = dateMillis,
                    targetHoursTotal = targetHours.coerceIn(1, 2000),
                    notes = notes.trim(),
                    subjectsCsv = subjectsCsv.trim(),
                    revisionTargetCount = revisionTargetCount.coerceIn(1, 200),
                    practiceTargetCount = practiceTargetCount.coerceIn(1, 500)
                )
            )
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun updateExam(exam: ExamProfileEntity) {
        viewModelScope.launch {
            repo.updateExam(
                exam.copy(
                    name = exam.name.trim(),
                    boardOrType = exam.boardOrType.trim(),
                    targetHoursTotal = exam.targetHoursTotal.coerceIn(1, 2000),
                    revisionTargetCount = exam.revisionTargetCount.coerceIn(1, 200),
                    practiceTargetCount = exam.practiceTargetCount.coerceIn(1, 500),
                    notes = exam.notes.trim(),
                    subjectsCsv = exam.subjectsCsv.trim()
                )
            )
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun deleteExam(exam: ExamProfileEntity) {
        viewModelScope.launch {
            repo.deleteExam(exam)
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    // --- LearnTube (YouTube Study Mode — Distraction-Free Library) ---
    fun addStudyVideo(title: String, channel: String, url: String, subject: String, isChannel: Boolean, notes: String) {
        saveStudyLibraryItem(
            existingId = null,
            title = title,
            channelName = channel,
            rawUrl = url,
            preferredType = if (isChannel) YouTubeLinkType.CHANNEL else null,
            subjectName = subject,
            chapterName = "",
            notes = notes,
            isCompleted = false
        )
    }

    fun saveStudyLibraryItem(
        existingId: Long?,
        title: String,
        channelName: String,
        rawUrl: String,
        preferredType: YouTubeLinkType?,
        subjectName: String,
        chapterName: String,
        notes: String,
        isCompleted: Boolean
    ): Result<String> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a title for this study resource."))
        }
        val parsed = YouTubeStudyEngine.parseYouTubeUrl(rawUrl, preferredType)
        if (!parsed.isValid) {
            return Result.failure(IllegalArgumentException(parsed.errorMessage))
        }
        val cleanSubject = subjectName.trim().ifBlank { "Mathematics" }
        val cleanChannel = channelName.trim().ifBlank {
            when (parsed.type) {
                YouTubeLinkType.CHANNEL -> cleanTitle
                YouTubeLinkType.PLAYLIST -> "YouTube Playlist"
                YouTubeLinkType.VIDEO -> "YouTube"
            }
        }
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            val existing = existingId?.let { repo.getSavedVideoById(it) }
            if (existing != null) {
                repo.updateSavedVideo(
                    existing.copy(
                        title = cleanTitle,
                        channelName = cleanChannel,
                        url = parsed.canonicalUrl,
                        subjectName = cleanSubject,
                        chapterName = chapterName.trim(),
                        isChannel = parsed.type == YouTubeLinkType.CHANNEL,
                        contentType = parsed.type.id,
                        notes = notes.trim(),
                        youtubeId = parsed.youtubeId,
                        isCompleted = isCompleted,
                        completedAtMillis = if (isCompleted) (existing.completedAtMillis ?: now) else null
                    )
                )
            } else {
                repo.addSavedVideo(
                    SavedStudyVideoEntity(
                        title = cleanTitle,
                        channelName = cleanChannel,
                        url = parsed.canonicalUrl,
                        subjectName = cleanSubject,
                        chapterName = chapterName.trim(),
                        isChannel = parsed.type == YouTubeLinkType.CHANNEL,
                        contentType = parsed.type.id,
                        notes = notes.trim(),
                        youtubeId = parsed.youtubeId,
                        isCompleted = isCompleted,
                        completedAtMillis = if (isCompleted) now else null,
                        addedAtMillis = now
                    )
                )
            }
        }
        return Result.success(parsed.canonicalUrl)
    }

    fun toggleVideoCompleted(video: SavedStudyVideoEntity) {
        val nextDone = !video.isCompleted
        viewModelScope.launch {
            repo.updateSavedVideo(
                video.copy(
                    isCompleted = nextDone,
                    completedAtMillis = if (nextDone) System.currentTimeMillis() else null
                )
            )
        }
    }

    fun deleteVideo(video: SavedStudyVideoEntity) {
        viewModelScope.launch { repo.deleteSavedVideo(video) }
    }

    /**
     * Opens an approved YouTube link through the official YouTube app (if installed)
     * or falls back cleanly to the default web browser. Records local open history.
     */
    fun openStudyLibraryItem(video: SavedStudyVideoEntity): Boolean {
        val parsed = YouTubeStudyEngine.parseYouTubeUrl(
            video.url,
            preferredType = YouTubeStudyEngine.itemType(video)
        )
        if (!parsed.isValid) return false
        val app = getApplication<Application>()
        val uri = runCatching { Uri.parse(parsed.canonicalUrl) }.getOrNull() ?: return false

        val launched = runCatching {
            val ytIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(YouTubeStudyEngine.YOUTUBE_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (ytIntent.resolveActivity(app.packageManager) != null) {
                app.startActivity(ytIntent)
                true
            } else {
                val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                app.startActivity(browserIntent)
                true
            }
        }.getOrDefault(false)

        if (launched) {
            viewModelScope.launch {
                repo.recordSavedVideoOpened(video)
            }
        }
        return launched
    }

    fun addCustomStudyCategory(rawName: String): Result<String> {
        val clean = rawName.trim().replace("|", " ").replace(",", " ")
        if (clean.length < 2) {
            return Result.failure(IllegalArgumentException("Enter at least 2 characters for the category name."))
        }
        val existingBuiltIn = YouTubeStudyEngine.builtInCategories.any { it.name.equals(clean, ignoreCase = true) }
        val existingCustom = YouTubeStudyEngine.parseCustomCategoriesCsv(preferences.value.customStudyCategoriesCsv)
        if (existingBuiltIn || existingCustom.any { it.equals(clean, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("'$clean' already exists."))
        }
        val updated = existingCustom + clean
        viewModelScope.launch {
            repo.prefs.updatePreferences {
                it.copy(customStudyCategoriesCsv = YouTubeStudyEngine.toCustomCategoriesCsv(updated))
            }
        }
        return Result.success(clean)
    }

    fun removeCustomStudyCategory(name: String) {
        val remaining = YouTubeStudyEngine.parseCustomCategoriesCsv(preferences.value.customStudyCategoriesCsv)
            .filterNot { it.equals(name, ignoreCase = true) }
        viewModelScope.launch {
            repo.prefs.updatePreferences {
                it.copy(customStudyCategoriesCsv = YouTubeStudyEngine.toCustomCategoriesCsv(remaining))
            }
        }
    }

    fun setYoutubeStudyModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.prefs.updatePreferences { it.copy(youtubeStudyModeEnabled = enabled) }
        }
    }

    fun openExternalUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        val normalized = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            getApplication<Application>().startActivity(intent)
            true
        }.getOrDefault(false)
    }

    // --- Study Arena (Honest Local Workspace Mode) ---
    fun createStudyRoom(name: String, category: String, examTag: String, durationMin: Int, isPrivate: Boolean) {
        viewModelScope.launch {
            val code = (100000..999999).random().toString()
            repo.addStudyRoom(
                StudyRoomEntity(
                    name = name.trim(),
                    category = category,
                    examTag = examTag,
                    inviteCode = code,
                    isPrivate = isPrivate,
                    createdByNickname = preferences.value.nickname,
                    sessionDurationMinutes = durationMin.coerceIn(15, 180)
                )
            )
        }
    }

    fun startRoomSession(room: StudyRoomEntity) {
        viewModelScope.launch {
            val end = System.currentTimeMillis() + room.sessionDurationMinutes * 60_000L
            repo.updateStudyRoom(room.copy(activeSessionEndMillis = end))
        }
    }

    fun deleteStudyRoom(room: StudyRoomEntity) {
        viewModelScope.launch { repo.deleteStudyRoom(room) }
    }

    // --- Data Export & Privacy ---
    fun exportDataJson() {
        viewModelScope.launch(Dispatchers.IO) {
            val json = repo.exportLocalDataAsJson()
            withContext(Dispatchers.Main) { _exportedJson.value = json }
        }
    }

    fun clearExportedJson() {
        _exportedJson.value = null
    }

    fun clearStudyHistory() {
        viewModelScope.launch {
            repo.clearStudyHistoryOnly()
            FocentraWidgetProvider.refreshWidgets(getApplication())
            ReminderScheduler.syncAllAsync(getApplication())
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            FocusTimerService.stop(getApplication())
            soundEngine.stop()
            ReminderScheduler.cancelAll(getApplication())
            repo.wipeAllLocalData()
            FocentraWidgetProvider.refreshWidgets(getApplication())
        }
    }

    override fun onCleared() {
        soundEngine.stop()
        soundManager.stopAlarm()
        super.onCleared()
    }
}

class FocentraViewModelFactory(
    private val application: Application,
    private val repo: FocentraRepository,
    private val sessionManager: FocusSessionManager,
    private val soundEngine: AmbientSoundEngine,
    private val soundManager: FocentraSoundManager
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return FocentraViewModel(application, repo, sessionManager, soundEngine, soundManager) as T
    }
}
