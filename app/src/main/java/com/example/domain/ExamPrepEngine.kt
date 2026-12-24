package com.example.domain

import com.example.data.local.ChapterEntity
import com.example.data.local.ExamProfileEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import java.util.concurrent.TimeUnit

enum class ExamPrepStage(
    val categoryCode: String,
    val label: String,
    val shortLabel: String,
    val defaultMinutes: Int,
    val aliases: Set<String>
) {
    CONCEPTS(
        categoryCode = "LEARN_CONCEPTS",
        label = "Concept Learning",
        shortLabel = "Concepts",
        defaultMinutes = 45,
        aliases = setOf("LEARN_CONCEPTS", "CONCEPTS")
    ),
    NOTES(
        categoryCode = "NOTES_REVISION",
        label = "Notes Revision",
        shortLabel = "Notes",
        defaultMinutes = 30,
        aliases = setOf("NOTES_REVISION", "NOTES", "REVISION")
    ),
    TEXTBOOK(
        categoryCode = "TEXTBOOK_QS",
        label = "Textbook Questions",
        shortLabel = "Textbook",
        defaultMinutes = 45,
        aliases = setOf("TEXTBOOK_QS", "TEXTBOOK", "EXAMPLES", "PRACTICE")
    ),
    COMPETENCY(
        categoryCode = "COMPETENCY_QS",
        label = "Competency Questions",
        shortLabel = "Competency",
        defaultMinutes = 40,
        aliases = setOf("COMPETENCY_QS", "COMPETENCY")
    ),
    PYQ(
        categoryCode = "PYQ",
        label = "Previous-Year Questions",
        shortLabel = "PYQs",
        defaultMinutes = 60,
        aliases = setOf("PYQ")
    ),
    SAMPLE_PAPER(
        categoryCode = "SAMPLE_PAPER",
        label = "Sample Papers",
        shortLabel = "Sample",
        defaultMinutes = 90,
        aliases = setOf("SAMPLE_PAPER", "SAMPLE_PAPERS")
    ),
    MOCK_TEST(
        categoryCode = "MOCK_TEST",
        label = "Mock Tests",
        shortLabel = "Mocks",
        defaultMinutes = 120,
        aliases = setOf("MOCK_TEST", "MOCK_TESTS")
    );

    fun matchesCategory(category: String): Boolean = category.trim().uppercase() in aliases
}

data class ExamStageProgress(
    val stage: ExamPrepStage,
    val completedCount: Int,
    val totalCount: Int
) {
    val fraction: Float
        get() = if (totalCount > 0) (completedCount.toFloat() / totalCount).coerceIn(0f, 1f) else 0f
}

data class ExamCountdownSummary(
    val exam: ExamProfileEntity,
    val daysLeft: Long,
    val isPast: Boolean,
    val linkedSubjectNames: List<String>,
    val linkedChaptersCount: Int,
    val completedChaptersCount: Int,
    val revisedChaptersCount: Int,
    val revisionTargetCount: Int,
    val practiceDoneCount: Int,
    val practiceTargetCount: Int,
    val syllabusProgress: Float
)

data class ExamPrepSnapshot(
    val totalChapters: Int,
    val masteredChapters: Int,
    val revisedOrAboveChapters: Int,
    val avgCompletionPercent: Int,
    val syllabusProgress: Float,
    val revisionProgress: Float,
    val pendingChapters: List<ChapterEntity>,
    val stageProgress: List<ExamStageProgress>,
    val upcomingPrepTasks: List<StudyTaskEntity>,
    val examSummaries: List<ExamCountdownSummary>,
    val nextExamDaysLeft: Long?
)

object ExamPrepEngine {

    private val revisionStatuses = setOf("REVISED", "PRACTICED", "MASTERED")
    private val practiceStages = setOf(
        ExamPrepStage.TEXTBOOK,
        ExamPrepStage.COMPETENCY,
        ExamPrepStage.PYQ,
        ExamPrepStage.SAMPLE_PAPER,
        ExamPrepStage.MOCK_TEST
    )

