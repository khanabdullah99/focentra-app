package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AchievementEntity
import com.example.data.local.AchievementEventEntity
import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.ChapterEntity
import com.example.data.local.CustomBlockListEntity
import com.example.data.local.DistractionLogEntity
import com.example.data.local.ExamProfileEntity
import com.example.data.local.FocentraDatabase
import com.example.data.local.FocusSessionEntity
import com.example.data.local.PersistedTimerState
import com.example.data.local.PreferencesRepository
import com.example.data.local.SavedStudyVideoEntity
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyRoomEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserPreferences
import com.example.domain.AchievementCatalog
import com.example.domain.AchievementStatsInput
import com.example.domain.PlannerEngine
import com.example.domain.StudyProgressCalculator
import com.example.domain.TimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

class FocentraRepository(
    private val context: Context,
    private val db: FocentraDatabase,
    val prefs: PreferencesRepository
) {
    val subjects: Flow<List<SubjectEntity>> = db.subjectDao().observeAll()
    val chapters: Flow<List<ChapterEntity>> = db.chapterDao().observeAll()
    val tasks: Flow<List<StudyTaskEntity>> = db.studyTaskDao().observeAll()
    val scheduleBlocks: Flow<List<ScheduleBlockEntity>> = db.scheduleBlockDao().observeAll()
    val focusSessions: Flow<List<FocusSessionEntity>> = db.focusSessionDao().observeAll()
    val blockedAppRules: Flow<List<BlockedAppRuleEntity>> = db.blockedAppRuleDao().observeAll()
    val customBlockLists: Flow<List<CustomBlockListEntity>> = db.customBlockListDao().observeAll()
    val blockingSchedules: Flow<List<BlockingScheduleEntity>> = db.blockingScheduleDao().observeAll()
    val distractionLogs: Flow<List<DistractionLogEntity>> = db.distractionLogDao().observeAll()
    val examProfiles: Flow<List<ExamProfileEntity>> = db.examProfileDao().observeAll()
    val savedVideos: Flow<List<SavedStudyVideoEntity>> = db.savedStudyVideoDao().observeAll()
    val studyRooms: Flow<List<StudyRoomEntity>> = db.studyRoomDao().observeAll()
    val achievements: Flow<List<AchievementEntity>> = db.achievementDao().observeAll()
    val achievementEvents: Flow<List<AchievementEventEntity>> = db.achievementEventDao().observeRecent()
    val userPreferences: Flow<UserPreferences> = prefs.userPreferences
    val timerState: Flow<PersistedTimerState> = prefs.persistedTimerState

    suspend fun seedAchievementsIfEmpty() {
        val defs = AchievementCatalog.definitions()
        db.achievementDao().insertAll(defs)
        // Ensure pre-existing v7 rows get their proper catalog metadata without touching unlock state or celebrationViewed
        val existingByCode = db.achievementDao().getAllOnce().associateBy { it.code }
        defs.forEach { def ->
            val current = existingByCode[def.code]
            if (current != null && (current.category != def.category || current.tier != def.tier || current.iconName != def.iconName)) {
                db.achievementDao().update(
                    current.copy(
                        title = def.title,
                        description = def.description,
                        iconName = def.iconName,
                        category = def.category,
                        tier = def.tier
                    )
                )
            }
        }
    }

    suspend fun addSubject(
        name: String,
        colorHex: Long,
        targetHours: Int,
        priority: Int,
        iconKey: String = "book"
    ): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return -1L
        val existing = db.subjectDao().findByName(clean)
        if (existing != null) return existing.id
        return db.subjectDao().insert(
            SubjectEntity(
                name = clean,
                colorHex = colorHex,
                targetHoursPerWeek = targetHours.coerceIn(1, 60),
                priority = priority.coerceIn(1, 3),
                iconKey = iconKey.ifBlank { "book" }
            )
        )
    }

    suspend fun updateSubject(subject: SubjectEntity): Boolean {
        val clean = subject.name.trim()
        if (clean.isEmpty()) return false
        val conflict = db.subjectDao().findByName(clean)
        if (conflict != null && conflict.id != subject.id) return false
        db.withTransaction {
            val existing = db.subjectDao().getById(subject.id)
            val normalized = subject.copy(
                name = clean,
                targetHoursPerWeek = subject.targetHoursPerWeek.coerceIn(1, 60),
                priority = subject.priority.coerceIn(1, 3),
                iconKey = subject.iconKey.ifBlank { "book" }
            )
            db.subjectDao().update(normalized)
            if (existing != null && existing.name != clean) {
                db.subjectDao().renameSubjectInTasks(subject.id, clean)
                db.subjectDao().renameSubjectInSchedule(subject.id, clean)
                db.subjectDao().renameSubjectInSessions(subject.id, clean)
            }
        }
        return true
    }

    suspend fun deleteSubject(subject: SubjectEntity) = db.withTransaction {
        db.subjectDao().unlinkTasksForSubject(subject.id)
        db.subjectDao().deleteChaptersForSubject(subject.id)
        db.subjectDao().delete(subject)
    }

    suspend fun addChapter(
        subjectId: Long,
        name: String,
        difficulty: Int,
        estMinutes: Int,
        priority: Int = 2,
        completionPercent: Int = 0,
        notes: String = ""
    ): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return -1L
        val pct = completionPercent.coerceIn(0, 100)
        val status = StudyProgressCalculator.statusForCompletion(pct, "NOT_STARTED")
        return db.chapterDao().insert(
            ChapterEntity(
                subjectId = subjectId,
                name = clean,
                status = status,
                difficulty = difficulty.coerceIn(1, 3),
                priority = priority.coerceIn(1, 3),
                completionPercent = pct,
                estimatedMinutes = estMinutes.coerceAtLeast(10),
                actualMinutes = 0,
                notes = notes.trim(),
                completedAtMillis = if (pct >= 100) System.currentTimeMillis() else null
            )
        )
    }

    suspend fun updateChapter(chapter: ChapterEntity) {
        db.withTransaction {
            val existing = db.chapterDao().getById(chapter.id)
            val clampedPct = chapter.completionPercent.coerceIn(0, 100)
            val isComplete = chapter.status == "MASTERED" || clampedPct >= 100
            val finalPct = if (chapter.status == "MASTERED") 100 else clampedPct
            val finalStatus = if (finalPct >= 100) "MASTERED" else chapter.status
            // Preserve original completion timestamp so repeated edits never duplicate weekly chapter goal counts
            val completedAt = when {
                isComplete -> existing?.completedAtMillis ?: chapter.completedAtMillis ?: System.currentTimeMillis()
                else -> null
            }
            db.chapterDao().update(
                chapter.copy(
                    name = chapter.name.trim().ifBlank { existing?.name ?: chapter.name },
                    priority = chapter.priority.coerceIn(1, 3),
                    difficulty = chapter.difficulty.coerceIn(1, 3),
                    estimatedMinutes = chapter.estimatedMinutes.coerceAtLeast(5),
                    actualMinutes = chapter.actualMinutes.coerceAtLeast(0),
                    completionPercent = finalPct,
                    status = finalStatus,
                    notes = chapter.notes.trim(),
                    completedAtMillis = completedAt
                )
            )
        }
        recomputeAchievements(sourceRecordId = "chapter:${chapter.id}")
    }

    suspend fun deleteChapter(chapter: ChapterEntity) = db.withTransaction {
        db.subjectDao().unlinkTasksForChapter(chapter.id)
        db.chapterDao().delete(chapter)
    }

    suspend fun addTask(task: StudyTaskEntity): Long = db.studyTaskDao().insert(
        task.copy(
            title = task.title.trim(),
            subjectName = task.subjectName.trim().ifBlank { "General" },
            description = task.description.trim(),
            estimatedMinutes = task.estimatedMinutes.coerceIn(5, 600),
            actualMinutes = task.actualMinutes.coerceAtLeast(0)
        )
    )

    suspend fun updateTask(task: StudyTaskEntity) {
        val existing = db.studyTaskDao().getById(task.id)
        db.withTransaction {
            db.studyTaskDao().update(
                task.copy(
                    title = task.title.trim().ifBlank { existing?.title ?: task.title },
                    subjectName = task.subjectName.trim().ifBlank { "General" },
                    description = task.description.trim(),
                    estimatedMinutes = task.estimatedMinutes.coerceIn(5, 600),
                    actualMinutes = task.actualMinutes.coerceAtLeast(0)
                )
            )
            // Only propagate strictly positive manual actualMinutes delta to linked chapter (never double-count)
            val chapterId = task.chapterId
            val addedMin = if (existing != null) (task.actualMinutes - existing.actualMinutes) else 0
            if (chapterId != null && chapterId > 0L && addedMin > 0) {
                db.chapterDao().getById(chapterId)?.let { ch ->
                    db.chapterDao().update(ch.copy(actualMinutes = ch.actualMinutes + addedMin))
                }
            }
        }
        recomputeAchievements()
    }

    suspend fun deleteTask(task: StudyTaskEntity) = db.studyTaskDao().delete(task)

    suspend fun addScheduleBlock(block: ScheduleBlockEntity): Long {
        val id = db.scheduleBlockDao().insert(block)
        recomputeAchievements(sourceRecordId = "schedule:$id")
        return id
    }

    suspend fun updateScheduleBlock(block: ScheduleBlockEntity) = db.scheduleBlockDao().update(block)

    suspend fun deleteScheduleBlock(block: ScheduleBlockEntity) = db.scheduleBlockDao().delete(block)

    suspend fun toggleScheduleBlockCompleteOnDate(block: ScheduleBlockEntity, dateKey: String) {
        db.scheduleBlockDao().update(PlannerEngine.toggleCompletedOn(block, dateKey))
        recomputeAchievements(sourceRecordId = "schedule_done:${block.id}:$dateKey")
    }

    suspend fun rescheduleScheduleOccurrence(
        block: ScheduleBlockEntity,
        fromDateKey: String,
        toDateKey: String,
        newStartHour: Int,
        newStartMinute: Int,
        newDurationMinutes: Int
    ): Long = db.withTransaction {
        val safeHour = newStartHour.coerceIn(0, 23)
        val safeMin = newStartMinute.coerceIn(0, 59)
        val safeDur = newDurationMinutes.coerceIn(15, 240)
        val slotType = TimeUtils.slotTypeForHour(safeHour)
        if (block.repeatRule == "ONCE") {
            db.scheduleBlockDao().update(
                block.copy(
                    scheduledDateKey = toDateKey,
                    dayOfWeek = PlannerEngine.dayOfWeek1To7(toDateKey),
                    startHour = safeHour,
                    startMinute = safeMin,
                    durationMinutes = safeDur,
                    slotType = slotType
                )
            )
            block.id
        } else {
            // Skip only the single missed/moved occurrence so future recurring blocks stay intact
            db.scheduleBlockDao().update(PlannerEngine.markSkippedOn(block, fromDateKey))
            db.scheduleBlockDao().insert(
                block.copy(
                    id = 0L,
                    scheduledDateKey = toDateKey,
                    dayOfWeek = PlannerEngine.dayOfWeek1To7(toDateKey),
                    startHour = safeHour,
                    startMinute = safeMin,
                    durationMinutes = safeDur,
                    repeatRule = "ONCE",
                    repeatDaysMask = 1 shl PlannerEngine.dayBitIndex(toDateKey),
                    slotType = slotType,
                    lastCompletedDayKey = "",
                    completedDayKeys = "",
                    skippedDayKeys = "",
                    notes = if (block.notes.isBlank()) "Rescheduled from $fromDateKey" else block.notes
                )
            )
        }
    }

    suspend fun replaceScheduleWithGenerated(blocks: List<ScheduleBlockEntity>) = db.withTransaction {
        db.scheduleBlockDao().clearAll()
        blocks.forEach { db.scheduleBlockDao().insert(it) }
    }

    suspend fun recordFocusSession(session: FocusSessionEntity): Long {
        val withDay = session.copy(
            dayKey = session.dayKey.ifBlank { TimeUtils.dayKeyForMillis(session.startedAtMillis) }
        )
        var insertedNew = false
        val id = db.withTransaction {
            val existing = db.focusSessionDao().findByStartTimeAndMode(withDay.startedAtMillis, withDay.mode)
            if (existing != null) {
                return@withTransaction existing.id
            }
            insertedNew = true
            val insertedId = db.focusSessionDao().insert(withDay)
            val addedMin = withDay.actualDurationSeconds / 60
            var creditedChapterId: Long? = null
            // Update linked task and linked chapter actual time accurately without inflating short exits
            if (withDay.taskId != null && withDay.taskId > 0L) {
                db.studyTaskDao().getById(withDay.taskId)?.let { t ->
                    if (addedMin > 0) {
                        db.studyTaskDao().update(
                            t.copy(
                                actualMinutes = t.actualMinutes + addedMin,
                                status = if (withDay.reflectionCompletedTarget == true) "COMPLETED" else "IN_PROGRESS"
                            )
                        )
                        val chId = t.chapterId
                        if (chId != null && chId > 0L) {
                            db.chapterDao().getById(chId)?.let { ch ->
                                db.chapterDao().update(ch.copy(actualMinutes = ch.actualMinutes + addedMin))
                                creditedChapterId = chId
                            }
                        }
                    }
                }
            }
            // If launched from a scheduled block with a chapter but no task (or different chapter), credit once
            val directChId = withDay.chapterId
            if (addedMin > 0 && directChId != null && directChId > 0L && directChId != creditedChapterId) {
                db.chapterDao().getById(directChId)?.let { ch ->
                    db.chapterDao().update(ch.copy(actualMinutes = ch.actualMinutes + addedMin))
                }
            }
            insertedId
        }
        if (insertedNew) {
            if (withDay.xpEarned > 0) {
                prefs.addXp(withDay.xpEarned)
            }
            recomputeAchievements()
        }
        return id
    }

    suspend fun updateSessionReflection(sessionId: Long, completedTarget: Boolean, rating: Int, note: String) {
        val found = db.focusSessionDao().getById(sessionId) ?: return
        db.withTransaction {
            db.focusSessionDao().update(
                found.copy(
                    reflectionCompletedTarget = completedTarget,
                    reflectionFocusRating = rating.coerceIn(1, 5),
                    reflectionNote = note.trim()
                )
            )
            if (completedTarget && found.taskId != null && found.taskId > 0L) {
                db.studyTaskDao().getById(found.taskId)?.let { t ->
                    db.studyTaskDao().update(t.copy(status = "COMPLETED"))
                }
            }
        }
        if (completedTarget) recomputeAchievements()
    }

    suspend fun getTodayFocusedMinutes(): Int {
        return db.focusSessionDao().getTotalSecondsForDay(TimeUtils.todayKey()) / 60
    }

    suspend fun getScheduleBlocksOnce(): List<ScheduleBlockEntity> = db.scheduleBlockDao().getAllOnce()

    suspend fun getExamsOnce(): List<ExamProfileEntity> = db.examProfileDao().getAllOnce()

    suspend fun getAllAppRulesOnce(): List<BlockedAppRuleEntity> = db.blockedAppRuleDao().getAllOnce()

    suspend fun getBlockedRulesOnce(): List<BlockedAppRuleEntity> = db.blockedAppRuleDao().getBlockedOnce()

    suspend fun getLimitedAppRulesOnce(): List<BlockedAppRuleEntity> = db.blockedAppRuleDao().getLimitedRulesOnce()

    suspend fun getCustomBlockListsOnce(): List<CustomBlockListEntity> = db.customBlockListDao().getAllOnce()

    suspend fun getBlockingSchedulesOnce(): List<BlockingScheduleEntity> = db.blockingScheduleDao().getAllOnce()

    suspend fun markAppLimitAlerted(pkg: String, dayKey: String) =
        db.blockedAppRuleDao().markLimitAlerted(pkg, dayKey)

    suspend fun upsertAppRule(rule: BlockedAppRuleEntity) = db.blockedAppRuleDao().upsert(rule)

    suspend fun upsertAppRules(rules: List<BlockedAppRuleEntity>) = db.blockedAppRuleDao().upsertAll(rules)

    suspend fun saveCustomBlockList(list: CustomBlockListEntity): Long {
        val clean = list.copy(
            name = list.name.trim().ifBlank { "Custom List" },
            description = list.description.trim()
        )
        return if (clean.id > 0L) {
            db.customBlockListDao().update(clean)
            clean.id
        } else {
            db.customBlockListDao().insert(clean)
        }
    }

    suspend fun deleteCustomBlockList(list: CustomBlockListEntity) = db.withTransaction {
        db.blockingScheduleDao().unlinkCustomList(list.id)
        db.customBlockListDao().delete(list)
    }

    suspend fun addBlockingSchedule(schedule: BlockingScheduleEntity): Long = db.blockingScheduleDao().insert(schedule)

    suspend fun updateBlockingSchedule(schedule: BlockingScheduleEntity) = db.blockingScheduleDao().update(schedule)

    suspend fun deleteBlockingSchedule(schedule: BlockingScheduleEntity) = db.blockingScheduleDao().delete(schedule)

    suspend fun logDistraction(reason: String, note: String) {
        val cal = java.util.Calendar.getInstance()
        db.distractionLogDao().insert(
            DistractionLogEntity(
                reason = reason,
                note = note.trim(),
                timestampMillis = System.currentTimeMillis(),
                hourOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY),
                dayKey = TimeUtils.todayKey()
            )
        )
    }

    suspend fun deleteDistraction(log: DistractionLogEntity) = db.distractionLogDao().delete(log)

    suspend fun addExam(exam: ExamProfileEntity) = db.examProfileDao().insert(exam)

    suspend fun updateExam(exam: ExamProfileEntity) = db.examProfileDao().update(exam)

    suspend fun deleteExam(exam: ExamProfileEntity) = db.examProfileDao().delete(exam)

    suspend fun addSavedVideo(video: SavedStudyVideoEntity): Long {
        val cleanUrl = video.url.trim()
        val existing = db.savedStudyVideoDao().findByUrl(cleanUrl)
        if (existing != null) {
            db.savedStudyVideoDao().update(
                existing.copy(
                    title = video.title.trim(),
                    channelName = video.channelName.trim(),
                    subjectName = video.subjectName,
                    isChannel = video.isChannel,
                    contentType = video.contentType,
                    chapterName = video.chapterName.trim(),
                    notes = video.notes.trim(),
                    youtubeId = video.youtubeId.ifBlank { existing.youtubeId },
                    isCompleted = video.isCompleted,
                    completedAtMillis = if (video.isCompleted) {
                        video.completedAtMillis ?: existing.completedAtMillis ?: System.currentTimeMillis()
                    } else {
                        null
                    }
                )
            )
            return existing.id
        }
        return db.savedStudyVideoDao().insert(video.copy(url = cleanUrl))
    }

    suspend fun getSavedVideoById(id: Long): SavedStudyVideoEntity? = db.savedStudyVideoDao().getById(id)

    suspend fun recordSavedVideoOpened(video: SavedStudyVideoEntity, nowMillis: Long = System.currentTimeMillis()) {
        db.savedStudyVideoDao().update(
            video.copy(
                lastOpenedAtMillis = nowMillis,
                openCount = video.openCount + 1
            )
        )
    }

    suspend fun updateSavedVideo(video: SavedStudyVideoEntity) = db.savedStudyVideoDao().update(video)

    suspend fun deleteSavedVideo(video: SavedStudyVideoEntity) = db.savedStudyVideoDao().delete(video)

    suspend fun addStudyRoom(room: StudyRoomEntity) = db.studyRoomDao().insert(room)

    suspend fun updateStudyRoom(room: StudyRoomEntity) = db.studyRoomDao().update(room)

    suspend fun deleteStudyRoom(room: StudyRoomEntity) = db.studyRoomDao().delete(room)

    suspend fun recomputeAchievements(sourceRecordId: String = ""): List<AchievementEntity> {
        seedAchievementsIfEmpty()
        val sessions = db.focusSessionDao().getAllOnce()
        val tasks = db.studyTaskDao().getAllOnce()
        val subjects = db.subjectDao().getAllOnce()
        val chapters = db.chapterDao().getAllOnce()
        val scheduleBlocks = db.scheduleBlockDao().getAllOnce()
        val p = prefs.userPreferences.first()
        val now = System.currentTimeMillis()

        val progressMap = AchievementCatalog.evaluateAll(
            AchievementStatsInput(
                sessions = sessions,
                tasks = tasks,
                subjects = subjects,
                chapters = chapters,
                scheduleBlocks = scheduleBlocks,
                prefs = p,
                nowMillis = now
            )
        )

        val newlyUnlocked = mutableListOf<AchievementEntity>()
        db.withTransaction {
            db.achievementDao().getAllOnce().forEach { ach ->
                val computed = progressMap[ach.code] ?: ach.currentValue
                val currentVal = maxOf(0, computed)
                val wasUnlocked = ach.unlockedAtMillis != null
                val shouldUnlock = !wasUnlocked && currentVal >= ach.targetValue
                val updatedUnlockedAt = if (shouldUnlock) now else ach.unlockedAtMillis
                val updatedSource = if (shouldUnlock) sourceRecordId else ach.eventSource
                val updatedViewed = if (shouldUnlock) false else ach.celebrationViewed

                if (currentVal != ach.currentValue || updatedUnlockedAt != ach.unlockedAtMillis) {
                    val updated = ach.copy(
                        currentValue = currentVal,
                        unlockedAtMillis = updatedUnlockedAt,
                        celebrationViewed = updatedViewed,
                        eventSource = updatedSource
                    )
                    db.achievementDao().update(updated)
                    if (shouldUnlock) {
                        val existingEvent = db.achievementEventDao().findEvent(ach.code, "UNLOCKED")
                        if (existingEvent == null) {
                            db.achievementEventDao().insert(
                                AchievementEventEntity(
                                    achievementCode = ach.code,
                                    eventType = "UNLOCKED",
                                    sourceRecordId = sourceRecordId,
                                    eventTimestampMillis = now
                                )
                            )
                            newlyUnlocked += updated
                        }
                    }
                }
            }
        }
        return newlyUnlocked
    }

    suspend fun getUnseenUnlockedAchievements(): List<AchievementEntity> =
        db.achievementDao().getUnseenUnlocked()

    suspend fun markAchievementCelebrationViewed(code: String) {
        db.withTransaction {
            db.achievementDao().markCelebrationViewed(code)
            val existing = db.achievementEventDao().findEvent(code, "CELEBRATED")
            if (existing == null) {
                db.achievementEventDao().insert(
                    AchievementEventEntity(
                        achievementCode = code,
                        eventType = "CELEBRATED",
                        sourceRecordId = "overlay",
                        eventTimestampMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun markAllAchievementCelebrationsViewed() {
        db.achievementDao().markAllCelebrationsViewed()
    }

    fun observeAchievementEventsFor(code: String): Flow<List<AchievementEventEntity>> =
        db.achievementEventDao().observeForAchievement(code)

    suspend fun exportLocalDataAsJson(): String {
        val p = prefs.userPreferences.first()
        val root = JSONObject()
        root.put("app", "Focentra")
        root.put("schemaVersion", 7)
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put("profile", JSONObject().apply {
            put("nickname", p.nickname)
            put("studentCategory", p.studentCategory)
            put("classOrGrade", p.classOrGrade)
            put("board", p.boardOrCurriculum)
            put("dailyGoalMinutes", p.dailyGoalMinutes)
            put("weeklyGoalMinutes", p.weeklyGoalMinutes)
            put("monthlyGoalMinutes", p.monthlyGoalMinutes)
            put("dailySessionGoal", p.dailySessionGoal)
            put("weeklyChapterGoal", p.weeklyChapterGoal)
            put("preferredSessionMinutes", p.preferredSessionMinutes)
            put("shortBreakMinutes", p.shortBreakMinutes)
            put("longBreakMinutes", p.longBreakMinutes)
            put("pomodoroCyclesBeforeLong", p.pomodoroCyclesBeforeLong)
            put("totalXp", p.totalXp)
        })
        root.put("subjects", JSONArray().apply {
            db.subjectDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("name", s.name); put("targetHoursPerWeek", s.targetHoursPerWeek)
                    put("priority", s.priority); put("iconKey", s.iconKey)
                })
            }
        })
        root.put("chapters", JSONArray().apply {
            db.chapterDao().getAllOnce().forEach { c ->
                put(JSONObject().apply {
                    put("subjectId", c.subjectId); put("name", c.name); put("status", c.status)
                    put("difficulty", c.difficulty); put("priority", c.priority)
                    put("completionPercent", c.completionPercent); put("actualMinutes", c.actualMinutes)
                    put("notes", c.notes)
                    if (c.completedAtMillis != null) put("completedAtMillis", c.completedAtMillis)
                })
            }
        })
        root.put("tasks", JSONArray().apply {
            db.studyTaskDao().getAllOnce().forEach { t ->
                put(JSONObject().apply {
                    put("title", t.title); put("subject", t.subjectName); put("status", t.status)
                    put("estimatedMinutes", t.estimatedMinutes); put("actualMinutes", t.actualMinutes)
                    put("priority", t.priority); put("category", t.category)
                })
            }
        })
        root.put("scheduleBlocks", JSONArray().apply {
            db.scheduleBlockDao().getAllOnce().forEach { b ->
                put(JSONObject().apply {
                    put("title", b.title); put("subject", b.subjectName); put("chapter", b.chapterName)
                    put("task", b.taskTitle); put("scheduledDateKey", b.scheduledDateKey)
                    put("dayOfWeek", b.dayOfWeek); put("startHour", b.startHour); put("startMinute", b.startMinute)
                    put("durationMinutes", b.durationMinutes); put("priority", b.priority)
                    put("repeatRule", b.repeatRule); put("repeatDaysMask", b.repeatDaysMask)
                    put("notes", b.notes); put("sessionKind", b.sessionKind)
                })
            }
        })
        root.put("sessions", JSONArray().apply {
            db.focusSessionDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("subject", s.subjectName); put("chapter", s.chapterName)
                    put("mode", s.mode); put("blockingMode", s.blockingMode)
                    put("actualSeconds", s.actualDurationSeconds); put("completed", s.completed)
                    put("exitedEarly", s.exitedEarly); put("dayKey", s.dayKey); put("startedAt", s.startedAtMillis)
                    put("xpEarned", s.xpEarned); put("reflectionNote", s.reflectionNote)
                })
            }
        })
        root.put("distractions", JSONArray().apply {
            db.distractionLogDao().getAllOnce().forEach { d ->
                put(JSONObject().apply {
                    put("reason", d.reason); put("note", d.note); put("hourOfDay", d.hourOfDay); put("dayKey", d.dayKey)
                })
            }
        })
        root.put("exams", JSONArray().apply {
            db.examProfileDao().getAllOnce().forEach { e ->
                put(JSONObject().apply {
                    put("name", e.name); put("boardOrType", e.boardOrType)
                    put("examDateMillis", e.examDateMillis); put("targetHoursTotal", e.targetHoursTotal)
                    put("notes", e.notes); put("subjectsCsv", e.subjectsCsv)
                    put("revisionTargetCount", e.revisionTargetCount)
                    put("practiceTargetCount", e.practiceTargetCount)
                })
            }
        })
        root.put("savedVideos", JSONArray().apply {
            db.savedStudyVideoDao().getAllOnce().forEach { v ->
                put(JSONObject().apply {
                    put("title", v.title); put("channel", v.channelName); put("url", v.url)
                    put("subject", v.subjectName); put("chapter", v.chapterName)
                    put("contentType", v.contentType); put("isChannel", v.isChannel)
                    put("completed", v.isCompleted); put("notes", v.notes)
                    put("lastOpenedAtMillis", v.lastOpenedAtMillis); put("openCount", v.openCount)
                    put("youtubeId", v.youtubeId)
                    if (v.completedAtMillis != null) put("completedAtMillis", v.completedAtMillis)
                })
            }
        })
        root.put("studyRooms", JSONArray().apply {
            db.studyRoomDao().getAllOnce().forEach { r ->
                put(JSONObject().apply {
                    put("name", r.name); put("category", r.category); put("examTag", r.examTag)
                    put("inviteCode", r.inviteCode); put("durationMinutes", r.sessionDurationMinutes)
                })
            }
        })
        root.put("blockedAppRules", JSONArray().apply {
            db.blockedAppRuleDao().getAllOnce().forEach { r ->
                put(JSONObject().apply {
                    put("packageName", r.packageName); put("appLabel", r.appLabel); put("category", r.category)
                    put("isBlockedDuringFocus", r.isBlockedDuringFocus); put("dailyLimitMinutes", r.dailyLimitMinutes)
                    put("limitAlertedDayKey", r.limitAlertedDayKey)
                })
            }
        })
        root.put("customBlockLists", JSONArray().apply {
            db.customBlockListDao().getAllOnce().forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("name", l.name); put("description", l.description)
                    put("packagesCsv", l.packagesCsv)
                })
            }
        })
        root.put("blockingSchedules", JSONArray().apply {
            db.blockingScheduleDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("title", s.title); put("startHour", s.startHour); put("startMinute", s.startMinute)
                    put("endHour", s.endHour); put("endMinute", s.endMinute); put("daysMask", s.daysMask)
                    put("isEnabled", s.isEnabled); put("temporarilyPaused", s.temporarilyPaused)
                    put("blockedPackagesCsv", s.blockedPackagesCsv)
                    if (s.customListId != null) put("customListId", s.customListId)
                })
            }
        })
        return root.toString(2)
    }

    suspend fun clearStudyHistoryOnly() {
        db.withTransaction {
            db.focusSessionDao().clearAll()
            db.achievementDao().resetAllProgress()
            db.achievementEventDao().clearAll()
        }
        prefs.updatePreferences {
            it.copy(
                totalXp = 0,
                lastDailyGoalCelebratedDayKey = "",
                lastCelebratedStreakMilestone = 0,
                lastStreakDayKeyCelebrated = ""
            )
        }
        recomputeAchievements()
    }

    suspend fun wipeAllLocalData() {
        db.clearAllTables()
        prefs.clearAllPreferences()
        seedAchievementsIfEmpty()
    }
}
