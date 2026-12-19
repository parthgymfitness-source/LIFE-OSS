package com.lifeos.jin

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.gson.GsonBuilder
import com.lifeos.jin.data.*
import com.lifeos.jin.services.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

val ObsidianBackground = Color(0xFF080B16)
val SlateCardSurface = Color(0xFF11182A)
val ElevatedCardSurface = Color(0xFF18223A)
val PurpleAccent = Color(0xFF8B5CF6)
val BlueAccent = Color(0xFF3B82F6)
val CyanGlow = Color(0xFF06B6D4)
val EmeraldSuccess = Color(0xFF10B981)
val AmberWarning = Color(0xFFF59E0B)
val RoseAlert = Color(0xFFF43F5E)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFF94A3B8)
val BorderSubtle = Color(0xFF1E293B)

@Composable
fun LifeOsTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    val scheme = if (darkTheme) darkColorScheme(
        primary = PurpleAccent, onPrimary = TextPrimary, secondary = BlueAccent, onSecondary = TextPrimary,
        tertiary = CyanGlow, background = ObsidianBackground, onBackground = TextPrimary, surface = SlateCardSurface,
        onSurface = TextPrimary, surfaceVariant = ElevatedCardSurface, onSurfaceVariant = TextSecondary, outline = BorderSubtle, error = RoseAlert
    ) else lightColorScheme(
        primary = PurpleAccent, secondary = BlueAccent, background = Color(0xFFF4F6FB), surface = Color.White,
        onBackground = Color(0xFF0F172A), onSurface = Color(0xFF0F172A)
    )
    val typo = Typography(
        headlineLarge = TextStyle(FontFamily.SansSerif, FontWeight.Bold, 28.sp, 34.sp),
        headlineMedium = TextStyle(FontFamily.SansSerif, FontWeight.SemiBold, 22.sp, 28.sp),
        titleLarge = TextStyle(FontFamily.SansSerif, FontWeight.SemiBold, 18.sp, 24.sp),
        titleMedium = TextStyle(FontFamily.SansSerif, FontWeight.Medium, 16.sp, 22.sp),
        bodyLarge = TextStyle(FontFamily.SansSerif, FontWeight.Normal, 15.sp, 22.sp),
        bodyMedium = TextStyle(FontFamily.SansSerif, FontWeight.Normal, 13.sp, 18.sp, color = TextSecondary),
        labelMedium = TextStyle(FontFamily.SansSerif, FontWeight.SemiBold, 12.sp, 16.sp, color = TextSecondary)
    )
    MaterialTheme(colorScheme = scheme, typography = typo, content = content)
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, accentBorder: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val border = if (accentBorder) Brush.linearGradient(listOf(PurpleAccent.copy(0.65f), BlueAccent.copy(0.65f)))
    else Brush.linearGradient(listOf(BorderSubtle, BorderSubtle))
    Card(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, border)
    ) { Column(modifier = Modifier.padding(16.dp), content = content) }
}

@Composable
fun GradientMetricBadge(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(PurpleAccent.copy(0.18f), BlueAccent.copy(0.14f))))
            .border(1.dp, PurpleAccent.copy(0.35f), RoundedCornerShape(16.dp)).padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(PurpleAccent.copy(0.25f)), contentAlignment = Alignment.Center) {
                Icon(icon, label, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun AnimatedNeonProgressBar(progress: Float, color: Color = PurpleAccent, modifier: Modifier = Modifier) {
    val anim by animateFloatAsState(progress.coerceIn(0f, 1f), tween(500), label = "prog")
    LinearProgressIndicator(progress = { anim }, modifier = modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
        color = color, trackColor = SlateCardSurface.copy(0.9f), strokeCap = StrokeCap.Round)
}

@Composable
fun SectionHeader(title: String, actionText: String? = null, onActionClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (actionText != null && onActionClick != null) {
            Text(actionText, style = MaterialTheme.typography.labelMedium, color = BlueAccent,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onActionClick).padding(8.dp, 4.dp))
        }
    }
}

sealed class Screen(val route: String, val label: String, val icon: ImageVector? = null) {
    data object Onboarding : Screen("onboarding", "Onboarding")
    data object Home : Screen("home", "Home", Icons.Rounded.Home)
    data object Routine : Screen("routine", "Routine", Icons.Rounded.CalendarMonth)
    data object Study : Screen("study", "Study", Icons.Rounded.MenuBook)
    data object Focus : Screen("focus", "Focus", Icons.Rounded.Timer)
    data object Jin : Screen("jin", "JIN", Icons.Rounded.AutoAwesome)
    data object Analytics : Screen("analytics", "Analytics")
    data object Settings : Screen("settings", "Settings")
    companion object { val bottomNavTabs = listOf(Home, Routine, Study, Focus, Jin) }
}

