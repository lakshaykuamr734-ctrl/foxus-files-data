package com.example.presentation.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.FocusScheduleEntity
import com.example.data.local.entity.StudyChapterEntity
import com.example.data.local.entity.StudyExamEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.StudyTaskEntity
import com.example.domain.planner.StudyPlannerEngine
import com.example.domain.planner.StudyPriority
import com.example.domain.planner.StudyTaskCategory
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.RedInterrupted

@Composable
internal fun TaskEditorDialog(
    initialTask: StudyTaskEntity?,
    defaultDateKey: String,
    subjects: List<StudySubjectEntity>,
    chapters: List<StudyChapterEntity>,
    onDismiss: () -> Unit,
    onSave: (StudyTaskEntity) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var notes by remember { mutableStateOf(initialTask?.notes ?: "") }
    var category by remember { mutableStateOf(initialTask?.category ?: StudyTaskCategory.TASK.key) }
    var priority by remember { mutableStateOf(initialTask?.priority ?: StudyPriority.MEDIUM.key) }
    var selectedSubjectId by remember { mutableLongStateOf(initialTask?.subjectId ?: 0L) }
    var selectedSubjectName by remember { mutableStateOf(initialTask?.subjectName ?: "General") }
    var selectedChapterId by remember { mutableLongStateOf(initialTask?.chapterId ?: 0L) }
    var selectedChapterTitle by remember { mutableStateOf(initialTask?.chapterTitle ?: "") }
    var dueDateKey by remember { mutableStateOf(initialTask?.dueDateKey ?: defaultDateKey) }
    var dueTimeText by remember { mutableStateOf(initialTask?.dueTimeText ?: "") }

    val subjectChapters = remember(chapters, selectedSubjectId) {
        chapters.filter { selectedSubjectId > 0L && it.subjectId == selectedSubjectId }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initialTask == null) "Add Study Task" else "Edit Study Task",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    placeholder = { Text("e.g., Physics Ch.4 problem set") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudyTaskCategory.entries.forEach { cat ->
                        SelectableTagChip(
                            label = cat.label,
                            selected = category == cat.key,
                            accent = if (cat == StudyTaskCategory.DEADLINE) AmberWarning else EmeraldBright,
                            onClick = { category = cat.key }
                        )
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudyPriority.entries.forEach { p ->
                        val accent = when (p) {
                            StudyPriority.HIGH -> RedInterrupted
                            StudyPriority.MEDIUM -> GoldPro
                            StudyPriority.LOW -> EmeraldBright
                        }
                        SelectableTagChip(
                            label = p.label,
                            selected = priority == p.key,
                            accent = accent,
                            onClick = { priority = p.key }
                        )
                    }
                }

                Text("Subject", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SelectableTagChip(
                        label = "General",
                        selected = selectedSubjectId == 0L,
                        accent = EmeraldElectric,
                        onClick = {
                            selectedSubjectId = 0L
                            selectedSubjectName = "General"
                            selectedChapterId = 0L
                            selectedChapterTitle = ""
                        }
                    )
                    subjects.forEach { subj ->
                        SelectableTagChip(
                            label = subj.name,
                            selected = selectedSubjectId == subj.id,
                            accent = Color(subj.colorHex),
                            onClick = {
                                selectedSubjectId = subj.id
                                selectedSubjectName = subj.name
                                selectedChapterId = 0L
                                selectedChapterTitle = ""
                            }
                        )
                    }
                }

                if (subjectChapters.isNotEmpty()) {
                    Text("Chapter (Optional)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SelectableTagChip(
                            label = "None",
                            selected = selectedChapterId == 0L,
                            accent = EmeraldElectric,
                            onClick = {
                                selectedChapterId = 0L
                                selectedChapterTitle = ""
                            }
                        )
                        subjectChapters.forEach { ch ->
                            SelectableTagChip(
                                label = ch.title,
                                selected = selectedChapterId == ch.id,
                                accent = EmeraldBright,
                                onClick = {
                                    selectedChapterId = ch.id
                                    selectedChapterTitle = ch.title
                                }
                            )
                        }
                    }
                }

                Text("Due Date (YYYY-MM-DD)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val today = StudyPlannerEngine.todayDateKey()
                    listOf(
                        today to "Today",
                        StudyPlannerEngine.shiftDateKey(today, 1) to "Tomorrow",
                        StudyPlannerEngine.shiftDateKey(today, 3) to "+3d",
                        StudyPlannerEngine.shiftDateKey(today, 7) to "+7d"
                    ).forEach { (key, label) ->
                        SelectableTagChip(
                            label = label,
                            selected = dueDateKey == key,
                            accent = EmeraldBright,
                            onClick = { dueDateKey = key }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dueDateKey,
                        onValueChange = { dueDateKey = it.take(10) },
                        label = { Text("Date") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = dueTimeText,
                        onValueChange = { dueTimeText = it.take(8) },
                        label = { Text("Time") },
                        placeholder = { Text("18:00") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.9f)
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalizedDate = if (Regex("""\d{4}-\d{2}-\d{2}""").matches(dueDateKey.trim())) {
                        dueDateKey.trim()
                    } else {
                        defaultDateKey
                    }
                    onSave(
                        StudyTaskEntity(
                            id = initialTask?.id ?: 0L,
                            title = title.trim(),
                            notes = notes.trim(),
                            category = category,
                            subjectId = selectedSubjectId,
                            subjectName = selectedSubjectName,
                            chapterId = selectedChapterId,
                            chapterTitle = selectedChapterTitle,
                            dueDateKey = normalizedDate,
                            dueTimeText = dueTimeText.trim(),
                            priority = priority,
                            isCompleted = initialTask?.isCompleted ?: false,
                            completedAt = initialTask?.completedAt,
                            createdAt = initialTask?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
internal fun SubjectEditorDialog(
    initialSubject: StudySubjectEntity?,
    onDismiss: () -> Unit,
    onSave: (StudySubjectEntity) -> Unit
) {
    var name by remember { mutableStateOf(initialSubject?.name ?: "") }
    var targetMinsText by remember { mutableStateOf((initialSubject?.targetWeeklyMinutes ?: 180).toString()) }
    var colorHex by remember { mutableLongStateOf(initialSubject?.colorHex ?: 0xFF8DEB75L) }
    val colorOptions = listOf(0xFF8DEB75L, 0xFF5EE8DAL, 0xFFFFCA28L, 0xFFF078A2L, 0xFF64B5F6L, 0xFFFF8A65L)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initialSubject == null) "Add Subject" else "Edit Subject",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subject Name") },
                    placeholder = { Text("e.g., Organic Chemistry") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetMinsText,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 4) targetMinsText = it },
                    label = { Text("Weekly Goal (Minutes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Subject Accent Color", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colorOptions.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else GlassBorderSubtle,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = ObsidianInk,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = (targetMinsText.toIntOrNull() ?: 180).coerceIn(15, 3000)
                    onSave(
                        StudySubjectEntity(
                            id = initialSubject?.id ?: 0L,
                            name = name.trim(),
                            colorHex = colorHex,
                            targetWeeklyMinutes = mins,
                            createdAt = initialSubject?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
internal fun ChapterEditorDialog(
    subject: StudySubjectEntity,
    initialChapter: StudyChapterEntity?,
    onDismiss: () -> Unit,
    onSave: (StudyChapterEntity) -> Unit
) {
    var title by remember { mutableStateOf(initialChapter?.title ?: "") }
    var estMinutesText by remember { mutableStateOf((initialChapter?.estimatedMinutes ?: 45).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initialChapter == null) "Add Chapter • ${subject.name}" else "Edit Chapter",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Chapter / Unit Title") },
                    placeholder = { Text("e.g., Chapter 5: Electrochemistry") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = estMinutesText,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 3) estMinutesText = it },
                    label = { Text("Estimated Study Minutes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val est = (estMinutesText.toIntOrNull() ?: 45).coerceIn(5, 600)
                    onSave(
                        StudyChapterEntity(
                            id = initialChapter?.id ?: 0L,
                            subjectId = subject.id,
                            title = title.trim(),
                            estimatedMinutes = est,
                            isCompleted = initialChapter?.isCompleted ?: false,
                            completedAt = initialChapter?.completedAt,
                            createdAt = initialChapter?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
internal fun ExamEditorDialog(
    initialExam: StudyExamEntity?,
    defaultDateKey: String,
    subjects: List<StudySubjectEntity>,
    onDismiss: () -> Unit,
    onSave: (StudyExamEntity) -> Unit
) {
    var title by remember { mutableStateOf(initialExam?.title ?: "") }
    var subjectId by remember { mutableLongStateOf(initialExam?.subjectId ?: 0L) }
    var subjectName by remember { mutableStateOf(initialExam?.subjectName ?: (subjects.firstOrNull()?.name ?: "General")) }
    var examDateKey by remember { mutableStateOf(initialExam?.examDateKey ?: defaultDateKey) }
    var examTimeText by remember { mutableStateOf(initialExam?.examTimeText ?: "09:00") }
    var locationNotes by remember { mutableStateOf(initialExam?.locationOrNotes ?: "") }
    var priority by remember { mutableStateOf(initialExam?.priority ?: StudyPriority.HIGH.key) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initialExam == null) "Add Exam Date" else "Edit Exam Date",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Exam Title") },
                    placeholder = { Text("e.g., Linear Algebra Midterm") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Subject", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SelectableTagChip(
                        label = "General",
                        selected = subjectId == 0L,
                        accent = EmeraldElectric,
                        onClick = {
                            subjectId = 0L
                            subjectName = "General"
                        }
                    )
                    subjects.forEach { subj ->
                        SelectableTagChip(
                            label = subj.name,
                            selected = subjectId == subj.id,
                            accent = Color(subj.colorHex),
                            onClick = {
                                subjectId = subj.id
                                subjectName = subj.name
                            }
                        )
                    }
                }

                Text("Exam Date (YYYY-MM-DD)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val today = StudyPlannerEngine.todayDateKey()
                    listOf(
                        StudyPlannerEngine.shiftDateKey(today, 3) to "+3d",
                        StudyPlannerEngine.shiftDateKey(today, 7) to "+7d",
                        StudyPlannerEngine.shiftDateKey(today, 14) to "+14d",
                        StudyPlannerEngine.shiftDateKey(today, 30) to "+30d"
                    ).forEach { (key, label) ->
                        SelectableTagChip(
                            label = label,
                            selected = examDateKey == key,
                            accent = AmberWarning,
                            onClick = { examDateKey = key }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = examDateKey,
                        onValueChange = { examDateKey = it.take(10) },
                        label = { Text("Exam Date") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = examTimeText,
                        onValueChange = { examTimeText = it.take(8) },
                        label = { Text("Time") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.9f)
                    )
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudyPriority.entries.forEach { p ->
                        val accent = when (p) {
                            StudyPriority.HIGH -> RedInterrupted
                            StudyPriority.MEDIUM -> GoldPro
                            StudyPriority.LOW -> EmeraldBright
                        }
                        SelectableTagChip(
                            label = p.label,
                            selected = priority == p.key,
                            accent = accent,
                            onClick = { priority = p.key }
                        )
                    }
                }

                OutlinedTextField(
                    value = locationNotes,
                    onValueChange = { locationNotes = it },
                    label = { Text("Syllabus / Room Notes") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalizedDate = if (Regex("""\d{4}-\d{2}-\d{2}""").matches(examDateKey.trim())) {
                        examDateKey.trim()
                    } else {
                        defaultDateKey
                    }
                    onSave(
                        StudyExamEntity(
                            id = initialExam?.id ?: 0L,
                            title = title.trim(),
                            subjectId = subjectId,
                            subjectName = subjectName,
                            examDateKey = normalizedDate,
                            examTimeText = examTimeText.trim().ifBlank { "09:00" },
                            locationOrNotes = locationNotes.trim(),
                            priority = priority,
                            isCompleted = initialExam?.isCompleted ?: false,
                            createdAt = initialExam?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
internal fun ScheduleEditorDialog(
    initialSchedule: FocusScheduleEntity?,
    subjects: List<StudySubjectEntity>,
    onDismiss: () -> Unit,
    onSave: (FocusScheduleEntity) -> Unit
) {
    var title by remember { mutableStateOf(initialSchedule?.title ?: "") }
    var subjectTag by remember { mutableStateOf(initialSchedule?.subjectTag ?: (subjects.firstOrNull()?.name ?: "Deep Study")) }
    var startHourText by remember { mutableStateOf((initialSchedule?.startHour ?: 18).toString()) }
    var startMinText by remember { mutableStateOf((initialSchedule?.startMinute ?: 0).toString().padStart(2, '0')) }
    var durationText by remember { mutableStateOf((initialSchedule?.durationMinutes ?: 45).toString()) }
    var mode by remember { mutableStateOf(initialSchedule?.mode ?: "PLACEMENT") }
    var timerProfile by remember { mutableStateOf(initialSchedule?.timerProfile ?: "STANDARD") }
    val todayKey = remember { StudyPlannerEngine.todayDateKey() }
    val tomorrowKey = remember {
        java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, 1) }
            .let { StudyPlannerEngine.formatCalendarToKey(it) }
    }
    var useSpecificDate by remember {
        mutableStateOf(!initialSchedule?.scheduledDateKey.isNullOrBlank())
    }
    var specificDateKey by remember {
        mutableStateOf(initialSchedule?.scheduledDateKey?.ifBlank { todayKey } ?: todayKey)
    }
    var selectedDays by remember {
        mutableStateOf(
            initialSchedule?.daysOfWeek?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet()
                ?: setOf("Mon", "Wed", "Fri")
        )
    }
    val allDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initialSchedule == null) "Add Study Schedule Alarm" else "Edit Study Schedule",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Schedule Name") },
                    placeholder = { Text("e.g., Evening Math Practice") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Subject", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SelectableTagChip(
                        label = "Deep Study",
                        selected = subjectTag == "Deep Study",
                        accent = EmeraldElectric,
                        onClick = { subjectTag = "Deep Study" }
                    )
                    subjects.forEach { subj ->
                        SelectableTagChip(
                            label = subj.name,
                            selected = subjectTag == subj.name,
                            accent = Color(subj.colorHex),
                            onClick = { subjectTag = subj.name }
                        )
                    }
                }

                Text("Alarm Date Type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectableTagChip(
                        label = "Specific Date",
                        selected = useSpecificDate,
                        accent = GoldPro,
                        onClick = { useSpecificDate = true }
                    )
                    SelectableTagChip(
                        label = "Weekly Repeat",
                        selected = !useSpecificDate,
                        accent = EmeraldBright,
                        onClick = { useSpecificDate = false }
                    )
                }

                if (useSpecificDate) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SelectableTagChip(
                            label = "Today",
                            selected = specificDateKey == todayKey,
                            accent = EmeraldBright,
                            onClick = { specificDateKey = todayKey }
                        )
                        SelectableTagChip(
                            label = "Tomorrow",
                            selected = specificDateKey == tomorrowKey,
                            accent = EmeraldElectric,
                            onClick = { specificDateKey = tomorrowKey }
                        )
                    }
                    OutlinedTextField(
                        value = specificDateKey,
                        onValueChange = { specificDateKey = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text("Repeat Days", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allDays.forEach { d ->
                            val active = selectedDays.contains(d)
                            SelectableTagChip(
                                label = d,
                                selected = active,
                                accent = EmeraldBright,
                                onClick = {
                                    selectedDays = if (active && selectedDays.size > 1) selectedDays - d else selectedDays + d
                                }
                            )
                        }
                    }
                }

                Text("Alarm Time (24h)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startHourText,
                        onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 2) startHourText = it },
                        label = { Text("Hour (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = startMinText,
                        onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 2) startMinText = it },
                        label = { Text("Min (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Exact Duration (Minutes)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(15, 25, 45, 60, 90, 120).forEach { mins ->
                        SelectableTagChip(
                            label = "${mins}m",
                            selected = durationText.toIntOrNull() == mins,
                            accent = EmeraldBright,
                            onClick = { durationText = mins.toString() }
                        )
                    }
                }
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 3) durationText = it },
                    label = { Text("Or Custom Minutes (1-720)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Focus Guard Mode", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectableTagChip(
                        label = "Placement",
                        selected = mode == "PLACEMENT",
                        accent = EmeraldElectric,
                        onClick = { mode = "PLACEMENT" }
                    )
                    SelectableTagChip(
                        label = "Standard",
                        selected = mode == "STANDARD",
                        accent = EmeraldBright,
                        onClick = { mode = "STANDARD" }
                    )
                }

                Text("Timer Profile", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectableTagChip(
                        label = "Standard",
                        selected = timerProfile == "STANDARD",
                        accent = EmeraldBright,
                        onClick = { timerProfile = "STANDARD" }
                    )
                    SelectableTagChip(
                        label = "Pomodoro",
                        selected = timerProfile == "POMODORO",
                        accent = GoldPro,
                        onClick = { timerProfile = "POMODORO" }
                    )
                    SelectableTagChip(
                        label = "Custom",
                        selected = timerProfile == "CUSTOM",
                        accent = EmeraldElectric,
                        onClick = { timerProfile = "CUSTOM" }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hr = (startHourText.toIntOrNull() ?: 9).coerceIn(0, 23)
                    val mn = (startMinText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val dur = (durationText.toIntOrNull() ?: 45).coerceIn(1, 720)
                    onSave(
                        FocusScheduleEntity(
                            id = initialSchedule?.id ?: 0L,
                            title = title.trim(),
                            subjectTag = subjectTag,
                            startHour = hr,
                            startMinute = mn,
                            durationMinutes = dur,
                            daysOfWeek = allDays.filter { selectedDays.contains(it) }.joinToString(","),
                            scheduledDateKey = if (useSpecificDate) specificDateKey.trim() else "",
                            mode = mode,
                            timerProfile = timerProfile,
                            isEnabled = initialSchedule?.isEnabled ?: true,
                            createdAt = initialSchedule?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
internal fun SelectableTagChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color(0x16FFFFFF),
        border = BorderStroke(1.dp, if (selected) accent else GlassBorderSubtle),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
