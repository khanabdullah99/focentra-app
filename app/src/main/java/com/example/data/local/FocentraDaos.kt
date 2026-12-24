package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY priority DESC, name ASC")
    fun observeAll(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects ORDER BY priority DESC, name ASC")
    suspend fun getAllOnce(): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByName(name: String): SubjectEntity?

    @Query("SELECT * FROM subjects WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SubjectEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: SubjectEntity): Long

    @Update
    suspend fun update(item: SubjectEntity)

    @Delete
    suspend fun delete(item: SubjectEntity)

    @Query("DELETE FROM chapters WHERE subjectId = :subjectId")
    suspend fun deleteChaptersForSubject(subjectId: Long)

    @Query("UPDATE study_tasks SET subjectName = :newName WHERE subjectId = :subjectId")
    suspend fun renameSubjectInTasks(subjectId: Long, newName: String)

    @Query("UPDATE study_tasks SET subjectId = NULL, chapterId = NULL WHERE subjectId = :subjectId")
    suspend fun unlinkTasksForSubject(subjectId: Long)

    @Query("UPDATE study_tasks SET chapterId = NULL WHERE chapterId = :chapterId")
    suspend fun unlinkTasksForChapter(chapterId: Long)

    @Query("UPDATE schedule_blocks SET subjectName = :newName WHERE subjectId = :subjectId")
    suspend fun renameSubjectInSchedule(subjectId: Long, newName: String)

    @Query("UPDATE focus_sessions SET subjectName = :newName WHERE subjectId = :subjectId")
    suspend fun renameSubjectInSessions(subjectId: Long, newName: String)
}

@Dao
interface ChapterDao {
    @Query("SELECT * FROM chapters ORDER BY subjectId, priority DESC, id ASC")
    fun observeAll(): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId ORDER BY priority DESC, id ASC")
    fun observeBySubject(subjectId: Long): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ChapterEntity?

    @Query("SELECT * FROM chapters")
    suspend fun getAllOnce(): List<ChapterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ChapterEntity): Long

    @Update
    suspend fun update(item: ChapterEntity)

    @Delete
    suspend fun delete(item: ChapterEntity)
}

@Dao
interface StudyTaskDao {
    @Query("SELECT * FROM study_tasks ORDER BY CASE status WHEN 'IN_PROGRESS' THEN 0 WHEN 'NOT_STARTED' THEN 1 WHEN 'RESCHEDULED' THEN 2 ELSE 3 END, CASE priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END, createdAtMillis DESC")
    fun observeAll(): Flow<List<StudyTaskEntity>>

    @Query("SELECT * FROM study_tasks")
    suspend fun getAllOnce(): List<StudyTaskEntity>

    @Query("SELECT * FROM study_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): StudyTaskEntity?

    @Query("SELECT COUNT(*) FROM study_tasks WHERE status = 'COMPLETED'")
    suspend fun countCompleted(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: StudyTaskEntity): Long

    @Update
    suspend fun update(item: StudyTaskEntity)

    @Delete
    suspend fun delete(item: StudyTaskEntity)
}

@Dao
interface ScheduleBlockDao {
    @Query("SELECT * FROM schedule_blocks ORDER BY startHour ASC, startMinute ASC")
    fun observeAll(): Flow<List<ScheduleBlockEntity>>

    @Query("SELECT * FROM schedule_blocks ORDER BY startHour ASC, startMinute ASC")
    suspend fun getAllOnce(): List<ScheduleBlockEntity>

