package com.example.domain

import com.example.data.local.ChapterEntity
import com.example.data.local.DistractionLogEntity
import com.example.data.local.ExamProfileEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class CoachActionType(val label: String) {
    START_FOCUS("Start Focus"),
    OPEN_PLANNER("Open Planner"),
    OPEN_SUBJECTS("Subjects & Tasks"),
    OPEN_FOCUS_SHIELD("Focus Shield"),
    OPEN_DISTRACTION_JOURNAL("Distraction Log"),
    OPEN_DAILY_GOALS("Daily Goals"),
    OPEN_BREAKDOWN("Task Breakdown"),
    OPEN_INSIGHTS("View Insights")
}

data class CoachMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val category: String = "GENERAL",
    val quickActions: List<CoachActionType> = emptyList()
)

data class CoachReply(
    val text: String,
    val category: String = "GENERAL",
    val quickActions: List<CoachActionType> = emptyList()
)

data class GoalBreakdownStep(
    val id: Long,
    val title: String,
    val subjectName: String,
    val estimatedMinutes: Int,
    val priority: String = "MEDIUM", // HIGH, MEDIUM, LOW
    val phase: String = "CONCEPTS", // CONCEPTS, NOTES, EXAMPLES, PRACTICE, REVISION
    val selected: Boolean = true,
    val notes: String = ""
)

data class GoalBreakdownPlan(
    val goalText: String,
    val detectedSubject: String,
    val detectedCount: Int,
    val totalMinutes: Int,
    val steps: List<GoalBreakdownStep>,
    val pacingAdvice: String
)

data class CoachRecommendation(
    val id: String,
    val title: String,
    val detail: String,
    val tag: String,
    val action: CoachActionType
)

data class ProductivityInsightsReport(
    val completedSessionsWeek: Int,
    val totalSessionsAllTime: Int,
    val exitedEarlyCountWeek: Int,
    val plannedMinutesWeek: Int,
    val actualMinutesWeek: Int,
    val planAdherencePercent: Int?, // null when no planned time recorded
    val dailyMinutesToday: Int,
    val dailyGoalMinutes: Int,
    val dailyGoalPercent: Int,
    val weeklyGoalMinutes: Int,
    val weeklyGoalPercent: Int,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val pendingTasksCount: Int,
    val completedTasksCount: Int,
    val missedBlocksCount: Int,
    val subjectMinutesWeek: List<Pair<String, Int>>,
    val distractionCountWeek: Int,
    val topDistractionReason: String?,
    val peakDistractionWindow: String?,
    val recommendedSessionMinutes: Int,
    val recommendedDailyMinutes: Int,
    val recommendations: List<CoachRecommendation>
)

/**
 * 100% Free, Zero-Cost, Local Rule-Based Intelligence Engine.
 * - Processes strictly on-device study records (never sends data to external servers).
 * - Never fabricates metrics, never claims unobservable monitoring, and never shames students.
 * - Requires zero API keys, zero credits, and works completely offline.
 */
object FocusCoachEngine {

    val SUGGESTED_QUESTIONS = listOf(
        "How is my study schedule today?",
        "What pending tasks should I prioritize?",
        "Am I on track for my daily goal?",
        "Show my weekly progress",
        "How consistent have I been?",
        "Help me recover missed sessions",
        "Suggest revision sessions",
        "Best session length for me?",
        "What distracts me most?",
        "How can I manage my time better?"
    )

    fun welcomeMessage(): CoachMessage = CoachMessage(
        id = 1L,
        isUser = false,
        text = "Hi! I'm your Focentra Focus Coach — 100% offline, private, and free forever (no API keys or cloud models). I read only the study records saved on your device to help with your schedule, pending tasks, goals, consistency, distractions, and breaking big goals into calm daily steps.",
        category = "WELCOME",
        quickActions = listOf(CoachActionType.OPEN_BREAKDOWN, CoachActionType.OPEN_INSIGHTS, CoachActionType.START_FOCUS)
    )

