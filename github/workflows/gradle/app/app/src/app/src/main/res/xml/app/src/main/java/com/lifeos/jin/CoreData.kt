package com.lifeos.jin.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

enum class RoutineCategory(val label: String) {
    MORNING("Morning"), SCHOOL("School"), STUDY("Study"), EXERCISE("Exercise"),
    BREAK("Break"), WATER("Hydration"), SLEEP("Sleep"), CUSTOM("Custom")
}

enum class FocusModeType(val label: String, val defaultMinutes: Int) {
    POMODORO_25("Focus 25", 25), SHORT_BREAK_5("Short Break", 5),
    LONG_BREAK_15("Long Break", 15), CUSTOM("Custom", 45)
}

enum class MessageSender { USER, JIN }

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val name: String,
    val wakeUpTime: String,
    val sleepTime: String,
    val schoolStartTime: String,
    val schoolEndTime: String,
    val hasSchoolToday: Boolean = true,
    val dailyStudyTargetMinutes: Int = 180,
    val examDateIso: String = "2027-02-18",
    val habitsCsv: String = "Exercise,Hydration,Breaks,Revision",
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "routine_activities")
data class RoutineActivity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: RoutineCategory,
    val startTime: String,
    val endTime: String,
    val isRecurring: Boolean = true,
    val daysOfWeekCsv: String = "1,2,3,4,5,6,7",
    val reminderEnabled: Boolean = true,
    val lastCompletedDateIso: String? = null,
    val sortOrder: Int = 0
)

@Entity(tableName = "study_subjects")
data class StudySubject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetHoursPerWeek: Int = 5,
    val colorHex: Long = 0xFF8B5CF6,
    val confidenceScore: Int = 3,
    val isIncluded: Boolean = true
)

