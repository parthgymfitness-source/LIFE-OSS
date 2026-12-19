package com.lifeos.jin.services

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.lifeos.jin.LifeOsApplication
import com.lifeos.jin.MainActivity
import com.lifeos.jin.data.FocusModeType
import com.lifeos.jin.data.FocusSession
import com.lifeos.jin.data.Reminder
import com.lifeos.jin.data.RoutineActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class NotificationHelper(private val context: Context) {
    companion object {
        const val CHANNEL_ROUTINE = "lifeos_routine_channel"
        const val CHANNEL_HYDRATION = "lifeos_hydration_channel"
        const val CHANNEL_REMINDERS = "lifeos_reminders_channel"
        const val CHANNEL_FOCUS = "lifeos_focus_channel"
    }

    fun createNotificationChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_ROUTINE, "Routine & Schedule", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CHANNEL_HYDRATION, "Hydration & Breaks", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(CHANNEL_REMINDERS, "JIN & Task Reminders", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CHANNEL_FOCUS, "Focus Pomodoro Timer", NotificationManager.IMPORTANCE_LOW)
            )
        )
    }

    fun hasNotificationPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true

    fun showNotification(notificationId: Int, channelId: String, title: String, message: String) {
        if (!hasNotificationPermission()) return
        val intent = Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
        val pi = PendingIntent.getActivity(context, notificationId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId, notif) }
    }
}

class RoutineReminderWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as LifeOsApplication
        val prefs = app.container.repository.preferencesFlow.first()
        val type = inputData.getString(KEY_TYPE) ?: TYPE_ROUTINE
        if (type == TYPE_ROUTINE && !prefs.routineNotificationsEnabled) return Result.success()
        if (type == TYPE_HYDRATION && !prefs.waterRemindersEnabled) return Result.success()

        val channel = when (type) {
            TYPE_HYDRATION -> NotificationHelper.CHANNEL_HYDRATION
            TYPE_REMINDER -> NotificationHelper.CHANNEL_REMINDERS
            else -> NotificationHelper.CHANNEL_ROUTINE
        }
        app.container.notificationHelper.createNotificationChannels()
        app.container.notificationHelper.showNotification(
            inputData.getInt(KEY_ID, (System.currentTimeMillis() % 100000).toInt()),
            channel,
            inputData.getString(KEY_TITLE) ?: "LIFE OS Reminder",
            inputData.getString(KEY_MSG) ?: "Time for your scheduled activity."
        )
        return Result.success()
    }

    companion object {
        const val KEY_TITLE = "title"; const val KEY_MSG = "message"; const val KEY_TYPE = "type"; const val KEY_ID = "notif_id"
        const val TYPE_ROUTINE = "routine"; const val TYPE_HYDRATION = "hydration"; const val TYPE_REMINDER = "reminder"
    }
}

class ReminderScheduler(context: Context) {
    private val wm = WorkManager.getInstance(context.applicationContext)
    private val fmt = DateTimeFormatter.ofPattern("HH:mm")