class AppContainer(context: Context) {
    private val app = context.applicationContext
    val database by lazy { AppDatabase.getInstance(app) }
    val preferencesManager by lazy { UserPreferencesManager(app) }
    val repository by lazy { LifeOsRepository(database, preferencesManager) }
    val notificationHelper by lazy { NotificationHelper(app).apply { createNotificationChannels() } }
    val reminderScheduler by lazy { ReminderScheduler(app) }
    val deviceController by lazy { DeviceController(app) }
    val wakeWordEngine: WakeWordEngine by lazy { ForegroundTranscriptWakeWordManager() }
    val offlineCommandParser by lazy { OfflineCommandParser(wakeWordEngine) }
    val speechVoiceManager by lazy { SpeechVoiceManager(app) }
}

class LifeOsApplication : Application() {
    lateinit var container: AppContainer private set
    override fun onCreate() { super.onCreate(); container = AppContainer(this) }
}

sealed interface AppStartupState {
    data object Loading : AppStartupState
    data class Ready(val onboardingCompleted: Boolean, val darkThemeEnabled: Boolean) : AppStartupState
}

class MainViewModel(repository: LifeOsRepository) : ViewModel() {
    val startupState: StateFlow<AppStartupState> = repository.preferencesFlow
        .map<AppPreferences, AppStartupState> { AppStartupState.Ready(it.onboardingCompleted, it.darkThemeEnabled) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppStartupState.Loading)
}

data class OnboardingUiState(
    val name: String = "", val wakeTime: String = "06:00", val sleepTime: String = "22:30",
    val schoolStart: String = "08:00", val schoolEnd: String = "14:00", val dailyStudyTargetMinutes: Int = 180,
    val examDateIso: String = "2027-02-18",
    val availableSubjects: List<String> = RoutineGenerator.icse2027SubjectTemplates.map { it.first },
    val selectedSubjects: Set<String> = RoutineGenerator.icse2027SubjectTemplates.map { it.first }.toSet(),
    val availableHabits: List<String> = listOf("Exercise", "Hydration", "Breaks", "Revision"),
    val selectedHabits: Set<String> = setOf("Exercise", "Hydration", "Breaks", "Revision"),
    val isSaving: Boolean = false, val errorMessage: String? = null
)

class OnboardingViewModel(private val repo: LifeOsRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState = _uiState.asStateFlow()
    fun updateName(v: String) = _uiState.update { it.copy(name = v, errorMessage = null) }
    fun updateWakeTime(v: String) = _uiState.update { it.copy(wakeTime = v) }
    fun updateSleepTime(v: String) = _uiState.update { it.copy(sleepTime = v) }
    fun updateSchoolStart(v: String) = _uiState.update { it.copy(schoolStart = v) }
    fun updateSchoolEnd(v: String) = _uiState.update { it.copy(schoolEnd = v) }
    fun updateStudyTarget(m: Int) = _uiState.update { it.copy(dailyStudyTargetMinutes = m) }
    fun updateExamDate(iso: String) = _uiState.update { it.copy(examDateIso = iso) }
    fun toggleSubject(s: String) = _uiState.update { st -> val u = st.selectedSubjects.toMutableSet(); if (!u.add(s) && u.size > 1) u.remove(s); st.copy(selectedSubjects = u) }
    fun toggleHabit(h: String) = _uiState.update { st -> val u = st.selectedHabits.toMutableSet(); if (!u.add(h)) u.remove(h); st.copy(selectedHabits = u) }
    fun completeOnboarding(onDone: () -> Unit) {
        val s = _uiState.value
        if (s.name.isBlank()) { _uiState.update { it.copy(errorMessage = "Please enter your name.") }; return }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            runCatching { repo.completeOnboarding(s.name, s.wakeTime, s.sleepTime, s.schoolStart, s.schoolEnd, s.dailyStudyTargetMinutes, s.examDateIso, s.selectedSubjects, s.selectedHabits) }
                .onSuccess { _uiState.update { it.copy(isSaving = false) }; onDone() }
                .onFailure { e -> _uiState.update { it.copy(isSaving = false, errorMessage = e.message) } }
        }
    }
}