    fun generateDailyInsight(
        sessions: List<FocusSessionEntity>,
        distractions: List<DistractionLogEntity>,
        tasks: List<StudyTaskEntity>,
        prefs: UserPreferences
    ): String {
        if (sessions.isEmpty()) {
            return "Complete your first focus session today to unlock personalized timing and subject insights."
        }

        val last7Keys = (0..6).map { TimeUtils.dayKeyForOffset(it) }.toSet()
        val recentSessions = sessions.filter {
            (it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) }) in last7Keys
        }

        val bySubject = recentSessions
            .groupBy { it.subjectName }
            .mapValues { (_, list) -> list.sumOf { it.actualDurationSeconds } }
        val topSubject = bySubject.maxByOrNull { it.value }

        val eveningAvg = recentSessions.filter {
            val h = Calendar.getInstance().apply { timeInMillis = it.startedAtMillis }.get(Calendar.HOUR_OF_DAY)
            h in 17..21
        }.map { it.actualDurationSeconds }.average()

        val morningAvg = recentSessions.filter {
            val h = Calendar.getInstance().apply { timeInMillis = it.startedAtMillis }.get(Calendar.HOUR_OF_DAY)
            h in 5..11
        }.map { it.actualDurationSeconds }.average()

        val recentDistractions = distractions.filter {
            (it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.timestampMillis) }) in last7Keys
        }

        return when {
            !eveningAvg.isNaN() && !morningAvg.isNaN() && eveningAvg > morningAvg * 1.25 && topSubject != null ->
                "You complete longer sessions in the evening (avg ${(eveningAvg / 60).toInt()}m) and focused most on ${topSubject.key} this week."
            recentDistractions.size >= 3 -> {
                val common = recentDistractions.groupingBy { it.reason }.eachCount().maxByOrNull { it.value }
                val label = common?.key?.lowercase()?.replace('_', ' ') ?: "distractions"
                "Your most logged distraction this week is $label (${common?.value ?: 0} times). Try a 25-minute Focus Shield block."
            }
            topSubject != null && recentSessions.size >= 2 -> {
                val mins = topSubject.value / 60
                "You completed ${recentSessions.size} focus sessions this week. ${topSubject.key} leads with ${TimeUtils.formatDurationMinutes(mins)}."
            }
            tasks.any { it.status == "RESCHEDULED" } ->
                "You have rescheduled tasks waiting. Pick one small 25-minute block today to build momentum."
            else ->
                "Your daily goal is ${TimeUtils.formatDurationMinutes(prefs.dailyGoalMinutes)}. Starting with a ${prefs.preferredSessionMinutes}-minute session builds steady progress."
        }
    }

    fun generateDistractionSuggestion(logs: List<DistractionLogEntity>): String {
        if (logs.isEmpty()) {
            return "Whenever you lose focus, tap 'I Got Distracted' to discover your patterns — zero judgment, practical tips."
        }
        val topReason = logs.groupingBy { it.reason }.eachCount().maxByOrNull { it.value }?.key
        val peakHour = logs.groupingBy { it.hourOfDay }.eachCount().maxByOrNull { it.value }?.key ?: 18
        val timeWindow = windowForHour(peakHour)
        val tip = when (topReason) {
            "SOCIAL_MEDIA" -> "Enable ScrollStop or add social apps to Focus Shield during your $timeWindow sessions."
            "NOTIFICATIONS" -> "Try enabling Do Not Disturb or Deep Focus mode during your $timeWindow blocks."
            "GAMING" -> "Set a daily gaming limit in Focus Shield so play stays after study goals."
            "BROWSING" -> "Keep only your approved subject notes and LearnTube links open while studying."
            "TIREDNESS" -> "Switch to shorter 25-minute Pomodoro cycles with a 5-minute walk or water break."
            "ENVIRONMENT" -> "Ambient rain or brown noise in the Focus Timer can soften background noise."
            else -> "Try starting with a gentle 20-minute warm-up block during your $timeWindow routine."
        }
        return "Most logged distractions happen in the $timeWindow. $tip"
    }

    /**
     * Backward-compatible plain-text wrapper for callers that only expect a String.
     */
    fun respondToPrompt(
        userQuery: String,
        subjects: List<SubjectEntity>,
        chapters: List<ChapterEntity>,
        tasks: List<StudyTaskEntity>,
        sessions: List<FocusSessionEntity>,
        schedule: List<ScheduleBlockEntity>,
        exams: List<ExamProfileEntity>,
        prefs: UserPreferences
    ): String = respondToPromptRich(
        userQuery = userQuery,
        subjects = subjects,
        chapters = chapters,
        tasks = tasks,
        sessions = sessions,
        schedule = schedule,
        distractions = emptyList(),
        exams = exams,
        prefs = prefs
    ).text

    fun respondToPromptRich(
        userQuery: String,
        subjects: List<SubjectEntity>,
        chapters: List<ChapterEntity>,
        tasks: List<StudyTaskEntity>,
        sessions: List<FocusSessionEntity>,
        schedule: List<ScheduleBlockEntity>,
        distractions: List<DistractionLogEntity>,
        exams: List<ExamProfileEntity>,
        prefs: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): CoachReply {
        val q = userQuery.trim().lowercase(Locale.ROOT)
        val todayKey = TimeUtils.dayKeyForMillis(nowMillis)
        val weekKeys = (0..6).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            TimeUtils.dayKeyForMillis(cal.timeInMillis)
        }.toSet()

        val insights = buildProductivityInsights(
            subjects = subjects,
            chapters = chapters,
            tasks = tasks,
            sessions = sessions,
            schedule = schedule,
            distractions = distractions,
            prefs = prefs,
            nowMillis = nowMillis
        )

        val todayBlocks = schedule.filter { PlannerEngine.occursOnDate(it, todayKey) }
            .sortedBy { it.startHour * 60 + it.startMinute }
        val completedTodayBlocks = todayBlocks.count { PlannerEngine.isCompletedOn(it, todayKey) }
        val pendingTasks = tasks.filter { it.status != "COMPLETED" }
            .sortedWith(
                compareByDescending<StudyTaskEntity> { priorityWeight(it.priority) }
                    .thenBy { it.deadlineMillis ?: Long.MAX_VALUE }
            )
        val unmasteredChapters = chapters.filter { it.status != "MASTERED" }
            .sortedWith(compareByDescending<ChapterEntity> { it.priority }.thenBy { it.completionPercent })
        val weekSessions = sessions.filter {
            (it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) }) in weekKeys
        }

        // Responsible boundary: honest about what local logs cannot observe
        if (q.contains("camera") || q.contains("watch me") || q.contains("read my mind") ||
            q.contains("eye track") || q.contains("spy") || q.contains("know my marks") ||
            q.contains("predict my score") || q.contains("monitor my brain")
        ) {
            return CoachReply(
                text = "I can only analyze the study data you save inside Focentra — like completed timer sessions, tasks, chapters, timetable blocks, and distraction notes. I cannot see your screen content, watch you, read your notes off-app, or predict exam marks. That keeps your privacy completely intact.",
                category = "PRIVACY",
                quickActions = listOf(CoachActionType.OPEN_INSIGHTS)
            )
        }

        // Missed-session recovery
        if (q.contains("miss") || q.contains("behind") || q.contains("recover") || q.contains("catch up") || q.contains("skip")) {
            val missed = insights.missedBlocksCount
            val rescheduled = tasks.count { it.status == "RESCHEDULED" }
            val body = if (missed == 0 && rescheduled == 0) {
                "Good news — I don't see any missed scheduled blocks today or rescheduled tasks waiting. If life ever gets busy, don't worry: just move one block to tomorrow rather than cramming."
            } else {
                val topPick = pendingTasks.firstOrNull()?.title
                    ?: todayBlocks.firstOrNull { !PlannerEngine.isCompletedOn(it, todayKey) }?.title
                    ?: "one short priority topic"
                "Missing a session happens to everyone — no guilt at all. You have $missed missed block(s) today" +
                    (if (rescheduled > 0) " and $rescheduled rescheduled task(s)" else "") +
                    ". Instead of doubling up tonight, try a calm recovery plan:\n" +
                    "1. Do one ${insights.recommendedSessionMinutes}-minute restart block on \"$topPick\".\n" +
                    "2. Move any remaining block to an open slot tomorrow in Planner.\n" +
                    "3. Keep your normal sleep time intact — rested focus beats late cramming."
            }
            return CoachReply(
                text = body,
                category = "RECOVERY",
                quickActions = listOf(CoachActionType.START_FOCUS, CoachActionType.OPEN_PLANNER)
            )
        }

        // Pending tasks & prioritization
        if (q.contains("task") || q.contains("pending") || q.contains("todo") || q.contains("to-do") || q.contains("priorit")) {
            val body = if (pendingTasks.isEmpty()) {
                "You currently have no pending tasks logged. You can add tasks in Subjects & Tasks or use Task Breakdown to split a big study goal into smaller steps."
            } else {
                val top3 = pendingTasks.take(3).mapIndexed { i, t ->
                    val est = TimeUtils.formatDurationMinutes(t.estimatedMinutes)
                    "${i + 1}. ${t.title} (${t.subjectName}, ${t.priority.lowercase()}, ~$est)"
                }.joinToString("\n")
                "You have ${pendingTasks.size} pending task(s). Here's a realistic top order based on priority and deadline:\n$top3\n\nStart with #1 for one ${insights.recommendedSessionMinutes}-minute block before checking the next."
            }
            return CoachReply(
                text = body,
                category = "TASKS",
                quickActions = listOf(CoachActionType.OPEN_SUBJECTS, CoachActionType.START_FOCUS, CoachActionType.OPEN_BREAKDOWN)
            )
        }

        // Daily goal check
        if (q.contains("daily goal") || (q.contains("goal") && !q.contains("break"))) {
            val rem = (insights.dailyGoalMinutes - insights.dailyMinutesToday).coerceAtLeast(0)
            val dailyStr = TimeUtils.formatDurationMinutes(insights.dailyGoalMinutes)
            val todayStr = TimeUtils.formatDurationMinutes(insights.dailyMinutesToday)
            val recStr = TimeUtils.formatDurationMinutes(insights.recommendedDailyMinutes)
            val body = buildString {
                append("Today you've focused for $todayStr out of your $dailyStr goal (${insights.dailyGoalPercent}%).")
                if (rem > 0) {
                    val blocksNeeded = (rem.toFloat() / insights.recommendedSessionMinutes.coerceAtLeast(15)).roundToInt().coerceAtLeast(1)
                    append(" That's ${TimeUtils.formatDurationMinutes(rem)} left — roughly $blocksNeeded calm block(s) of ${insights.recommendedSessionMinutes}m.")
                } else {
                    append(" You've already hit your daily goal — great consistency! Rest and light revision are plenty now.")
                }
                append("\n\nRealistic target check: based on your recent 7-day pace, ~$recStr/day is sustainable without burnout.")
            }
            return CoachReply(
                text = body,
                category = "GOALS",
                quickActions = listOf(CoachActionType.START_FOCUS, CoachActionType.OPEN_DAILY_GOALS)
            )
        }

        // Consistency & streaks
        if (q.contains("consisten") || q.contains("streak") || q.contains("habit") || q.contains("regular")) {
            val daysActiveWeek = weekSessions.map { it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) } }.toSet().size
            val body = if (sessions.isEmpty()) {
                "No completed sessions are saved yet, so I don't have a consistency trend to measure yet. Even one short 20-minute session today starts your streak!"
            } else {
                buildString {
                    append("Your current streak is ${insights.currentStreakDays} day(s) (best: ${insights.bestStreakDays} day(s)). ")
                    append("Over the last 7 days, you showed up on $daysActiveWeek day(s). ")
                    when {
                        daysActiveWeek >= 5 -> append("That's strong, steady pacing — keep protecting your rest day.")
                        daysActiveWeek >= 3 -> append("Solid rhythm! Anchoring one fixed start time each day can turn this into an effortless habit.")
                        else -> append("Every restart counts. Keep sessions short (${insights.recommendedSessionMinutes}m) so showing up feels easy.")
                    }
                }
            }
            return CoachReply(
                text = body,
                category = "CONSISTENCY",
                quickActions = listOf(CoachActionType.START_FOCUS, CoachActionType.OPEN_INSIGHTS)
            )
        }

        // Distractions
        if (q.contains("distract") || q.contains("phone") || q.contains("scroll") || q.contains("reel") || q.contains("short")) {
            val tip = generateDistractionSuggestion(distractions)
            val countNote = if (insights.distractionCountWeek > 0) {
                "You logged ${insights.distractionCountWeek} distraction(s) in the last 7 days. "
            } else ""
            return CoachReply(
                text = "$countNote$tip",
                category = "DISTRACTIONS",
                quickActions = listOf(CoachActionType.OPEN_FOCUS_SHIELD, CoachActionType.OPEN_DISTRACTION_JOURNAL)
            )
        }

        // Schedule & timetable
        if (q.contains("schedule") || q.contains("timetable") || q.contains("today") || q.contains("plan")) {
            val conflicts = detectScheduleConflicts(schedule)
            val pendingCount = pendingTasks.size
            val conflictNote = if (conflicts > 0) {
                "\n• Note: I found $conflicts overlapping block(s) in your timetable — open Planner to adjust them."
            } else if (schedule.isNotEmpty()) {
                "\n• No overlapping blocks detected."
            } else ""
            val todayLine = if (todayBlocks.isEmpty()) {
                "No blocks are scheduled for today yet. Try setting 2–3 balanced blocks during your ${prefs.preferredStudyWindow.lowercase()} window."
            } else {
                val preview = todayBlocks.take(3).joinToString("\n") { b ->
                    val status = when {
                        PlannerEngine.isCompletedOn(b, todayKey) -> "Done"
                        else -> "Planned"
                    }
                    "• %02d:%02d — %s (%dm, %s)".format(b.startHour, b.startMinute, b.title, b.durationMinutes, status)
                }
                "Today's schedule has ${todayBlocks.size} block(s) ($completedTodayBlocks completed):\n$preview"
            }
            val topSub = subjects.maxByOrNull { it.priority }?.name ?: "your priority subject"
            return CoachReply(
                text = "$todayLine\n\nYou have $pendingCount pending task(s). Put $topSub in your highest-energy window using ${insights.recommendedSessionMinutes}m focus + ${prefs.shortBreakMinutes}m breaks.$conflictNote",
                category = "SCHEDULE",
                quickActions = listOf(CoachActionType.OPEN_PLANNER, CoachActionType.START_FOCUS)
            )
        }

        // Revision sessions
        if (q.contains("revis") || q.contains("exam") || q.contains("jee") || q.contains("neet") || q.contains("board")) {
            val nextExam = exams.filter { it.examDateMillis >= nowMillis }.minByOrNull { it.examDateMillis }
            val reviseTargets = unmasteredChapters.filter { it.status == "LEARNING" || it.status == "REVISED" || it.completionPercent in 20..85 }
                .take(3)
            val body = buildString {
                if (nextExam != null) {
                    val days = TimeUtils.daysUntil(nextExam.examDateMillis)
                    append("Upcoming exam: ${nextExam.name} ($days day(s) left). ")
                }
                if (reviseTargets.isNotEmpty()) {
                    append("Best chapters for a quick revision session right now:\n")
                    reviseTargets.forEachIndexed { idx, ch ->
                        append("${idx + 1}. ${ch.name} (${ch.completionPercent}% done, ${ch.status.lowercase().replace('_', ' ')})\n")
                    }
                    append("\nSpend 15m recalling formulas from memory, then 15m solving 3–5 practice problems.")
                } else {
                    append("Aim to revise topics 1 day, 3 days, and 7 days after first learning them. Add chapters in Subjects & Tasks so I can suggest exact revision targets from your progress.")
                }
            }
            return CoachReply(
                text = body.trim(),
                category = "REVISION",
                quickActions = listOf(CoachActionType.OPEN_SUBJECTS, CoachActionType.START_FOCUS)
            )
        }

        // Inline goal breakdown detection
        if (q.contains("chapter") || q.contains("break") || q.contains("split") || q.contains("complete ")) {
            val plan = parseAndBreakdownGoal(userQuery, subjects, chapters, prefs)
            val preview = plan.steps.take(6).mapIndexed { i, s ->
                "${i + 1}. ${s.title} (${s.estimatedMinutes}m)"
            }.joinToString("\n")
            val more = if (plan.steps.size > 6) "\n…and ${plan.steps.size - 6} more step(s)." else ""
            return CoachReply(
                text = "I broke \"${plan.goalText}\" into ${plan.steps.size} manageable tasks (~${TimeUtils.formatDurationMinutes(plan.totalMinutes)} total):\n$preview$more\n\n${plan.pacingAdvice} Tap Task Breakdown below to edit or save them directly to your study tasks.",
                category = "BREAKDOWN",
                quickActions = listOf(CoachActionType.OPEN_BREAKDOWN, CoachActionType.OPEN_SUBJECTS)
            )
        }

        // Weekly progress & planned vs actual
        if (q.contains("trend") || q.contains("week") || q.contains("progress") || q.contains("report") || q.contains("insight") || q.contains("actual")) {
            val body = if (weekSessions.isEmpty()) {
                "You haven't logged any focus sessions in the last 7 days yet. Once you complete one session, I'll compare planned vs actual time, subject balance, and goal progress using your real data."
            } else {
                val topSub = insights.subjectMinutesWeek.firstOrNull()
                val plannedNote = insights.planAdherencePercent?.let {
                    "\n• Planned vs actual: ${TimeUtils.formatDurationMinutes(insights.actualMinutesWeek)} / ${TimeUtils.formatDurationMinutes(insights.plannedMinutesWeek)} ($it%)"
                } ?: ""
                val subjLine = topSub?.let { "\n• Top subject: ${it.first} (${TimeUtils.formatDurationMinutes(it.second)})" } ?: ""
                "Here's your real last-7-days summary:\n" +
                    "• Focused time: ${TimeUtils.formatDurationMinutes(insights.actualMinutesWeek)} across ${insights.completedSessionsWeek} completed session(s) (${insights.weeklyGoalPercent}% of weekly goal)" +
                    plannedNote +
                    subjLine +
                    "\n• Distractions logged: ${insights.distractionCountWeek}"
            }
            return CoachReply(
                text = body,
                category = "INSIGHTS",
                quickActions = listOf(CoachActionType.OPEN_INSIGHTS, CoachActionType.START_FOCUS)
            )
        }

        // Time management & session duration
        if (q.contains("duration") || q.contains("pomodoro") || q.contains("length") || q.contains("time") || q.contains("tired")) {
            val avgSec = if (weekSessions.isNotEmpty()) weekSessions.map { it.actualDurationSeconds }.average() else 0.0
            val breakRec = if (insights.recommendedSessionMinutes <= 25) 5 else if (insights.recommendedSessionMinutes <= 40) 7 else 10
            val basis = if (avgSec > 0) {
                "Your recent sessions average ${(avgSec / 60).toInt()} minutes"
            } else {
                "Starting from a gentle baseline (no logged sessions yet)"
            }
            return CoachReply(
                text = "$basis, so I recommend ${insights.recommendedSessionMinutes}-minute focus blocks with ${breakRec}-minute breaks. Keep one buffer break between subjects, and stop while you still feel steady rather than exhausted.",
                category = "TIME_MANAGEMENT",
                quickActions = listOf(CoachActionType.START_FOCUS, CoachActionType.OPEN_PLANNER)
            )
        }

        return CoachReply(
            text = "I work 100% locally with zero API fees using your real Focentra logs. Try asking me:\n" +
                "• \"How is my study schedule today?\"\n" +
                "• \"What pending tasks should I prioritize?\"\n" +
                "• \"Am I on track for my daily goal?\"\n" +
                "• \"Show my weekly progress\"\n" +
                "• \"Help me recover missed sessions\"\n" +
                "• \"Complete two Mathematics chapters\" (or open Task Breakdown!)",
            category = "HELP",
            quickActions = listOf(
                CoachActionType.OPEN_BREAKDOWN,
                CoachActionType.OPEN_INSIGHTS,
                CoachActionType.START_FOCUS
            )
        )
    }

    /**
     * Converts a large study goal like "Complete two Mathematics chapters"
     * into editable, realistic study tasks covering all 5 learning stages.
     */
    fun parseAndBreakdownGoal(
        goalText: String,
        subjects: List<SubjectEntity>,
        chapters: List<ChapterEntity>,
        prefs: UserPreferences
    ): GoalBreakdownPlan {
        val clean = goalText.trim().ifBlank { "Complete one chapter" }
        val lower = clean.lowercase(Locale.ROOT)
        val count = detectCount(lower).coerceIn(1, 4)
        val subject = detectSubject(lower, subjects, chapters)
        val baseSession = prefs.preferredSessionMinutes.coerceIn(20, 60)

        val steps = mutableListOf<GoalBreakdownStep>()
        var nextId = 1L
        val unitLabel = when {
            lower.contains("chapter") -> "Ch"
            lower.contains("unit") -> "Unit"
            lower.contains("topic") -> "Topic"
            lower.contains("lesson") -> "Lesson"
            else -> "Part"
        }

        val matchingChapters = chapters.filter {
            it.status != "MASTERED" && (subject.equals("General", true) ||
                subjects.any { s -> s.id == it.subjectId && s.name.equals(subject, true) })
        }

        for (i in 1..count) {
            val chHint = matchingChapters.getOrNull(i - 1)?.name
            val prefix = when {
                !chHint.isNullOrBlank() -> "$chHint — "
                count > 1 -> "$subject $unitLabel $i — "
                else -> "$subject — "
            }
            val conceptMins = baseSession.coerceIn(25, 45)
            val notesMins = 20
            val examplesMins = 30
            val practiceMins = 40
            val revisionMins = 20

            steps += GoalBreakdownStep(nextId++, "${prefix}Understand concepts", subject, conceptMins, "HIGH", "CONCEPTS", true, "Focus on core ideas and definitions.")
            steps += GoalBreakdownStep(nextId++, "${prefix}Read notes", subject, notesMins, "MEDIUM", "NOTES", true, "Highlight key formulas and summaries.")
            steps += GoalBreakdownStep(nextId++, "${prefix}Solve examples", subject, examplesMins, "HIGH", "EXAMPLES", true, "Work through examples without peeking first.")
            steps += GoalBreakdownStep(nextId++, "${prefix}Practice questions", subject, practiceMins, "HIGH", "PRACTICE", true, "Attempt graded questions and mark doubts.")
            steps += GoalBreakdownStep(nextId++, "${prefix}Revise important points", subject, revisionMins, "MEDIUM", "REVISION", true, "Quick active-recall summary before moving on.")
        }

        val totalMins = steps.sumOf { it.estimatedMinutes }
        val safeDaily = prefs.dailyGoalMinutes.coerceIn(60, 300)
        val suggestedDays = ((totalMins.toFloat() / (safeDaily * 0.65f)).roundToInt()).coerceAtLeast(1)
        val pacing = if (suggestedDays == 1) {
            "This fits comfortably into 1 focused day with short breaks between steps."
        } else {
            "Spread this across $suggestedDays calm days (~${TimeUtils.formatDurationMinutes(totalMins / suggestedDays)}/day on $subject) so you still have room for other subjects and rest."
        }

        return GoalBreakdownPlan(
            goalText = clean,
            detectedSubject = subject,
            detectedCount = count,
            totalMinutes = totalMins,
            steps = steps,
            pacingAdvice = pacing
        )
    }

    /**
     * Generates a strictly data-backed productivity insights report from Room records.
     */
    fun buildProductivityInsights(
        subjects: List<SubjectEntity>,
        chapters: List<ChapterEntity>,
        tasks: List<StudyTaskEntity>,
        sessions: List<FocusSessionEntity>,
        schedule: List<ScheduleBlockEntity>,
        distractions: List<DistractionLogEntity>,
        prefs: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): ProductivityInsightsReport {
        val todayKey = TimeUtils.dayKeyForMillis(nowMillis)
        val weekKeys = (0..6).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            TimeUtils.dayKeyForMillis(cal.timeInMillis)
        }.toSet()

        val validSessions = sessions.filter { it.actualDurationSeconds >= 60 }
        val weekSessions = validSessions.filter {
            (it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) }) in weekKeys
        }
        val todayMinutes = validSessions
            .filter { (it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) }) == todayKey }
            .sumOf { it.actualDurationSeconds } / 60

        val actualWeekMin = weekSessions.sumOf { it.actualDurationSeconds } / 60
        val plannedWeekMin = weekSessions.sumOf { it.targetDurationSeconds.coerceAtLeast(0) } / 60
        val adherence = if (plannedWeekMin > 0) {
            ((actualWeekMin.toFloat() / plannedWeekMin) * 100f).roundToInt().coerceIn(0, 200)
        } else null

        val completedWeek = weekSessions.count { it.completed }
        val earlyExitsWeek = weekSessions.count { it.exitedEarly }

        val (streak, bestStreak) = TimeUtils.computeStreaks(validSessions, prefs.restDaysMask)

        val subjectMinutesWeek = weekSessions
            .groupBy { it.subjectName.trim().ifBlank { "General" } }
            .mapValues { (_, list) -> list.sumOf { it.actualDurationSeconds } / 60 }
            .entries
            .filter { it.value > 0 }
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val weekDistractions = distractions.filter {
            (it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.timestampMillis) }) in weekKeys
        }
        val topDistraction = weekDistractions.groupingBy { it.reason }.eachCount().maxByOrNull { it.value }?.key
        val peakHour = weekDistractions.groupingBy { it.hourOfDay }.eachCount().maxByOrNull { it.value }?.key
        val peakWindow = peakHour?.let(::windowForHour)

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMinuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val missedBlocks = schedule.count { b ->
            PlannerEngine.occursOnDate(b, todayKey) &&
                !PlannerEngine.isCompletedOn(b, todayKey) &&
                !PlannerEngine.isSkippedOn(b, todayKey) &&
                (b.startHour * 60 + b.startMinute + b.durationMinutes) < nowMinuteOfDay
        }

        val avgWeekSec = if (weekSessions.isNotEmpty()) weekSessions.map { it.actualDurationSeconds }.average() else 0.0
        val recSession = when {
            avgWeekSec <= 0 -> 25
            avgWeekSec < 22 * 60 -> 25
            avgWeekSec < 38 * 60 -> 35
            avgWeekSec < 52 * 60 -> 45
            else -> 50
        }
        val recDaily = if (weekSessions.isEmpty()) {
            prefs.dailyGoalMinutes.coerceIn(60, 180)
        } else {
            val avgDaily = actualWeekMin / 7
            (avgDaily + 20).coerceIn(60, 300)
        }

        val dailyGoalSafe = prefs.dailyGoalMinutes.coerceAtLeast(15)
        val weeklyGoalSafe = prefs.weeklyGoalMinutes.coerceAtLeast(60)
        val dailyPct = ((todayMinutes.toFloat() / dailyGoalSafe) * 100f).roundToInt().coerceIn(0, 100)
        val weeklyPct = ((actualWeekMin.toFloat() / weeklyGoalSafe) * 100f).roundToInt().coerceIn(0, 100)

        val recommendations = buildList {
            if (missedBlocks > 0) {
                add(
                    CoachRecommendation(
                        id = "missed_recovery",
                        title = "Gentle missed-session recovery",
                        detail = "$missedBlocks scheduled block(s) passed today. Move what matters to an open slot tomorrow instead of cramming tonight.",
                        tag = "Schedule",
                        action = CoachActionType.OPEN_PLANNER
                    )
                )
            }
            if (weekSessions.isNotEmpty() && earlyExitsWeek > completedWeek) {
                add(
                    CoachRecommendation(
                        id = "shorter_blocks",
                        title = "Try shorter ${recSession}m focus sprints",
                        detail = "You exited $earlyExitsWeek session(s) early this week. Shorter blocks make finishing feel easier and build momentum.",
                        tag = "Duration",
                        action = CoachActionType.START_FOCUS
                    )
                )
            }
            if (topDistraction != null) {
                add(
                    CoachRecommendation(
                        id = "distraction_pattern",
                        title = "Top distraction: ${prettyReason(topDistraction)}",
                        detail = "Most logged distractions occur in the ${peakWindow ?: "day"}. Pair your next session with Focus Shield.",
                        tag = "Focus Shield",
                        action = CoachActionType.OPEN_FOCUS_SHIELD
                    )
                )
            }
            val revChapter = chapters.firstOrNull { it.status == "LEARNING" || it.status == "REVISED" }
            if (revChapter != null) {
                add(
                    CoachRecommendation(
                        id = "revision_pick",
                        title = "Revision pick: ${revChapter.name}",
                        detail = "At ${revChapter.completionPercent}% complete. A quick 20-minute active-recall review strengthens retention.",
                        tag = "Revision",
                        action = CoachActionType.OPEN_SUBJECTS
                    )
                )
            }
            if (prefs.dailyGoalMinutes > recDaily + 90) {
                add(
                    CoachRecommendation(
                        id = "realistic_goal",
                        title = "Consider a steadier daily goal",
                        detail = "Your goal is ${TimeUtils.formatDurationMinutes(prefs.dailyGoalMinutes)}/day. Shifting closer to ${TimeUtils.formatDurationMinutes(recDaily)}/day matches your recent pace.",
                        tag = "Goals",
                        action = CoachActionType.OPEN_DAILY_GOALS
                    )
                )
            }
            if (isEmpty()) {
                add(
                    CoachRecommendation(
                        id = "start_first",
                        title = "Start with one ${recSession}m block",
                        detail = "Log a single session or break down a big goal to unlock real planned-vs-actual and subject insights.",
                        tag = "Get Started",
                        action = CoachActionType.START_FOCUS
                    )
                )
            }
        }

        return ProductivityInsightsReport(
            completedSessionsWeek = completedWeek,
            totalSessionsAllTime = validSessions.count { it.completed },
            exitedEarlyCountWeek = earlyExitsWeek,
            plannedMinutesWeek = plannedWeekMin,
            actualMinutesWeek = actualWeekMin,
            planAdherencePercent = adherence,
            dailyMinutesToday = todayMinutes,
            dailyGoalMinutes = dailyGoalSafe,
            dailyGoalPercent = dailyPct,
            weeklyGoalMinutes = weeklyGoalSafe,
            weeklyGoalPercent = weeklyPct,
            currentStreakDays = streak,
            bestStreakDays = bestStreak,
            pendingTasksCount = tasks.count { it.status != "COMPLETED" },
            completedTasksCount = tasks.count { it.status == "COMPLETED" },
            missedBlocksCount = missedBlocks,
            subjectMinutesWeek = subjectMinutesWeek,
            distractionCountWeek = weekDistractions.size,
            topDistractionReason = topDistraction?.let(::prettyReason),
            peakDistractionWindow = peakWindow,
            recommendedSessionMinutes = recSession,
            recommendedDailyMinutes = recDaily,
            recommendations = recommendations
        )
    }

    fun serializeHistory(messages: List<CoachMessage>): String {
        val arr = JSONArray()
        messages.takeLast(80).forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("isUser", m.isUser)
                put("text", m.text)
                put("ts", m.timestampMillis)
                put("cat", m.category)
                put("actions", JSONArray(m.quickActions.map { it.name }))
            })
        }
        return arr.toString()
    }

    fun deserializeHistory(raw: String?): List<CoachMessage> {
        if (raw.isNullOrBlank()) return listOf(welcomeMessage())
        return runCatching {
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val actionsArr = obj.optJSONArray("actions")
                    val actions = buildList {
                        if (actionsArr != null) {
                            for (j in 0 until actionsArr.length()) {
                                val name = actionsArr.optString(j)
                                CoachActionType.entries.firstOrNull { it.name == name }?.let(::add)
                            }
                        }
                    }
                    add(
                        CoachMessage(
                            id = obj.optLong("id", i + 1L),
                            isUser = obj.optBoolean("isUser", false),
                            text = obj.optString("text", ""),
                            timestampMillis = obj.optLong("ts", System.currentTimeMillis()),
                            category = obj.optString("cat", "GENERAL"),
                            quickActions = actions
                        )
                    )
                }
            }.filter { it.text.isNotBlank() }
            list.ifEmpty { listOf(welcomeMessage()) }
        }.getOrElse { listOf(welcomeMessage()) }
    }

    fun detectScheduleConflicts(schedule: List<ScheduleBlockEntity>): Int {
        var conflicts = 0
        val sorted = schedule.sortedWith(compareBy({ it.dayOfWeek }, { it.startHour * 60 + it.startMinute }))
        for (i in 0 until sorted.size - 1) {
            val a = sorted[i]
            val b = sorted[i + 1]
            val sameDay = a.dayOfWeek == b.dayOfWeek || a.dayOfWeek == 0 || b.dayOfWeek == 0
            if (sameDay) {
                val aEnd = a.startHour * 60 + a.startMinute + a.durationMinutes
                val bStart = b.startHour * 60 + b.startMinute
                if (aEnd > bStart) conflicts++
            }
        }
        return conflicts
    }

    /**
     * Rule-based balanced timetable generator. Avoids overlapping blocks, includes breaks,
     * weights higher-priority subjects, and leaves flexible buffer time.
     */
    fun generateSmartTimetable(
        subjects: List<SubjectEntity>,
        chapters: List<ChapterEntity>,
        dailyAvailableMinutes: Int,
        sessionMinutes: Int,
        breakMinutes: Int,
        startHour: Int
    ): List<ScheduleBlockEntity> {
        val effectiveSubjects = if (subjects.isNotEmpty()) {
            subjects.sortedByDescending { sub ->
                val hardIncomplete = chapters.count { it.subjectId == sub.id && it.status != "MASTERED" && it.difficulty == 3 }
                sub.priority * 10 + hardIncomplete * 4
            }
        } else {
            listOf(
                SubjectEntity(name = "Mathematics", priority = 3),
                SubjectEntity(name = "Physics", priority = 2),
                SubjectEntity(name = "Chemistry", priority = 2),
                SubjectEntity(name = "Revision & PYQs", priority = 1)
            )
        }

        val maxBlocks = ((dailyAvailableMinutes * 0.85f) / (sessionMinutes + breakMinutes).coerceAtLeast(15))
            .toInt()
            .coerceIn(2, 5)

        val result = mutableListOf<ScheduleBlockEntity>()
        var cursorMinutes = (startHour.coerceIn(5, 20)) * 60
        for (i in 0 until maxBlocks) {
            val subject = effectiveSubjects[i % effectiveSubjects.size]
            val h = (cursorMinutes / 60) % 24
            val m = cursorMinutes % 60
            val phase = when {
                i == maxBlocks - 1 && maxBlocks >= 3 -> "Revision & Practice"
                else -> "Deep Study"
            }
            result += ScheduleBlockEntity(
                title = "${subject.name} — $phase",
                subjectId = subject.id.takeIf { it > 0 },
                subjectName = subject.name,
                dayOfWeek = 0, // Daily
                startHour = h,
                startMinute = m,
                durationMinutes = sessionMinutes,
                slotType = TimeUtils.slotTypeForHour(h)
            )
            cursorMinutes += sessionMinutes + breakMinutes
        }
        return result
    }

    private fun detectCount(lower: String): Int {
        val digitMatch = Regex("\\b([1-9])\\b").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (digitMatch != null) return digitMatch
        return when {
            lower.contains("four") -> 4
            lower.contains("three") -> 3
            lower.contains("two") -> 2
            lower.contains("pair") -> 2
            lower.contains("couple") -> 2
            else -> 1
        }
    }

    private fun detectSubject(
        lower: String,
        subjects: List<SubjectEntity>,
        chapters: List<ChapterEntity>
    ): String {
        subjects.firstOrNull { lower.contains(it.name.lowercase(Locale.ROOT)) }?.let { return it.name }
        val knownMap = listOf(
            listOf("mathematics", "maths", "math", "algebra", "calculus", "geometry", "trigonometry") to "Mathematics",
            listOf("physics", "mechanics", "optics", "electromagnetism") to "Physics",
            listOf("chemistry", "organic", "inorganic") to "Chemistry",
            listOf("biology", "bio", "genetics", "anatomy") to "Biology",
            listOf("english", "grammar", "literature") to "English",
            listOf("history") to "History",
            listOf("geography") to "Geography",
            listOf("computer science", "coding", "programming", "python", "java") to "Computer Science"
        )
        knownMap.firstOrNull { (keys, _) -> keys.any { lower.contains(it) } }?.let { return it.second }
        val matchedCh = chapters.firstOrNull { lower.contains(it.name.lowercase(Locale.ROOT)) }
        if (matchedCh != null) {
            subjects.firstOrNull { it.id == matchedCh.subjectId }?.let { return it.name }
        }
        return subjects.firstOrNull()?.name ?: "General"
    }

    private fun priorityWeight(priority: String): Int = when (priority.uppercase(Locale.ROOT)) {
        "HIGH" -> 3
        "MEDIUM" -> 2
        else -> 1
    }

    private fun windowForHour(hour: Int): String = when (hour) {
        in 5..11 -> "morning"
        in 12..16 -> "afternoon"
        in 17..21 -> "evening"
        else -> "late night"
    }

    private fun prettyReason(raw: String): String =
        raw.lowercase(Locale.ROOT).replace('_', ' ').replaceFirstChar { it.uppercase() }
}