    fun scheduleActivityNotification(a: RoutineActivity) {
        val name = "routine_activity_${a.id}"
        if (!a.reminderEnabled) { wm.cancelUniqueWork(name); return }
        val time = runCatching { LocalTime.parse(a.startTime, fmt) }.getOrNull() ?: return
        val now = LocalDateTime.now()
        var target = LocalDateTime.of(now.toLocalDate(), time)
        if (!target.isAfter(now)) target = target.plusDays(1)
        val delayMin = Duration.between(now, target).toMinutes().coerceAtLeast(1)
        val req = OneTimeWorkRequestBuilder<RoutineReminderWorker>()
            .setInitialDelay(delayMin, TimeUnit.MINUTES)
            .setInputData(Data.Builder().putString(RoutineReminderWorker.KEY_TITLE, a.title)
                .putString(RoutineReminderWorker.KEY_MSG, "${a.startTime} – ${a.endTime} · ${a.category.label}")
                .putString(RoutineReminderWorker.KEY_TYPE, RoutineReminderWorker.TYPE_ROUTINE)
                .putInt(RoutineReminderWorker.KEY_ID, (10_000 + a.id).toInt()).build())
            .build()
        wm.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, req)
    }

    fun cancelActivityNotification(id: Long) { wm.cancelUniqueWork("routine_activity_$id") }

    fun scheduleReminder(r: Reminder) {
        val name = "reminder_${r.id}"
        if (!r.isEnabled || r.isCompleted) { wm.cancelUniqueWork(name); return }
        val date = runCatching { LocalDate.parse(r.dateIso) }.getOrDefault(LocalDate.now())
        val time = runCatching { LocalTime.parse(r.timeText, fmt) }.getOrNull() ?: return
        val delaySec = Duration.between(LocalDateTime.now(), LocalDateTime.of(date, time)).seconds.coerceAtLeast(5)
        val req = OneTimeWorkRequestBuilder<RoutineReminderWorker>()
            .setInitialDelay(delaySec, TimeUnit.SECONDS)
            .setInputData(Data.Builder().putString(RoutineReminderWorker.KEY_TITLE, "Reminder: ${r.title}")
                .putString(RoutineReminderWorker.KEY_MSG, "Scheduled for ${r.timeText}")
                .putString(RoutineReminderWorker.KEY_TYPE, RoutineReminderWorker.TYPE_REMINDER)
                .putInt(RoutineReminderWorker.KEY_ID, (20_000 + r.id).toInt()).build())
            .build()
        wm.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, req)
    }

    fun cancelReminder(id: Long) { wm.cancelUniqueWork("reminder_$id") }

    fun setPeriodicHydrationReminders(enabled: Boolean) {
        val name = "lifeos_hydration_periodic"
        if (!enabled) { wm.cancelUniqueWork(name); return }
        val req = PeriodicWorkRequestBuilder<RoutineReminderWorker>(2, TimeUnit.HOURS)
            .setInitialDelay(2, TimeUnit.HOURS)
            .setInputData(Data.Builder().putString(RoutineReminderWorker.KEY_TITLE, "Hydration & Posture Check")
                .putString(RoutineReminderWorker.KEY_MSG, "Drink a glass of water and relax your eyes.")
                .putString(RoutineReminderWorker.KEY_TYPE, RoutineReminderWorker.TYPE_HYDRATION)
                .putInt(RoutineReminderWorker.KEY_ID, 30_001).build())
            .build()
        wm.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun scheduleQuickBreakReminder(afterMinutes: Long = 45L) {
        val req = OneTimeWorkRequestBuilder<RoutineReminderWorker>()
            .setInitialDelay(afterMinutes.coerceAtLeast(1), TimeUnit.MINUTES)
            .setInputData(Data.Builder().putString(RoutineReminderWorker.KEY_TITLE, "Time for a Break")
                .putString(RoutineReminderWorker.KEY_MSG, "Stand up, stretch, and hydrate for 5 minutes.")
                .putString(RoutineReminderWorker.KEY_TYPE, RoutineReminderWorker.TYPE_HYDRATION)
                .putInt(RoutineReminderWorker.KEY_ID, 30_002).build())
            .build()
        wm.enqueueUniqueWork("lifeos_quick_break", ExistingWorkPolicy.REPLACE, req)
    }
}

data class FocusTimerState(
    val mode: FocusModeType = FocusModeType.POMODORO_25,
    val label: String = "Deep Study",
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val hasActiveSession: Boolean = false
)

object FocusTimerController {
    private val _state = MutableStateFlow(FocusTimerState())
    val state: StateFlow<FocusTimerState> = _state.asStateFlow()
    internal fun update(fn: (FocusTimerState) -> FocusTimerState) { _state.update(fn) }

    fun selectPreset(mode: FocusModeType, customMinutes: Int = mode.defaultMinutes, label: String = mode.label) {
        if (_state.value.hasActiveSession) return
        val secs = customMinutes.coerceIn(1, 180) * 60
        _state.value = FocusTimerState(mode, label.ifBlank { mode.label }, secs, secs, false, false)
    }

