package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubjectEntity::class,
        ChapterEntity::class,
        StudyTaskEntity::class,
        ScheduleBlockEntity::class,
        FocusSessionEntity::class,
        BlockedAppRuleEntity::class,
        CustomBlockListEntity::class,
        BlockingScheduleEntity::class,
        DistractionLogEntity::class,
        ExamProfileEntity::class,
        SavedStudyVideoEntity::class,
        StudyRoomEntity::class,
        AchievementEntity::class,
        AchievementEventEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class FocentraDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun chapterDao(): ChapterDao
    abstract fun studyTaskDao(): StudyTaskDao
    abstract fun scheduleBlockDao(): ScheduleBlockDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun blockedAppRuleDao(): BlockedAppRuleDao
    abstract fun customBlockListDao(): CustomBlockListDao
    abstract fun blockingScheduleDao(): BlockingScheduleDao
    abstract fun distractionLogDao(): DistractionLogDao
    abstract fun examProfileDao(): ExamProfileDao
    abstract fun savedStudyVideoDao(): SavedStudyVideoDao
    abstract fun studyRoomDao(): StudyRoomDao
    abstract fun achievementDao(): AchievementDao
    abstract fun achievementEventDao(): AchievementEventDao

    companion object {
        @Volatile
        private var INSTANCE: FocentraDatabase? = null

        /**
         * Preserves all existing v1 user data while deduplicating subjects/videos
         * and creating performance indices introduced in schema v2.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Remove duplicate subject names (keeping earliest id) before creating unique index
                db.execSQL(
                    """
                    DELETE FROM subjects
                    WHERE id NOT IN (SELECT MIN(id) FROM subjects GROUP BY name)
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_subjects_name ON subjects (name)")

                // Remove duplicate video URLs (keeping earliest id) before creating unique index
                db.execSQL(
                    """
                    DELETE FROM saved_study_videos
                    WHERE id NOT IN (SELECT MIN(id) FROM saved_study_videos GROUP BY url)
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_saved_study_videos_url ON saved_study_videos (url)")

                // Query performance indices
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chapters_subjectId ON chapters (subjectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_study_tasks_status ON study_tasks (status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_study_tasks_subjectId ON study_tasks (subjectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_schedule_blocks_dayOfWeek_startHour_startMinute ON schedule_blocks (dayOfWeek, startHour, startMinute)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_focus_sessions_dayKey ON focus_sessions (dayKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_focus_sessions_startedAtMillis ON focus_sessions (startedAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_focus_sessions_subjectId ON focus_sessions (subjectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_distraction_logs_dayKey ON distraction_logs (dayKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_distraction_logs_timestampMillis ON distraction_logs (timestampMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_exam_profiles_examDateMillis ON exam_profiles (examDateMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_study_rooms_inviteCode ON study_rooms (inviteCode)")
            }
        }

        /**
         * Preserves all existing v2 user data while adding subject icon customization
         * and rich chapter tracking columns (priority, completionPercent, actualMinutes,
         * notes, completedAtMillis).
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE subjects ADD COLUMN iconKey TEXT NOT NULL DEFAULT 'book'")
                db.execSQL("ALTER TABLE chapters ADD COLUMN priority INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE chapters ADD COLUMN completionPercent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chapters ADD COLUMN actualMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chapters ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chapters ADD COLUMN completedAtMillis INTEGER")

                // Backfill chapter completionPercent from existing revision status
                db.execSQL(
                    """
                    UPDATE chapters SET completionPercent = CASE status
                        WHEN 'MASTERED' THEN 100
                        WHEN 'PRACTICED' THEN 80
                        WHEN 'REVISED' THEN 60
                        WHEN 'LEARNING' THEN 30
                        ELSE 0
                    END
                    """.trimIndent()
                )
            }
        }

        /**
         * Preserves all existing v3 user data while upgrading schedule_blocks into a full
         * calendar/timetable model (chapter/task links, specific dates, priority, repetition,
         * notes, multi-day completion/skip history) and adding chapter tracking to focus_sessions.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN chapterId INTEGER")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN chapterName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN taskId INTEGER")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN taskTitle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN scheduledDateKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN priority TEXT NOT NULL DEFAULT 'MEDIUM'")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN repeatRule TEXT NOT NULL DEFAULT 'DAILY'")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN repeatDaysMask INTEGER NOT NULL DEFAULT 127")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN completedDayKeys TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN skippedDayKeys TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE schedule_blocks ADD COLUMN sessionKind TEXT NOT NULL DEFAULT 'STUDY'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_schedule_blocks_scheduledDateKey ON schedule_blocks (scheduledDateKey)")

                // Backfill repeatRule and completedDayKeys from existing dayOfWeek / lastCompletedDayKey
                db.execSQL(
                    """
                    UPDATE schedule_blocks
                    SET repeatRule = CASE WHEN dayOfWeek = 0 THEN 'DAILY' ELSE 'WEEKLY' END,
                        repeatDaysMask = CASE WHEN dayOfWeek BETWEEN 1 AND 7 THEN (1 << (dayOfWeek - 1)) ELSE 127 END,
                        completedDayKeys = CASE WHEN lastCompletedDayKey != '' THEN lastCompletedDayKey ELSE '' END
                    """.trimIndent()
                )

                db.execSQL("ALTER TABLE focus_sessions ADD COLUMN chapterId INTEGER")
                db.execSQL("ALTER TABLE focus_sessions ADD COLUMN chapterName TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * Preserves all existing v4 user data while adding custom blocking lists,
         * schedule-specific blocked app overrides, and once-per-day usage limit alert tracking.
         */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE blocked_app_rules ADD COLUMN limitAlertedDayKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE blocking_schedules ADD COLUMN blockedPackagesCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE blocking_schedules ADD COLUMN customListId INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_block_lists` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `packagesCsv` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Preserves all existing v5 user data while upgrading saved_study_videos into a full
         * distraction-reduced YouTube Study Library (content type, chapter, offline notes,
         * recently opened history, completion timestamp, and validated YouTube ID).
         */
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_study_videos ADD COLUMN contentType TEXT NOT NULL DEFAULT 'VIDEO'")
                db.execSQL("ALTER TABLE saved_study_videos ADD COLUMN chapterName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_study_videos ADD COLUMN lastOpenedAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_study_videos ADD COLUMN openCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_study_videos ADD COLUMN completedAtMillis INTEGER")
                db.execSQL("ALTER TABLE saved_study_videos ADD COLUMN youtubeId TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE saved_study_videos SET contentType = 'CHANNEL' WHERE isChannel = 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_study_videos_subjectName ON saved_study_videos (subjectName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_study_videos_lastOpenedAtMillis ON saved_study_videos (lastOpenedAtMillis)")
            }
        }

        /**
         * Preserves all existing v6 user data while adding subject associations and
         * revision/practice targets to exam_profiles.
         */
        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exam_profiles ADD COLUMN subjectsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exam_profiles ADD COLUMN revisionTargetCount INTEGER NOT NULL DEFAULT 5")
                db.execSQL("ALTER TABLE exam_profiles ADD COLUMN practiceTargetCount INTEGER NOT NULL DEFAULT 10")
            }
        }

        /**
         * Preserves all existing v7 user data while expanding achievements with categories,
         * rarity tiers, celebration tracking, and an achievement_events history table.
         * Pre-existing unlocked achievements are marked as viewed so upgrades never replay celebrations.
         */
        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE achievements ADD COLUMN category TEXT NOT NULL DEFAULT 'FOCUS'")
                db.execSQL("ALTER TABLE achievements ADD COLUMN tier TEXT NOT NULL DEFAULT 'BRONZE'")
                db.execSQL("ALTER TABLE achievements ADD COLUMN celebrationViewed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE achievements ADD COLUMN eventSource TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE achievements SET celebrationViewed = 1 WHERE unlockedAtMillis IS NOT NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `achievement_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `achievementCode` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `sourceRecordId` TEXT NOT NULL,
                        `eventTimestampMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_achievement_events_achievementCode ON achievement_events (achievementCode)")
            }
        }

        fun getInstance(context: Context): FocentraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocentraDatabase::class.java,
                    "focentra_db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