@Entity(
    tableName = "study_chapters",
    foreignKeys = [ForeignKey(entity = StudySubject::class, parentColumns = ["id"], childColumns = ["subjectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("subjectId")]
)
data class StudyChapter(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val title: String,
    val notes: String = "",
    val isCompleted: Boolean = false,
    val revisionCount: Int = 0,
    val practiceQuestionsSolved: Int = 0,
    val practiceQuestionsTarget: Int = 20,
    val nextRevisionDateIso: String? = null,
    val lastStudiedEpochMs: Long? = null
)

@Entity(
    tableName = "study_sessions",
    foreignKeys = [ForeignKey(entity = StudySubject::class, parentColumns = ["id"], childColumns = ["subjectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("subjectId"), Index("dateIso")]
)
data class StudySession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val chapterTitle: String,
    val durationMinutes: Int,
    val dateIso: String,
    val isRevision: Boolean = false,
    val timestampEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "mock_test_records",
    foreignKeys = [ForeignKey(entity = StudySubject::class, parentColumns = ["id"], childColumns = ["subjectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("subjectId")]
)
data class MockTestRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val title: String,
    val scoredMarks: Float,
    val maxMarks: Float,
    val dateIso: String,
    val notes: String = ""
)

@Entity(tableName = "focus_sessions", indices = [Index("dateIso")])
data class FocusSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val modeType: FocusModeType,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val wasCompleted: Boolean,
    val dateIso: String,
    val completedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val timeText: String,
    val dateIso: String,
    val isCompleted: Boolean = false,
    val isEnabled: Boolean = true,
    val source: String = "Manual"
)

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dueDateIso: String,
    val priority: Int = 2,
    val isCompleted: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "jin_messages")
data class JinMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: MessageSender,
    val content: String,
    val timestampEpochMs: Long = System.currentTimeMillis(),
    val isOfflineHandled: Boolean = true
)

class Converters {
    @TypeConverter fun fromCat(v: RoutineCategory): String = v.name
    @TypeConverter fun toCat(v: String): RoutineCategory = runCatching { RoutineCategory.valueOf(v) }.getOrDefault(RoutineCategory.CUSTOM)
    @TypeConverter fun fromMode(v: FocusModeType): String = v.name
    @TypeConverter fun toMode(v: String): FocusModeType = runCatching { FocusModeType.valueOf(v) }.getOrDefault(FocusModeType.POMODORO_25)
    @TypeConverter fun fromSender(v: MessageSender): String = v.name
    @TypeConverter fun toSender(v: String): MessageSender = runCatching { MessageSender.valueOf(v) }.getOrDefault(MessageSender.JIN)
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1") fun observeProfile(): Flow<UserProfile?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(profile: UserProfile)
    @Query("DELETE FROM user_profile") suspend fun deleteAll()
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routine_activities ORDER BY startTime ASC, sortOrder ASC") fun observeAll(): Flow<List<RoutineActivity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(activity: RoutineActivity): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(activities: List<RoutineActivity>)
    @Update suspend fun update(activity: RoutineActivity)
    @Delete suspend fun delete(activity: RoutineActivity)
    @Query("DELETE FROM routine_activities") suspend fun deleteAll()
}

@Dao
interface StudyDao {
    @Query("SELECT * FROM study_subjects ORDER BY id ASC") fun observeSubjects(): Flow<List<StudySubject>>
    @Query("SELECT * FROM study_subjects ORDER BY id ASC") suspend fun getSubjectsOnce(): List<StudySubject>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSubjects(subjects: List<StudySubject>)
    @Update suspend fun updateSubject(subject: StudySubject)
    @Query("SELECT * FROM study_chapters ORDER BY id ASC") fun observeAllChapters(): Flow<List<StudyChapter>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertChapter(chapter: StudyChapter): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertChapters(chapters: List<StudyChapter>)
    @Update suspend fun updateChapter(chapter: StudyChapter)
    @Delete suspend fun deleteChapter(chapter: StudyChapter)
    @Query("SELECT * FROM study_sessions ORDER BY timestampEpochMs DESC") fun observeAllStudySessions(): Flow<List<StudySession>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertStudySession(session: StudySession): Long
    @Query("SELECT * FROM mock_test_records ORDER BY dateIso DESC, id DESC") fun observeAllMockTests(): Flow<List<MockTestRecord>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertMockTest(record: MockTestRecord): Long
    @Delete suspend fun deleteMockTest(record: MockTestRecord)
    @Query("DELETE FROM study_subjects") suspend fun deleteAllSubjects()
}

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions ORDER BY completedAtEpochMs DESC") fun observeAllSessions(): Flow<List<FocusSession>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(session: FocusSession): Long
    @Query("DELETE FROM focus_sessions") suspend fun deleteAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY dateIso ASC, timeText ASC") fun observeAll(): Flow<List<Reminder>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(reminder: Reminder): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(reminders: List<Reminder>)
    @Update suspend fun update(reminder: Reminder)
    @Delete suspend fun delete(reminder: Reminder)
    @Query("DELETE FROM reminders") suspend fun deleteAll()
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, priority DESC, dueDateIso ASC") fun observeAll(): Flow<List<Task>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(task: Task): Long
    @Update suspend fun update(task: Task)
    @Delete suspend fun delete(task: Task)
    @Query("DELETE FROM tasks") suspend fun deleteAll()
}

@Dao
interface JinMessageDao {
    @Query("SELECT * FROM jin_messages ORDER BY timestampEpochMs ASC") fun observeConversation(): Flow<List<JinMessage>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(message: JinMessage): Long
    @Query("DELETE FROM jin_messages") suspend fun clearConversation()
}

@Database(
    entities = [UserProfile::class, RoutineActivity::class, StudySubject::class, StudyChapter::class,
        StudySession::class, MockTestRecord::class, FocusSession::class, Reminder::class, Task::class, JinMessage::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun routineDao(): RoutineDao
    abstract fun studyDao(): StudyDao
    abstract fun focusDao(): FocusDao
    abstract fun reminderDao(): ReminderDao
    abstract fun taskDao(): TaskDao
    abstract fun jinMessageDao(): JinMessageDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun getInstance(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "lifeos_jin.db").build().also { INSTANCE = it }
        }
    }
}

private val Context.lifeOsDataStore: DataStore<Preferences> by preferencesDataStore(name = "lifeos_preferences")

data class AppPreferences(
    val onboardingCompleted: Boolean = false,
    val darkThemeEnabled: Boolean = true,
    val routineNotificationsEnabled: Boolean = true,
    val waterRemindersEnabled: Boolean = true,
    val voiceTtsEnabled: Boolean = true,
    val ttsSpeechRate: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val languageCode: String = "en-US",
    val backendBaseUrl: String = "",
    val backendAuthToken: String = "",
    val onlineAiEnabled: Boolean = false
)

class UserPreferencesManager(private val context: Context) {
    private object Keys {
        val ONBOARDING = booleanPreferencesKey("onboarding_completed")
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val ROUTINE_NOTIF = booleanPreferencesKey("routine_notifications_enabled")
        val WATER_REM = booleanPreferencesKey("water_reminders_enabled")
        val VOICE_TTS = booleanPreferencesKey("voice_tts_enabled")
        val TTS_RATE = floatPreferencesKey("tts_speech_rate")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val LANG = stringPreferencesKey("language_code")
        val URL = stringPreferencesKey("backend_base_url")
        val TOKEN = stringPreferencesKey("backend_auth_token")
        val ONLINE_AI = booleanPreferencesKey("online_ai_enabled")
    }

    val preferencesFlow: Flow<AppPreferences> = context.lifeOsDataStore.data.map { p ->
        AppPreferences(
            onboardingCompleted = p[Keys.ONBOARDING] ?: false,
            darkThemeEnabled = p[Keys.DARK_THEME] ?: true,
            routineNotificationsEnabled = p[Keys.ROUTINE_NOTIF] ?: true,
            waterRemindersEnabled = p[Keys.WATER_REM] ?: true,
            voiceTtsEnabled = p[Keys.VOICE_TTS] ?: true,
            ttsSpeechRate = p[Keys.TTS_RATE] ?: 1.0f,
            ttsPitch = p[Keys.TTS_PITCH] ?: 1.0f,
            languageCode = p[Keys.LANG] ?: "en-US",
            backendBaseUrl = p[Keys.URL] ?: "",
            backendAuthToken = p[Keys.TOKEN] ?: "",
            onlineAiEnabled = p[Keys.ONLINE_AI] ?: false
        )
    }

    suspend fun setOnboardingCompleted(v: Boolean) { context.lifeOsDataStore.edit { it[Keys.ONBOARDING] = v } }
    suspend fun setDarkThemeEnabled(v: Boolean) { context.lifeOsDataStore.edit { it[Keys.DARK_THEME] = v } }
    suspend fun setRoutineNotificationsEnabled(v: Boolean) { context.lifeOsDataStore.edit { it[Keys.ROUTINE_NOTIF] = v } }
    suspend fun setWaterRemindersEnabled(v: Boolean) { context.lifeOsDataStore.edit { it[Keys.WATER_REM] = v } }
    suspend fun setVoiceTtsEnabled(v: Boolean) { context.lifeOsDataStore.edit { it[Keys.VOICE_TTS] = v } }
    suspend fun setVoiceParameters(r: Float, pt: Float) {
        context.lifeOsDataStore.edit { it[Keys.TTS_RATE] = r.coerceIn(0.6f, 1.6f); it[Keys.TTS_PITCH] = pt.coerceIn(0.7f, 1.4f) }
    }
    suspend fun setLanguageCode(c: String) { context.lifeOsDataStore.edit { it[Keys.LANG] = c } }
    suspend fun setBackendConfiguration(url: String, token: String, enabled: Boolean) {
        context.lifeOsDataStore.edit { it[Keys.URL] = url.trim(); it[Keys.TOKEN] = token.trim(); it[Keys.ONLINE_AI] = enabled }
    }
    suspend fun clearAll() { context.lifeOsDataStore.edit { it.clear() } }
}

data class JinChatRequest(
    val prompt: String, val userName: String, val examCountdownDays: Long,
    val pendingTasksCount: Int, val nextActivityTitle: String?, val studyFocusSuggestion: String?
)
data class JinChatResponse(val reply: String, val suggestedAction: String? = null)

interface JinApiService {
    @POST("api/v1/jin/chat")
    suspend fun sendPrompt(@Header("Authorization") bearerToken: String?, @Body request: JinChatRequest): Response<JinChatResponse>

    companion object {
        fun create(baseUrl: String): JinApiService {
            val norm = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
            val client = OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS)
                .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }).build()
            return Retrofit.Builder().baseUrl(norm).client(client).addConverterFactory(GsonConverterFactory.create()).build().create(JinApiService::class.java)
        }
    }
}

