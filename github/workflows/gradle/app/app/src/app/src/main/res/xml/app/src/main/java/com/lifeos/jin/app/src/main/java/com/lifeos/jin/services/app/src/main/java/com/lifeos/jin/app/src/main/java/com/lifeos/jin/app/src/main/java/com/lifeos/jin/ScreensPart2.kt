package com.lifeos.jin

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.jin.data.FocusModeType
import com.lifeos.jin.data.MessageSender

@Composable
fun FocusScreen(viewModel: FocusViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val timer = state.timer
    val progress = if (timer.totalSeconds > 0) timer.remainingSeconds.toFloat() / timer.totalSeconds else 1f

    LazyColumn(Modifier.fillMaxSize().background(ObsidianBackground), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Focus Pomodoro OS", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Foreground timer survives background & screen rotation", style = MaterialTheme.typography.bodyMedium)
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusModeType.entries.forEach { m ->
                    FilterChip(selected = timer.mode == m, enabled = !timer.hasActiveSession, onClick = { viewModel.selectMode(m) }, label = { Text(m.label) })
                }
            }
        }
        item {
            GlassCard(accentBorder = true) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(186.dp)) {
                            drawArc(SlateCardSurface, -90f, 360f, false, style = Stroke(16.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(Brush.sweepGradient(listOf(PurpleAccent, BlueAccent, PurpleAccent)), -90f, 360f * progress, false, style = Stroke(16.dp.toPx(), cap = StrokeCap.Round))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("%02d:%02d".format(timer.remainingSeconds / 60, timer.remainingSeconds % 60), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(timer.mode.label, color = BlueAccent, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(state.sessionLabel, viewModel::updateLabel, enabled = !timer.hasActiveSession, label = { Text("Focus Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (timer.mode == FocusModeType.CUSTOM && !timer.hasActiveSession) {
                        Spacer(Modifier.height(8.dp))
                        Text("Custom: ${state.customMinutes} min", style = MaterialTheme.typography.bodyMedium)
                        Slider(state.customMinutes.toFloat(), { viewModel.updateCustom(it.toInt()) }, valueRange = 5f..120f)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { when { !timer.hasActiveSession -> viewModel.start(ctx); timer.isRunning -> viewModel.pause(ctx); else -> viewModel.resume(ctx) } },
                            modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent)
                        ) {
                            Icon(if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(6.dp))
                            Text(when { !timer.hasActiveSession -> "Start"; timer.isRunning -> "Pause"; else -> "Resume" })
                        }
                        OutlinedButton({ viewModel.reset(ctx) }, Modifier.height(50.dp), shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Refresh, "Reset"); Spacer(Modifier.width(4.dp)); Text("Reset")
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientMetricBadge("Today Focus", "${state.todayFocusMinutes}m (${state.todaySessionsCount})", Icons.Rounded.Timer, Modifier.weight(1f))
                GradientMetricBadge("Total Focus", "${state.totalFocusMinutes / 60}h ${state.totalFocusMinutes % 60}m", Icons.Rounded.CheckCircle, Modifier.weight(1f))
            }
        }
        item { Text("Focus History", style = MaterialTheme.typography.titleMedium) }
        items(state.history, key = { it.id }) { s ->
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(s.label, style = MaterialTheme.typography.titleMedium)
                        Text("${s.dateIso} · ${s.modeType.label} · ${s.completedMinutes}/${s.plannedMinutes}m", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(if (s.wasCompleted) "DONE" else "PARTIAL", color = if (s.wasCompleted) EmeraldSuccess else BlueAccent, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun JinScreen(viewModel: JinViewModel, onNavigate: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) viewModel.startVoice(ctx) }

    LaunchedEffect(Unit) { viewModel.navEvents.collect { if (it is JinNavEvent.Go) onNavigate(it.route) } }
    LaunchedEffect(state.messages.size) { if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex) }

    val chips = listOf("What time is it?", "What should I study today?", "Read my next task", "Start focus mode", "Open my study planner", "Set a reminder at 6 PM", "Open YouTube", "Turn on flashlight")

    Column(Modifier.fillMaxSize().background(ObsidianBackground).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = PurpleAccent); Spacer(Modifier.width(8.dp))
                Column {
                    Text("JIN AI Assistant", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(if (state.onlineAiEnabled) "Online AI + Offline" else "Offline Commands Ready", color = CyanGlow, style = MaterialTheme.typography.labelMedium)
                }
            }
            IconButton(viewModel::clearHistory) { Icon(Icons.Rounded.DeleteSweep, "Clear", tint = RoseAlert) }
        }
        Text(state.wakeStatus, style = MaterialTheme.typography.bodyMedium)
        state.voiceStatus?.let {
            Spacer(Modifier.height(6.dp))
            GlassCard(onClick = viewModel::clearStatus, accentBorder = true) { Text(it, color = RoseAlert, style = MaterialTheme.typography.bodyMedium) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            chips.forEach { cmd -> AssistChip({ viewModel.sendPrompt(cmd, ctx) }, { Text(cmd) }) }
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.messages, key = { it.id }) { m ->
                val isUser = m.sender == MessageSender.USER
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
                    Surface(Modifier.widthIn(max = 300.dp), shape = RoundedCornerShape(18.dp), color = if (isUser) PurpleAccent.copy(0.28f) else SlateCardSurface) {
                        Column(Modifier.padding(12.dp)) {
                            Text(if (isUser) "You" else if (m.isOfflineHandled) "JIN (Local)" else "JIN (Cloud)", color = if (isUser) CyanGlow else BlueAccent, style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(m.content, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
        if (state.liveTranscript.isNotBlank()) Text("Heard: ${state.liveTranscript}", color = CyanGlow, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(input, { input = it }, placeholder = { Text("Ask JIN or 'Hey Jin...'") }, singleLine = true, modifier = Modifier.weight(1f))
            IconButton({ val q = input; input = ""; viewModel.sendPrompt(q, ctx) }, Modifier.size(48.dp).clip(CircleShape).background(BlueAccent)) {
                Icon(Icons.Rounded.Send, "Send", tint = Color.White)
            }
            Box(Modifier.size(52.dp).clip(CircleShape).background(Brush.linearGradient(if (state.isListening) listOf(RoseAlert, PurpleAccent) else listOf(PurpleAccent, BlueAccent))), contentAlignment = Alignment.Center) {
                IconButton({ if (state.isListening) viewModel.stopVoice() else micPerm.launch(Manifest.permission.RECORD_AUDIO) }) {
                    Icon(if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic, "Voice", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize().background(ObsidianBackground), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White) }
                Column {
                    Text("Performance Analytics", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("7-day study, streaks & syllabus progress", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientMetricBadge("Streak", "${state.streak} days", Icons.Rounded.LocalFireDepartment, Modifier.weight(1f))
                GradientMetricBadge("7-Day Study", "${state.weeklyMins / 60}h ${state.weeklyMins % 60}m", Icons.Rounded.Schedule, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientMetricBadge("Focus Sprints", "${state.focusCount}", Icons.Rounded.Timer, Modifier.weight(1f))
                GradientMetricBadge("Revisions", "${state.revisions}x", Icons.Rounded.Refresh, Modifier.weight(1f))
            }
        }
        item {
            GlassCard(accentBorder = true) {
                Text("Weekly Study & Focus Chart (Min/Day)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                val maxVal = (state.bars.maxOfOrNull { it.totalMinutes } ?: 60).coerceAtLeast(30).toFloat()
                Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                    val count = state.bars.size.coerceAtLeast(1); val slot = size.width / count; val bw = slot * 0.5f
                    state.bars.forEachIndexed { i, b ->
                        val h = size.height * (b.totalMinutes / maxVal).coerceIn(0.05f, 1f)
                        drawRoundRect(Brush.verticalGradient(listOf(PurpleAccent, BlueAccent)), Offset(i * slot + (slot - bw) / 2f, size.height - h), Size(bw, h), CornerRadius(10f, 10f))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) { state.bars.forEach { Text(it.dayLabel, style = MaterialTheme.typography.labelMedium) } }
            }
        }
        item {
            GlassCard {
                Text("Today's Routine: ${state.routinePctToday}%", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                AnimatedNeonProgressBar(state.routinePctToday / 100f, PurpleAccent)
            }
        }
        items(state.subjects, key = { it.name }) { s ->
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(s.name, style = MaterialTheme.typography.titleMedium); Text("${s.completed}/${s.total}", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp))
                AnimatedNeonProgressBar(if (s.total > 0) s.completed.toFloat() / s.total else 0f, Color(s.colorHex))
            }
        }
    }
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit, onDataDeleted: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val status by viewModel.statusMessage.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var url by remember { mutableStateOf("") }; var token by remember { mutableStateOf("") }
    var online by remember { mutableStateOf(false) }; var showDel by remember { mutableStateOf(false) }

    LaunchedEffect(prefs.backendBaseUrl, prefs.backendAuthToken, prefs.onlineAiEnabled) {
        url = prefs.backendBaseUrl; token = prefs.backendAuthToken; online = prefs.onlineAiEnabled
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    val hasMic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED else true

    LazyColumn(Modifier.fillMaxSize().background(ObsidianBackground), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White) }
                Text("LIFE OS Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }
        status?.let { item { GlassCard(onClick = viewModel::clearMsg, accentBorder = true) { Text(it, color = CyanGlow) } } }
        item {
            GlassCard {
                Text("Appearance & Notifications", style = MaterialTheme.typography.titleMedium)
                ToggleRow("Futuristic Dark Theme", prefs.darkThemeEnabled, viewModel::setDarkTheme)
                ToggleRow("Routine Alerts", prefs.routineNotificationsEnabled, viewModel::setRoutineNotifs)
                ToggleRow("Water Reminders (2h)", prefs.waterRemindersEnabled, viewModel::setWaterReminders)
            }
        }
        item {
            GlassCard {
                Text("JIN Voice & Language", style = MaterialTheme.typography.titleMedium)
                ToggleRow("Spoken TTS Replies", prefs.voiceTtsEnabled, viewModel::setVoiceTts)
                Text("Rate: ${"%.2f".format(prefs.ttsSpeechRate)}x", style = MaterialTheme.typography.bodyMedium)
                Slider(prefs.ttsSpeechRate, { viewModel.setVoiceParams(it, prefs.ttsPitch) }, valueRange = 0.6f..1.5f)
                Text("Pitch: ${"%.2f".format(prefs.ttsPitch)}x", style = MaterialTheme.typography.bodyMedium)
                Slider(prefs.ttsPitch, { viewModel.setVoiceParams(prefs.ttsSpeechRate, it) }, valueRange = 0.7f..1.3f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("en-US" to "US", "en-IN" to "IN", "en-GB" to "UK").forEach { (c, l) -> FilterChip(prefs.languageCode == c, { viewModel.setLang(c) }, { Text(l) }) }
                }
            }
        }
        item {
            GlassCard {
                Text("Online AI Backend (Zero Hardcoded Keys)", style = MaterialTheme.typography.titleMedium)
                ToggleRow("Enable Online Backend", online) { online = it }
                OutlinedTextField(url, { url = it }, label = { Text("HTTPS Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(token, { token = it }, label = { Text("Optional Bearer Token") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button({ viewModel.saveBackend(url, token, online) }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = BlueAccent)) { Text("Save Backend Settings") }
            }
        }
        item {
            GlassCard {
                Text("Permissions & Data", style = MaterialTheme.typography.titleMedium)
                Text("Mic: ${if (hasMic) "Granted" else "Denied"} · Notifications: ${if (hasNotif) "Granted" else "Denied"}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({
                        val ps = buildList { add(Manifest.permission.RECORD_AUDIO); if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS) }.toTypedArray()
                        permLauncher.launch(ps)
                    }, Modifier.weight(1f)) { Text("Request") }
                    OutlinedButton({ ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { data = Uri.fromParts("package", ctx.packageName, null) }) }, Modifier.weight(1f)) { Text("App Info") }
                }
                Spacer(Modifier.height(8.dp))
                Button({ viewModel.exportData(ctx) }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent)) { Text("Export Data (JSON)") }
                Spacer(Modifier.height(6.dp))
                OutlinedButton({ showDel = true }, Modifier.fillMaxWidth()) { Text("Delete All User Data", color = RoseAlert) }
            }
        }
    }
    if (showDel) {
        AlertDialog(
            onDismissRequest = { showDel = false }, title = { Text("Delete All Data?") },
            text = { Text("This clears profile, routine, ICSE progress, focus logs & JIN history.") },
            confirmButton = { Button({ showDel = false; viewModel.deleteAll(onDataDeleted) }, colors = ButtonDefaults.buttonColors(containerColor = RoseAlert)) { Text("Delete") } },
            dismissButton = { TextButton({ showDel = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge); Switch(checked, onChange)
    }
}
