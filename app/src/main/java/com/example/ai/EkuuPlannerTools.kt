package com.example.ai

import com.example.data.local.dao.StudentProductivityDao
import com.example.data.local.entity.FocusScheduleEntity
import com.example.data.local.entity.StudyChapterEntity
import com.example.data.local.entity.StudyExamEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.StudyTaskEntity
import com.example.domain.planner.StudyPlannerEngine
import com.example.domain.planner.StudyPriority
import com.example.domain.planner.StudyTaskCategory
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Contract for executing AI Coach tool calls against local FoXus storage.
 */
interface EkuuPlannerActionExecutor {
    suspend fun execute(functionName: String, args: Map<String, JsonElement>): JsonObject
}

/**
 * Gemini Function Calling schema & declarations giving Ekuu (Coach) full read/write/edit/delete
 * access over Subjects, Chapters, Study Plans/Tasks/Assignments/Deadlines, Exams, and Classes/Schedules.
 */
object EkuuPlannerTools {

    val plannerTool: Tool by lazy {
        Tool.functionDeclarations(
            listOf(
                FunctionDeclaration(
                    name = "get_planner_snapshot",
                    description = "Fetch all current Subjects, Chapters, Study Tasks/Plans, Exams, and Classes/Schedules with their exact IDs and dates.",
                    parameters = emptyMap(),
                    optionalParameters = emptyList()
                ),
                FunctionDeclaration(
                    name = "upsert_subject",
                    description = "Create a new Study Subject or update/rename an existing Subject and its weekly target minutes.",
                    parameters = mapOf(
                        "name" to Schema.string("Subject name, e.g. Physics or Mathematics", nullable = false),
                        "targetWeeklyMinutes" to Schema.integer("Weekly target study minutes (15-3000), default 180", nullable = true),
                        "subjectId" to Schema.long("Existing subject ID when editing", nullable = true),
                        "existingName" to Schema.string("Existing subject name to match and rename/update", nullable = true)
                    ),
                    optionalParameters = listOf("targetWeeklyMinutes", "subjectId", "existingName")
                ),
                FunctionDeclaration(
                    name = "delete_subject",
                    description = "Delete a Study Subject and its chapters by ID or name.",
                    parameters = mapOf(
                        "subjectId" to Schema.long("Subject ID to delete", nullable = true),
                        "name" to Schema.string("Subject name to delete", nullable = true)
                    ),
                    optionalParameters = listOf("subjectId", "name")
                ),
                FunctionDeclaration(
                    name = "upsert_chapter",
                    description = "Add a new Chapter under a Subject (auto-creates the Subject if missing) or update/complete an existing Chapter.",
                    parameters = mapOf(
                        "title" to Schema.string("Chapter title, e.g. Kinematics or Organic Chemistry", nullable = false),
                        "subjectName" to Schema.string("Parent subject name (defaults to General if omitted)", nullable = true),
                        "estimatedMinutes" to Schema.integer("Estimated study minutes (5-600), default 45", nullable = true),
                        "isCompleted" to Schema.boolean("Mark chapter completed true/false", nullable = true),
                        "chapterId" to Schema.long("Existing chapter ID when editing", nullable = true),
                        "existingTitle" to Schema.string("Existing chapter title to match and update", nullable = true)
                    ),
                    optionalParameters = listOf("subjectName", "estimatedMinutes", "isCompleted", "chapterId", "existingTitle")
                ),
                FunctionDeclaration(
                    name = "delete_chapter",
                    description = "Delete a Chapter by ID or title.",
                    parameters = mapOf(
                        "chapterId" to Schema.long("Chapter ID to delete", nullable = true),
                        "title" to Schema.string("Chapter title to delete", nullable = true),
                        "subjectName" to Schema.string("Optional subject name to narrow match", nullable = true)
                    ),
                    optionalParameters = listOf("chapterId", "title", "subjectName")
                ),
                FunctionDeclaration(
                    name = "upsert_task",
                    description = "Add a new Study Task / Plan / Assignment / Homework / Deadline or edit/reschedule/complete an existing one.",
                    parameters = mapOf(
                        "title" to Schema.string("Task or plan title", nullable = false),
                        "category" to Schema.enumeration(
                            listOf("TASK", "ASSIGNMENT", "HOMEWORK", "DEADLINE"),
                            "Task category",
                            nullable = true
                        ),
                        "subjectName" to Schema.string("Subject name (defaults to General)", nullable = true),
                        "dueDateKey" to Schema.string("Due date in YYYY-MM-DD format (defaults to today)", nullable = true),
                        "dueTimeText" to Schema.string("Optional time text e.g. 18:00 or 6:30 PM", nullable = true),
                        "priority" to Schema.enumeration(
                            listOf("HIGH", "MEDIUM", "LOW"),
                            "Task priority",
                            nullable = true
                        ),
                        "notes" to Schema.string("Optional study notes or plan details", nullable = true),
                        "isCompleted" to Schema.boolean("Mark task done/completed true/false", nullable = true),
                        "taskId" to Schema.long("Existing task ID when editing", nullable = true),
                        "existingTitle" to Schema.string("Existing task title to match when renaming/updating", nullable = true)
                    ),
                    optionalParameters = listOf(
                        "category", "subjectName", "dueDateKey", "dueTimeText",
                        "priority", "notes", "isCompleted", "taskId", "existingTitle"
                    )
                ),
                FunctionDeclaration(
                    name = "delete_task",
                    description = "Delete a Study Task, Assignment, Homework, or Deadline by ID or title.",
                    parameters = mapOf(
                        "taskId" to Schema.long("Task ID to delete", nullable = true),
                        "title" to Schema.string("Task title to delete", nullable = true)
                    ),
                    optionalParameters = listOf("taskId", "title")
                ),
                FunctionDeclaration(
                    name = "upsert_exam",
                    description = "Add a new Exam or reschedule/edit/complete an existing Exam.",
                    parameters = mapOf(
                        "title" to Schema.string("Exam title e.g. Physics Mid-Term", nullable = false),
                        "subjectName" to Schema.string("Subject name", nullable = true),
                        "examDateKey" to Schema.string("Exam date in YYYY-MM-DD format", nullable = true),
                        "examTimeText" to Schema.string("Exam time e.g. 09:00 or 10:30 AM", nullable = true),
                        "locationOrNotes" to Schema.string("Room/hall or syllabus notes", nullable = true),
                        "priority" to Schema.enumeration(
                            listOf("HIGH", "MEDIUM", "LOW"),
                            "Exam priority",
                            nullable = true
                        ),
                        "isCompleted" to Schema.boolean("Mark exam completed true/false", nullable = true),
                        "examId" to Schema.long("Existing exam ID when editing", nullable = true),
                        "existingTitle" to Schema.string("Existing exam title to match when updating", nullable = true)
                    ),
                    optionalParameters = listOf(
                        "subjectName", "examDateKey", "examTimeText",
                        "locationOrNotes", "priority", "isCompleted", "examId", "existingTitle"
                    )
                ),
                FunctionDeclaration(
                    name = "delete_exam",
                    description = "Delete an Exam by ID or title.",
                    parameters = mapOf(
                        "examId" to Schema.long("Exam ID to delete", nullable = true),
                        "title" to Schema.string("Exam title to delete", nullable = true)
                    ),
                    optionalParameters = listOf("examId", "title")
                ),
                FunctionDeclaration(
                    name = "upsert_schedule",
                    description = "Add or update a recurring Class, Coaching, Lecture, or Daily Study Schedule slot.",
                    parameters = mapOf(
                        "title" to Schema.string("Class or schedule title e.g. Physics Live Class or Morning Revision", nullable = false),
                        "subjectTag" to Schema.string("Subject name or tag e.g. Physics", nullable = true),
                        "startHour" to Schema.integer("Start hour in 24h format (0-23)", nullable = true),
                        "startMinute" to Schema.integer("Start minute (0-59)", nullable = true),
                        "durationMinutes" to Schema.integer("Duration in minutes (1-720), default 45", nullable = true),
                        "daysOfWeek" to Schema.string("Comma-separated short days e.g. Mon,Tue,Wed,Thu,Fri or Sun,Sat", nullable = true),
                        "mode" to Schema.enumeration(
                            listOf("PLACEMENT", "STANDARD"),
                            "Focus mode for this slot",
                            nullable = true
                        ),
                        "isEnabled" to Schema.boolean("Whether schedule/class is active (true/false)", nullable = true),
                        "scheduleId" to Schema.long("Existing schedule ID when editing", nullable = true),
                        "existingTitle" to Schema.string("Existing schedule/class title to match when updating", nullable = true)
                    ),
                    optionalParameters = listOf(
                        "subjectTag", "startHour", "startMinute", "durationMinutes",
                        "daysOfWeek", "mode", "isEnabled", "scheduleId", "existingTitle"
                    )
                ),
                FunctionDeclaration(
                    name = "delete_schedule",
                    description = "Delete a Class or Study Schedule by ID or title.",
                    parameters = mapOf(
                        "scheduleId" to Schema.long("Schedule ID to delete", nullable = true),
                        "title" to Schema.string("Class or schedule title to delete", nullable = true)
                    ),
                    optionalParameters = listOf("scheduleId", "title")
                )
            )
        )
    }
}