object RoutineGenerator {
    private val fmt = DateTimeFormatter.ofPattern("HH:mm")
    val icse2027SubjectTemplates = listOf(
        "Mathematics" to 0xFF8B5CF6, "Physics" to 0xFF3B82F6, "Chemistry" to 0xFF06B6D4,
        "Biology" to 0xFF10B981, "English" to 0xFFF59E0B, "Hindi" to 0xFFEC4899,
        "Robotics and Artificial Intelligence" to 0xFF6366F1
    )

    fun buildDefaultSubjects(selected: Set<String>) = icse2027SubjectTemplates.map { (name, color) ->
        StudySubject(name = name, targetHoursPerWeek = if (name == "Mathematics" || name == "Physics") 6 else 4,
            colorHex = color, confidenceScore = 3, isIncluded = selected.isEmpty() || selected.contains(name))
    }

    fun buildEditableStarterChapters(subjects: List<StudySubject>) = subjects.filter { it.isIncluded }.map { s ->
        StudyChapter(subjectId = s.id, title = "Module 1 – Add & verify ${s.name} syllabus unit",
            notes = "Tap edit to populate from your official ICSE 2027 syllabus.")
    }

    fun generateFromOnboarding(wakeTime: String, schoolStart: String, schoolEnd: String, sleepTime: String,
                               dailyStudyMinutes: Int, habits: Set<String>): Pair<List<RoutineActivity>, List<Reminder>> {
        val wake = parse(wakeTime, LocalTime.of(6, 0))
        val sStart = parse(schoolStart, LocalTime.of(8, 0))
        val sEnd = parse(schoolEnd, LocalTime.of(14, 0))
        val sleep = parse(sleepTime, LocalTime.of(22, 30))
        val acts = mutableListOf<RoutineActivity>()
        val rems = mutableListOf<Reminder>()
        val today = LocalDate.now().toString()
        var order = 1

        acts += RoutineActivity(title = "Wake Up & Morning Reset", description = "Hydrate and set daily intention.", category = RoutineCategory.MORNING, startTime = wake.format(fmt), endTime = wake.plusMinutes(30).format(fmt), sortOrder = order++)
        var cur = wake.plusMinutes(30)
        if ("Exercise" in habits && cur.plusMinutes(30).isBefore(sStart)) {
            acts += RoutineActivity(title = "Morning Exercise", description = "30m stretch & fitness.", category = RoutineCategory.EXERCISE, startTime = cur.format(fmt), endTime = cur.plusMinutes(30).format(fmt), sortOrder = order++)
            cur = cur.plusMinutes(30)
        }
        if ("Revision" in habits && cur.plusMinutes(30).isBefore(sStart)) {
            acts += RoutineActivity(title = "Quick Revision", description = "Review key formulas & notes.", category = RoutineCategory.STUDY, startTime = cur.format(fmt), endTime = cur.plusMinutes(30).format(fmt), sortOrder = order++)
        }
        acts += RoutineActivity(title = "School Classes", description = "ICSE Class 10 schedule.", category = RoutineCategory.SCHOOL, startTime = sStart.format(fmt), endTime = sEnd.format(fmt), daysOfWeekCsv = "1,2,3,4,5,6", sortOrder = order++)

        val restEnd = sEnd.plusMinutes(45)
        if ("Breaks" in habits) acts += RoutineActivity(title = "Lunch & Recharge", description = "Screen-free rest.", category = RoutineCategory.BREAK, startTime = sEnd.format(fmt), endTime = restEnd.format(fmt), sortOrder = order++)
        val b1Dur = (dailyStudyMinutes / 2).coerceIn(45, 120).toLong()
        val b1End = restEnd.plusMinutes(b1Dur)
        if (b1End.isBefore(sleep.minusMinutes(90))) acts += RoutineActivity(title = "Deep Study Block 1", description = "Core numerical/conceptual practice.", category = RoutineCategory.STUDY, startTime = restEnd.format(fmt), endTime = b1End.format(fmt), sortOrder = order++)
        val b2Start = if ("Breaks" in habits) b1End.plusMinutes(20) else b1End.plusMinutes(10)
        if ("Breaks" in habits && b2Start.isBefore(sleep.minusMinutes(60))) acts += RoutineActivity(title = "Evening Break", description = "Walk & hydrate.", category = RoutineCategory.BREAK, startTime = b1End.format(fmt), endTime = b2Start.format(fmt), sortOrder = order++)
        val b2End = b2Start.plusMinutes((dailyStudyMinutes - b1Dur.toInt()).coerceIn(45, 120).toLong())
        if (b2End.isBefore(sleep.minusMinutes(30))) acts += RoutineActivity(title = "Deep Study Block 2", description = "Active recall & mock questions.", category = RoutineCategory.STUDY, startTime = b2Start.format(fmt), endTime = b2End.format(fmt), sortOrder = order++)
        if ("Hydration" in habits) {
            acts += RoutineActivity(title = "Hydration Check-In", description = "Drink water.", category = RoutineCategory.WATER, startTime = "17:00", endTime = "17:05", sortOrder = order++)
            rems += Reminder(title = "Drink Water & Stretch", timeText = "17:00", dateIso = today, source = "Routine")
        }
        acts += RoutineActivity(title = "Wind Down & Sleep", description = "Restorative sleep.", category = RoutineCategory.SLEEP, startTime = sleep.format(fmt), endTime = sleep.plusMinutes(15).format(fmt), sortOrder = order)
        rems += Reminder(title = "Evening Study Check-in", timeText = restEnd.format(fmt), dateIso = today, source = "Routine")
        return acts to rems
    }

