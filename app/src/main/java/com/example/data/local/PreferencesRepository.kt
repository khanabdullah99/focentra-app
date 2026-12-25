package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.focentraDataStore: DataStore<Preferences> by preferencesDataStore(name = "focentra_prefs")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val nickname: String = "Student",
    val isGuest: Boolean = true,
    val studentCategory: String = "School Student",
    val classOrGrade: String = "Class 10",
    val boardOrCurriculum: String = "CBSE",
    val examType: String = "Board Exams",
    val upcomingExamDateMillis: Long = 0L,
    val dailyGoalMinutes: Int = 240,
    val weeklyGoalMinutes: Int = 1440,
    val monthlyGoalMinutes: Int = 6000,
    val dailySessionGoal: Int = 4,
    val weeklyChapterGoal: Int = 3,
    val preferredSessionMinutes: Int = 45,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val pomodoroCyclesBeforeLong: Int = 4,
    val pomodoroAutoTransition: Boolean = true,
    val wakeUpTime: String = "06:30 AM",
    val schoolTiming: String = "08:00 AM - 02:30 PM",
    val coachingTiming: String = "None",
    val preferredStudyWindow: String = "Evening",
    val darkModeEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val ambientSoundType: String = "OFF", // OFF, RAIN, BROWN_NOISE, SOFT_WIND
    val soundVolume: Float = 0.4f,
    val scrollStopEnabled: Boolean = false,
    val scrollStopOnlyInFocus: Boolean = true,
    val scrollStopStrictMode: Boolean = false,
    val scrollStopTriggerMode: String = "FOCUS_OR_SCHEDULES",
    val scrollStopPlatformsCsv: String = "INSTAGRAM_REELS,YOUTUBE_SHORTS",
    val scrollStopPausedUntilMillis: Long = 0L,
    val scrollStopScheduleIdsCsv: String = "",
    val scrollStopAllowedWindowEnabled: Boolean = false,
    val scrollStopAllowedStartHour: Int = 20,
    val scrollStopAllowedStartMinute: Int = 0,
    val scrollStopAllowedEndHour: Int = 20,
    val scrollStopAllowedEndMinute: Int = 30,
    val accessibilityDisclosureAccepted: Boolean = false,
    val youtubeStudyModeEnabled: Boolean = false,
    val youtubeStrictBlockFallback: Boolean = false,
    val customStudyCategoriesCsv: String = "",
    val notificationsEnabled: Boolean = true,
    val scheduleRemindersEnabled: Boolean = true,
    val scheduleReminderLeadMinutes: Int = 5,
    val goalRemindersEnabled: Boolean = true,
    val goalReminderHour: Int = 19,
    val completionRemindersEnabled: Boolean = true,
    val breakRemindersEnabled: Boolean = true,
    val examRemindersEnabled: Boolean = true,
    val examReminderHour: Int = 9,
    val weeklySummaryRemindersEnabled: Boolean = true,
    val restDaysMask: Int = 0b1000000, // Sunday optional rest by default
    val totalXp: Int = 0,
    val avatarColorIndex: Int = 0,
    val languageCode: String = "en",
    // Sound effects & alarm settings
    val masterSoundEnabled: Boolean = true,
    val uiSoundsEnabled: Boolean = true,
    val achievementSoundsEnabled: Boolean = true,
    val streakSoundsEnabled: Boolean = true,
    val timerAlarmSoundEnabled: Boolean = true,
    val selectedAlarmSound: String = "SOFT_BELL", // SOFT_BELL, CLASSIC_CHIME, GENTLE_DIGITAL, DEEP_FOCUS_BELL
    val alarmVibrationEnabled: Boolean = true,
    val timerWarningEnabled: Boolean = false,
    val timerWarningMinutes: Int = 5,
    // Animations & celebrations settings
    val animationsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val celebrationEffectsEnabled: Boolean = true,
    val confettiEnabled: Boolean = true,
    // Achievement notification & celebration deduplication guards
    val achievementNotificationsEnabled: Boolean = true,
    val lastDailyGoalCelebratedDayKey: String = "",
    val lastCelebratedStreakMilestone: Int = 0,
    val lastStreakDayKeyCelebrated: String = "",
    // Unified user profile identity (shared between Main Profile & Focentra Arena)
    val avatarId: String = "leaf_emerald",
    val username: String = "",
    val bio: String = "",
    val interestsCsv: String = "",
    val subjectsCsv: String = "",
    val pinnedBadgesCsv: String = "",
    val profileVisibility: String = "FRIENDS",
    val shareStreak: Boolean = true,
    val shareActivity: Boolean = true,
    val shareInRankings: Boolean = true,
    val friendCode: String = "",
    val highestStreakRecorded: Int = 0
)

