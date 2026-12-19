package com.lifeos.jin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.jin.data.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private enum class TimeTarget { WAKE, SLEEP, SCHOOL_START, SCHOOL_END }

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel, onDone: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTime by remember { mutableStateOf<TimeTarget?>(null) }
    var showDate by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(ObsidianBackground, Color(0xFF0E1529), ObsidianBackground))).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = PurpleAccent)
                Text("  LIFE OS · JIN SETUP", style = MaterialTheme.typography.labelMedium, color = BlueAccent)
            }
            Text("Configure Your Personal AI OS", style = MaterialTheme.typography.headlineLarge)
            Text("JIN builds an editable routine & ICSE Class 10 (2027) study planner.", style = MaterialTheme.typography.bodyMedium)

            GlassCard(accentBorder = true) {
                OutlinedTextField(state.name, viewModel::updateName, label = { Text("Your Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedButton({ showDate = true }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.CalendarToday, null); Text("  Exam Date: ${state.examDateIso}")
                }
            }

            GlassCard {
                Text("Daily Timings", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ activeTime = TimeTarget.WAKE }, Modifier.weight(1f)) { Text("Wake ${state.wakeTime}") }
                    OutlinedButton({ activeTime = TimeTarget.SLEEP }, Modifier.weight(1f)) { Text("Sleep ${state.sleepTime}") }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ activeTime = TimeTarget.SCHOOL_START }, Modifier.weight(1f)) { Text("School ${state.schoolStart}") }
                    OutlinedButton({ activeTime = TimeTarget.SCHOOL_END }, Modifier.weight(1f)) { Text("End ${state.schoolEnd}") }
                }
                Spacer(Modifier.height(10.dp))
                Text("Daily Study Target: ${state.dailyStudyTargetMinutes / 60}h ${state.dailyStudyTargetMinutes % 60}m", fontWeight = FontWeight.Medium)
                Slider(state.dailyStudyTargetMinutes.toFloat(), { viewModel.updateStudyTarget(it.toInt()) }, valueRange = 60f..360f, steps = 9)
            }

            GlassCard {
                Text("ICSE Class 10 (2027) Subjects", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.availableSubjects.forEach { s ->
                        FilterChip(s in state.selectedSubjects, { viewModel.toggleSubject(s) }, { Text(s) })
                    }
                }
            }

            GlassCard {
                Text("Daily Habits", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.availableHabits.forEach { h ->
                        FilterChip(h in state.selectedHabits, { viewModel.toggleHabit(h) }, { Text(h) })
                    }
                }
            }

            state.errorMessage?.let { Text(it, color = RoseAlert) }

            Button(
                onClick = { viewModel.completeOnboarding(onDone) },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent)
            ) {
                if (state.isSaving) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                else Text("Initialize LIFE OS & Generate Routine", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    activeTime?.let { t ->
        val cur = when (t) { TimeTarget.WAKE -> state.wakeTime; TimeTarget.SLEEP -> state.sleepTime; TimeTarget.SCHOOL_START -> state.schoolStart; TimeTarget.SCHOOL_END -> state.schoolEnd }
        val p = cur.split(":").mapNotNull { it.toIntOrNull() }
        val tp = rememberTimePickerState(p.getOrElse(0) { 6 }, p.getOrElse(1) { 0 }, true)
        AlertDialog(
            onDismissRequest = { activeTime = null },
            confirmButton = {
                TextButton({
                    val fmt = "%02d:%02d".format(tp.hour, tp.minute)
                    when (t) { TimeTarget.WAKE -> viewModel.updateWakeTime(fmt); TimeTarget.SLEEP -> viewModel.updateSleepTime(fmt); TimeTarget.SCHOOL_START -> viewModel.updateSchoolStart(fmt); TimeTarget.SCHOOL_END -> viewModel.updateSchoolEnd(fmt) }
                    activeTime = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton({ activeTime = null }) { Text("Cancel") } },
            text = { TimePicker(tp) }
        )
    }

    if (showDate) {
        val dp = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton({
                    dp.selectedDateMillis?.let { viewModel.updateExamDate(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toString()) }
                    showDate = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton({ showDate = false }) { Text("Cancel") } }
        ) { DatePicker(dp) }
    }
}

@Composable
fun HomeScreen(
    viewModel: HomeViewModel, onOpenRoutine: () -> Unit, onOpenStudy: () -> Unit,
    onOpenFocus: () -> Unit, onOpenJin: () -> Unit, onOpenAnalytics: () -> Unit, onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val todayIso = LocalDate.now().toString()

    LazyColumn(Modifier.fillMaxSize().background(ObsidianBackground), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${state.greeting}, ${state.userName}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("${state.formattedDate} · ${state.formattedTime}", style = MaterialTheme.typography.bodyMedium)
                }
                Row {
                    IconButton(onOpenAnalytics) { Icon(Icons.Rounded.Insights, "Analytics", tint = BlueAccent) }
                    IconButton(onOpenSettings) { Icon(Icons.Rounded.Settings, "Settings", tint = TextSecondary) }
                }
            }
        }
        item {
            GlassCard(accentBorder = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("DAILY PRODUCTIVITY SCORE", style = MaterialTheme.typography.labelMedium)
                        Text("${state.productivityScore}%", style = MaterialTheme.typography.headlineLarge, color = PurpleAccent)
                        Text("ICSE 2027 Countdown: ${state.daysToExam} days left", style = MaterialTheme.typography.bodyMedium)
                    }
                    Box(Modifier.size(58.dp).clip(CircleShape).background(Brush.linearGradient(listOf(PurpleAccent, BlueAccent))), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Bolt, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                AnimatedNeonProgressBar(state.productivityScore / 100f, PurpleAccent)
            }
        }
        item {
            GlassCard(onClick = onOpenJin, accentBorder = true) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(PurpleAccent, BlueAccent))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.AutoAwesome, "JIN", tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Ask JIN AI Assistant", style = MaterialTheme.typography.titleMedium)
                            Text("Voice & text · \"What should I study today?\"", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Text("OPEN", style = MaterialTheme.typography.labelMedium, color = CyanGlow)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientMetricBadge("Routine Done", "${state.routineCompletedCount}/${state.routineTotalCount}", Icons.Rounded.CheckCircle, Modifier.weight(1f).clickable(onClick = onOpenRoutine))
                GradientMetricBadge("Focus Today", "${state.todayFocusMinutes}m (${state.todayFocusSessions})", Icons.Rounded.Timer, Modifier.weight(1f).clickable(onClick = onOpenFocus))
            }
        }
        item {
            GlassCard(onClick = onOpenStudy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MenuBook, null, tint = BlueAccent)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("ICSE Class 10 Study Progress", style = MaterialTheme.typography.titleMedium)
                        Text("${state.studyCompletedChapters}/${state.studyTotalChapters} modules · ${state.todayStudyMinutes}m logged today", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                AnimatedNeonProgressBar(if (state.studyTotalChapters > 0) state.studyCompletedChapters.toFloat() / state.studyTotalChapters else 0f, BlueAccent)
            }
        }
        item { SectionHeader("Today's Activities", "Manage Routine", onOpenRoutine) }
        items(state.todaysActivities.take(6), key = { it.id }) { a ->
            val done = a.lastCompletedDateIso == todayIso
            GlassCard(onClick = { viewModel.toggleActivity(a) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (done) EmeraldSuccess else TextSecondary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.title, style = MaterialTheme.typography.titleMedium, textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None)
                        Text("${a.startTime} – ${a.endTime} · ${a.category.label}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        item { SectionHeader("Upcoming Reminders") }
        if (state.upcomingReminders.isEmpty()) {
            item { GlassCard { Text("All reminders cleared. Ask JIN to set one anytime.", style = MaterialTheme.typography.bodyMedium) } }
        } else {
            items(state.upcomingReminders, key = { it.id }) { r ->
                GlassCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.NotificationsActive, null, tint = PurpleAccent)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.title, style = MaterialTheme.typography.titleMedium)
                            Text("${r.dateIso} · ${r.timeText} · ${r.source}", style = MaterialTheme.typography.bodyMedium)
                        }
                        Checkbox(r.isCompleted, { viewModel.toggleReminder(r) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RoutineScreen(viewModel: RoutineViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editAct by remember { mutableStateOf<RoutineActivity?>(null) }
    var showActDlg by remember { mutableStateOf(false) }
    var showRemDlg by remember { mutableStateOf(false) }
    var showTaskDlg by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (state.selectedTab) {
                        RoutineTab.TIMETABLE -> { editAct = null; showActDlg = true }
                        RoutineTab.REMINDERS -> showRemDlg = true
                        RoutineTab.TASKS -> showTaskDlg = true
                    }
                },
                containerColor = PurpleAccent, contentColor = Color.White
            ) { Icon(Icons.Rounded.Add, "Add") }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).background(ObsidianBackground)) {
            Column(Modifier.padding(16.dp, 12.dp)) {
                Text("Routine & Habit OS", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Daily timetable, WorkManager alerts & tasks", style = MaterialTheme.typography.bodyMedium)
            }
            TabRow(state.selectedTab.ordinal, containerColor = SlateCardSurface, contentColor = Color.White) {
                RoutineTab.entries.forEach { t -> Tab(state.selectedTab == t, { viewModel.selectTab(t) }, text = { Text(t.label) }) }
            }
            state.statusBanner?.let {
                GlassCard(Modifier.padding(16.dp, 8.dp), onClick = viewModel::clearBanner, accentBorder = true) {
                    Text(it, color = CyanGlow, style = MaterialTheme.typography.bodyMedium)
                }
            }
            when (state.selectedTab) {
                RoutineTab.TIMETABLE -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        GlassCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.WaterDrop, null, tint = CyanGlow); Spacer(Modifier.width(8.dp))
                                    Text("2-Hour Hydration Alerts", style = MaterialTheme.typography.titleMedium)
                                }
                                Switch(state.waterRemindersEnabled, viewModel::toggleWater)
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(viewModel::quickBreak, Modifier.fillMaxWidth()) { Text("Schedule Break Reminder in 45 min") }
                        }
                    }
                    item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(state.selectedCategoryFilter == null, { viewModel.selectCat(null) }, { Text("All") })
                            RoutineCategory.entries.forEach { c -> FilterChip(state.selectedCategoryFilter == c, { viewModel.selectCat(c) }, { Text(c.label) }) }
                        }
                    }
                    items(state.activities, key = { it.id }) { a ->
                        val done = a.lastCompletedDateIso == state.todayIso
                        GlassCard(onClick = { viewModel.toggleActivity(a) }) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (done) EmeraldSuccess else TextSecondary)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(a.title, style = MaterialTheme.typography.titleMedium, textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None)
                                    Text("${a.startTime} – ${a.endTime} · ${a.category.label}", style = MaterialTheme.typography.bodyMedium, color = BlueAccent)
                                }
                                IconButton({ editAct = a; showActDlg = true }) { Icon(Icons.Rounded.Edit, "Edit", tint = TextSecondary) }
                                IconButton({ viewModel.deleteActivity(a) }) { Icon(Icons.Rounded.Delete, "Delete", tint = RoseAlert) }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(64.dp)) }
                }
                RoutineTab.REMINDERS -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.reminders, key = { it.id }) { r ->
                        GlassCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.NotificationsActive, null, tint = PurpleAccent); Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(r.title, style = MaterialTheme.typography.titleMedium, textDecoration = if (r.isCompleted) TextDecoration.LineThrough else TextDecoration.None)
                                    Text("${r.dateIso} · ${r.timeText} · ${r.source}", style = MaterialTheme.typography.bodyMedium)
                                }
                                Checkbox(r.isCompleted, { viewModel.toggleReminder(r) })
                                IconButton({ viewModel.deleteReminder(r) }) { Icon(Icons.Rounded.Delete, "Delete", tint = RoseAlert) }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(64.dp)) }
                }
                RoutineTab.TASKS -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.tasks, key = { it.id }) { t ->
                        GlassCard(onClick = { viewModel.toggleTask(t) }) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (t.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (t.isCompleted) EmeraldSuccess else TextSecondary)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(t.title, style = MaterialTheme.typography.titleMedium, textDecoration = if (t.isCompleted) TextDecoration.LineThrough else TextDecoration.None)
                                    Text("Due ${t.dueDateIso} · Priority ${t.priority}", style = MaterialTheme.typography.bodyMedium)
                                }
                                IconButton({ viewModel.deleteTask(t) }) { Icon(Icons.Rounded.Delete, "Delete", tint = RoseAlert) }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(64.dp)) }
                }
            }
        }
    }

    if (showActDlg) {
        var title by remember { mutableStateOf(editAct?.title ?: "") }
        var start by remember { mutableStateOf(editAct?.startTime ?: "16:00") }
        var end by remember { mutableStateOf(editAct?.endTime ?: "17:00") }
        var cat by remember { mutableStateOf(editAct?.category ?: RoutineCategory.STUDY) }
        AlertDialog(
            onDismissRequest = { showActDlg = false },
            title = { Text(if (editAct == null) "Add Activity" else "Edit Activity") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(start, { start = it }, label = { Text("Start HH:mm") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(end, { end = it }, label = { Text("End HH:mm") }, modifier = Modifier.weight(1f))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RoutineCategory.entries.forEach { c -> FilterChip(cat == c, { cat = c }, { Text(c.label) }) }
                    }
                }
            },
            confirmButton = {
                Button({ if (title.isNotBlank()) { viewModel.saveActivity(RoutineActivity(id = editAct?.id ?: 0L, title = title.trim(), category = cat, startTime = start, endTime = end, lastCompletedDateIso = editAct?.lastCompletedDateIso)); showActDlg = false } }) { Text("Save") }
            },
            dismissButton = { TextButton({ showActDlg = false }) { Text("Cancel") } }
        )
    }

    if (showRemDlg) {
        var title by remember { mutableStateOf("") }; var time by remember { mutableStateOf("18:00") }
        AlertDialog(
            onDismissRequest = { showRemDlg = false },
            title = { Text("New Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Remind me to...") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(time, { time = it }, label = { Text("Time (HH:mm)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { Button({ if (title.isNotBlank()) { viewModel.addReminder(title, time, LocalDate.now().toString()); showRemDlg = false } }) { Text("Save") } },
            dismissButton = { TextButton({ showRemDlg = false }) { Text("Cancel") } }
        )
    }

    if (showTaskDlg) {
        var title by remember { mutableStateOf("") }; var prio by remember { mutableIntStateOf(2) }
        AlertDialog(
            onDismissRequest = { showTaskDlg = false },
            title = { Text("New Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Task Title") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "Low", 2 to "Med", 3 to "High").forEach { (p, l) -> FilterChip(prio == p, { prio = p }, { Text(l) }) }
                    }
                }
            },
            confirmButton = { Button({ if (title.isNotBlank()) { viewModel.addTask(title, LocalDate.now().toString(), prio); showTaskDlg = false } }) { Text("Add") } },
            dismissButton = { TextButton({ showTaskDlg = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun StudyScreen(viewModel: StudyViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val active = state.subjectsSummary.firstOrNull { it.subject.id == state.selectedSubjectId }
    var editChapter by remember { mutableStateOf<StudyChapter?>(null) }
    var showChDlg by remember { mutableStateOf(false) }
    var showSessDlg by remember { mutableStateOf(false) }
    var showMockDlg by remember { mutableStateOf(false) }
    var editSubTarget by remember { mutableStateOf<StudySubject?>(null) }

    Scaffold(
        containerColor = ObsidianBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (state.selectedTab) {
                        StudyTab.SUBJECTS -> { editChapter = null; showChDlg = true }
                        StudyTab.REVISION -> showSessDlg = true
                        StudyTab.TESTS -> showMockDlg = true
                    }
                },
                containerColor = BlueAccent, contentColor = Color.White
            ) { Icon(Icons.Rounded.Add, "Add") }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).background(ObsidianBackground)) {
            Column(Modifier.padding(16.dp, 12.dp)) {
                Text("ICSE Class 10 Planner · 2027", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("${state.examCountdownDays} days to exam (${state.examDateIso}) · ${state.weeklyTotalStudyMinutes}m this week", style = MaterialTheme.typography.bodyMedium, color = CyanGlow)
            }
            TabRow(state.selectedTab.ordinal, containerColor = SlateCardSurface, contentColor = Color.White) {
                StudyTab.entries.forEach { t -> Tab(state.selectedTab == t, { viewModel.selectTab(t) }, text = { Text(t.label) }) }
            }
            when (state.selectedTab) {
                StudyTab.SUBJECTS -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val weak = state.subjectsSummary.filter { it.isWeakSubject }
                    if (weak.isNotEmpty()) {
                        item {
                            GlassCard(accentBorder = true) {
                                Text("Weak Subjects: ${weak.joinToString { it.subject.name }}", color = AmberWarning, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.subjectsSummary.forEach { s ->
                                FilterChip(s.subject.id == active?.subject?.id, { viewModel.selectSubject(s.subject.id) }, { Text(s.subject.name) })
                            }
                        }
                    }
                    active?.let { cur ->
                        item {
                            GlassCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(cur.subject.name, style = MaterialTheme.typography.titleLarge)
                                        Text("${cur.completedChapters}/${cur.chapters.size} chapters · ${cur.weeklyMinutesLogged}m / ${cur.subject.targetHoursPerWeek * 60}m week", style = MaterialTheme.typography.bodyMedium)
                                        Text("Confidence: ${cur.subject.confidenceScore}/5" + (cur.averageMockPercent?.let { " · Mock Avg ${it.toInt()}%" } ?: ""), color = BlueAccent, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    IconButton({ editSubTarget = cur.subject }) { Icon(Icons.Rounded.Edit, "Target", tint = PurpleAccent) }
                                }
                                Spacer(Modifier.height(8.dp))
                                AnimatedNeonProgressBar(if (cur.chapters.isNotEmpty()) cur.completedChapters.toFloat() / cur.chapters.size else 0f, Color(cur.subject.colorHex))
                            }
                        }
                        items(cur.chapters, key = { it.id }) { ch ->
                            GlassCard(onClick = { viewModel.toggleChapter(ch) }) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (ch.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (ch.isCompleted) EmeraldSuccess else TextSecondary)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(ch.title, style = MaterialTheme.typography.titleMedium, textDecoration = if (ch.isCompleted) TextDecoration.LineThrough else TextDecoration.None)
                                        Text("Rev: ${ch.revisionCount}x · Practice: ${ch.practiceQuestionsSolved}/${ch.practiceQuestionsTarget} Qs", color = CyanGlow, style = MaterialTheme.typography.labelMedium)
                                    }
                                    IconButton({ editChapter = ch; showChDlg = true }) { Icon(Icons.Rounded.Edit, "Edit", tint = TextSecondary) }
                                    IconButton({ viewModel.deleteChapter(ch) }) { Icon(Icons.Rounded.Delete, "Delete", tint = RoseAlert) }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton({ viewModel.addRevision(ch) }, Modifier.weight(1f)) { Text("+1 Rev") }
                                    OutlinedButton({ viewModel.addPractice(ch) }, Modifier.weight(1f)) { Text("+5 Qs") }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(64.dp)) }
                }
                StudyTab.REVISION -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val names = state.subjectsSummary.associate { it.subject.id to it.subject.name }
                    items(state.recentStudySessions, key = { it.id }) { s ->
                        GlassCard {
                            Text("${names[s.subjectId] ?: "Subject"} · ${s.chapterTitle}", style = MaterialTheme.typography.titleMedium)
                            Text("${s.dateIso} · ${s.durationMinutes}m" + if (s.isRevision) " · Revision" else "", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    item { Spacer(Modifier.height(64.dp)) }
                }
                StudyTab.TESTS -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val names = state.subjectsSummary.associate { it.subject.id to it.subject.name }
                    items(state.mockTests, key = { it.id }) { m ->
                        val pct = if (m.maxMarks > 0f) ((m.scoredMarks / m.maxMarks) * 100f).toInt() else 0
                        GlassCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(m.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${names[m.subjectId] ?: "Subject"} · ${m.scoredMarks}/${m.maxMarks} ($pct%) · ${m.dateIso}", style = MaterialTheme.typography.bodyMedium)
                                }
                                IconButton({ viewModel.deleteMockTest(m) }) { Icon(Icons.Rounded.Delete, "Delete", tint = RoseAlert) }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(64.dp)) }
                }
            }
        }
    }

    if (showChDlg && active != null) {
        var title by remember { mutableStateOf(editChapter?.title ?: "") }
        var notes by remember { mutableStateOf(editChapter?.notes ?: "") }
        AlertDialog(
            onDismissRequest = { showChDlg = false }, title = { Text(if (editChapter == null) "Add Chapter" else "Edit Chapter") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Chapter Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button({
                    if (title.isNotBlank()) {
                        viewModel.saveChapter(StudyChapter(id = editChapter?.id ?: 0L, subjectId = editChapter?.subjectId ?: active.subject.id, title = title.trim(), notes = notes.trim(), isCompleted = editChapter?.isCompleted ?: false, revisionCount = editChapter?.revisionCount ?: 0, practiceQuestionsSolved = editChapter?.practiceQuestionsSolved ?: 0))
                        showChDlg = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton({ showChDlg = false }) { Text("Cancel") } }
        )
    }

    if (showSessDlg && active != null) {
        var topic by remember { mutableStateOf("") }; var mins by remember { mutableStateOf("45") }; var rev by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showSessDlg = false }, title = { Text("Log Study (${active.subject.name})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(topic, { topic = it }, label = { Text("Chapter / Topic") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(mins, { mins = it.filter(Char::isDigit) }, label = { Text("Minutes") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Revision"); Switch(rev, { rev = it }) }
                }
            },
            confirmButton = { Button({ viewModel.logSession(active.subject.id, topic, mins.toIntOrNull() ?: 45, rev); showSessDlg = false }) { Text("Log") } },
            dismissButton = { TextButton({ showSessDlg = false }) { Text("Cancel") } }
        )
    }

    if (showMockDlg && active != null) {
        var title by remember { mutableStateOf("") }; var scored by remember { mutableStateOf("") }; var max by remember { mutableStateOf("80") }
        AlertDialog(
            onDismissRequest = { showMockDlg = false }, title = { Text("Mock Test (${active.subject.name})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Test Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(scored, { scored = it }, label = { Text("Scored") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(max, { max = it }, label = { Text("Max Marks") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { Button({ viewModel.addMockTest(active.subject.id, title, scored.toFloatOrNull() ?: 0f, max.toFloatOrNull() ?: 80f, ""); showMockDlg = false }) { Text("Save") } },
            dismissButton = { TextButton({ showMockDlg = false }) { Text("Cancel") } }
        )
    }

    editSubTarget?.let { s ->
        var conf by remember { mutableFloatStateOf(s.confidenceScore.toFloat()) }
        var hrs by remember { mutableIntStateOf(s.targetHoursPerWeek) }
        AlertDialog(
            onDismissRequest = { editSubTarget = null }, title = { Text("${s.name} Targets") },
            text = {
                Column {
                    Text("Confidence: ${conf.toInt()}/5"); Slider(conf, { conf = it }, valueRange = 1f..5f, steps = 3)
                    Text("Weekly Goal: $hrs hrs"); Slider(hrs.toFloat(), { hrs = it.toInt() }, valueRange = 1f..20f)
                }
            },
            confirmButton = { Button({ viewModel.updateSubjectTarget(s, conf.toInt(), hrs); editSubTarget = null }) { Text("Update") } },
            dismissButton = { TextButton({ editSubTarget = null }) { Text("Cancel") } }
        )
    }
}