    private fun parse(raw: String, fallback: LocalTime) = runCatching { LocalTime.parse(raw.trim(), fmt) }.getOrDefault(fallback)
}

class LifeOsRepository(private val db: AppDatabase, private val prefs: UserPreferencesManager) {
    val preferencesFlow: Flow<AppPreferences> = prefs.preferencesFlow
    val userProfileFlow: Flow<UserProfile?> = db.userProfileDao().observeProfile()
    val routineFlow: Flow<List<RoutineActivity>> = db.routineDao().observeAll()
    val subjectsFlow: Flow<List<StudySubject>> = db.studyDao().observeSubjects()
    val chaptersFlow: Flow<List<StudyChapter>> = db.studyDao().observeAllChapters()
    val studySessionsFlow: Flow<List<StudySession>> = db.studyDao().observeAllStudySessions()
    val mockTestsFlow: Flow<List<MockTestRecord>> = db.studyDao().observeAllMockTests()
    val focusSessionsFlow: Flow<List<FocusSession>> = db.focusDao().observeAllSessions()
    val remindersFlow: Flow<List<Reminder>> = db.reminderDao().observeAll()
    val tasksFlow: Flow<List<Task>> = db.taskDao().observeAll()
    val jinMessagesFlow: Flow<List<JinMessage>> = db.jinMessageDao().observeConversation()

