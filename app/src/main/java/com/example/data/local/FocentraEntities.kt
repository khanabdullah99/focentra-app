package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "subjects",
    indices = [Index(value = ["name"], unique = true)]
)
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long = 0xFF37D66FL,
    val targetHoursPerWeek: Int = 5,
    val priority: Int = 2, // 1=Low, 2=Medium, 3=High
    val iconKey: String = "book",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chapters",
    indices = [Index(value = ["subjectId"])]
)
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val name: String,
    val status: String = "NOT_STARTED", // NOT_STARTED, LEARNING, REVISED, PRACTICED, MASTERED
    val difficulty: Int = 2, // 1=Easy, 2=Medium, 3=Hard
    val priority: Int = 2, // 1=Low, 2=Medium, 3=High
    val completionPercent: Int = 0, // 0..100
    val estimatedMinutes: Int = 90,
    val actualMinutes: Int = 0,
    val notes: String = "",
    val completedAtMillis: Long? = null
)

@Entity(
    tableName = "study_tasks",
    indices = [Index(value = ["status"]), Index(value = ["subjectId"])]
)
data class StudyTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subjectId: Long? = null,
    val subjectName: String = "General",
    val chapterId: Long? = null,
    val description: String = "",
    val estimatedMinutes: Int = 45,
    val actualMinutes: Int = 0,
    val priority: String = "MEDIUM", // LOW, MEDIUM, HIGH
    val category: String = "LEARN_CONCEPTS",
    val deadlineMillis: Long? = null,
    val status: String = "NOT_STARTED", // NOT_STARTED, IN_PROGRESS, COMPLETED, RESCHEDULED
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "schedule_blocks",
    indices = [
        Index(value = ["dayOfWeek", "startHour", "startMinute"]),
        Index(value = ["scheduledDateKey"])
    ]
)
data class ScheduleBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subjectId: Long? = null,
    val subjectName: String = "General",
    val chapterId: Long? = null,
    val chapterName: String = "",
    val taskId: Long? = null,
    val taskTitle: String = "",
    val scheduledDateKey: String = "", // yyyy-MM-dd for ONCE / specific date override; empty for recurring
    val dayOfWeek: Int = 0, // 0=Daily, 1=Mon..7=Sun (for legacy & WEEKLY)
    val startHour: Int = 17,
    val startMinute: Int = 0,
    val durationMinutes: Int = 60,
    val priority: String = "MEDIUM", // LOW, MEDIUM, HIGH
    val repeatRule: String = "DAILY", // ONCE, DAILY, WEEKDAYS, WEEKLY, CUSTOM
    val repeatDaysMask: Int = 0b1111111, // Mon=bit0..Sun=bit6 (used for CUSTOM)
    val notes: String = "",
    val slotType: String = "EVENING", // MORNING, AFTERNOON, EVENING, NIGHT
    val lastCompletedDayKey: String = "",
    val completedDayKeys: String = "", // comma-separated yyyy-MM-dd keys for multi-day history
    val skippedDayKeys: String = "", // comma-separated yyyy-MM-dd keys when single occurrence rescheduled/skipped
    val sessionKind: String = "STUDY" // STUDY, REVISION, PRACTICE, FLEXIBLE
)

@Entity(
    tableName = "focus_sessions",
    indices = [Index(value = ["dayKey"]), Index(value = ["startedAtMillis"]), Index(value = ["subjectId"])]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long? = null,
    val subjectName: String = "General",
    val chapterId: Long? = null,
    val chapterName: String = "",
    val taskId: Long? = null,
    val taskTitle: String = "",
    val mode: String = "COUNTDOWN", // COUNTDOWN, STOPWATCH, POMODORO, DEEP_FOCUS
    val blockingMode: String = "NORMAL", // NORMAL, COMMITMENT, FLEXIBLE
    val targetDurationSeconds: Int = 1500,
    val actualDurationSeconds: Int = 0,
    val startedAtMillis: Long = System.currentTimeMillis(),
    val endedAtMillis: Long = System.currentTimeMillis(),
    val dayKey: String = "",
    val completed: Boolean = true,
    val exitedEarly: Boolean = false,
    val reflectionCompletedTarget: Boolean? = null,
    val reflectionFocusRating: Int? = null,
    val reflectionNote: String = "",
    val xpEarned: Int = 0
)

