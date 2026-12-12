package com.example.presentation.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.FocusScheduleEntity
import com.example.data.local.entity.StudyChapterEntity
import com.example.data.local.entity.StudyExamEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.StudyTaskEntity
import com.example.domain.planner.PlannerViewMode
import com.example.domain.planner.StudyPlannerEngine
import com.example.domain.planner.StudyPriority
import com.example.domain.planner.StudyTaskCategory
import com.example.presentation.MainViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.EmeraldPillSwitch
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.RedInterrupted
import com.example.ui.theme.ScreenHeader
import java.util.Calendar
import java.util.Locale

private enum class PlannerHub(val label: String) {
    SCHEDULES("Schedules"),
    PLANNER("Calendar"),
    SUBJECTS("Subjects"),
    EXAMS("Exams")
}

@Composable
fun StudyPlannerScreen(
    viewModel: MainViewModel,
    onAiCoachClicked: () -> Unit = {},
    onGroupStudyClicked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val subjects by viewModel.studySubjects.collectAsStateWithLifecycle()
    val chapters by viewModel.studyChapters.collectAsStateWithLifecycle()
    val tasks by viewModel.studyTasks.collectAsStateWithLifecycle()
    val exams by viewModel.studyExams.collectAsStateWithLifecycle()
    val schedules by viewModel.studySchedules.collectAsStateWithLifecycle()
    val plannerStats by viewModel.plannerStats.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val todayKey = remember { StudyPlannerEngine.todayDateKey() }
    var activeHub by remember { mutableStateOf(PlannerHub.SCHEDULES) }
    var selectedScheduleForActions by remember { mutableStateOf<FocusScheduleEntity?>(null) }
    var plannerViewMode by remember { mutableStateOf(PlannerViewMode.DAILY) }
    var selectedDateKey by remember { mutableStateOf(todayKey) }

    val initialCal = remember { StudyPlannerEngine.parseDateKeyToCalendar(todayKey) }
    var visibleMonthYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var visibleMonthIndex by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }

    var subjectFilterId by remember { mutableStateOf<Long?>(null) }

    // Memoize grouped lookups & filtered lists cleanly outside LazyColumn pass
    val tasksByDate = remember(tasks) { tasks.groupBy { it.dueDateKey } }
    val examsByDate = remember(exams) { exams.groupBy { it.examDateKey } }
    val upcomingExams = remember(exams, todayKey) {
        exams.filter { !it.isCompleted && it.examDateKey >= todayKey }.sortedBy { it.examDateKey }
    }
    val upcomingDeadlines = remember(tasks, todayKey) {
        tasks.filter {
            !it.isCompleted && it.dueDateKey >= todayKey &&
                (it.category == StudyTaskCategory.DEADLINE.key || it.category == StudyTaskCategory.ASSIGNMENT.key)
        }.sortedBy { it.dueDateKey }
    }
    val dayTasks = remember(tasksByDate, selectedDateKey, subjectFilterId) {
        StudyPlannerEngine.sortTasksForPlanner(
            (tasksByDate[selectedDateKey] ?: emptyList()).filter {
                subjectFilterId == null || it.subjectId == subjectFilterId
            }
        )
    }
    val dayExams = remember(examsByDate, selectedDateKey) {
        examsByDate[selectedDateKey] ?: emptyList()
    }
    val daySchedules = remember(schedules, selectedDateKey) {
        schedules.filter { StudyPlannerEngine.scheduleAppliesToDate(it, selectedDateKey) }
    }
    val weekKeys = remember(selectedDateKey) { StudyPlannerEngine.weekDateKeys(selectedDateKey) }
    val gridCells = remember(visibleMonthYear, visibleMonthIndex, todayKey) {
        StudyPlannerEngine.monthGridDays(visibleMonthYear, visibleMonthIndex, todayKey)
    }

    // Modal editors
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<StudyTaskEntity?>(null) }

    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<StudySubjectEntity?>(null) }

    var chapterTargetSubject by remember { mutableStateOf<StudySubjectEntity?>(null) }
    var editingChapter by remember { mutableStateOf<StudyChapterEntity?>(null) }

    var showExamDialog by remember { mutableStateOf(false) }
    var editingExam by remember { mutableStateOf<StudyExamEntity?>(null) }

    var showScheduleDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<FocusScheduleEntity?>(null) }

    if (activeHub == PlannerHub.SCHEDULES) {
        val canExactAlarm = com.example.notifications.ScheduleAlarmScheduler.canScheduleExactAlarms(context)
        val hasNotifPerm = com.example.notifications.MotivationalNotificationScheduler.hasNotificationPermission(context)
        FocusSchedulesView(
            schedules = schedules,
            canExactAlarm = canExactAlarm,
            hasNotifPermission = hasNotifPerm,
            onOpenProgress = { activeHub = PlannerHub.PLANNER },
            onToggleEnabled = { viewModel.toggleStudyScheduleEnabled(it) },
            onScheduleCardClicked = { selectedScheduleForActions = it },
            onAddSuggestedSchedule = { viewModel.saveStudySchedule(it) },
            onCreateSchedule = {
                editingSchedule = null
                showScheduleDialog = true
            },
            onFixNotifications = {
                runCatching {
                    context.startActivity(
                        com.example.notifications.ScheduleAlarmScheduler.buildNotificationSettingsIntent(context)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            onFixExactAlarms = {
                runCatching {
                    context.startActivity(
                        com.example.notifications.ScheduleAlarmScheduler.buildExactAlarmSettingsIntent(context)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            modifier = modifier
        )
    } else {
        EmeraldAmbientBackdrop(modifier = modifier.testTag("study_planner_screen")) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(top = 14.dp, bottom = 128.dp, start = 20.dp, end = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Header + Primary Add CTA
                item {
                ScreenHeader(
                    title = "Study Planner",
                    subtitle = "Subjects, chapters, tasks, exams & schedules.",
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xCC13221A),
                                border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onGroupStudyClicked() }
                                    .testTag("planner_group_study_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = "Group Study",
                                        tint = EmeraldBright,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Group",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldBright
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = EmeraldBright,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onAiCoachClicked() }
                                    .testTag("planner_ai_coach_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Ekuu (Coach)",
                                        tint = ObsidianInk,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Ekuu",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianInk
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = EmeraldElectric.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "${plannerStats.completedTasks}/${plannerStats.totalTasks}",
                                    style = BadgeNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = EmeraldBright,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                )
            }

            // 2. Hub Tabs (Calendar | Subjects | Exams | Schedules)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlannerHub.entries.forEach { hub ->
                        val selected = activeHub == hub
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) EmeraldBright else Color(0xCC131B16),
                            border = BorderStroke(1.dp, if (selected) EmeraldElectric else GlassBorderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { activeHub = hub }
                                .testTag("planner_hub_${hub.name.lowercase()}")
                        ) {
                            Text(
                                text = hub.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) ObsidianInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            when (activeHub) {
                PlannerHub.PLANNER -> {
                    // 3. Planner View Switcher (Daily | Weekly | Monthly) + Date Navigation
                    item {
                        LiquidGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PlannerViewMode.entries.forEach { mode ->
                                        val isModeSelected = plannerViewMode == mode
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isModeSelected) EmeraldElectric.copy(alpha = 0.24f) else Color(0x16FFFFFF),
                                            border = BorderStroke(1.dp, if (isModeSelected) EmeraldBright else GlassBorderSubtle),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { plannerViewMode = mode }
                                                .testTag("planner_mode_${mode.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = mode.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isModeSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isModeSelected) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Date / Week / Month Navigation Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            when (plannerViewMode) {
                                                PlannerViewMode.DAILY -> selectedDateKey = StudyPlannerEngine.shiftDateKey(selectedDateKey, -1)
                                                PlannerViewMode.WEEKLY -> selectedDateKey = StudyPlannerEngine.shiftDateKey(selectedDateKey, -7)
                                                PlannerViewMode.MONTHLY -> {
                                                    if (visibleMonthIndex == 0) {
                                                        visibleMonthIndex = 11
                                                        visibleMonthYear -= 1
                                                    } else {
                                                        visibleMonthIndex -= 1
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous", tint = EmeraldBright)
                                    }

                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        val titleText = when (plannerViewMode) {
                                            PlannerViewMode.DAILY -> StudyPlannerEngine.formatDisplayDate(selectedDateKey, todayKey)
                                            PlannerViewMode.WEEKLY -> {
                                                val wk = StudyPlannerEngine.weekDateKeys(selectedDateKey)
                                                "${StudyPlannerEngine.formatDisplayDate(wk.first(), todayKey)} – ${StudyPlannerEngine.formatDisplayDate(wk.last(), todayKey)}"
                                            }
                                            PlannerViewMode.MONTHLY -> StudyPlannerEngine.formatMonthHeader(visibleMonthYear, visibleMonthIndex)
                                        }
                                        Text(
                                            text = titleText,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (selectedDateKey != todayKey) {
                                            Text(
                                                text = "Tap to jump to Today",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldBright,
                                                modifier = Modifier.clickable {
                                                    selectedDateKey = todayKey
                                                    val c = StudyPlannerEngine.parseDateKeyToCalendar(todayKey)
                                                    visibleMonthYear = c.get(Calendar.YEAR)
                                                    visibleMonthIndex = c.get(Calendar.MONTH)
                                                }
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            when (plannerViewMode) {
                                                PlannerViewMode.DAILY -> selectedDateKey = StudyPlannerEngine.shiftDateKey(selectedDateKey, 1)
                                                PlannerViewMode.WEEKLY -> selectedDateKey = StudyPlannerEngine.shiftDateKey(selectedDateKey, 7)
                                                PlannerViewMode.MONTHLY -> {
                                                    if (visibleMonthIndex == 11) {
                                                        visibleMonthIndex = 0
                                                        visibleMonthYear += 1
                                                    } else {
                                                        visibleMonthIndex += 1
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next", tint = EmeraldBright)
                                    }
                                }
                            }
                        }
                    }

                    // 4. Upcoming Exams & Deadlines Quick Strip (real user items only)
                    if (upcomingExams.isNotEmpty() || upcomingDeadlines.isNotEmpty()) {
                        item(key = "planner_upcoming_strip") {
                            LiquidGlassCard(highlighted = true, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Upcoming Exams & Deadlines",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = GoldPro
                                    )
                                    upcomingExams.take(2).forEach { exam ->
                                        val d = StudyPlannerEngine.daysUntil(exam.examDateKey, todayKey)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Exam: ${exam.title} (${exam.subjectName})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                                            )
                                            Surface(shape = RoundedCornerShape(8.dp), color = RedInterrupted.copy(alpha = 0.18f)) {
                                                Text(
                                                    text = StudyPlannerEngine.formatCountdownLabel(d),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = RedInterrupted,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    upcomingDeadlines.take(2).forEach { dl ->
                                        val d = StudyPlannerEngine.daysUntil(dl.dueDateKey, todayKey)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${StudyTaskCategory.fromKey(dl.category).label}: ${dl.title}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                                            )
                                            Surface(shape = RoundedCornerShape(8.dp), color = AmberWarning.copy(alpha = 0.18f)) {
                                                Text(
                                                    text = StudyPlannerEngine.formatCountdownLabel(d),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AmberWarning,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Render Active Calendar Mode: DAILY, WEEKLY, or MONTHLY
                    when (plannerViewMode) {
                        PlannerViewMode.DAILY -> {
                            // Daily overview progress + subject filter + Add Task button
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Daily Overview (${dayTasks.count { it.isCompleted }}/${dayTasks.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Button(
                                        onClick = {
                                            editingTask = null
                                            showTaskDialog = true
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("add_task_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Task", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (subjects.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        SelectableTagChip(
                                            label = "All Subjects",
                                            selected = subjectFilterId == null,
                                            accent = EmeraldBright,
                                            onClick = { subjectFilterId = null }
                                        )
                                        subjects.forEach { subj ->
                                            SelectableTagChip(
                                                label = subj.name,
                                                selected = subjectFilterId == subj.id,
                                                accent = Color(subj.colorHex),
                                                onClick = { subjectFilterId = subj.id }
                                            )
                                        }
                                    }
                                }
                            }

                            items(dayExams, key = { "dex_${it.id}" }) { exam ->
                                ExamItemCard(
                                    exam = exam,
                                    todayKey = todayKey,
                                    onToggleComplete = { viewModel.toggleStudyExamCompleted(exam) },
                                    onEdit = {
                                        editingExam = exam
                                        showExamDialog = true
                                    },
                                    onDelete = { viewModel.deleteStudyExam(exam) }
                                )
                            }

                            items(daySchedules, key = { "dsch_${it.id}" }) { sched ->
                                ScheduleCompactRow(
                                    schedule = sched,
                                    onLaunchFocus = { viewModel.launchFocusForSchedule(sched) }
                                )
                            }

                            if (dayTasks.isEmpty() && dayExams.isEmpty() && daySchedules.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.EventAvailable,
                                        title = "Nothing scheduled for this day",
                                        description = "Add study tasks, assignments, homework, or deadlines to plan your focus.",
                                        actionLabel = "Add Task",
                                        onAction = {
                                            editingTask = null
                                            showTaskDialog = true
                                        }
                                    )
                                }
                            } else {
                                items(dayTasks, key = { "task_${it.id}" }) { task ->
                                    StudyTaskCard(
                                        task = task,
                                        onToggleDone = { viewModel.toggleStudyTaskCompleted(task) },
                                        onEdit = {
                                            editingTask = task
                                            showTaskDialog = true
                                        },
                                        onDelete = { viewModel.deleteStudyTask(task) }
                                    )
                                }
                            }
                        }

                        PlannerViewMode.WEEKLY -> {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Weekly Schedule",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Button(
                                        onClick = {
                                            editingTask = null
                                            showTaskDialog = true
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Task", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            items(weekKeys, key = { "wk_$it" }) { dayKey ->
                                val dTasks = remember(tasksByDate, dayKey) {
                                    StudyPlannerEngine.sortTasksForPlanner(tasksByDate[dayKey] ?: emptyList())
                                }
                                val dExams = examsByDate[dayKey] ?: emptyList()
                                val dScheds = remember(schedules, dayKey) {
                                    schedules.filter { StudyPlannerEngine.scheduleAppliesToDate(it, dayKey) }
                                }
                                val isSel = dayKey == selectedDateKey
                                LiquidGlassCard(
                                    highlighted = dayKey == todayKey || isSel,
                                    cornerRadius = 18.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedDateKey = dayKey
                                            plannerViewMode = PlannerViewMode.DAILY
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${StudyPlannerEngine.shortWeekdayTag(dayKey)} · ${StudyPlannerEngine.formatDisplayDate(dayKey, todayKey)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (dayKey == todayKey) EmeraldBright else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${dTasks.count { it.isCompleted }}/${dTasks.size} tasks",
                                                style = BadgeNumericStyle.copy(fontSize = 11.sp),
                                                color = EmeraldElectric
                                            )
                                        }
                                        dExams.forEach { ex ->
                                            Text(
                                                text = "• Exam: ${ex.title} (${ex.examTimeText})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = RedInterrupted
                                            )
                                        }
                                        dScheds.forEach { sc ->
                                            Text(
                                                text = String.format(Locale.US, "• %02d:%02d %s (%dm)", sc.startHour, sc.startMinute, sc.title, sc.durationMinutes),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EmeraldBright
                                            )
                                        }
                                        if (dTasks.isEmpty() && dExams.isEmpty() && dScheds.isEmpty()) {
                                            Text(
                                                text = "No items scheduled — tap to add.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            dTasks.take(3).forEach { t ->
                                                Text(
                                                    text = (if (t.isCompleted) "✓ " else "○ ") + "${t.title} [${t.subjectName}]",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (t.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (dTasks.size > 3) {
                                                Text(
                                                    text = "+${dTasks.size - 3} more...",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldBright
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        PlannerViewMode.MONTHLY -> {
                            item(key = "planner_monthly_grid") {
                                LiquidGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth()) {
                                            listOf("M", "T", "W", "T", "F", "S", "S").forEach { dow ->
                                                Text(
                                                    text = dow,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        gridCells.chunked(7).forEach { weekRow ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                weekRow.forEach { cell ->
                                                    val isSelected = cell.dateKey == selectedDateKey
                                                    val dateTasksList = tasksByDate[cell.dateKey] ?: emptyList()
                                                    val hasTask = dateTasksList.any { it.category != StudyTaskCategory.DEADLINE.key }
                                                    val hasDeadline = dateTasksList.any { it.category == StudyTaskCategory.DEADLINE.key }
                                                    val hasExam = !examsByDate[cell.dateKey].isNullOrEmpty()
                                                    Column(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(44.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(
                                                                when {
                                                                    isSelected -> EmeraldBright.copy(alpha = 0.24f)
                                                                    cell.isToday -> Color(0x22FFFFFF)
                                                                    else -> Color.Transparent
                                                                }
                                                            )
                                                            .border(
                                                                width = if (isSelected) 1.2.dp else 0.dp,
                                                                color = if (isSelected) EmeraldBright else Color.Transparent,
                                                                shape = RoundedCornerShape(10.dp)
                                                            )
                                                            .clickable { selectedDateKey = cell.dateKey },
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Text(
                                                            text = cell.dayOfMonth.toString(),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = if (cell.isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                                            color = when {
                                                                !cell.isCurrentMonth -> Color(0xFF55625A)
                                                                cell.isToday -> EmeraldBright
                                                                else -> MaterialTheme.colorScheme.onSurface
                                                            }
                                                        )
                                                        if (hasTask || hasDeadline || hasExam) {
                                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                if (hasExam) Box(Modifier.size(4.dp).clip(CircleShape).background(RedInterrupted))
                                                                if (hasDeadline) Box(Modifier.size(4.dp).clip(CircleShape).background(AmberWarning))
                                                                if (hasTask) Box(Modifier.size(4.dp).clip(CircleShape).background(EmeraldBright))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                        }
                                    }
                                }
                            }

                            // Selected Month Day Overview underneath calendar
                            val selTasks = StudyPlannerEngine.sortTasksForPlanner(tasks.filter { it.dueDateKey == selectedDateKey })
                            val selExams = exams.filter { it.examDateKey == selectedDateKey }
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${StudyPlannerEngine.formatDisplayDate(selectedDateKey, todayKey)} Overview",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Button(
                                        onClick = {
                                            editingTask = null
                                            showTaskDialog = true
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            items(selExams, key = { "mex_${it.id}" }) { exam ->
                                ExamItemCard(
                                    exam = exam,
                                    todayKey = todayKey,
                                    onToggleComplete = { viewModel.toggleStudyExamCompleted(exam) },
                                    onEdit = {
                                        editingExam = exam
                                        showExamDialog = true
                                    },
                                    onDelete = { viewModel.deleteStudyExam(exam) }
                                )
                            }
                            if (selTasks.isEmpty() && selExams.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.CalendarMonth,
                                        title = "No deadlines or tasks on this date",
                                        description = "Select any date above or tap Add to schedule a study task or assignment."
                                    )
                                }
                            } else {
                                items(selTasks, key = { "mtask_${it.id}" }) { task ->
                                    StudyTaskCard(
                                        task = task,
                                        onToggleDone = { viewModel.toggleStudyTaskCompleted(task) },
                                        onEdit = {
                                            editingTask = task
                                            showTaskDialog = true
                                        },
                                        onDelete = { viewModel.deleteStudyTask(task) }
                                    )
                                }
                            }
                        }
                    }
                }

                PlannerHub.SUBJECTS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Subjects & Chapters (${subjects.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Button(
                                onClick = {
                                    editingSubject = null
                                    showSubjectDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                                modifier = Modifier.testTag("add_subject_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Subject", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (subjects.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.MenuBook,
                                title = "No subjects created yet",
                                description = "Add your study subjects to organize chapters, tasks, assignments, and exam dates.",
                                actionLabel = "Add First Subject",
                                onAction = {
                                    editingSubject = null
                                    showSubjectDialog = true
                                }
                            )
                        }
                    } else {
                        items(subjects, key = { "subj_${it.id}" }) { subject ->
                            val subjChapters = chapters.filter { it.subjectId == subject.id }
                            val doneChapters = subjChapters.count { it.isCompleted }
                            val subjTasks = tasks.filter { it.subjectId == subject.id }
                            SubjectDetailCard(
                                subject = subject,
                                chapters = subjChapters,
                                completedChapters = doneChapters,
                                pendingTasksCount = subjTasks.count { !it.isCompleted },
                                onEditSubject = {
                                    editingSubject = subject
                                    showSubjectDialog = true
                                },
                                onDeleteSubject = { viewModel.deleteSubject(subject) },
                                onAddChapter = {
                                    editingChapter = null
                                    chapterTargetSubject = subject
                                },
                                onToggleChapter = { viewModel.toggleChapterCompleted(it) },
                                onEditChapter = { ch ->
                                    editingChapter = ch
                                    chapterTargetSubject = subject
                                },
                                onDeleteChapter = { viewModel.deleteChapter(it) }
                            )
                        }
                    }
                }

                PlannerHub.EXAMS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Exam Dates & Deadlines",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Button(
                                onClick = {
                                    editingExam = null
                                    showExamDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBright, contentColor = ObsidianInk),
                                modifier = Modifier.testTag("add_exam_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Exam", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    val deadlineTasks = StudyPlannerEngine.sortTasksForPlanner(
                        tasks.filter { it.category == StudyTaskCategory.DEADLINE.key || it.category == StudyTaskCategory.ASSIGNMENT.key }
                    )

                    if (exams.isEmpty() && deadlineTasks.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.School,
                                title = "No exams or deadlines yet",
                                description = "Add your upcoming exam dates or assignment deadlines to track countdowns.",
                                actionLabel = "Add Exam Date",
                                onAction = {
                                    editingExam = null
                                    showExamDialog = true
                                }
                            )
                        }
                    } else {
                        items(exams, key = { "exam_${it.id}" }) { exam ->
                            ExamItemCard(
                                exam = exam,
                                todayKey = todayKey,
                                onToggleComplete = { viewModel.toggleStudyExamCompleted(exam) },
                                onEdit = {
                                    editingExam = exam
                                    showExamDialog = true
                                },
                                onDelete = { viewModel.deleteStudyExam(exam) }
                            )
                        }
                        items(deadlineTasks, key = { "dl_${it.id}" }) { task ->
                            StudyTaskCard(
                                task = task,
                                onToggleDone = { viewModel.toggleStudyTaskCompleted(task) },
                                onEdit = {
                                    editingTask = task
                                    showTaskDialog = true
                                },
                                onDelete = { viewModel.deleteStudyTask(task) }
                            )
                        }
                    }
                }

                PlannerHub.SCHEDULES -> Unit
            }
        }
        }
    }

    selectedScheduleForActions?.let { targetSched ->
        val timeRange = com.example.notifications.ScheduleAlarmScheduler.formatTimeRange12h(
            targetSched.startHour,
            targetSched.startMinute,
            targetSched.durationMinutes
        )
        val daysOrDate = targetSched.scheduledDateKey.takeIf { it.isNotBlank() } ?: targetSched.daysOfWeek
        AlertDialog(
            onDismissRequest = { selectedScheduleForActions = null },
            containerColor = Color(0xFF101613),
            title = {
                Text(
                    text = targetSched.title,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "$timeRange · ${targetSched.durationMinutes}m · $daysOrDate",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF98A39C)
                    )
                    Button(
                        onClick = {
                            selectedScheduleForActions = null
                            viewModel.launchFocusForSchedule(targetSched)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.PureWhiteCta, contentColor = ObsidianInk),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Start Focus Session Now", fontWeight = FontWeight.Bold)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedScheduleForActions = null
                                editingSchedule = targetSched
                                showScheduleDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0x28FFFFFF)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = {
                                selectedScheduleForActions = null
                                viewModel.deleteStudySchedule(targetSched)
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0x45EF5350)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = RedInterrupted, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete", color = RedInterrupted, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedScheduleForActions = null }) {
                    Text("Close", color = Color(0xFF98A39C))
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            initialTask = editingTask,
            defaultDateKey = selectedDateKey,
            subjects = subjects,
            chapters = chapters,
            onDismiss = { showTaskDialog = false },
            onSave = { task ->
                viewModel.saveStudyTask(task)
                showTaskDialog = false
            }
        )
    }

    if (showSubjectDialog) {
        SubjectEditorDialog(
            initialSubject = editingSubject,
            onDismiss = { showSubjectDialog = false },
            onSave = { subj ->
                viewModel.saveSubject(subj)
                showSubjectDialog = false
            }
        )
    }

    chapterTargetSubject?.let { subj ->
        ChapterEditorDialog(
            subject = subj,
            initialChapter = editingChapter,
            onDismiss = { chapterTargetSubject = null },
            onSave = { ch ->
                viewModel.saveChapter(ch)
                chapterTargetSubject = null
            }
        )
    }

    if (showExamDialog) {
        ExamEditorDialog(
            initialExam = editingExam,
            defaultDateKey = selectedDateKey,
            subjects = subjects,
            onDismiss = { showExamDialog = false },
            onSave = { ex ->
                viewModel.saveStudyExam(ex)
                showExamDialog = false
            }
        )
    }

    if (showScheduleDialog) {
        ScheduleEditorDialog(
            initialSchedule = editingSchedule,
            subjects = subjects,
            onDismiss = { showScheduleDialog = false },
            onSave = { sc ->
                viewModel.saveStudySchedule(sc)
                showScheduleDialog = false
            }
        )
    }
}

@Composable
private fun StudyTaskCard(
    task: StudyTaskEntity,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val category = StudyTaskCategory.fromKey(task.category)
    val priority = StudyPriority.fromKey(task.priority)
    val priorityColor = when (priority) {
        StudyPriority.HIGH -> RedInterrupted
        StudyPriority.MEDIUM -> GoldPro
        StudyPriority.LOW -> EmeraldBright
    }

    LiquidGlassCard(
        highlighted = !task.isCompleted && priority == StudyPriority.HIGH,
        cornerRadius = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleDone, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = "Toggle completion",
                    tint = if (task.isCompleted) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (task.notes.isNotBlank()) {
                    Text(
                        text = task.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallBadgePill(category.label, EmeraldElectric)
                    SmallBadgePill(task.subjectName, EmeraldBright)
                    SmallBadgePill(priority.label, priorityColor)
                    if (task.dueTimeText.isNotBlank()) {
                        Text(
                            text = task.dueTimeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit task", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete task", tint = RedInterrupted.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ExamItemCard(
    exam: StudyExamEntity,
    todayKey: String,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val daysLeft = StudyPlannerEngine.daysUntil(exam.examDateKey, todayKey)
    LiquidGlassCard(highlighted = !exam.isCompleted, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleComplete, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (exam.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.School,
                    contentDescription = "Exam status",
                    tint = if (exam.isCompleted) EmeraldBright else RedInterrupted,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exam.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (exam.isCompleted) TextDecoration.LineThrough else null,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${exam.subjectName} • ${exam.examDateKey} at ${exam.examTimeText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (exam.locationOrNotes.isNotBlank()) {
                    Text(
                        text = exam.locationOrNotes,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!exam.isCompleted) {
                SmallBadgePill(StudyPlannerEngine.formatCountdownLabel(daysLeft), if (daysLeft <= 3) RedInterrupted else AmberWarning)
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit exam", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete exam", tint = RedInterrupted.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SubjectDetailCard(
    subject: StudySubjectEntity,
    chapters: List<StudyChapterEntity>,
    completedChapters: Int,
    pendingTasksCount: Int,
    onEditSubject: () -> Unit,
    onDeleteSubject: () -> Unit,
    onAddChapter: () -> Unit,
    onToggleChapter: (StudyChapterEntity) -> Unit,
    onEditChapter: (StudyChapterEntity) -> Unit,
    onDeleteChapter: (StudyChapterEntity) -> Unit
) {
    val accent = Color(subject.colorHex)
    val chapterRatio = if (chapters.isEmpty()) 0f else (completedChapters.toFloat() / chapters.size.toFloat()).coerceIn(0f, 1f)

    LiquidGlassCard(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(accent))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = subject.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${completedChapters}/${chapters.size} chapters • $pendingTasksCount pending tasks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onAddChapter, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add chapter", tint = EmeraldBright, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onEditSubject, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit subject", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onDeleteSubject, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete subject", tint = RedInterrupted.copy(alpha = 0.85f), modifier = Modifier.size(17.dp))
                    }
                }
            }

            if (chapters.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { chapterRatio },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                    color = accent,
                    trackColor = Color(0x22FFFFFF)
                )
                chapters.forEach { ch ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onToggleChapter(ch) }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = if (ch.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Toggle chapter",
                                tint = if (ch.isCompleted) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "${ch.title} (${ch.estimatedMinutes}m)",
                            style = MaterialTheme.typography.bodySmall,
                            textDecoration = if (ch.isCompleted) TextDecoration.LineThrough else null,
                            color = if (ch.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f).clickable { onEditChapter(ch) }
                        )
                        IconButton(onClick = { onDeleteChapter(ch) }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete chapter", tint = RedInterrupted.copy(alpha = 0.7f), modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FocusSchedulesView(
    schedules: List<FocusScheduleEntity>,
    canExactAlarm: Boolean,
    hasNotifPermission: Boolean,
    onOpenProgress: () -> Unit,
    onToggleEnabled: (FocusScheduleEntity) -> Unit,
    onScheduleCardClicked: (FocusScheduleEntity) -> Unit,
    onAddSuggestedSchedule: (FocusScheduleEntity) -> Unit,
    onCreateSchedule: () -> Unit,
    onFixNotifications: () -> Unit,
    onFixExactAlarms: () -> Unit,
    modifier: Modifier = Modifier
) {
    val suggestions = remember {
        listOf(
            FocusScheduleEntity(
                title = "Afternoon Study",
                subjectTag = "Revision",
                startHour = 14,
                startMinute = 0,
                durationMinutes = 120,
                daysOfWeek = "Mon - Fri",
                mode = "PLACEMENT",
                isEnabled = true
            ),
            FocusScheduleEntity(
                title = "Morning Deep Work",
                subjectTag = "Deep Study",
                startHour = 6,
                startMinute = 0,
                durationMinutes = 120,
                daysOfWeek = "Mon - Fri",
                mode = "PLACEMENT",
                isEnabled = true
            ),
            FocusScheduleEntity(
                title = "Evening Revision",
                subjectTag = "Practice",
                startHour = 19,
                startMinute = 0,
                durationMinutes = 90,
                daysOfWeek = "Daily",
                mode = "STANDARD",
                isEnabled = true
            )
        )
    }
    val suggestedRowState = rememberLazyListState()

    EmeraldAmbientBackdrop(modifier = modifier.testTag("focus_schedules_screen")) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(top = 18.dp, bottom = 188.dp, start = 20.dp, end = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Reference Top Bar: Focus Schedules + Progress pill
                item(key = "schedules_top_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Focus Schedules",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFFF5F7F4)
                        )
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF151C18),
                            border = BorderStroke(1.dp, Color(0x1CFFFFFF)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onOpenProgress() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "Open Progress & Planner",
                                    tint = Color(0xFFF5F7F4),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Progress",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                    color = Color(0xFFF5F7F4)
                                )
                            }
                        }
                    }
                }

                // Compact OS Permission Strip (only shown if Notifications or Exact Alarms are disabled)
                if (!hasNotifPermission || !canExactAlarm) {
                    item(key = "schedule_perm_strip") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0x1EFFA726),
                            border = BorderStroke(1.dp, Color(0x40FFA726)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = AmberWarning,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = if (!hasNotifPermission) "Allow notifications for schedule alarms" else "Allow exact alarms for on-time alerts",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFF3DEC0),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0x38FFA726),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (!hasNotifPermission) onFixNotifications() else onFixExactAlarms()
                                        }
                                ) {
                                    Text(
                                        text = "Allow",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFFFFD180),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Active Schedule Cards (clean Regain minimal dark card geometry)
                if (schedules.isEmpty()) {
                    item(key = "schedules_empty_minimal") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF121714),
                            border = BorderStroke(1.dp, Color(0x16FFFFFF)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No active focus schedules",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFFF5F7F4)
                                )
                                Text(
                                    text = "Add a suggested routine below or tap Create Schedule for exact-time alarms.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF87918B)
                                )
                            }
                        }
                    }
                } else {
                    items(schedules, key = { "sched_${it.id}" }) { sched ->
                        StudyScheduleCard(
                            schedule = sched,
                            onToggleEnabled = { onToggleEnabled(sched) },
                            onClick = { onScheduleCardClicked(sched) }
                        )
                    }
                }

                // Reference "Suggested schedule" section + 3-dot carousel indicator
                item(key = "suggested_schedules_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Suggested schedule",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal),
                            color = Color(0xFF87918B)
                        )
                        LazyRow(
                            state = suggestedRowState,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(suggestions) { _, preset ->
                                val cleanDays = when (preset.daysOfWeek) {
                                    "Mon - Fri" -> "Mon,Tue,Wed,Thu,Fri"
                                    else -> preset.daysOfWeek
                                }
                                val alreadyAdded = schedules.any {
                                    it.title.equals(preset.title, ignoreCase = true) &&
                                        it.startHour == preset.startHour &&
                                        it.startMinute == preset.startMinute
                                }
                                val timeRange = com.example.notifications.ScheduleAlarmScheduler.formatTimeRange12h(
                                    preset.startHour,
                                    preset.startMinute,
                                    preset.durationMinutes
                                )
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color(0xFF121714),
                                    border = BorderStroke(1.dp, Color(0x14FFFFFF)),
                                    modifier = Modifier.width(292.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp, vertical = 18.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = preset.title,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontSize = 16.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = Color(0xFFF5F7F4),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "$timeRange | ${preset.daysOfWeek}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF87918B),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = if (alreadyAdded) EmeraldElectric.copy(alpha = 0.22f) else Color(0xFFEAF2EA),
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = !alreadyAdded) {
                                                    onAddSuggestedSchedule(preset.copy(daysOfWeek = cleanDays))
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (alreadyAdded) Icons.Rounded.CheckCircle else Icons.Rounded.Add,
                                                    contentDescription = if (alreadyAdded) "Added" else "Add ${preset.title}",
                                                    tint = if (alreadyAdded) EmeraldElectric else Color(0xFF07100C),
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Carousel pagination dots (matching reference screenshot)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val activeDot = suggestedRowState.firstVisibleItemIndex.coerceIn(0, suggestions.lastIndex)
                            suggestions.indices.forEach { dotIdx ->
                                val isSelectedDot = dotIdx == activeDot
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 3.dp)
                                        .height(5.dp)
                                        .width(if (isSelectedDot) 16.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelectedDot) Color(0xFFF5F7F4) else Color(0xFF333C37))
                                )
                            }
                        }
                    }
                }
            }

            // Reference Floating Pinned White "Create Schedule" CTA hovering neatly above bottom dock
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 104.dp)
            ) {
                Button(
                    onClick = onCreateSchedule,
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = com.example.ui.theme.PureWhiteCta,
                        contentColor = Color(0xFF07100C)
                    ),
                    contentPadding = PaddingValues(horizontal = 30.dp, vertical = 15.dp),
                    modifier = Modifier.testTag("add_schedule_button")
                ) {
                    Text(
                        text = "Create Schedule",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyScheduleCard(
    schedule: FocusScheduleEntity,
    onToggleEnabled: () -> Unit,
    onClick: () -> Unit
) {
    val startsInLabel = com.example.notifications.ScheduleAlarmScheduler.formatStartsInCountdown(schedule)
    val timeRange12h = com.example.notifications.ScheduleAlarmScheduler.formatTimeRange12h(
        schedule.startHour,
        schedule.startMinute,
        schedule.durationMinutes
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF121714),
        border = BorderStroke(1.dp, Color(0x16FFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = if (schedule.isEnabled) GoldPro else Color(0xFF7D8580),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = schedule.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color(0xFFF5F7F4),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                EmeraldPillSwitch(
                    checked = schedule.isEnabled,
                    onCheckedChange = { onToggleEnabled() }
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1C221E)
                ) {
                    Text(
                        text = startsInLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = if (schedule.isEnabled) Color(0xFFD6DFDA) else Color(0xFF7D8580),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Text(
                    text = timeRange12h,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = Color(0xFF87918B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ScheduleCompactRow(
    schedule: FocusScheduleEntity,
    onLaunchFocus: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EmeraldElectric.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Scheduled: ${schedule.title}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = String.format(Locale.US, "%02d:%02d • %dm • %s", schedule.startHour, schedule.startMinute, schedule.durationMinutes, schedule.subjectTag),
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldBright
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EmeraldBright,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onLaunchFocus)
            ) {
                Text(
                    text = "Start",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = ObsidianInk,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun SmallBadgePill(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            maxLines = 1
        )
    }
}