    @Query("SELECT * FROM schedule_blocks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScheduleBlockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ScheduleBlockEntity): Long

    @Update
    suspend fun update(item: ScheduleBlockEntity)

    @Delete
    suspend fun delete(item: ScheduleBlockEntity)

    @Query("DELETE FROM schedule_blocks")
    suspend fun clearAll()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAtMillis DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startedAtMillis DESC")
    suspend fun getAllOnce(): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions WHERE startedAtMillis = :startedAtMillis AND mode = :mode LIMIT 1")
    suspend fun findByStartTimeAndMode(startedAtMillis: Long, mode: String): FocusSessionEntity?

    @Query("SELECT COALESCE(SUM(actualDurationSeconds), 0) FROM focus_sessions WHERE dayKey = :dayKey")
    suspend fun getTotalSecondsForDay(dayKey: String): Int

    @Query("SELECT COALESCE(SUM(actualDurationSeconds), 0) FROM focus_sessions")
    suspend fun getTotalSecondsAllTime(): Int

    @Query("SELECT COUNT(*) FROM focus_sessions WHERE completed = 1 AND actualDurationSeconds >= 60")
    suspend fun countCompletedValid(): Int

    @Query("SELECT COUNT(*) FROM focus_sessions WHERE mode = 'POMODORO' AND completed = 1")
    suspend fun countCompletedPomodoros(): Int

    @Query("SELECT COALESCE(SUM(actualDurationSeconds), 0) FROM focus_sessions WHERE dayKey >= :fromDayKey")
    suspend fun getTotalSecondsSince(fromDayKey: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: FocusSessionEntity): Long

    @Update
    suspend fun update(item: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAll()
}

@Dao
interface BlockedAppRuleDao {
    @Query("SELECT * FROM blocked_app_rules ORDER BY category ASC, appLabel ASC")
    fun observeAll(): Flow<List<BlockedAppRuleEntity>>

    @Query("SELECT * FROM blocked_app_rules WHERE isBlockedDuringFocus = 1")
    suspend fun getBlockedOnce(): List<BlockedAppRuleEntity>

    @Query("SELECT * FROM blocked_app_rules WHERE dailyLimitMinutes > 0")
    suspend fun getLimitedRulesOnce(): List<BlockedAppRuleEntity>

    @Query("SELECT * FROM blocked_app_rules")
    suspend fun getAllOnce(): List<BlockedAppRuleEntity>

    @Query("SELECT * FROM blocked_app_rules WHERE packageName = :pkg LIMIT 1")
    suspend fun getByPackageName(pkg: String): BlockedAppRuleEntity?

    @Query("UPDATE blocked_app_rules SET limitAlertedDayKey = :dayKey WHERE packageName = :pkg")
    suspend fun markLimitAlerted(pkg: String, dayKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: BlockedAppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<BlockedAppRuleEntity>)
}

@Dao
interface CustomBlockListDao {
    @Query("SELECT * FROM custom_block_lists ORDER BY name ASC")
    fun observeAll(): Flow<List<CustomBlockListEntity>>

    @Query("SELECT * FROM custom_block_lists ORDER BY name ASC")
    suspend fun getAllOnce(): List<CustomBlockListEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(list: CustomBlockListEntity): Long

    @Update
    suspend fun update(list: CustomBlockListEntity)

    @Delete
    suspend fun delete(list: CustomBlockListEntity)
}

@Dao
interface BlockingScheduleDao {
    @Query("SELECT * FROM blocking_schedules ORDER BY startHour ASC, startMinute ASC")
    fun observeAll(): Flow<List<BlockingScheduleEntity>>

    @Query("SELECT * FROM blocking_schedules")
    suspend fun getAllOnce(): List<BlockingScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: BlockingScheduleEntity): Long

    @Update
    suspend fun update(schedule: BlockingScheduleEntity)

    @Query("UPDATE blocking_schedules SET customListId = NULL WHERE customListId = :listId")
    suspend fun unlinkCustomList(listId: Long)

    @Delete
    suspend fun delete(schedule: BlockingScheduleEntity)
}

@Dao
interface DistractionLogDao {
    @Query("SELECT * FROM distraction_logs ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<DistractionLogEntity>>

    @Query("SELECT * FROM distraction_logs ORDER BY timestampMillis DESC")
    suspend fun getAllOnce(): List<DistractionLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: DistractionLogEntity): Long