    fun start(context: Context, mode: FocusModeType, minutes: Int, label: String) {
        val intent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_START
            putExtra(FocusTimerService.EXTRA_MODE, mode.name)
            putExtra(FocusTimerService.EXTRA_MINUTES, minutes.coerceIn(1, 180))
            putExtra(FocusTimerService.EXTRA_LABEL, label)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun pause(context: Context) = context.startService(Intent(context, FocusTimerService::class.java).apply { action = FocusTimerService.ACTION_PAUSE })
    fun resume(context: Context) = context.startService(Intent(context, FocusTimerService::class.java).apply { action = FocusTimerService.ACTION_RESUME })
    fun reset(context: Context) = context.startService(Intent(context, FocusTimerService::class.java).apply { action = FocusTimerService.ACTION_RESET })
}

class FocusTimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        (application as LifeOsApplication).container.notificationHelper.createNotificationChannels()
        when (intent?.action) {
            ACTION_START -> {
                val mode = runCatching { FocusModeType.valueOf(intent.getStringExtra(EXTRA_MODE) ?: "") }.getOrDefault(FocusModeType.POMODORO_25)
                val mins = intent.getIntExtra(EXTRA_MINUTES, mode.defaultMinutes).coerceIn(1, 180)
                val label = intent.getStringExtra(EXTRA_LABEL)?.takeIf { it.isNotBlank() } ?: mode.label
                val total = mins * 60
                FocusTimerController.update { FocusTimerState(mode, label, total, total, true, true) }
                startForeground(NOTIF_ID, buildNotif(FocusTimerController.state.value))
                startTicker()
            }
            ACTION_PAUSE -> { tickerJob?.cancel(); FocusTimerController.update { it.copy(isRunning = false) }; updateNotif() }
            ACTION_RESUME -> if (FocusTimerController.state.value.hasActiveSession && !FocusTimerController.state.value.isRunning) {
                FocusTimerController.update { it.copy(isRunning = true) }; startTicker()
            }
            ACTION_RESET -> {
                tickerJob?.cancel()
                val cur = FocusTimerController.state.value
                val elapsed = (cur.totalSeconds - cur.remainingSeconds) / 60
                if (cur.hasActiveSession && elapsed >= 1) persist(cur, elapsed, false)
                FocusTimerController.update { it.copy(remainingSeconds = it.totalSeconds, isRunning = false, hasActiveSession = false) }
                stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (FocusTimerController.state.value.isRunning && FocusTimerController.state.value.remainingSeconds > 0) {
                delay(1_000)
                FocusTimerController.update { it.copy(remainingSeconds = (it.remainingSeconds - 1).coerceAtLeast(0)) }
                updateNotif()
            }
            val done = FocusTimerController.state.value
            if (done.isRunning && done.remainingSeconds == 0) {
                val planned = (done.totalSeconds / 60).coerceAtLeast(1)
                persist(done, planned, true)
                (application as LifeOsApplication).container.notificationHelper.showNotification(
                    NOTIF_ID + 1, NotificationHelper.CHANNEL_ROUTINE, "${done.mode.label} Complete!", "Completed ${done.label} ($planned min)."
                )
                FocusTimerController.update { it.copy(remainingSeconds = it.totalSeconds, isRunning = false, hasActiveSession = false) }
                stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
            }
        }
    }

    private fun persist(s: FocusTimerState, mins: Int, completed: Boolean) {
        val app = application as LifeOsApplication
        scope.launch(Dispatchers.IO) {
            app.container.repository.logFocusSession(FocusSession(label = s.label, modeType = s.mode, plannedMinutes = (s.totalSeconds / 60).coerceAtLeast(1), completedMinutes = mins, wasCompleted = completed, dateIso = LocalDate.now().toString()))
        }
    }

    private fun updateNotif() {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_ID, buildNotif(FocusTimerController.state.value))
    }

    private fun buildNotif(s: FocusTimerState): Notification {
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, NotificationHelper.CHANNEL_FOCUS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("${s.label} · %02d:%02d".format(s.remainingSeconds / 60, s.remainingSeconds % 60))
            .setContentText(if (s.isRunning) "Focusing (${s.mode.label})" else "Paused")
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(pi).build()
    }

    override fun onDestroy() { tickerJob?.cancel(); scope.cancel(); super.onDestroy() }

    companion object {
        const val ACTION_START = "com.lifeos.jin.focus.START"; const val ACTION_PAUSE = "com.lifeos.jin.focus.PAUSE"
        const val ACTION_RESUME = "com.lifeos.jin.focus.RESUME"; const val ACTION_RESET = "com.lifeos.jin.focus.RESET"
        const val EXTRA_MODE = "extra_mode"; const val EXTRA_MINUTES = "extra_minutes"; const val EXTRA_LABEL = "extra_label"
        private const val NOTIF_ID = 41001
    }
}

class DeviceController(private val context: Context) {
    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun setFlashlight(turnOn: Boolean): Result<String> {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH))
            return Result.failure(IllegalStateException("Device has no camera flash."))
        return runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
                ?: error("No torch hardware found.")
            cm.setTorchMode(id, turnOn)
            if (turnOn) "Flashlight turned on." else "Flashlight turned off."
        }
    }

    fun openYouTube(): Result<String> = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        if (intent != null) { context.startActivity(intent); "Opening YouTube." }
        else { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }); "Opening YouTube in browser." }
    }
}

interface WakeWordEngine {
    val engineName: String
    fun stripWakePhrase(transcript: String): String
}

class ForegroundTranscriptWakeWordManager : WakeWordEngine {
    override val engineName = "Foreground Speech Engine (Tap Mic · Say 'Hey Jin ...')"
    override fun stripWakePhrase(transcript: String): String =
        transcript.trim().replace(Regex("^(hey|hi|ok)\\s+jin[,:\\s]*", RegexOption.IGNORE_CASE), "").trim()
}

class SpeechVoiceManager(private val context: Context) : TextToSpeech.OnInitListener {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ttsReady = false; private var lang = "en-US"; private var rate = 1.0f; private var pitch = 1.0f