data class HomeUiState(
    val greeting: String = "Welcome", val userName: String = "Scholar", val formattedDate: String = "", val formattedTime: String = "",
    val productivityScore: Int = 0, val routineCompletedCount: Int = 0, val routineTotalCount: Int = 0,
    val studyCompletedChapters: Int = 0, val studyTotalChapters: Int = 0, val todayStudyMinutes: Int = 0,
    val todayFocusMinutes: Int = 0, val todayFocusSessions: Int = 0, val daysToExam: Long = 0,
    val todaysActivities: List<RoutineActivity> = emptyList(), val upcomingReminders: List<Reminder> = emptyList()
)

class HomeViewModel(private val repo: LifeOsRepository) : ViewModel() {
    private val clock = flow { while (true) { emit(LocalDateTime.now()); delay(15_000) } }
    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<HomeUiState> = combine(clock, repo.userProfileFlow, repo.routineFlow, repo.chaptersFlow, repo.studySessionsFlow, repo.focusSessionsFlow, repo.remindersFlow) { v ->
        val now = v[0] as LocalDateTime; val profile = v[1] as? UserProfile
        val routine = v[2] as List<RoutineActivity>; val chapters = v[3] as List<StudyChapter>
        val study = v[4] as List<StudySession>; val focus = v[5] as List<FocusSession>; val rems = v[6] as List<Reminder>
        val todayIso = now.toLocalDate().toString(); val dow = now.dayOfWeek.value.toString()
        val todays = routine.filter { !it.isRecurring || dow in it.daysOfWeekCsv.split(",") }
        val doneR = todays.count { it.lastCompletedDateIso == todayIso }
        val studyMins = study.filter { it.dateIso == todayIso }.sumOf { it.durationMinutes }
        val focusDone = focus.filter { it.dateIso == todayIso && it.wasCompleted }
        val focusMins = focusDone.sumOf { it.completedMinutes }
        val target = (profile?.dailyStudyTargetMinutes ?: 180).coerceAtLeast(30)
        val rRatio = if (todays.isNotEmpty()) doneR.toFloat() / todays.size else 0f
        val sRatio = ((studyMins + focusMins).toFloat() / target).coerceIn(0f, 1f)
        val score = ((rRatio * 55f) + (sRatio * 45f)).toInt().coerceIn(0, 100)
        val examDate = runCatching { LocalDate.parse(profile?.examDateIso ?: "2027-02-18") }.getOrDefault(LocalDate.of(2027, 2, 18))
        val greet = when (now.hour) { in 4..11 -> "Good Morning"; in 12..16 -> "Good Afternoon"; in 17..20 -> "Good Evening"; else -> "Late Night Focus" }
        HomeUiState(greet, profile?.name ?: "Scholar", now.format(DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy")),
            now.format(DateTimeFormatter.ofPattern("hh:mm a")), score, doneR, todays.size, chapters.count { it.isCompleted },
            chapters.size, studyMins, focusMins, focusDone.size, ChronoUnit.DAYS.between(now.toLocalDate(), examDate).coerceAtLeast(0),
            todays, rems.filter { !it.isCompleted }.take(4))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
    fun toggleActivity(a: RoutineActivity) = viewModelScope.launch { repo.toggleRoutineActivityToday(a) }
    fun toggleReminder(r: Reminder) = viewModelScope.launch { repo.updateReminder(r.copy(isCompleted = !r.isCompleted)) }
}

enum class RoutineTab(val label: String) { TIMETABLE("Timetable"), REMINDERS("Reminders"), TASKS("Tasks") }
data class RoutineUiState(
    val selectedTab: RoutineTab = RoutineTab.TIMETABLE, val selectedCategoryFilter: RoutineCategory? = null,
    val activities: List<RoutineActivity> = emptyList(), val reminders: List<Reminder> = emptyList(),
    val tasks: List<Task> = emptyList(), val waterRemindersEnabled: Boolean = true,
    val todayIso: String = LocalDate.now().toString(), val statusBanner: String? = null
)

class RoutineViewModel(private val repo: LifeOsRepository, private val scheduler: ReminderScheduler) : ViewModel() {
    private val tab = MutableStateFlow(RoutineTab.TIMETABLE); private val cat = MutableStateFlow<RoutineCategory?>(null); private val banner = MutableStateFlow<String?>(null)
    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<RoutineUiState> = combine(tab, cat, repo.routineFlow, repo.remindersFlow, repo.tasksFlow, repo.preferencesFlow, banner) { v ->
        val c = v[1] as RoutineCategory?; val all = v[2] as List<RoutineActivity>
        RoutineUiState(v[0] as RoutineTab, c, if (c == null) all else all.filter { it.category == c },
            v[3] as List<Reminder>, v[4] as List<Task>, (v[5] as AppPreferences).waterRemindersEnabled, LocalDate.now().toString(), v[6] as String?)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoutineUiState())

    fun selectTab(t: RoutineTab) { tab.value = t }; fun selectCat(c: RoutineCategory?) { cat.value = c }; fun clearBanner() { banner.value = null }
    fun toggleActivity(a: RoutineActivity) = viewModelScope.launch { repo.toggleRoutineActivityToday(a) }
    fun saveActivity(a: RoutineActivity) = viewModelScope.launch {
        repo.upsertRoutineActivity(a)
        val saved = repo.routineFlow.first().let { l -> if (a.id == 0L) l.lastOrNull { it.title == a.title && it.startTime == a.startTime } ?: a else a }
        if (saved.id != 0L) scheduler.scheduleActivityNotification(saved)
        banner.value = "Saved \"${a.title}\""
    }
    fun deleteActivity(a: RoutineActivity) = viewModelScope.launch { scheduler.cancelActivityNotification(a.id); repo.deleteRoutineActivity(a) }
    fun toggleWater(on: Boolean) = viewModelScope.launch { repo.updateWaterReminders(on); scheduler.setPeriodicHydrationReminders(on); banner.value = if (on) "Water alerts every 2h." else "Water alerts paused." }
    fun quickBreak() { scheduler.scheduleQuickBreakReminder(45); banner.value = "Break reminder set in 45m." }
    fun addReminder(t: String, time: String, date: String) = viewModelScope.launch {
        if (t.isBlank()) return@launch; val r = Reminder(title = t.trim(), timeText = time, dateIso = date); val id = repo.addReminder(r); scheduler.scheduleReminder(r.copy(id = id))
    }
    fun toggleReminder(r: Reminder) = viewModelScope.launch { val u = r.copy(isCompleted = !r.isCompleted); repo.updateReminder(u); if (u.isCompleted) scheduler.cancelReminder(u.id) else scheduler.scheduleReminder(u) }
    fun deleteReminder(r: Reminder) = viewModelScope.launch { scheduler.cancelReminder(r.id); repo.deleteReminder(r) }
    fun addTask(t: String, due: String, prio: Int) = viewModelScope.launch { if (t.isNotBlank()) repo.upsertTask(Task(title = t.trim(), dueDateIso = due, priority = prio)) }
    fun toggleTask(t: Task) = viewModelScope.launch { repo.upsertTask(t.copy(isCompleted = !t.isCompleted)) }
    fun deleteTask(t: Task) = viewModelScope.launch { repo.deleteTask(t) }
}

enum class StudyTab(val label: String) { SUBJECTS("Subjects"), REVISION("Revision & Log"), TESTS("Mock Tests") }
data class SubjectProgressSummary(val subject: StudySubject, val chapters: List<StudyChapter>, val completedChapters: Int, val weeklyMinutesLogged: Int, val averageMockPercent: Float?, val isWeakSubject: Boolean)
data class StudyUiState(
    val selectedTab: StudyTab = StudyTab.SUBJECTS, val selectedSubjectId: Long? = null, val examCountdownDays: Long = 0,
    val examDateIso: String = "2027-02-18", val weeklyTotalStudyMinutes: Int = 0, val subjectsSummary: List<SubjectProgressSummary> = emptyList(),
    val mockTests: List<MockTestRecord> = emptyList(), val recentStudySessions: List<StudySession> = emptyList()
)

class StudyViewModel(private val repo: LifeOsRepository) : ViewModel() {
    private val tab = MutableStateFlow(StudyTab.SUBJECTS); private val subId = MutableStateFlow<Long?>(null)
    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<StudyUiState> = combine(tab, subId, repo.userProfileFlow, repo.subjectsFlow, repo.chaptersFlow, repo.studySessionsFlow, repo.mockTestsFlow) { v ->
        val profile = v[2] as? UserProfile; val subs = v[3] as List<StudySubject>; val chs = v[4] as List<StudyChapter>
        val sess = v[5] as List<StudySession>; val mocks = v[6] as List<MockTestRecord>
        val today = LocalDate.now(); val weekSess = sess.filter { it.dateIso >= today.minusDays(6).toString() }
        val examIso = profile?.examDateIso ?: "2027-02-18"; val examD = runCatching { LocalDate.parse(examIso) }.getOrDefault(LocalDate.of(2027, 2, 18))
        val summaries = subs.filter { it.isIncluded }.map { s ->
            val sc = chs.filter { it.subjectId == s.id }; val sm = weekSess.filter { it.subjectId == s.id }.sumOf { it.durationMinutes }
            val st = mocks.filter { it.subjectId == s.id && it.maxMarks > 0f }
            val avg = if (st.isNotEmpty()) st.map { (it.scoredMarks / it.maxMarks) * 100f }.average().toFloat() else null
            SubjectProgressSummary(s, sc, sc.count { it.isCompleted }, sm, avg, s.confidenceScore <= 2 || (avg != null && avg < 65f))
        }
        val activeId = (v[1] as Long?)?.takeIf { id -> summaries.any { it.subject.id == id } } ?: summaries.firstOrNull()?.subject?.id
        StudyUiState(v[0] as StudyTab, activeId, ChronoUnit.DAYS.between(today, examD).coerceAtLeast(0), examIso, weekSess.sumOf { it.durationMinutes }, summaries, mocks, sess.take(20))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StudyUiState())

    fun selectTab(t: StudyTab) { tab.value = t }; fun selectSubject(id: Long) { subId.value = id }
    fun saveChapter(c: StudyChapter) = viewModelScope.launch { repo.upsertChapter(c) }
    fun toggleChapter(c: StudyChapter) = viewModelScope.launch { repo.upsertChapter(c.copy(isCompleted = !c.isCompleted, lastStudiedEpochMs = System.currentTimeMillis())) }
    fun addRevision(c: StudyChapter) = viewModelScope.launch { repo.upsertChapter(c.copy(revisionCount = c.revisionCount + 1, nextRevisionDateIso = LocalDate.now().plusDays(4).toString())) }
    fun addPractice(c: StudyChapter) = viewModelScope.launch { repo.upsertChapter(c.copy(practiceQuestionsSolved = c.practiceQuestionsSolved + 5)) }
    fun deleteChapter(c: StudyChapter) = viewModelScope.launch { repo.deleteChapter(c) }
    fun updateSubjectTarget(s: StudySubject, conf: Int, hrs: Int) = viewModelScope.launch { repo.upsertSubject(s.copy(confidenceScore = conf, targetHoursPerWeek = hrs)) }
    fun logSession(subId: Long, topic: String, mins: Int, rev: Boolean) = viewModelScope.launch { if (mins > 0) repo.logStudySession(StudySession(subjectId = subId, chapterTitle = topic.ifBlank { "General Study" }, durationMinutes = mins, dateIso = LocalDate.now().toString(), isRevision = rev)) }
    fun addMockTest(subId: Long, title: String, scored: Float, max: Float, notes: String) = viewModelScope.launch { if (title.isNotBlank() && max > 0f) repo.addMockTest(MockTestRecord(subjectId = subId, title = title.trim(), scoredMarks = scored.coerceIn(0f, max), maxMarks = max, dateIso = LocalDate.now().toString(), notes = notes.trim())) }
    fun deleteMockTest(r: MockTestRecord) = viewModelScope.launch { repo.deleteMockTest(r) }
}

data class FocusUiState(val timer: FocusTimerState = FocusTimerState(), val customMinutes: Int = 45, val sessionLabel: String = "Deep Study", val todayFocusMinutes: Int = 0, val todaySessionsCount: Int = 0, val totalFocusMinutes: Int = 0, val history: List<FocusSession> = emptyList())
class FocusViewModel(repo: LifeOsRepository) : ViewModel() {
    private val customMins = MutableStateFlow(45); private val label = MutableStateFlow("Deep Study")
    val uiState: StateFlow<FocusUiState> = combine(FocusTimerController.state, customMins, label, repo.focusSessionsFlow) { t, cm, lbl, sess ->
        val today = LocalDate.now().toString()
        val tod = sess.filter { it.dateIso == today && it.modeType != FocusModeType.SHORT_BREAK_5 && it.modeType != FocusModeType.LONG_BREAK_15 }
        FocusUiState(t, cm, lbl, tod.sumOf { it.completedMinutes }, tod.count { it.wasCompleted }, sess.sumOf { it.completedMinutes }, sess.take(25))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FocusUiState())
    fun updateLabel(l: String) { label.value = l; FocusTimerController.selectPreset(uiState.value.timer.mode, minsFor(uiState.value.timer.mode), l) }
    fun updateCustom(m: Int) { customMins.value = m.coerceIn(5, 180); if (uiState.value.timer.mode == FocusModeType.CUSTOM) FocusTimerController.selectPreset(FocusModeType.CUSTOM, customMins.value, label.value) }
    fun selectMode(m: FocusModeType) = FocusTimerController.selectPreset(m, minsFor(m), label.value)
    fun start(c: Context) = FocusTimerController.start(c, uiState.value.timer.mode, minsFor(uiState.value.timer.mode), label.value)
    fun pause(c: Context) = FocusTimerController.pause(c); fun resume(c: Context) = FocusTimerController.resume(c); fun reset(c: Context) = FocusTimerController.reset(c)
    private fun minsFor(m: FocusModeType) = if (m == FocusModeType.CUSTOM) customMins.value else m.defaultMinutes
}

sealed interface JinNavEvent { data class Go(val route: String) : JinNavEvent }
data class JinUiState(val messages: List<JinMessage> = emptyList(), val isListening: Boolean = false, val liveTranscript: String = "", val onlineAiEnabled: Boolean = false, val wakeStatus: String = "", val voiceStatus: String? = null)

class JinViewModel(
    private val repo: LifeOsRepository, private val voice: SpeechVoiceManager, private val parser: OfflineCommandParser,
    private val device: DeviceController, private val wake: WakeWordEngine, private val scheduler: ReminderScheduler
) : ViewModel() {
    private val listening = MutableStateFlow(false); private val transcript = MutableStateFlow(""); private val status = MutableStateFlow<String?>(null)
    private val _nav = MutableSharedFlow<JinNavEvent>(); val navEvents = _nav.asSharedFlow()
    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<JinUiState> = combine(repo.jinMessagesFlow, listening, transcript, repo.preferencesFlow, status) { v ->
        val p = v[3] as AppPreferences
        voice.applyVoiceConfig(p.languageCode, p.ttsSpeechRate, p.ttsPitch)
        JinUiState(v[0] as List<JinMessage>, v[1] as Boolean, v[2] as String, p.onlineAiEnabled && p.backendBaseUrl.isNotBlank(), wake.engineName, v[4] as String?)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JinUiState())

    fun startVoice(c: Context) {
        if (!device.hasRecordAudioPermission()) { status.value = "Microphone permission required."; return }
        status.value = null; voice.stopSpeaking()
        voice.startListening({ listening.value = true; transcript.value = "Listening..." }, { transcript.value = it },
            { txt -> listening.value = false; transcript.value = ""; sendPrompt(txt, c) },
            { err -> listening.value = false; transcript.value = ""; status.value = err })
    }
    fun stopVoice() { voice.stopListening(); listening.value = false; transcript.value = "" }
    fun clearHistory() = viewModelScope.launch { repo.clearJinHistory() }
    fun clearStatus() { status.value = null }

    fun sendPrompt(raw: String, c: Context) {
        val txt = raw.trim(); if (txt.isEmpty()) return
        viewModelScope.launch {
            repo.saveJinMessage(JinMessage(sender = MessageSender.USER, content = txt))
            val (reply, off) = when (val cmd = parser.parse(txt)) {
                ParsedJinCommand.WhatTimeIsIt -> "It is ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("hh:mm a, EEEE dd MMM"))}." to true
                ParsedJinCommand.OpenStudyPlanner -> { _nav.emit(JinNavEvent.Go(Screen.Study.route)); "Opening ICSE Study Planner." to true }
                ParsedJinCommand.StartFocusMode -> { FocusTimerController.start(c, FocusModeType.POMODORO_25, 25, "JIN Focus"); _nav.emit(JinNavEvent.Go(Screen.Focus.route)); "Started 25-minute Pomodoro timer." to true }
                ParsedJinCommand.ReadNextTask -> nextTaskReply() to true
                ParsedJinCommand.WhatToStudyToday -> studySuggestion() to true
                is ParsedJinCommand.SetReminder -> { val r = Reminder(title = cmd.title, timeText = cmd.timeText, dateIso = LocalDate.now().toString(), source = "JIN"); val id = repo.addReminder(r); scheduler.scheduleReminder(r.copy(id = id)); "Reminder set for ${cmd.timeText}: ${cmd.title}." to true }
                ParsedJinCommand.OpenYouTube -> device.openYouTube().getOrElse { "Error: ${it.message}" } to true
                is ParsedJinCommand.SetFlashlight -> device.setFlashlight(cmd.turnOn).getOrElse { "Flashlight error: ${it.message}" } to true
                is ParsedJinCommand.Unmatched -> generalQuery(cmd.cleanedQuery)
            }
            repo.saveJinMessage(JinMessage(sender = MessageSender.JIN, content = reply, isOfflineHandled = off))
            if (repo.preferencesFlow.first().voiceTtsEnabled) voice.speak(reply)
        }
    }

    private suspend fun nextTaskReply(): String {
        val t = repo.tasksFlow.first().firstOrNull { !it.isCompleted }
        val r = repo.routineFlow.first().firstOrNull { it.lastCompletedDateIso != LocalDate.now().toString() }
        return when {
            t != null -> "Next task: ${t.title}, due ${t.dueDateIso}."
            r != null -> "Next routine block: ${r.title} at ${r.startTime}."
            else -> "No pending tasks or routine blocks right now."
        }
    }

    private suspend fun studySuggestion(): String {
        val subs = repo.subjectsFlow.first().filter { it.isIncluded }
        val chs = repo.chaptersFlow.first(); val mocks = repo.mockTestsFlow.first()
        val weak = subs.minByOrNull { s -> val t = mocks.filter { it.subjectId == s.id && it.maxMarks > 0f }; s.confidenceScore * 20.0 + (if (t.isNotEmpty()) t.map { (it.scoredMarks / it.maxMarks) * 100f }.average() else 75.0) }
        val ch = weak?.let { s -> chs.filter { it.subjectId == s.id }.minByOrNull { (if (it.isCompleted) 10 else 0) + it.revisionCount } }
        return if (weak != null && ch != null) "Focus on ${weak.name} today: revise '${ch.title}' and solve practice questions."
        else if (weak != null) "Prioritize ${weak.name} today for 45 minutes."
        else "Add chapters in the Study tab to get tailored recommendations."
    }

    private suspend fun generalQuery(q: String): Pair<String, Boolean> {
        val p = repo.preferencesFlow.first(); val sug = studySuggestion()
        if (p.onlineAiEnabled && p.backendBaseUrl.isNotBlank()) {
            val prof = repo.userProfileFlow.first()
            val d = ChronoUnit.DAYS.between(LocalDate.now(), runCatching { LocalDate.parse(prof?.examDateIso ?: "2027-02-18") }.getOrDefault(LocalDate.of(2027, 2, 18))).coerceAtLeast(0)
            val res = repo.queryOnlineJinBackend(JinChatRequest(q, prof?.name ?: "Scholar", d, repo.tasksFlow.first().count { !it.isCompleted }, null, sug))
            res.onSuccess { return it to false }
            return "Offline fallback (${res.exceptionOrNull()?.message}). $sug" to true
        }
        return "Offline mode. Try 'Start focus mode', 'What should I study today?', 'Set a reminder at 6 PM', 'Open YouTube', or 'Turn on flashlight'. Add a secure backend URL in Settings for online AI." to true
    }
}

data class DailyBarStat(val dayLabel: String, val totalMinutes: Int)
data class SubjectAnalyticsItem(val name: String, val colorHex: Long, val completed: Int, val total: Int)
data class AnalyticsUiState(val streak: Int = 0, val weeklyMins: Int = 0, val focusCount: Int = 0, val revisions: Int = 0, val routinePctToday: Int = 0, val bars: List<DailyBarStat> = emptyList(), val subjects: List<SubjectAnalyticsItem> = emptyList())

class AnalyticsViewModel(repo: LifeOsRepository) : ViewModel() {
    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<AnalyticsUiState> = combine(repo.routineFlow, repo.subjectsFlow, repo.chaptersFlow, repo.studySessionsFlow, repo.focusSessionsFlow) { v ->
        val routine = v[0] as List<RoutineActivity>; val subs = v[1] as List<StudySubject>; val chs = v[2] as List<StudyChapter>
        val study = v[3] as List<StudySession>; val focus = v[4] as List<FocusSession>
        val today = LocalDate.now(); val fmt = DateTimeFormatter.ofPattern("EEE")
        val dates = (study.map { it.dateIso } + focus.filter { it.wasCompleted }.map { it.dateIso }).toSet()
        var streak = 0; var cur = today; while (cur.toString() in dates) { streak++; cur = cur.minusDays(1) }
        val bars = (6L downTo 0L).map { off -> val d = today.minusDays(off); val iso = d.toString()
            DailyBarStat(d.format(fmt), study.filter { it.dateIso == iso }.sumOf { it.durationMinutes } + focus.filter { it.dateIso == iso }.sumOf { it.completedMinutes })
        }
        val rPct = if (routine.isNotEmpty()) (routine.count { it.lastCompletedDateIso == today.toString() } * 100) / routine.size else 0
        val subItems = subs.filter { it.isIncluded }.map { s -> val sc = chs.filter { it.subjectId == s.id }; SubjectAnalyticsItem(s.name, s.colorHex, sc.count { it.isCompleted }, sc.size) }
        AnalyticsUiState(streak, bars.sumOf { it.totalMinutes }, focus.count { it.wasCompleted }, chs.sumOf { it.revisionCount }, rPct, bars, subItems)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())
}

class SettingsViewModel(private val repo: LifeOsRepository, private val scheduler: ReminderScheduler) : ViewModel() {
    val preferences = repo.preferencesFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())
    private val _status = MutableStateFlow<String?>(null); val statusMessage = _status.asStateFlow()
    fun setDarkTheme(v: Boolean) = viewModelScope.launch { repo.updateDarkTheme(v) }
    fun setRoutineNotifs(v: Boolean) = viewModelScope.launch { repo.updateRoutineNotifications(v) }
    fun setWaterReminders(v: Boolean) = viewModelScope.launch { repo.updateWaterReminders(v); scheduler.setPeriodicHydrationReminders(v) }
    fun setVoiceTts(v: Boolean) = viewModelScope.launch { repo.updateVoiceTts(v) }
    fun setVoiceParams(r: Float, p: Float) = viewModelScope.launch { repo.updateVoiceParams(r, p) }
    fun setLang(c: String) = viewModelScope.launch { repo.updateLanguage(c) }
    fun saveBackend(u: String, t: String, e: Boolean) = viewModelScope.launch { repo.updateBackendConfig(u, t, e); _status.value = "Backend saved securely." }
    fun clearMsg() { _status.value = null }
    fun exportData(c: Context) = viewModelScope.launch {
        runCatching {
            val payload = mapOf("profile" to repo.userProfileFlow.first(), "routine" to repo.routineFlow.first(), "subjects" to repo.subjectsFlow.first(),
                "chapters" to repo.chaptersFlow.first(), "focus" to repo.focusSessionsFlow.first(), "reminders" to repo.remindersFlow.first(), "tasks" to repo.tasksFlow.first())
            val dir = File(c.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "lifeos_jin_export.json").apply { writeText(GsonBuilder().setPrettyPrinting().create().toJson(payload)) }
            val uri = FileProvider.getUriForFile(c, "${c.packageName}.fileprovider", file)
            c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "application/json"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Export LIFE OS Data"))
        }.onFailure { _status.value = "Export failed: ${it.message}" }
    }
    fun deleteAll(onDone: () -> Unit) = viewModelScope.launch { scheduler.setPeriodicHydrationReminders(false); repo.deleteAllUserData(); onDone() }
}

class LifeOsViewModelFactory(private val c: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(MainViewModel::class.java) -> MainViewModel(c.repository) as T
        modelClass.isAssignableFrom(OnboardingViewModel::class.java) -> OnboardingViewModel(c.repository) as T
        modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(c.repository) as T
        modelClass.isAssignableFrom(RoutineViewModel::class.java) -> RoutineViewModel(c.repository, c.reminderScheduler) as T
        modelClass.isAssignableFrom(StudyViewModel::class.java) -> StudyViewModel(c.repository) as T
        modelClass.isAssignableFrom(FocusViewModel::class.java) -> FocusViewModel(c.repository) as T
        modelClass.isAssignableFrom(JinViewModel::class.java) -> JinViewModel(c.repository, c.speechVoiceManager, c.offlineCommandParser, c.deviceController, c.wakeWordEngine, c.reminderScheduler) as T
        modelClass.isAssignableFrom(AnalyticsViewModel::class.java) -> AnalyticsViewModel(c.repository) as T
        modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(c.repository, c.reminderScheduler) as T
        else -> throw IllegalArgumentException("Unknown VM: ${modelClass.name}")
    }
}