    fun parseSubjectsCsv(csv: String): List<String> = csv
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }

    fun formatSubjectsCsv(names: Collection<String>): String = names
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .joinToString(",")

    fun computeDaysUntil(targetMillis: Long, nowMillis: Long): Long {
        val diff = targetMillis - nowMillis
        return if (diff <= 0L) 0L else TimeUnit.MILLISECONDS.toDays(diff) + 1L
    }

    fun computeExamPrepSnapshot(
        exams: List<ExamProfileEntity>,
        subjects: List<SubjectEntity>,
        chapters: List<ChapterEntity>,
        tasks: List<StudyTaskEntity>,
        selectedExamId: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): ExamPrepSnapshot {
        val subjectById = subjects.associateBy { it.id }
        val subjectByNameLower = subjects.associateBy { it.name.trim().lowercase() }

        val selectedExam = selectedExamId?.let { id -> exams.firstOrNull { it.id == id } }
        val scopedSubjectNamesLower = selectedExam
            ?.let { parseSubjectsCsv(it.subjectsCsv).map { n -> n.lowercase() }.toSet() }
            ?.takeIf { it.isNotEmpty() }

        val scopedChapters = if (scopedSubjectNamesLower != null) {
            chapters.filter { ch ->
                val subName = subjectById[ch.subjectId]?.name?.trim()?.lowercase().orEmpty()
                subName in scopedSubjectNamesLower
            }
        } else {
            chapters
        }

        val scopedTasks = if (scopedSubjectNamesLower != null) {
            tasks.filter { t -> t.subjectName.trim().lowercase() in scopedSubjectNamesLower }
        } else {
            tasks
        }

        val totalChapters = scopedChapters.size
        val masteredChapters = scopedChapters.count { it.status == "MASTERED" || it.completionPercent >= 100 }
        val revisedOrAbove = scopedChapters.count { it.status in revisionStatuses || it.completionPercent >= 60 }
        val avgCompletion = if (totalChapters > 0) {
            (scopedChapters.sumOf { it.completionPercent.coerceIn(0, 100) } / totalChapters).coerceIn(0, 100)
        } else 0
        val syllabusProgress = if (totalChapters > 0) avgCompletion / 100f else 0f
        val revisionProgress = if (totalChapters > 0) {
            (revisedOrAbove.toFloat() / totalChapters).coerceIn(0f, 1f)
        } else 0f

        val pendingChapters = scopedChapters
            .filter { it.status != "MASTERED" && it.completionPercent < 100 }
            .sortedWith(
                compareByDescending<ChapterEntity> { it.priority }
                    .thenBy { it.completionPercent }
                    .thenBy { it.name.lowercase() }
            )

        val stageProgress = ExamPrepStage.entries.map { stage ->
            val stageTasks = scopedTasks.filter { stage.matchesCategory(it.category) }
            val completed = stageTasks.count { it.status == "COMPLETED" }
            ExamStageProgress(stage = stage, completedCount = completed, totalCount = stageTasks.size)
        }

        val upcomingPrepTasks = scopedTasks
            .filter { it.status != "COMPLETED" }
            .sortedWith(
                compareBy<StudyTaskEntity> { if (it.deadlineMillis == null) Long.MAX_VALUE else it.deadlineMillis }
                    .thenByDescending {
                        when (it.priority.uppercase()) {
                            "HIGH" -> 3
                            "MEDIUM" -> 2
                            else -> 1
                        }
                    }
                    .thenBy { it.title.lowercase() }
            )

        val examSummaries = exams
            .sortedBy { it.examDateMillis }
            .map { exam ->
                val linkedNames = parseSubjectsCsv(exam.subjectsCsv)
                val linkedLower = linkedNames.map { it.lowercase() }.toSet()
                val examSubjectIds = linkedLower.mapNotNull { subjectByNameLower[it]?.id }.toSet()

                val examChapters = if (linkedLower.isEmpty()) {
                    chapters
                } else {
                    chapters.filter { it.subjectId in examSubjectIds }
                }
                val examTasks = if (linkedLower.isEmpty()) {
                    tasks
                } else {
                    tasks.filter { it.subjectName.trim().lowercase() in linkedLower }
                }

                val linkedCount = examChapters.size
                val completedCount = examChapters.count { it.status == "MASTERED" || it.completionPercent >= 100 }
                val revisedCount = examChapters.count { it.status in revisionStatuses || it.completionPercent >= 60 }
                val examSyllabusPct = if (linkedCount > 0) {
                    (examChapters.sumOf { it.completionPercent.coerceIn(0, 100) }.toFloat() / (linkedCount * 100)).coerceIn(0f, 1f)
                } else 0f

                val practiceDone = examTasks.count { task ->
                    task.status == "COMPLETED" && practiceStages.any { it.matchesCategory(task.category) }
                }

                val isPast = exam.examDateMillis < nowMillis
                ExamCountdownSummary(
                    exam = exam,
                    daysLeft = computeDaysUntil(exam.examDateMillis, nowMillis),
                    isPast = isPast,
                    linkedSubjectNames = linkedNames,
                    linkedChaptersCount = linkedCount,
                    completedChaptersCount = completedCount,
                    revisedChaptersCount = revisedCount,
                    revisionTargetCount = exam.revisionTargetCount.coerceAtLeast(1),
                    practiceDoneCount = practiceDone,
                    practiceTargetCount = exam.practiceTargetCount.coerceAtLeast(1),
                    syllabusProgress = examSyllabusPct
                )
            }

        val nextExamDaysLeft = examSummaries.firstOrNull { !it.isPast }?.daysLeft

        return ExamPrepSnapshot(
            totalChapters = totalChapters,
            masteredChapters = masteredChapters,
            revisedOrAboveChapters = revisedOrAbove,
            avgCompletionPercent = avgCompletion,
            syllabusProgress = syllabusProgress,
            revisionProgress = revisionProgress,
            pendingChapters = pendingChapters,
            stageProgress = stageProgress,
            upcomingPrepTasks = upcomingPrepTasks,
            examSummaries = examSummaries,
            nextExamDaysLeft = nextExamDaysLeft
        )
    }

    fun stageLabelForCategory(category: String): String =
        ExamPrepStage.entries.firstOrNull { it.matchesCategory(category) }?.shortLabel ?: "Study"
}