    override fun onInit(status: Int) { ttsReady = status == TextToSpeech.SUCCESS; if (ttsReady) applyVoiceConfig(lang, rate, pitch) }

    fun applyVoiceConfig(languageTag: String, speechRate: Float, voicePitch: Float) {
        lang = languageTag; rate = speechRate.coerceIn(0.6f, 1.6f); pitch = voicePitch.coerceIn(0.7f, 1.4f)
        if (ttsReady) {
            val res = tts?.setLanguage(Locale.forLanguageTag(lang))
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) tts?.setLanguage(Locale.US)
            tts?.setSpeechRate(rate); tts?.setPitch(pitch)
        }
    }

    fun speak(text: String) { if (ttsReady && text.isNotBlank()) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jin_${System.currentTimeMillis()}") }
    fun stopSpeaking() { tts?.stop() }

    fun startListening(onStart: () -> Unit, onPartial: (String) -> Unit, onFinal: (String) -> Unit, onError: (String) -> Unit) {
        handler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) { onError("Speech recognition unavailable on this device."); return@post }
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(p: Bundle?) = onStart()
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(v: Float) {}
                    override fun onBufferReceived(b: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(err: Int) = onError(when (err) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        else -> "Voice error ($err)."
                    })
                    override fun onResults(r: Bundle?) {
                        val txt = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (txt.isNotBlank()) onFinal(txt) else onError("No speech recognized.")
                    }
                    override fun onPartialResults(p: Bundle?) { p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onPartial) }
                    override fun onEvent(t: Int, p: Bundle?) {}
                })
            }
            recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            })
        }
    }

    fun stopListening() { handler.post { recognizer?.stopListening() } }
}

sealed interface ParsedJinCommand {
    data object WhatTimeIsIt : ParsedJinCommand
    data object OpenStudyPlanner : ParsedJinCommand
    data object StartFocusMode : ParsedJinCommand
    data object ReadNextTask : ParsedJinCommand
    data object WhatToStudyToday : ParsedJinCommand
    data class SetReminder(val title: String, val timeText: String) : ParsedJinCommand
    data object OpenYouTube : ParsedJinCommand
    data class SetFlashlight(val turnOn: Boolean) : ParsedJinCommand
    data class Unmatched(val cleanedQuery: String) : ParsedJinCommand
}

class OfflineCommandParser(private val wakeWordEngine: WakeWordEngine) {
    fun parse(rawInput: String): ParsedJinCommand {
        val cleaned = wakeWordEngine.stripWakePhrase(rawInput)
        val lower = cleaned.lowercase().trim()
        return when {
            lower.contains("what time") || lower == "time" -> ParsedJinCommand.WhatTimeIsIt
            lower.contains("study planner") || lower.contains("open study") -> ParsedJinCommand.OpenStudyPlanner
            lower.contains("start focus") || lower.contains("focus mode") || lower.contains("pomodoro") -> ParsedJinCommand.StartFocusMode
            lower.contains("next task") || lower.contains("next activity") -> ParsedJinCommand.ReadNextTask
            lower.contains("what should i study") || lower.contains("study today") -> ParsedJinCommand.WhatToStudyToday
            lower.contains("set a reminder") || lower.startsWith("remind me") || lower.contains("add reminder") -> parseReminder(cleaned)
            lower.contains("open youtube") -> ParsedJinCommand.OpenYouTube
            lower.contains("turn on flashlight") || lower.contains("flashlight on") -> ParsedJinCommand.SetFlashlight(true)
            lower.contains("turn off flashlight") || lower.contains("flashlight off") -> ParsedJinCommand.SetFlashlight(false)
            else -> ParsedJinCommand.Unmatched(cleaned)
        }
    }

    private fun parseReminder(text: String): ParsedJinCommand.SetReminder {
        val match = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""", RegexOption.IGNORE_CASE).find(text)
        val timeText = if (match != null) {
            var h = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: 18
            val m = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
            val amPm = match.groupValues[3].lowercase()
            if (amPm == "pm" && h in 1..11) h += 12
            if (amPm == "am" && h == 12) h = 0
            "%02d:%02d".format(h, m)
        } else LocalTime.now().plusHours(1).format(DateTimeFormatter.ofPattern("HH:mm"))
        val title = text.replace(Regex("^(set a reminder( to| for)?|remind me( to)?|add reminder( to| for)?)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+at\\s+\\d{1,2}(?::\\d{2})?\\s*(am|pm)?", RegexOption.IGNORE_CASE), "").trim().ifBlank { "Scheduled Reminder" }
        return ParsedJinCommand.SetReminder(title, timeText)
    }
}