@Entity(tableName = "blocked_app_rules")
data class BlockedAppRuleEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val category: String = "OTHER", // SOCIAL, ENTERTAINMENT, GAMES, BROWSER, OTHER
    val isBlockedDuringFocus: Boolean = false,
    val dailyLimitMinutes: Int = 0, // 0 = no limit
    val isScrollStopEnabled: Boolean = false,
    val limitAlertedDayKey: String = "" // prevents repeated limit notifications on same day
)

@Entity(tableName = "custom_block_lists")
data class CustomBlockListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val packagesCsv: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "blocking_schedules")
data class BlockingScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startHour: Int = 17,
    val startMinute: Int = 0,
    val endHour: Int = 21,
    val endMinute: Int = 0,
    val daysMask: Int = 0b1111111, // Mon=bit0..Sun=bit6
    val isEnabled: Boolean = true,
    val temporarilyPaused: Boolean = false,
    val blockedPackagesCsv: String = "", // empty = uses global focus blocked apps
    val customListId: Long? = null
)

@Entity(
    tableName = "distraction_logs",
    indices = [Index(value = ["dayKey"]), Index(value = ["timestampMillis"])]
)
data class DistractionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reason: String, // SOCIAL_MEDIA, NOTIFICATIONS, GAMING, BROWSING, TIREDNESS, ENVIRONMENT, OTHER
    val note: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
    val hourOfDay: Int = 18,
    val dayKey: String = ""
)

@Entity(
    tableName = "exam_profiles",
    indices = [Index(value = ["examDateMillis"])]
)
data class ExamProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val boardOrType: String = "CBSE",
    val examDateMillis: Long,
    val targetHoursTotal: Int = 120,
    val notes: String = "",
    val subjectsCsv: String = "",
    val revisionTargetCount: Int = 5,
    val practiceTargetCount: Int = 10
)

@Entity(
    tableName = "saved_study_videos",
    indices = [
        Index(value = ["url"], unique = true),
        Index(value = ["subjectName"]),
        Index(value = ["lastOpenedAtMillis"])
    ]
)
data class SavedStudyVideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val channelName: String,
    val url: String,
    val subjectName: String = "General",
    val isChannel: Boolean = false,
    val isCompleted: Boolean = false,
    val notes: String = "",
    val addedAtMillis: Long = System.currentTimeMillis(),
    val contentType: String = "VIDEO", // VIDEO, PLAYLIST, CHANNEL
    val chapterName: String = "",
    val lastOpenedAtMillis: Long = 0L,
    val openCount: Int = 0,
    val completedAtMillis: Long? = null,
    val youtubeId: String = ""
)

@Entity(
    tableName = "study_rooms",
    indices = [Index(value = ["inviteCode"])]
)
data class StudyRoomEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String = "General",
    val examTag: String = "CBSE",
    val inviteCode: String = "",
    val isPrivate: Boolean = false,
    val createdByNickname: String = "Student",
    val sessionDurationMinutes: Int = 50,
    val activeSessionEndMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val code: String,
    val title: String,
    val description: String,
    val targetValue: Int,
    val currentValue: Int = 0,
    val unlockedAtMillis: Long? = null,
    val iconName: String = "trophy",
    val category: String = "FOCUS", // FOCUS, CONSISTENCY, GOALS, TIME, PLANNING, SUBJECT, SPECIAL
    val tier: String = "BRONZE", // BRONZE, SILVER, GOLD, PLATINUM, SPECIAL
    val celebrationViewed: Boolean = false,
    val eventSource: String = ""
)

@Entity(
    tableName = "achievement_events",
    indices = [Index(value = ["achievementCode"])]
)
data class AchievementEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val achievementCode: String,
    val eventType: String, // UNLOCKED, CELEBRATED, PROGRESS_MILESTONE
    val sourceRecordId: String = "",
    val eventTimestampMillis: Long = System.currentTimeMillis()
)