    @Delete
    suspend fun delete(log: DistractionLogEntity)
}

@Dao
interface ExamProfileDao {
    @Query("SELECT * FROM exam_profiles ORDER BY examDateMillis ASC")
    fun observeAll(): Flow<List<ExamProfileEntity>>

    @Query("SELECT * FROM exam_profiles ORDER BY examDateMillis ASC")
    suspend fun getAllOnce(): List<ExamProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exam: ExamProfileEntity): Long

    @Update
    suspend fun update(exam: ExamProfileEntity)

    @Delete
    suspend fun delete(exam: ExamProfileEntity)
}

@Dao
interface SavedStudyVideoDao {
    @Query("SELECT * FROM saved_study_videos ORDER BY addedAtMillis DESC")
    fun observeAll(): Flow<List<SavedStudyVideoEntity>>

    @Query("SELECT * FROM saved_study_videos ORDER BY addedAtMillis DESC")
    suspend fun getAllOnce(): List<SavedStudyVideoEntity>

    @Query("SELECT * FROM saved_study_videos WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SavedStudyVideoEntity?

    @Query("SELECT * FROM saved_study_videos WHERE LOWER(url) = LOWER(:url) LIMIT 1")
    suspend fun findByUrl(url: String): SavedStudyVideoEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(video: SavedStudyVideoEntity): Long

    @Update
    suspend fun update(video: SavedStudyVideoEntity)

    @Delete
    suspend fun delete(video: SavedStudyVideoEntity)
}

@Dao
interface StudyRoomDao {
    @Query("SELECT * FROM study_rooms ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<StudyRoomEntity>>

    @Query("SELECT * FROM study_rooms ORDER BY createdAtMillis DESC")
    suspend fun getAllOnce(): List<StudyRoomEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(room: StudyRoomEntity): Long

    @Update
    suspend fun update(room: StudyRoomEntity)

    @Delete
    suspend fun delete(room: StudyRoomEntity)
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY CASE WHEN unlockedAtMillis IS NOT NULL THEN 0 ELSE 1 END, unlockedAtMillis DESC, targetValue ASC")
    fun observeAll(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAllOnce(): List<AchievementEntity>

    @Query("SELECT * FROM achievements WHERE code = :code LIMIT 1")
    suspend fun getByCode(code: String): AchievementEntity?

    @Query("SELECT * FROM achievements WHERE unlockedAtMillis IS NOT NULL AND celebrationViewed = 0 ORDER BY unlockedAtMillis ASC")
    suspend fun getUnseenUnlocked(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<AchievementEntity>)

    @Update
    suspend fun update(item: AchievementEntity)

    @Query("UPDATE achievements SET celebrationViewed = 1 WHERE code = :code")
    suspend fun markCelebrationViewed(code: String)

    @Query("UPDATE achievements SET celebrationViewed = 1 WHERE unlockedAtMillis IS NOT NULL")
    suspend fun markAllCelebrationsViewed()

    @Query("UPDATE achievements SET currentValue = 0, unlockedAtMillis = NULL, celebrationViewed = 0, eventSource = ''")
    suspend fun resetAllProgress()
}

@Dao
interface AchievementEventDao {
    @Query("SELECT * FROM achievement_events WHERE achievementCode = :code ORDER BY eventTimestampMillis DESC")
    fun observeForAchievement(code: String): Flow<List<AchievementEventEntity>>

    @Query("SELECT * FROM achievement_events ORDER BY eventTimestampMillis DESC LIMIT 50")
    fun observeRecent(): Flow<List<AchievementEventEntity>>

    @Query("SELECT * FROM achievement_events WHERE achievementCode = :code AND eventType = :eventType LIMIT 1")
    suspend fun findEvent(code: String, eventType: String): AchievementEventEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: AchievementEventEntity): Long

    @Query("DELETE FROM achievement_events")
    suspend fun clearAll()
}