/**
 * Room-backed implementation of [EkuuPlannerActionExecutor] with full read/write/update/delete access
 * to Subjects, Chapters, Study Tasks/Plans, Exams, and Classes/Schedules.
 */
class RoomEkuuPlannerExecutor(
    private val studentDao: StudentProductivityDao
) : EkuuPlannerActionExecutor {

    override suspend fun execute(functionName: String, args: Map<String, JsonElement>): JsonObject {
        return try {
            when (functionName) {
                "get_planner_snapshot" -> handleSnapshot()
                "upsert_subject" -> handleUpsertSubject(args)
                "delete_subject" -> handleDeleteSubject(args)
                "upsert_chapter" -> handleUpsertChapter(args)
                "delete_chapter" -> handleDeleteChapter(args)
                "upsert_task" -> handleUpsertTask(args)
                "delete_task" -> handleDeleteTask(args)
                "upsert_exam" -> handleUpsertExam(args)
                "delete_exam" -> handleDeleteExam(args)
                "upsert_schedule" -> handleUpsertSchedule(args)
                "delete_schedule" -> handleDeleteSchedule(args)
                else -> errorJson("Unknown planner tool: $functionName")
            }
        } catch (e: Exception) {
            errorJson(e.message ?: "Failed to execute $functionName")
        }
    }

    private suspend fun handleSnapshot(): JsonObject {
        val today = StudyPlannerEngine.todayDateKey()
        val subjects = studentDao.getAllSubjectsFlow().first()
        val chapters = studentDao.getAllChaptersFlow().first()
        val tasks = studentDao.getAllTasksFlow().first()
        val exams = studentDao.getAllExamsFlow().first()
        val schedules = studentDao.getAllSchedulesFlow().first()

        return buildJsonObject {
            put("ok", true)
            put("todayDateKey", today)
            put("dayOfWeek", StudyPlannerEngine.shortWeekdayTag(today))
            put("subjects", JsonArray(subjects.map { s ->
                buildJsonObject {
                    put("id", s.id)
                    put("name", s.name)
                    put("targetWeeklyMinutes", s.targetWeeklyMinutes)
                }
            }))
            put("chapters", JsonArray(chapters.map { ch ->
                buildJsonObject {
                    put("id", ch.id)
                    put("subjectId", ch.subjectId)
                    put("title", ch.title)
                    put("estimatedMinutes", ch.estimatedMinutes)
                    put("isCompleted", ch.isCompleted)
                }
            }))
            put("tasks", JsonArray(tasks.map { t ->
                buildJsonObject {
                    put("id", t.id)
                    put("title", t.title)
                    put("category", t.category)
                    put("subjectId", t.subjectId)
                    put("subjectName", t.subjectName)
                    put("dueDateKey", t.dueDateKey)
                    put("dueTimeText", t.dueTimeText)
                    put("priority", t.priority)
                    put("isCompleted", t.isCompleted)
                    put("notes", t.notes)
                }
            }))
            put("exams", JsonArray(exams.map { ex ->
                buildJsonObject {
                    put("id", ex.id)
                    put("title", ex.title)
                    put("subjectId", ex.subjectId)
                    put("subjectName", ex.subjectName)
                    put("examDateKey", ex.examDateKey)
                    put("examTimeText", ex.examTimeText)
                    put("priority", ex.priority)
                    put("isCompleted", ex.isCompleted)
                    put("locationOrNotes", ex.locationOrNotes)
                }
            }))
            put("schedules", JsonArray(schedules.map { sc ->
                buildJsonObject {
                    put("id", sc.id)
                    put("title", sc.title)
                    put("subjectTag", sc.subjectTag)
                    put("startHour", sc.startHour)
                    put("startMinute", sc.startMinute)
                    put("durationMinutes", sc.durationMinutes)
                    put("daysOfWeek", sc.daysOfWeek)
                    put("mode", sc.mode)
                    put("isEnabled", sc.isEnabled)
                }
            }))
        }
    }

    private suspend fun handleUpsertSubject(args: Map<String, JsonElement>): JsonObject {
        val name = args.str("name")?.trim().orEmpty()
        if (name.isBlank()) return errorJson("Subject name cannot be blank.")
        val subjectId = args.long("subjectId")
        val existingName = args.str("existingName")?.trim()
        val allSubjects = studentDao.getAllSubjectsFlow().first()

        val existing = when {
            subjectId != null && subjectId > 0L -> allSubjects.firstOrNull { it.id == subjectId }
            !existingName.isNullOrBlank() -> allSubjects.firstOrNull { it.name.equals(existingName, ignoreCase = true) }
            else -> allSubjects.firstOrNull { it.name.equals(name, ignoreCase = true) }
        }

        val targetMinutes = args.int("targetWeeklyMinutes")?.coerceIn(15, 3000)
            ?: existing?.targetWeeklyMinutes
            ?: 180

        return if (existing != null) {
            val updated = existing.copy(name = name, targetWeeklyMinutes = targetMinutes)
            studentDao.updateSubject(updated)
            buildJsonObject {
                put("ok", true)
                put("action", "updated_subject")
                put("id", updated.id)
                put("name", updated.name)
                put("targetWeeklyMinutes", updated.targetWeeklyMinutes)
            }
        } else {
            val newId = studentDao.insertSubject(
                StudySubjectEntity(
                    name = name,
                    targetWeeklyMinutes = targetMinutes
                )
            )
            buildJsonObject {
                put("ok", true)
                put("action", "created_subject")
                put("id", newId)
                put("name", name)
                put("targetWeeklyMinutes", targetMinutes)
            }
        }
    }

    private suspend fun handleDeleteSubject(args: Map<String, JsonElement>): JsonObject {
        val subjectId = args.long("subjectId")
        val name = args.str("name")?.trim()
        val allSubjects = studentDao.getAllSubjectsFlow().first()
        val target = when {
            subjectId != null && subjectId > 0L -> allSubjects.firstOrNull { it.id == subjectId }
            !name.isNullOrBlank() -> allSubjects.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?: allSubjects.firstOrNull { it.name.contains(name, ignoreCase = true) }
            else -> null
        } ?: return errorJson("Matching subject not found.")

        studentDao.deleteChaptersBySubject(target.id)
        studentDao.deleteSubject(target)
        return buildJsonObject {
            put("ok", true)
            put("action", "deleted_subject")
            put("id", target.id)
            put("name", target.name)
        }
    }

    private suspend fun handleUpsertChapter(args: Map<String, JsonElement>): JsonObject {
        val title = args.str("title")?.trim().orEmpty()
        if (title.isBlank()) return errorJson("Chapter title cannot be blank.")
        val chapterId = args.long("chapterId")
        val existingTitle = args.str("existingTitle")?.trim()
        val subjectNameArg = args.str("subjectName")?.trim()

        val subjects = studentDao.getAllSubjectsFlow().first()
        val chapters = studentDao.getAllChaptersFlow().first()

        var existingChapter = when {
            chapterId != null && chapterId > 0L -> chapters.firstOrNull { it.id == chapterId }
            !existingTitle.isNullOrBlank() -> chapters.firstOrNull { it.title.equals(existingTitle, ignoreCase = true) }
            subjectNameArg.isNullOrBlank() -> chapters.firstOrNull { it.title.equals(title, ignoreCase = true) }
            else -> null
        }

        val resolvedSubjectId: Long = when {
            !subjectNameArg.isNullOrBlank() -> ensureSubjectId(subjectNameArg, subjects)
            existingChapter != null -> existingChapter.subjectId
            else -> ensureSubjectId("General", subjects)
        }

        if (existingChapter == null) {
            existingChapter = chapters.firstOrNull {
                it.subjectId == resolvedSubjectId && it.title.equals(title, ignoreCase = true)
            }
        }

        val estMin = args.int("estimatedMinutes")?.coerceIn(5, 600)
            ?: existingChapter?.estimatedMinutes
            ?: 45
        val isDone = args.bool("isCompleted") ?: existingChapter?.isCompleted ?: false
        val completedAt = if (isDone) (existingChapter?.completedAt ?: System.currentTimeMillis()) else null

        return if (existingChapter != null) {
            val updated = existingChapter.copy(
                subjectId = resolvedSubjectId,
                title = title,
                estimatedMinutes = estMin,
                isCompleted = isDone,
                completedAt = completedAt
            )
            studentDao.updateChapter(updated)
            buildJsonObject {
                put("ok", true)
                put("action", "updated_chapter")
                put("id", updated.id)
                put("subjectId", updated.subjectId)
                put("title", updated.title)
                put("isCompleted", updated.isCompleted)
            }
        } else {
            val newId = studentDao.insertChapter(
                StudyChapterEntity(
                    subjectId = resolvedSubjectId,
                    title = title,
                    estimatedMinutes = estMin,
                    isCompleted = isDone,
                    completedAt = completedAt
                )
            )
            buildJsonObject {
                put("ok", true)
                put("action", "created_chapter")
                put("id", newId)
                put("subjectId", resolvedSubjectId)
                put("title", title)
                put("isCompleted", isDone)
            }
        }
    }

    private suspend fun handleDeleteChapter(args: Map<String, JsonElement>): JsonObject {
        val chapterId = args.long("chapterId")
        val title = args.str("title")?.trim()
        val subjectName = args.str("subjectName")?.trim()
        val chapters = studentDao.getAllChaptersFlow().first()
        val subjects = studentDao.getAllSubjectsFlow().first()
        val subjectIdFilter = if (!subjectName.isNullOrBlank()) {
            subjects.firstOrNull { it.name.equals(subjectName, ignoreCase = true) }?.id
        } else null

        val target = when {
            chapterId != null && chapterId > 0L -> chapters.firstOrNull { it.id == chapterId }
            !title.isNullOrBlank() -> chapters.firstOrNull {
                (subjectIdFilter == null || it.subjectId == subjectIdFilter) &&
                    it.title.equals(title, ignoreCase = true)
            } ?: chapters.firstOrNull {
                (subjectIdFilter == null || it.subjectId == subjectIdFilter) &&
                    it.title.contains(title, ignoreCase = true)
            }
            else -> null
        } ?: return errorJson("Matching chapter not found.")

        studentDao.deleteChapter(target)
        return buildJsonObject {
            put("ok", true)
            put("action", "deleted_chapter")
            put("id", target.id)
            put("title", target.title)
        }
    }

    private suspend fun handleUpsertTask(args: Map<String, JsonElement>): JsonObject {
        val title = args.str("title")?.trim().orEmpty()
        if (title.isBlank()) return errorJson("Task title cannot be blank.")
        val taskId = args.long("taskId")
        val existingTitle = args.str("existingTitle")?.trim()
        val tasks = studentDao.getAllTasksFlow().first()
        val subjects = studentDao.getAllSubjectsFlow().first()

        val existing = when {
            taskId != null && taskId > 0L -> tasks.firstOrNull { it.id == taskId }
            !existingTitle.isNullOrBlank() -> tasks.firstOrNull { it.title.equals(existingTitle, ignoreCase = true) }
                ?: tasks.firstOrNull { it.title.contains(existingTitle, ignoreCase = true) }
            else -> tasks.firstOrNull { it.title.equals(title, ignoreCase = true) }
        }

        val resolvedSubjectName = args.str("subjectName")?.trim()?.takeIf { it.isNotBlank() }
            ?: existing?.subjectName
            ?: "General"
        val matchedSubjectId = subjects.firstOrNull {
            it.name.equals(resolvedSubjectName, ignoreCase = true)
        }?.id ?: existing?.subjectId ?: 0L

        val rawCategory = args.str("category") ?: existing?.category ?: StudyTaskCategory.TASK.key
        val category = StudyTaskCategory.fromKey(rawCategory).key
        val rawPriority = args.str("priority") ?: existing?.priority ?: StudyPriority.MEDIUM.key
        val priority = StudyPriority.fromKey(rawPriority).key
        val dueDateKey = normalizeDateKey(args.str("dueDateKey"))
            ?: existing?.dueDateKey
            ?: StudyPlannerEngine.todayDateKey()
        val dueTimeText = args.str("dueTimeText")?.trim() ?: existing?.dueTimeText ?: ""
        val notes = args.str("notes")?.trim() ?: existing?.notes ?: ""
        val isDone = args.bool("isCompleted") ?: existing?.isCompleted ?: false
        val completedAt = if (isDone) (existing?.completedAt ?: System.currentTimeMillis()) else null

        return if (existing != null) {
            val updated = existing.copy(
                title = title,
                notes = notes,
                category = category,
                subjectId = matchedSubjectId,
                subjectName = resolvedSubjectName,
                dueDateKey = dueDateKey,
                dueTimeText = dueTimeText,
                priority = priority,
                isCompleted = isDone,
                completedAt = completedAt
            )
            studentDao.updateTask(updated)
            buildJsonObject {
                put("ok", true)
                put("action", "updated_task")
                put("id", updated.id)
                put("title", updated.title)
                put("dueDateKey", updated.dueDateKey)
                put("isCompleted", updated.isCompleted)
            }
        } else {
            val newId = studentDao.insertTask(
                StudyTaskEntity(
                    title = title,
                    notes = notes,
                    category = category,
                    subjectId = matchedSubjectId,
                    subjectName = resolvedSubjectName,
                    dueDateKey = dueDateKey,
                    dueTimeText = dueTimeText,
                    priority = priority,
                    isCompleted = isDone,
                    completedAt = completedAt
                )
            )
            buildJsonObject {
                put("ok", true)
                put("action", "created_task")
                put("id", newId)
                put("title", title)
                put("category", category)
                put("dueDateKey", dueDateKey)
                put("isCompleted", isDone)
            }
        }
    }

    private suspend fun handleDeleteTask(args: Map<String, JsonElement>): JsonObject {
        val taskId = args.long("taskId")
        val title = args.str("title")?.trim()
        val tasks = studentDao.getAllTasksFlow().first()
        val target = when {
            taskId != null && taskId > 0L -> tasks.firstOrNull { it.id == taskId }
            !title.isNullOrBlank() -> tasks.firstOrNull { it.title.equals(title, ignoreCase = true) }
                ?: tasks.firstOrNull { it.title.contains(title, ignoreCase = true) }
            else -> null
        } ?: return errorJson("Matching task not found.")

        studentDao.deleteTask(target)
        return buildJsonObject {
            put("ok", true)
            put("action", "deleted_task")
            put("id", target.id)
            put("title", target.title)
        }
    }

    private suspend fun handleUpsertExam(args: Map<String, JsonElement>): JsonObject {
        val title = args.str("title")?.trim().orEmpty()
        if (title.isBlank()) return errorJson("Exam title cannot be blank.")
        val examId = args.long("examId")
        val existingTitle = args.str("existingTitle")?.trim()
        val exams = studentDao.getAllExamsFlow().first()
        val subjects = studentDao.getAllSubjectsFlow().first()

        val existing = when {
            examId != null && examId > 0L -> exams.firstOrNull { it.id == examId }
            !existingTitle.isNullOrBlank() -> exams.firstOrNull { it.title.equals(existingTitle, ignoreCase = true) }
                ?: exams.firstOrNull { it.title.contains(existingTitle, ignoreCase = true) }
            else -> exams.firstOrNull { it.title.equals(title, ignoreCase = true) }
        }

        val resolvedSubjectName = args.str("subjectName")?.trim()?.takeIf { it.isNotBlank() }
            ?: existing?.subjectName
            ?: "General"
        val matchedSubjectId = subjects.firstOrNull {
            it.name.equals(resolvedSubjectName, ignoreCase = true)
        }?.id ?: existing?.subjectId ?: 0L

        val examDateKey = normalizeDateKey(args.str("examDateKey"))
            ?: existing?.examDateKey
            ?: StudyPlannerEngine.todayDateKey()
        val examTimeText = args.str("examTimeText")?.trim()?.takeIf { it.isNotBlank() }
            ?: existing?.examTimeText
            ?: "09:00"
        val locationOrNotes = args.str("locationOrNotes")?.trim() ?: existing?.locationOrNotes ?: ""
        val rawPriority = args.str("priority") ?: existing?.priority ?: StudyPriority.HIGH.key
        val priority = StudyPriority.fromKey(rawPriority).key
        val isDone = args.bool("isCompleted") ?: existing?.isCompleted ?: false

        return if (existing != null) {
            val updated = existing.copy(
                title = title,
                subjectId = matchedSubjectId,
                subjectName = resolvedSubjectName,
                examDateKey = examDateKey,
                examTimeText = examTimeText,
                locationOrNotes = locationOrNotes,
                priority = priority,
                isCompleted = isDone
            )
            studentDao.updateExam(updated)
            buildJsonObject {
                put("ok", true)
                put("action", "updated_exam")
                put("id", updated.id)
                put("title", updated.title)
                put("examDateKey", updated.examDateKey)
                put("examTimeText", updated.examTimeText)
            }
        } else {
            val newId = studentDao.insertExam(
                StudyExamEntity(
                    title = title,
                    subjectId = matchedSubjectId,
                    subjectName = resolvedSubjectName,
                    examDateKey = examDateKey,
                    examTimeText = examTimeText,
                    locationOrNotes = locationOrNotes,
                    priority = priority,
                    isCompleted = isDone
                )
            )
            buildJsonObject {
                put("ok", true)
                put("action", "created_exam")
                put("id", newId)
                put("title", title)
                put("examDateKey", examDateKey)
                put("examTimeText", examTimeText)
            }
        }
    }

    private suspend fun handleDeleteExam(args: Map<String, JsonElement>): JsonObject {
        val examId = args.long("examId")
        val title = args.str("title")?.trim()
        val exams = studentDao.getAllExamsFlow().first()
        val target = when {
            examId != null && examId > 0L -> exams.firstOrNull { it.id == examId }
            !title.isNullOrBlank() -> exams.firstOrNull { it.title.equals(title, ignoreCase = true) }
                ?: exams.firstOrNull { it.title.contains(title, ignoreCase = true) }
            else -> null
        } ?: return errorJson("Matching exam not found.")

        studentDao.deleteExam(target)
        return buildJsonObject {
            put("ok", true)
            put("action", "deleted_exam")
            put("id", target.id)
            put("title", target.title)
        }
    }

    private suspend fun handleUpsertSchedule(args: Map<String, JsonElement>): JsonObject {
        val title = args.str("title")?.trim().orEmpty()
        if (title.isBlank()) return errorJson("Schedule/class title cannot be blank.")
        val scheduleId = args.long("scheduleId")
        val existingTitle = args.str("existingTitle")?.trim()
        val schedules = studentDao.getAllSchedulesFlow().first()

        val existing = when {
            scheduleId != null && scheduleId > 0L -> schedules.firstOrNull { it.id == scheduleId }
            !existingTitle.isNullOrBlank() -> schedules.firstOrNull { it.title.equals(existingTitle, ignoreCase = true) }
                ?: schedules.firstOrNull { it.title.contains(existingTitle, ignoreCase = true) }
            else -> schedules.firstOrNull { it.title.equals(title, ignoreCase = true) }
        }

        val subjectTag = args.str("subjectTag")?.trim()?.takeIf { it.isNotBlank() }
            ?: existing?.subjectTag
            ?: "Deep Study"
        val startHour = args.int("startHour")?.coerceIn(0, 23) ?: existing?.startHour ?: 9
        val startMinute = args.int("startMinute")?.coerceIn(0, 59) ?: existing?.startMinute ?: 0
        val durationMinutes = args.int("durationMinutes")?.coerceIn(1, 720) ?: existing?.durationMinutes ?: 45
        val daysOfWeek = normalizeDaysOfWeek(args.str("daysOfWeek"))
            ?: existing?.daysOfWeek
            ?: "Mon,Tue,Wed,Thu,Fri"
        val rawMode = args.str("mode")?.trim()?.uppercase() ?: existing?.mode ?: "PLACEMENT"
        val mode = if (rawMode == "STANDARD") "STANDARD" else "PLACEMENT"
        val isEnabled = args.bool("isEnabled") ?: existing?.isEnabled ?: true

        return if (existing != null) {
            val updated = existing.copy(
                title = title,
                subjectTag = subjectTag,
                startHour = startHour,
                startMinute = startMinute,
                durationMinutes = durationMinutes,
                daysOfWeek = daysOfWeek,
                mode = mode,
                isEnabled = isEnabled
            )
            studentDao.updateSchedule(updated)
            buildJsonObject {
                put("ok", true)
                put("action", "updated_schedule")
                put("id", updated.id)
                put("title", updated.title)
                put("startHour", updated.startHour)
                put("startMinute", updated.startMinute)
                put("durationMinutes", updated.durationMinutes)
                put("daysOfWeek", updated.daysOfWeek)
                put("isEnabled", updated.isEnabled)
            }
        } else {
            val newId = studentDao.insertSchedule(
                FocusScheduleEntity(
                    title = title,
                    subjectTag = subjectTag,
                    startHour = startHour,
                    startMinute = startMinute,
                    durationMinutes = durationMinutes,
                    daysOfWeek = daysOfWeek,
                    mode = mode,
                    isEnabled = isEnabled
                )
            )
            buildJsonObject {
                put("ok", true)
                put("action", "created_schedule")
                put("id", newId)
                put("title", title)
                put("startHour", startHour)
                put("startMinute", startMinute)
                put("durationMinutes", durationMinutes)
                put("daysOfWeek", daysOfWeek)
                put("isEnabled", isEnabled)
            }
        }
    }

    private suspend fun handleDeleteSchedule(args: Map<String, JsonElement>): JsonObject {
        val scheduleId = args.long("scheduleId")
        val title = args.str("title")?.trim()
        val schedules = studentDao.getAllSchedulesFlow().first()
        val target = when {
            scheduleId != null && scheduleId > 0L -> schedules.firstOrNull { it.id == scheduleId }
            !title.isNullOrBlank() -> schedules.firstOrNull { it.title.equals(title, ignoreCase = true) }
                ?: schedules.firstOrNull { it.title.contains(title, ignoreCase = true) }
            else -> null
        } ?: return errorJson("Matching schedule or class not found.")

        studentDao.deleteSchedule(target)
        return buildJsonObject {
            put("ok", true)
            put("action", "deleted_schedule")
            put("id", target.id)
            put("title", target.title)
        }
    }

    private suspend fun ensureSubjectId(
        subjectName: String,
        existingSubjects: List<StudySubjectEntity>
    ): Long {
        val cleaned = subjectName.trim().ifBlank { "General" }
        val existing = existingSubjects.firstOrNull { it.name.equals(cleaned, ignoreCase = true) }
        if (existing != null) return existing.id
        return studentDao.insertSubject(StudySubjectEntity(name = cleaned))
    }

    private fun normalizeDateKey(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return null
        val match = Regex("""^\d{4}-\d{2}-\d{2}$""").matches(clean)
        return if (match) clean else null
    }

    private fun normalizeDaysOfWeek(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return null
        if (clean.equals("daily", ignoreCase = true) || clean.equals("everyday", ignoreCase = true)) {
            return "Mon,Tue,Wed,Thu,Fri,Sat,Sun"
        }
        val mapDay = listOf(
            "mon" to "Mon",
            "tue" to "Tue",
            "wed" to "Wed",
            "thu" to "Thu",
            "fri" to "Fri",
            "sat" to "Sat",
            "sun" to "Sun"
        )
        val matched = clean.split(",", " ", "/", ";")
            .mapNotNull { token ->
                val lower = token.trim().lowercase()
                mapDay.firstOrNull { lower.startsWith(it.first) }?.second
            }
            .distinct()
        return if (matched.isNotEmpty()) matched.joinToString(",") else clean
    }

    private fun errorJson(message: String): JsonObject = buildJsonObject {
        put("ok", false)
        put("error", message)
    }

    private fun Map<String, JsonElement>.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun Map<String, JsonElement>.int(key: String): Int? {
        val prim = this[key]?.jsonPrimitive ?: return null
        return prim.intOrNull ?: prim.contentOrNull?.toDoubleOrNull()?.toInt()
    }

    private fun Map<String, JsonElement>.long(key: String): Long? {
        val prim = this[key]?.jsonPrimitive ?: return null
        return prim.longOrNull ?: prim.contentOrNull?.toDoubleOrNull()?.toLong()
    }

    private fun Map<String, JsonElement>.bool(key: String): Boolean? =
        this[key]?.jsonPrimitive?.booleanOrNull
            ?: this[key]?.jsonPrimitive?.contentOrNull?.lowercase()?.let {
                when (it) {
                    "true" -> true
                    "false" -> false
                    else -> null
                }
            }
}