    suspend fun completeOnboarding(name: String, wakeTime: String, sleepTime: String, schoolStart: String, schoolEnd: String,
                                   dailyStudyMinutes: Int, examDateIso: String, selectedSubjects: Set<String>, habits: Set<String>) {
        val profile = UserProfile(1, name.trim().ifEmpty { "Scholar" }, wakeTime, sleepTime, schoolStart, schoolEnd, true, dailyStudyMinutes, examDateIso, habits.joinToString(","))
        db.userProfileDao().upsert(profile)
        db.routineDao().deleteAll()
        val (acts, rems) = RoutineGenerator.generateFromOnboarding(wakeTime, schoolStart, schoolEnd, sleepTime, dailyStudyMinutes, habits)
        db.routineDao().insertAll(acts); db.reminderDao().insertAll(rems)
        if (db.studyDao().getSubjectsOnce().isEmpty()) {
            db.studyDao().insertSubjects(RoutineGenerator.buildDefaultSubjects(selectedSubjects))
            db.studyDao().insertChapters(RoutineGenerator.buildEditableStarterChapters(db.studyDao().getSubjectsOnce()))
        }
        db.jinMessageDao().insert(JinMessage(sender = MessageSender.JIN, content = "Welcome to LIFE OS, ${profile.name}. Your routine and ICSE 2027 planner are ready!"))
        prefs.setWaterRemindersEnabled("Hydration" in habits)
        prefs.setOnboardingCompleted(true)
    }