data class PersistedTimerState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val mode: String = "COUNTDOWN", // COUNTDOWN, STOPWATCH, POMODORO, DEEP_FOCUS
    val blockingMode: String = "NORMAL", // NORMAL, COMMITMENT, FLEXIBLE
    val subjectId: Long = -1L,
    val subjectName: String = "General",
    val chapterId: Long = -1L,
    val chapterName: String = "",
    val taskId: Long = -1L,
    val taskTitle: String = "",
    val targetDurationSeconds: Int = 2700,
    val startedAtMillis: Long = 0L,
    val targetEndAtMillis: Long = 0L,
    val accumulatedElapsedSeconds: Int = 0,
    val accumulatedElapsedMillis: Long = 0L,
    val lastResumedAtMillis: Long = 0L,
    val pausedAtMillis: Long = 0L,
    val pomodoroPhase: String = "FOCUS", // FOCUS, SHORT_BREAK, LONG_BREAK
    val completedPomodoroCycles: Int = 0,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroShortBreakMinutes: Int = 5,
    val pomodoroLongBreakMinutes: Int = 15,
    val pomodoroCyclesBeforeLong: Int = 4,
    val pomodoroAutoTransition: Boolean = true,
    val focusShieldEnabled: Boolean = true,
    val breakResumeAtMillis: Long = 0L
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val NICKNAME = stringPreferencesKey("nickname")
        val IS_GUEST = booleanPreferencesKey("is_guest")
        val STUDENT_CATEGORY = stringPreferencesKey("student_category")
        val CLASS_OR_GRADE = stringPreferencesKey("class_or_grade")
        val BOARD = stringPreferencesKey("board")
        val EXAM_TYPE = stringPreferencesKey("exam_type")
        val UPCOMING_EXAM_DATE = longPreferencesKey("upcoming_exam_date")
        val DAILY_GOAL_MIN = intPreferencesKey("daily_goal_min")
        val WEEKLY_GOAL_MIN = intPreferencesKey("weekly_goal_min")
        val MONTHLY_GOAL_MIN = intPreferencesKey("monthly_goal_min")
        val DAILY_SESSION_GOAL = intPreferencesKey("daily_session_goal")
        val WEEKLY_CHAPTER_GOAL = intPreferencesKey("weekly_chapter_goal")
        val PREFERRED_SESSION_MIN = intPreferencesKey("preferred_session_min")
        val SHORT_BREAK_MIN = intPreferencesKey("short_break_min")
        val LONG_BREAK_MIN = intPreferencesKey("long_break_min")
        val POMODORO_CYCLES = intPreferencesKey("pomodoro_cycles")
        val POMODORO_AUTO_TRANSITION = booleanPreferencesKey("pomodoro_auto_transition")
        val WAKE_UP_TIME = stringPreferencesKey("wake_up_time")
        val SCHOOL_TIMING = stringPreferencesKey("school_timing")
        val COACHING_TIMING = stringPreferencesKey("coaching_timing")
        val PREFERRED_WINDOW = stringPreferencesKey("preferred_window")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val HAPTICS = booleanPreferencesKey("haptics")
        val AMBIENT_SOUND = stringPreferencesKey("ambient_sound")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val SCROLL_STOP_ENABLED = booleanPreferencesKey("scroll_stop_enabled")
        val SCROLL_STOP_ONLY_FOCUS = booleanPreferencesKey("scroll_stop_only_focus")
        val SCROLL_STOP_STRICT = booleanPreferencesKey("scroll_stop_strict")
        val SCROLL_STOP_TRIGGER_MODE = stringPreferencesKey("scroll_stop_trigger_mode")
        val SCROLL_STOP_PLATFORMS_CSV = stringPreferencesKey("scroll_stop_platforms_csv")
        val SCROLL_STOP_PAUSED_UNTIL = longPreferencesKey("scroll_stop_paused_until")
        val SCROLL_STOP_SCHEDULE_IDS = stringPreferencesKey("scroll_stop_schedule_ids")
        val SCROLL_STOP_ALLOWED_ENABLED = booleanPreferencesKey("scroll_stop_allowed_enabled")
        val SCROLL_STOP_ALLOWED_START_H = intPreferencesKey("scroll_stop_allowed_start_h")
        val SCROLL_STOP_ALLOWED_START_M = intPreferencesKey("scroll_stop_allowed_start_m")
        val SCROLL_STOP_ALLOWED_END_H = intPreferencesKey("scroll_stop_allowed_end_h")
        val SCROLL_STOP_ALLOWED_END_M = intPreferencesKey("scroll_stop_allowed_end_m")
        val ACCESSIBILITY_DISCLOSURE = booleanPreferencesKey("accessibility_disclosure")
        val YT_STUDY_MODE = booleanPreferencesKey("yt_study_mode")
        val YT_STRICT_FALLBACK = booleanPreferencesKey("yt_strict_fallback")
        val YT_CUSTOM_CATEGORIES_CSV = stringPreferencesKey("yt_custom_categories_csv")
        val NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
        val NOTIF_SCHEDULE = booleanPreferencesKey("notif_schedule")
        val NOTIF_SCHEDULE_LEAD_MIN = intPreferencesKey("notif_schedule_lead_min")
        val NOTIF_GOAL = booleanPreferencesKey("notif_goal")
        val NOTIF_GOAL_HOUR = intPreferencesKey("notif_goal_hour")
        val NOTIF_COMPLETION = booleanPreferencesKey("notif_completion")
        val NOTIF_BREAK = booleanPreferencesKey("notif_break")
        val NOTIF_EXAM = booleanPreferencesKey("notif_exam")
        val NOTIF_EXAM_HOUR = intPreferencesKey("notif_exam_hour")
        val NOTIF_WEEKLY_SUMMARY = booleanPreferencesKey("notif_weekly_summary")
        val REST_DAYS_MASK = intPreferencesKey("rest_days_mask")
        val TOTAL_XP = intPreferencesKey("total_xp")
        val AVATAR_COLOR = intPreferencesKey("avatar_color")
        val LANGUAGE = stringPreferencesKey("language")

        // Sound effects & alarm keys
        val MASTER_SOUND = booleanPreferencesKey("master_sound_enabled")
        val UI_SOUNDS = booleanPreferencesKey("ui_sounds_enabled")
        val ACHIEVEMENT_SOUNDS = booleanPreferencesKey("achievement_sounds_enabled")
        val STREAK_SOUNDS = booleanPreferencesKey("streak_sounds_enabled")
        val TIMER_ALARM_SOUND = booleanPreferencesKey("timer_alarm_sound_enabled")
        val SELECTED_ALARM_SOUND = stringPreferencesKey("selected_alarm_sound")
        val ALARM_VIBRATION = booleanPreferencesKey("alarm_vibration_enabled")
        val TIMER_WARNING_ENABLED = booleanPreferencesKey("timer_warning_enabled")
        val TIMER_WARNING_MINUTES = intPreferencesKey("timer_warning_minutes")

        // Animation & celebration keys
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val CELEBRATION_EFFECTS = booleanPreferencesKey("celebration_effects_enabled")
        val CONFETTI_ENABLED = booleanPreferencesKey("confetti_enabled")

        // Achievement notifications & celebration dedup keys
        val NOTIF_ACHIEVEMENTS = booleanPreferencesKey("notif_achievements_enabled")
        val LAST_DAILY_GOAL_CELEBRATED_DAY = stringPreferencesKey("last_daily_goal_celebrated_day")
        val LAST_STREAK_MILESTONE_CELEBRATED = intPreferencesKey("last_streak_milestone_celebrated")
        val LAST_STREAK_DAY_CELEBRATED = stringPreferencesKey("last_streak_day_celebrated")

        // Unified profile identity keys
        val AVATAR_ID = stringPreferencesKey("profile_avatar_id")
        val USERNAME = stringPreferencesKey("profile_username")
        val BIO = stringPreferencesKey("profile_bio")
        val INTERESTS_CSV = stringPreferencesKey("profile_interests_csv")
        val SUBJECTS_CSV = stringPreferencesKey("profile_subjects_csv")
        val PINNED_BADGES_CSV = stringPreferencesKey("profile_pinned_badges_csv")
        val PROFILE_VISIBILITY = stringPreferencesKey("profile_visibility")
        val SHARE_STREAK = booleanPreferencesKey("profile_share_streak")
        val SHARE_ACTIVITY = booleanPreferencesKey("profile_share_activity")
        val SHARE_IN_RANKINGS = booleanPreferencesKey("profile_share_in_rankings")
        val FRIEND_CODE = stringPreferencesKey("profile_friend_code")
        val HIGHEST_STREAK_RECORDED = intPreferencesKey("profile_highest_streak")

        // Persisted active timer keys for accurate process-death recovery
        val TIMER_ACTIVE = booleanPreferencesKey("timer_active")
        val TIMER_PAUSED = booleanPreferencesKey("timer_paused")
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TIMER_BLOCKING_MODE = stringPreferencesKey("timer_blocking_mode")
        val TIMER_SUBJECT_ID = longPreferencesKey("timer_subject_id")
        val TIMER_SUBJECT_NAME = stringPreferencesKey("timer_subject_name")
        val TIMER_CHAPTER_ID = longPreferencesKey("timer_chapter_id")
        val TIMER_CHAPTER_NAME = stringPreferencesKey("timer_chapter_name")
        val TIMER_TASK_ID = longPreferencesKey("timer_task_id")
        val TIMER_TASK_TITLE = stringPreferencesKey("timer_task_title")
        val TIMER_TARGET_SEC = intPreferencesKey("timer_target_sec")
        val TIMER_STARTED_AT = longPreferencesKey("timer_started_at")
        val TIMER_END_AT = longPreferencesKey("timer_end_at")
        val TIMER_ACCUM_SEC = intPreferencesKey("timer_accum_sec")
        val TIMER_ACCUM_MS = longPreferencesKey("timer_accum_ms")
        val TIMER_LAST_RESUMED = longPreferencesKey("timer_last_resumed")
        val TIMER_PAUSED_AT = longPreferencesKey("timer_paused_at")
        val TIMER_POMO_PHASE = stringPreferencesKey("timer_pomo_phase")
        val TIMER_POMO_CYCLES = intPreferencesKey("timer_pomo_cycles")
        val TIMER_POMO_FOCUS_MIN = intPreferencesKey("timer_pomo_focus_min")
        val TIMER_POMO_SHORT_MIN = intPreferencesKey("timer_pomo_short_min")
        val TIMER_POMO_LONG_MIN = intPreferencesKey("timer_pomo_long_min")
        val TIMER_POMO_CYCLES_LONG = intPreferencesKey("timer_pomo_cycles_long")
        val TIMER_POMO_AUTO = booleanPreferencesKey("timer_pomo_auto")
        val TIMER_SHIELD_ENABLED = booleanPreferencesKey("timer_shield_enabled")
        val TIMER_BREAK_RESUME_AT = longPreferencesKey("timer_break_resume_at")
    }

    private fun readUserPreferences(p: Preferences): UserPreferences = UserPreferences(
        onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
        nickname = p[Keys.NICKNAME] ?: "Student",
        isGuest = p[Keys.IS_GUEST] ?: true,
        studentCategory = p[Keys.STUDENT_CATEGORY] ?: "School Student",
        classOrGrade = p[Keys.CLASS_OR_GRADE] ?: "Class 10",
        boardOrCurriculum = p[Keys.BOARD] ?: "CBSE",
        examType = p[Keys.EXAM_TYPE] ?: "Board Exams",
        upcomingExamDateMillis = p[Keys.UPCOMING_EXAM_DATE] ?: 0L,
        dailyGoalMinutes = p[Keys.DAILY_GOAL_MIN] ?: 240,
        weeklyGoalMinutes = p[Keys.WEEKLY_GOAL_MIN] ?: 1440,
        monthlyGoalMinutes = p[Keys.MONTHLY_GOAL_MIN] ?: 6000,
        dailySessionGoal = p[Keys.DAILY_SESSION_GOAL] ?: 4,
        weeklyChapterGoal = p[Keys.WEEKLY_CHAPTER_GOAL] ?: 3,
        preferredSessionMinutes = p[Keys.PREFERRED_SESSION_MIN] ?: 45,
        shortBreakMinutes = p[Keys.SHORT_BREAK_MIN] ?: 5,
        longBreakMinutes = p[Keys.LONG_BREAK_MIN] ?: 15,
        pomodoroCyclesBeforeLong = p[Keys.POMODORO_CYCLES] ?: 4,
        pomodoroAutoTransition = p[Keys.POMODORO_AUTO_TRANSITION] ?: true,
        wakeUpTime = p[Keys.WAKE_UP_TIME] ?: "06:30 AM",
        schoolTiming = p[Keys.SCHOOL_TIMING] ?: "08:00 AM - 02:30 PM",
        coachingTiming = p[Keys.COACHING_TIMING] ?: "None",
        preferredStudyWindow = p[Keys.PREFERRED_WINDOW] ?: "Evening",
        darkModeEnabled = p[Keys.DARK_MODE] ?: true,
        hapticsEnabled = p[Keys.HAPTICS] ?: true,
        ambientSoundType = p[Keys.AMBIENT_SOUND] ?: "OFF",
        soundVolume = p[Keys.SOUND_VOLUME] ?: 0.4f,
        scrollStopEnabled = p[Keys.SCROLL_STOP_ENABLED] ?: false,
        scrollStopOnlyInFocus = p[Keys.SCROLL_STOP_ONLY_FOCUS] ?: true,
        scrollStopStrictMode = p[Keys.SCROLL_STOP_STRICT] ?: false,
        scrollStopTriggerMode = p[Keys.SCROLL_STOP_TRIGGER_MODE] ?: if (p[Keys.SCROLL_STOP_ONLY_FOCUS] == false) "ALWAYS_ON" else "FOCUS_OR_SCHEDULES",
        scrollStopPlatformsCsv = p[Keys.SCROLL_STOP_PLATFORMS_CSV] ?: "INSTAGRAM_REELS,YOUTUBE_SHORTS",
        scrollStopPausedUntilMillis = p[Keys.SCROLL_STOP_PAUSED_UNTIL] ?: 0L,
        scrollStopScheduleIdsCsv = p[Keys.SCROLL_STOP_SCHEDULE_IDS] ?: "",
        scrollStopAllowedWindowEnabled = p[Keys.SCROLL_STOP_ALLOWED_ENABLED] ?: false,
        scrollStopAllowedStartHour = p[Keys.SCROLL_STOP_ALLOWED_START_H] ?: 20,
        scrollStopAllowedStartMinute = p[Keys.SCROLL_STOP_ALLOWED_START_M] ?: 0,
        scrollStopAllowedEndHour = p[Keys.SCROLL_STOP_ALLOWED_END_H] ?: 20,
        scrollStopAllowedEndMinute = p[Keys.SCROLL_STOP_ALLOWED_END_M] ?: 30,
        accessibilityDisclosureAccepted = p[Keys.ACCESSIBILITY_DISCLOSURE] ?: false,
        youtubeStudyModeEnabled = p[Keys.YT_STUDY_MODE] ?: false,
        youtubeStrictBlockFallback = p[Keys.YT_STRICT_FALLBACK] ?: false,
        customStudyCategoriesCsv = p[Keys.YT_CUSTOM_CATEGORIES_CSV] ?: "",
        notificationsEnabled = p[Keys.NOTIF_ENABLED] ?: true,
        scheduleRemindersEnabled = p[Keys.NOTIF_SCHEDULE] ?: true,
        scheduleReminderLeadMinutes = (p[Keys.NOTIF_SCHEDULE_LEAD_MIN] ?: 5).coerceIn(5, 30),
        goalRemindersEnabled = p[Keys.NOTIF_GOAL] ?: true,
        goalReminderHour = (p[Keys.NOTIF_GOAL_HOUR] ?: 19).coerceIn(15, 22),
        completionRemindersEnabled = p[Keys.NOTIF_COMPLETION] ?: true,
        breakRemindersEnabled = p[Keys.NOTIF_BREAK] ?: true,
        examRemindersEnabled = p[Keys.NOTIF_EXAM] ?: true,
        examReminderHour = (p[Keys.NOTIF_EXAM_HOUR] ?: 9).coerceIn(6, 20),
        weeklySummaryRemindersEnabled = p[Keys.NOTIF_WEEKLY_SUMMARY] ?: true,
        restDaysMask = p[Keys.REST_DAYS_MASK] ?: 0b1000000,
        totalXp = p[Keys.TOTAL_XP] ?: 0,
        avatarColorIndex = p[Keys.AVATAR_COLOR] ?: 0,
        languageCode = p[Keys.LANGUAGE] ?: "en",
        masterSoundEnabled = p[Keys.MASTER_SOUND] ?: true,
        uiSoundsEnabled = p[Keys.UI_SOUNDS] ?: true,
        achievementSoundsEnabled = p[Keys.ACHIEVEMENT_SOUNDS] ?: true,
        streakSoundsEnabled = p[Keys.STREAK_SOUNDS] ?: true,
        timerAlarmSoundEnabled = p[Keys.TIMER_ALARM_SOUND] ?: true,
        selectedAlarmSound = p[Keys.SELECTED_ALARM_SOUND] ?: "SOFT_BELL",
        alarmVibrationEnabled = p[Keys.ALARM_VIBRATION] ?: true,
        timerWarningEnabled = p[Keys.TIMER_WARNING_ENABLED] ?: false,
        timerWarningMinutes = (p[Keys.TIMER_WARNING_MINUTES] ?: 5).coerceIn(1, 30),
        animationsEnabled = p[Keys.ANIMATIONS_ENABLED] ?: true,
        reducedMotion = p[Keys.REDUCED_MOTION] ?: false,
        celebrationEffectsEnabled = p[Keys.CELEBRATION_EFFECTS] ?: true,
        confettiEnabled = p[Keys.CONFETTI_ENABLED] ?: true,
        achievementNotificationsEnabled = p[Keys.NOTIF_ACHIEVEMENTS] ?: true,
        lastDailyGoalCelebratedDayKey = p[Keys.LAST_DAILY_GOAL_CELEBRATED_DAY] ?: "",
        lastCelebratedStreakMilestone = p[Keys.LAST_STREAK_MILESTONE_CELEBRATED] ?: 0,
        lastStreakDayKeyCelebrated = p[Keys.LAST_STREAK_DAY_CELEBRATED] ?: "",
        avatarId = p[Keys.AVATAR_ID] ?: "leaf_emerald",
        username = p[Keys.USERNAME] ?: "",
        bio = p[Keys.BIO] ?: "",
        interestsCsv = p[Keys.INTERESTS_CSV] ?: "",
        subjectsCsv = p[Keys.SUBJECTS_CSV] ?: "",
        pinnedBadgesCsv = p[Keys.PINNED_BADGES_CSV] ?: "",
        profileVisibility = p[Keys.PROFILE_VISIBILITY] ?: "FRIENDS",
        shareStreak = p[Keys.SHARE_STREAK] ?: true,
        shareActivity = p[Keys.SHARE_ACTIVITY] ?: true,
        shareInRankings = p[Keys.SHARE_IN_RANKINGS] ?: true,
        friendCode = p[Keys.FRIEND_CODE] ?: "",
        highestStreakRecorded = p[Keys.HIGHEST_STREAK_RECORDED] ?: 0
    )

    val userPreferences: Flow<UserPreferences> = context.focentraDataStore.data.map { p ->
        readUserPreferences(p)
    }

    val persistedTimerState: Flow<PersistedTimerState> = context.focentraDataStore.data.map { p ->
        PersistedTimerState(
            isActive = p[Keys.TIMER_ACTIVE] ?: false,
            isPaused = p[Keys.TIMER_PAUSED] ?: false,
            mode = p[Keys.TIMER_MODE] ?: "COUNTDOWN",
            blockingMode = p[Keys.TIMER_BLOCKING_MODE] ?: "NORMAL",
            subjectId = p[Keys.TIMER_SUBJECT_ID] ?: -1L,
            subjectName = p[Keys.TIMER_SUBJECT_NAME] ?: "General",
            chapterId = p[Keys.TIMER_CHAPTER_ID] ?: -1L,
            chapterName = p[Keys.TIMER_CHAPTER_NAME] ?: "",
            taskId = p[Keys.TIMER_TASK_ID] ?: -1L,
            taskTitle = p[Keys.TIMER_TASK_TITLE] ?: "",
            targetDurationSeconds = p[Keys.TIMER_TARGET_SEC] ?: 2700,
            startedAtMillis = p[Keys.TIMER_STARTED_AT] ?: 0L,
            targetEndAtMillis = p[Keys.TIMER_END_AT] ?: 0L,
            accumulatedElapsedSeconds = p[Keys.TIMER_ACCUM_SEC] ?: 0,
            accumulatedElapsedMillis = p[Keys.TIMER_ACCUM_MS] ?: ((p[Keys.TIMER_ACCUM_SEC] ?: 0) * 1000L),
            lastResumedAtMillis = p[Keys.TIMER_LAST_RESUMED] ?: 0L,
            pausedAtMillis = p[Keys.TIMER_PAUSED_AT] ?: 0L,
            pomodoroPhase = p[Keys.TIMER_POMO_PHASE] ?: "FOCUS",
            completedPomodoroCycles = p[Keys.TIMER_POMO_CYCLES] ?: 0,
            pomodoroFocusMinutes = p[Keys.TIMER_POMO_FOCUS_MIN] ?: 25,
            pomodoroShortBreakMinutes = p[Keys.TIMER_POMO_SHORT_MIN] ?: (p[Keys.SHORT_BREAK_MIN] ?: 5),
            pomodoroLongBreakMinutes = p[Keys.TIMER_POMO_LONG_MIN] ?: (p[Keys.LONG_BREAK_MIN] ?: 15),
            pomodoroCyclesBeforeLong = p[Keys.TIMER_POMO_CYCLES_LONG] ?: (p[Keys.POMODORO_CYCLES] ?: 4),
            pomodoroAutoTransition = p[Keys.TIMER_POMO_AUTO] ?: (p[Keys.POMODORO_AUTO_TRANSITION] ?: true),
            focusShieldEnabled = p[Keys.TIMER_SHIELD_ENABLED] ?: true,
            breakResumeAtMillis = p[Keys.TIMER_BREAK_RESUME_AT] ?: 0L
        )
    }

    suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        context.focentraDataStore.edit { p ->
            val current = readUserPreferences(p)
            val updated = transform(current)
            p[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
            p[Keys.NICKNAME] = updated.nickname
            p[Keys.IS_GUEST] = updated.isGuest
            p[Keys.STUDENT_CATEGORY] = updated.studentCategory
            p[Keys.CLASS_OR_GRADE] = updated.classOrGrade
            p[Keys.BOARD] = updated.boardOrCurriculum
            p[Keys.EXAM_TYPE] = updated.examType
            p[Keys.UPCOMING_EXAM_DATE] = updated.upcomingExamDateMillis
            p[Keys.DAILY_GOAL_MIN] = updated.dailyGoalMinutes
            p[Keys.WEEKLY_GOAL_MIN] = updated.weeklyGoalMinutes
            p[Keys.MONTHLY_GOAL_MIN] = updated.monthlyGoalMinutes
            p[Keys.DAILY_SESSION_GOAL] = updated.dailySessionGoal
            p[Keys.WEEKLY_CHAPTER_GOAL] = updated.weeklyChapterGoal
            p[Keys.PREFERRED_SESSION_MIN] = updated.preferredSessionMinutes
            p[Keys.SHORT_BREAK_MIN] = updated.shortBreakMinutes
            p[Keys.LONG_BREAK_MIN] = updated.longBreakMinutes
            p[Keys.POMODORO_CYCLES] = updated.pomodoroCyclesBeforeLong
            p[Keys.POMODORO_AUTO_TRANSITION] = updated.pomodoroAutoTransition
            p[Keys.WAKE_UP_TIME] = updated.wakeUpTime
            p[Keys.SCHOOL_TIMING] = updated.schoolTiming
            p[Keys.COACHING_TIMING] = updated.coachingTiming
            p[Keys.PREFERRED_WINDOW] = updated.preferredStudyWindow
            p[Keys.DARK_MODE] = updated.darkModeEnabled
            p[Keys.HAPTICS] = updated.hapticsEnabled
            p[Keys.AMBIENT_SOUND] = updated.ambientSoundType
            p[Keys.SOUND_VOLUME] = updated.soundVolume
            p[Keys.SCROLL_STOP_ENABLED] = updated.scrollStopEnabled
            p[Keys.SCROLL_STOP_ONLY_FOCUS] = updated.scrollStopOnlyInFocus
            p[Keys.SCROLL_STOP_STRICT] = updated.scrollStopStrictMode
            p[Keys.SCROLL_STOP_TRIGGER_MODE] = updated.scrollStopTriggerMode
            p[Keys.SCROLL_STOP_PLATFORMS_CSV] = updated.scrollStopPlatformsCsv
            p[Keys.SCROLL_STOP_PAUSED_UNTIL] = updated.scrollStopPausedUntilMillis
            p[Keys.SCROLL_STOP_SCHEDULE_IDS] = updated.scrollStopScheduleIdsCsv
            p[Keys.SCROLL_STOP_ALLOWED_ENABLED] = updated.scrollStopAllowedWindowEnabled
            p[Keys.SCROLL_STOP_ALLOWED_START_H] = updated.scrollStopAllowedStartHour
            p[Keys.SCROLL_STOP_ALLOWED_START_M] = updated.scrollStopAllowedStartMinute
            p[Keys.SCROLL_STOP_ALLOWED_END_H] = updated.scrollStopAllowedEndHour
            p[Keys.SCROLL_STOP_ALLOWED_END_M] = updated.scrollStopAllowedEndMinute
            p[Keys.ACCESSIBILITY_DISCLOSURE] = updated.accessibilityDisclosureAccepted
            p[Keys.YT_STUDY_MODE] = updated.youtubeStudyModeEnabled
            p[Keys.YT_STRICT_FALLBACK] = updated.youtubeStrictBlockFallback
            p[Keys.YT_CUSTOM_CATEGORIES_CSV] = updated.customStudyCategoriesCsv
            p[Keys.NOTIF_ENABLED] = updated.notificationsEnabled
            p[Keys.NOTIF_SCHEDULE] = updated.scheduleRemindersEnabled
            p[Keys.NOTIF_SCHEDULE_LEAD_MIN] = updated.scheduleReminderLeadMinutes.coerceIn(5, 30)
            p[Keys.NOTIF_GOAL] = updated.goalRemindersEnabled
            p[Keys.NOTIF_GOAL_HOUR] = updated.goalReminderHour.coerceIn(15, 22)
            p[Keys.NOTIF_COMPLETION] = updated.completionRemindersEnabled
            p[Keys.NOTIF_BREAK] = updated.breakRemindersEnabled
            p[Keys.NOTIF_EXAM] = updated.examRemindersEnabled
            p[Keys.NOTIF_EXAM_HOUR] = updated.examReminderHour.coerceIn(6, 20)
            p[Keys.NOTIF_WEEKLY_SUMMARY] = updated.weeklySummaryRemindersEnabled
            p[Keys.REST_DAYS_MASK] = updated.restDaysMask
            p[Keys.TOTAL_XP] = updated.totalXp
            p[Keys.AVATAR_COLOR] = updated.avatarColorIndex
            p[Keys.LANGUAGE] = updated.languageCode
            p[Keys.MASTER_SOUND] = updated.masterSoundEnabled
            p[Keys.UI_SOUNDS] = updated.uiSoundsEnabled
            p[Keys.ACHIEVEMENT_SOUNDS] = updated.achievementSoundsEnabled
            p[Keys.STREAK_SOUNDS] = updated.streakSoundsEnabled
            p[Keys.TIMER_ALARM_SOUND] = updated.timerAlarmSoundEnabled
            p[Keys.SELECTED_ALARM_SOUND] = updated.selectedAlarmSound
            p[Keys.ALARM_VIBRATION] = updated.alarmVibrationEnabled
            p[Keys.TIMER_WARNING_ENABLED] = updated.timerWarningEnabled
            p[Keys.TIMER_WARNING_MINUTES] = updated.timerWarningMinutes.coerceIn(1, 30)
            p[Keys.ANIMATIONS_ENABLED] = updated.animationsEnabled
            p[Keys.REDUCED_MOTION] = updated.reducedMotion
            p[Keys.CELEBRATION_EFFECTS] = updated.celebrationEffectsEnabled
            p[Keys.CONFETTI_ENABLED] = updated.confettiEnabled
            p[Keys.NOTIF_ACHIEVEMENTS] = updated.achievementNotificationsEnabled
            p[Keys.LAST_DAILY_GOAL_CELEBRATED_DAY] = updated.lastDailyGoalCelebratedDayKey
            p[Keys.LAST_STREAK_MILESTONE_CELEBRATED] = updated.lastCelebratedStreakMilestone
            p[Keys.LAST_STREAK_DAY_CELEBRATED] = updated.lastStreakDayKeyCelebrated
            p[Keys.AVATAR_ID] = updated.avatarId
            p[Keys.USERNAME] = updated.username
            p[Keys.BIO] = updated.bio
            p[Keys.INTERESTS_CSV] = updated.interestsCsv
            p[Keys.SUBJECTS_CSV] = updated.subjectsCsv
            p[Keys.PINNED_BADGES_CSV] = updated.pinnedBadgesCsv
            p[Keys.PROFILE_VISIBILITY] = updated.profileVisibility
            p[Keys.SHARE_STREAK] = updated.shareStreak
            p[Keys.SHARE_ACTIVITY] = updated.shareActivity
            p[Keys.SHARE_IN_RANKINGS] = updated.shareInRankings
            p[Keys.FRIEND_CODE] = updated.friendCode
            p[Keys.HIGHEST_STREAK_RECORDED] = updated.highestStreakRecorded
        }
    }

    suspend fun saveTimerState(state: PersistedTimerState) {
        context.focentraDataStore.edit { p ->
            p[Keys.TIMER_ACTIVE] = state.isActive
            p[Keys.TIMER_PAUSED] = state.isPaused
            p[Keys.TIMER_MODE] = state.mode
            p[Keys.TIMER_BLOCKING_MODE] = state.blockingMode
            p[Keys.TIMER_SUBJECT_ID] = state.subjectId
            p[Keys.TIMER_SUBJECT_NAME] = state.subjectName
            p[Keys.TIMER_CHAPTER_ID] = state.chapterId
            p[Keys.TIMER_CHAPTER_NAME] = state.chapterName
            p[Keys.TIMER_TASK_ID] = state.taskId
            p[Keys.TIMER_TASK_TITLE] = state.taskTitle
            p[Keys.TIMER_TARGET_SEC] = state.targetDurationSeconds
            p[Keys.TIMER_STARTED_AT] = state.startedAtMillis
            p[Keys.TIMER_END_AT] = state.targetEndAtMillis
            p[Keys.TIMER_ACCUM_SEC] = state.accumulatedElapsedSeconds
            p[Keys.TIMER_ACCUM_MS] = state.accumulatedElapsedMillis
            p[Keys.TIMER_LAST_RESUMED] = state.lastResumedAtMillis
            p[Keys.TIMER_PAUSED_AT] = state.pausedAtMillis
            p[Keys.TIMER_POMO_PHASE] = state.pomodoroPhase
            p[Keys.TIMER_POMO_CYCLES] = state.completedPomodoroCycles
            p[Keys.TIMER_POMO_FOCUS_MIN] = state.pomodoroFocusMinutes
            p[Keys.TIMER_POMO_SHORT_MIN] = state.pomodoroShortBreakMinutes
            p[Keys.TIMER_POMO_LONG_MIN] = state.pomodoroLongBreakMinutes
            p[Keys.TIMER_POMO_CYCLES_LONG] = state.pomodoroCyclesBeforeLong
            p[Keys.TIMER_POMO_AUTO] = state.pomodoroAutoTransition
            p[Keys.TIMER_SHIELD_ENABLED] = state.focusShieldEnabled
            p[Keys.TIMER_BREAK_RESUME_AT] = state.breakResumeAtMillis
        }
    }

    suspend fun addXp(points: Int) {
        context.focentraDataStore.edit { p ->
            val current = p[Keys.TOTAL_XP] ?: 0
            p[Keys.TOTAL_XP] = current + points.coerceAtLeast(0)
        }
    }

    suspend fun clearAllPreferences() {
        context.focentraDataStore.edit { it.clear() }
    }
}