    suspend fun toggleRoutineActivityToday(a: RoutineActivity) {
        val today = LocalDate.now().toString()
        db.routineDao().update(a.copy(lastCompletedDateIso = if (a.lastCompletedDateIso == today) null else today))
    }
    suspend fun upsertRoutineActivity(a: RoutineActivity) { if (a.id == 0L) db.routineDao().insert(a) else db.routineDao().update(a) }
    suspend fun deleteRoutineActivity(a: RoutineActivity) = db.routineDao().delete(a)
    suspend fun upsertSubject(s: StudySubject) = db.studyDao().updateSubject(s)
    suspend fun upsertChapter(c: StudyChapter) { if (c.id == 0L) db.studyDao().insertChapter(c) else db.studyDao().updateChapter(c) }
    suspend fun deleteChapter(c: StudyChapter) = db.studyDao().deleteChapter(c)
    suspend fun logStudySession(s: StudySession) = db.studyDao().insertStudySession(s)
    suspend fun addMockTest(r: MockTestRecord) = db.studyDao().insertMockTest(r)
    suspend fun deleteMockTest(r: MockTestRecord) = db.studyDao().deleteMockTest(r)
    suspend fun logFocusSession(s: FocusSession) = db.focusDao().insert(s)
    suspend fun addReminder(r: Reminder): Long = db.reminderDao().insert(r)
    suspend fun updateReminder(r: Reminder) = db.reminderDao().update(r)
    suspend fun deleteReminder(r: Reminder) = db.reminderDao().delete(r)
    suspend fun upsertTask(t: Task) { if (t.id == 0L) db.taskDao().insert(t) else db.taskDao().update(t) }
    suspend fun deleteTask(t: Task) = db.taskDao().delete(t)
    suspend fun saveJinMessage(m: JinMessage) = db.jinMessageDao().insert(m)
    suspend fun clearJinHistory() = db.jinMessageDao().clearConversation()

    suspend fun queryOnlineJinBackend(req: JinChatRequest): Result<String> {
        val p = prefs.preferencesFlow.first()
        if (!p.onlineAiEnabled || p.backendBaseUrl.isBlank()) return Result.failure(IllegalStateException("Online backend not configured."))
        return runCatching {
            val bearer = p.backendAuthToken.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
            val resp = JinApiService.create(p.backendBaseUrl).sendPrompt(bearer, req)
            if (resp.isSuccessful) resp.body()?.reply ?: "Empty reply." else error("HTTP ${resp.code()}")
        }
    }

    suspend fun updateDarkTheme(v: Boolean) = prefs.setDarkThemeEnabled(v)
    suspend fun updateRoutineNotifications(v: Boolean) = prefs.setRoutineNotificationsEnabled(v)
    suspend fun updateWaterReminders(v: Boolean) = prefs.setWaterRemindersEnabled(v)
    suspend fun updateVoiceTts(v: Boolean) = prefs.setVoiceTtsEnabled(v)
    suspend fun updateVoiceParams(r: Float, pt: Float) = prefs.setVoiceParameters(r, pt)
    suspend fun updateLanguage(c: String) = prefs.setLanguageCode(c)
    suspend fun updateBackendConfig(u: String, t: String, e: Boolean) = prefs.setBackendConfiguration(u, t, e)
    suspend fun deleteAllUserData() {
        db.userProfileDao().deleteAll(); db.routineDao().deleteAll(); db.studyDao().deleteAllSubjects()
        db.focusDao().deleteAll(); db.reminderDao().deleteAll(); db.taskDao().deleteAll()
        db.jinMessageDao().clearConversation(); prefs.clearAll()
    }
}
