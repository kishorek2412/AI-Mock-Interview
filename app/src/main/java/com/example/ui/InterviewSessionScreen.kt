package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sensors.CameraPresenceAnalyzer
import com.example.sensors.SpeechEngine
import com.example.sensors.TtsVoiceReader
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IndigoLight
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.viewmodel.InterviewSessionViewModel
import com.example.viewmodel.SessionPhase

@Composable
fun InterviewSessionScreen(
    viewModel: InterviewSessionViewModel,
    autoReadQuestions: Boolean,
    onCompleted: (String) -> Unit,
    onAbort: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsStateWithLifecycle()

    val speechEngine = remember(context) { SpeechEngine(context) }
    val ttsReader = remember(context) { TtsVoiceReader(context) }
    val cameraAnalyzer = remember(context) { CameraPresenceAnalyzer(context) }

    val isRecording by speechEngine.isRecording.collectAsStateWithLifecycle()
    val rmsLevel by speechEngine.rmsLevel.collectAsStateWithLifecycle()
    val speechTranscript by speechEngine.transcript.collectAsStateWithLifecycle()
    val speechMetrics by speechEngine.metrics.collectAsStateWithLifecycle()
    val speechStatus by speechEngine.statusMessage.collectAsStateWithLifecycle()
    val isTtsSpeaking by ttsReader.isSpeaking.collectAsStateWithLifecycle()
    val cameraMetrics by cameraAnalyzer.metrics.collectAsStateWithLifecycle()

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraEnabledInUi by remember(state.useCameraPresence) { mutableStateOf(state.useCameraPresence) }
    var showExitConfirm by remember { mutableStateOf(false) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            speechEngine.startRecording(state.language)
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) cameraEnabledInUi = false
    }

    DisposableEffect(Unit) {
        onDispose {
            speechEngine.release()
            ttsReader.release()
            cameraAnalyzer.release()
        }
    }

    // Sync live STT transcript into ViewModel draft
    LaunchedEffect(speechTranscript) {
        if (speechTranscript.isNotBlank()) {
            viewModel.updateDraftAnswer(speechTranscript)
        }
    }

    // Reset speech engine & optionally read each new question aloud
    LaunchedEffect(state.currentIndex, state.phase) {
        if (state.phase == SessionPhase.ACTIVE_QUESTION) {
            speechEngine.resetForNewQuestion()
            val prompt = state.currentQuestion?.promptText.orEmpty()
            if (autoReadQuestions && prompt.isNotBlank()) {
                ttsReader.speak(prompt, state.language)
            }
        }
    }

    // Request camera permission automatically only if user opted into camera presence
    LaunchedEffect(cameraEnabledInUi) {
        if (cameraEnabledInUi && !hasCameraPermission) {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        } else if (!cameraEnabledInUi) {
            cameraAnalyzer.unbind()
        }
    }

    // Navigate to report when session completes
    LaunchedEffect(state.phase) {
        if (state.phase == SessionPhase.COMPLETED && state.sessionId != null) {
            speechEngine.stopRecording()
            ttsReader.stop()
            cameraAnalyzer.unbind()
            onCompleted(state.sessionId!!)
        }
    }

    BackHandler {
        showExitConfirm = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (state.phase) {
            SessionPhase.PREPARING_QUESTIONS -> {
                LoadingStage(
                    title = "Preparing Your 10-Question Interview",
                    subtitle = "Tailoring ${state.difficulty.label} prompts for ${state.role?.title.orEmpty()}..."
                )
            }
            SessionPhase.EVALUATING_ANSWER -> {
                LoadingStage(
                    title = "Evaluating Response Across 8 Rubrics",
                    subtitle = "Checking technical correctness, structure, concept coverage & delivery..."
                )
            }
            SessionPhase.FINALIZING_REPORT -> {
                LoadingStage(
                    title = "Generating Executive Performance Report",
                    subtitle = "Aggregating scores, speech pacing & personalized coaching plan..."
                )
            }
            SessionPhase.ERROR -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Session Error",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CoralError
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.errorMessage ?: "Unable to continue session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(onClick = onAbort) {
                        Text("Return to Practice")
                    }
                }
            }
            else -> {
                val question = state.currentQuestion
                if (question != null) {
                    val total = state.questions.size.coerceAtLeast(1)
                    val qNum = state.currentIndex + 1
                    val progress = qNum.toFloat() / total.toFloat()
                    val mins = state.remainingSeconds / 60
                    val secs = state.remainingSeconds % 60
                    val timerColor = when {
                        state.remainingSeconds <= 15 -> CoralError
                        state.remainingSeconds <= 35 -> AmberWarning
                        else -> EmeraldAccent
                    }

                    Column(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top Session Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { showExitConfirm = true }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Exit interview")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${state.role?.title.orEmpty()} • Q$qNum / $total",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${state.difficulty.label} • ${question.sourceLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = timerColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, timerColor.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "%02d:%02d".format(mins, secs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = timerColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = IndigoPrimary,
                            trackColor = SlateBorder
                        )

                        // Optional AI / Fallback Notice
                        if (state.aiNotice != null) {
                            Surface(
                                color = AmberWarning.copy(alpha = 0.12f),
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.aiNotice.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmberWarning,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { viewModel.dismissNotice() }) {
                                        Text("OK")
                                    }
                                }
                            }
                        }

                        // Last evaluated question quick score pill
                        state.lastEvaluationFeedback?.let { prev ->
                            Surface(
                                color = EmeraldAccent.copy(alpha = 0.10f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Previous Answer Scored ${prev.score}/100 (${prev.source.label})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EmeraldAccent
                                    )
                                }
                            }
                        }

                        // Question Card + TTS Control
                        StudioCard {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryPill(
                                        text = question.questionType.label.uppercase(),
                                        color = IndigoLight
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            if (isTtsSpeaking) ttsReader.stop()
                                            else ttsReader.speak(question.promptText, state.language)
                                        },
                                        modifier = Modifier.testTag("tts_read_aloud_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (isTtsSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                            contentDescription = "Read question aloud",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isTtsSpeaking) "Stop Voice" else "Read Aloud")
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = question.promptText,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Camera Presence Strip (if enabled)
                        StudioCard {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (cameraEnabledInUi) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                            contentDescription = null,
                                            tint = if (cameraMetrics.faceDetected) EmeraldAccent else IndigoLight,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Camera Presence Studio",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                    TextButton(onClick = { cameraEnabledInUi = !cameraEnabledInUi }) {
                                        Text(if (cameraEnabledInUi) "Turn Off" else "Turn On")
                                    }
                                }

                                if (cameraEnabledInUi && hasCameraPermission) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 92.dp, height = 112.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(SlateSurface)
                                        ) {
                                            AndroidView(
                                                factory = { ctx ->
                                                    PreviewView(ctx).also { pv ->
                                                        cameraAnalyzer.bindCamera(lifecycleOwner, pv)
                                                    }
                                                },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (cameraMetrics.faceDetected) "Face Detected" else "No Face in Frame",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (cameraMetrics.faceDetected) EmeraldAccent else AmberWarning
                                            )
                                            Text(
                                                text = "Approx. Gaze Framing: ${(cameraMetrics.eyeContactRatio * 100).toInt()}%",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Visibility: ${(cameraMetrics.faceVisibilityRatio * 100).toInt()}% • ${cameraMetrics.headStabilityLabel}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    PresenceDisclaimerBanner()
                                }
                            }
                        }

                        // Speech & Answer Input Card
                        StudioCard {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            if (isRecording) {
                                                speechEngine.stopRecording()
                                            } else if (hasAudioPermission) {
                                                ttsReader.stop()
                                                speechEngine.startRecording(state.language)
                                            } else {
                                                audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        },
                                        modifier = Modifier.testTag("mic_record_toggle_btn"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isRecording) CoralError else IndigoPrimary
                                        )
                                    ) {
                                        Icon(
                                            imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isRecording) "Stop Recording" else "Speak Answer")
                                    }

                                    AudioPulseBar(rmsLevel = rmsLevel, isActive = isRecording)
                                }

                                if (speechStatus != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = speechStatus.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isRecording) EmeraldAccent else AmberWarning
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "WPM: ${speechMetrics.wpm}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = IndigoLight
                                    )
                                    Text(
                                        text = "Fillers: ${speechMetrics.fillerCount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (speechMetrics.fillerCount > 3) AmberWarning else EmeraldAccent
                                    )
                                    Text(
                                        text = "Pauses: ${speechMetrics.longPauseCount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = speechMetrics.clarityLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldAccent
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = state.draftAnswer,
                                    onValueChange = {
                                        viewModel.updateDraftAnswer(it)
                                        speechEngine.updateFromManualEdit(it)
                                    },
                                    label = { Text("Your Answer (voice transcript or type directly)") },
                                    placeholder = { Text("Speak using the mic button or type your structured answer here...") },
                                    minLines = 5,
                                    maxLines = 9,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("answer_text_field")
                                )
                            }
                        }

                        // Bottom Navigation Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    speechEngine.stopRecording()
                                    ttsReader.stop()
                                    viewModel.submitAnswer(
                                        answerText = "",
                                        speech = speechMetrics,
                                        camera = cameraMetrics,
                                        skipped = true
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("skip_question_btn")
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Skip")
                            }

                            Button(
                                onClick = {
                                    speechEngine.stopRecording()
                                    ttsReader.stop()
                                    val finalMetrics = speechEngine.recomputeMetrics(state.draftAnswer)
                                    viewModel.submitAnswer(
                                        answerText = state.draftAnswer,
                                        speech = finalMetrics,
                                        camera = cameraMetrics,
                                        skipped = false
                                    )
                                },
                                enabled = state.draftAnswer.isNotBlank(),
                                modifier = Modifier
                                    .weight(2f)
                                    .height(50.dp)
                                    .testTag("submit_answer_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = ObsidianBg)
                            ) {
                                val isLast = qNum >= total
                                Text(if (isLast) "Finish & Analyze" else "Save & Next")
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        if (qNum < total && state.evaluatedRecords.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    speechEngine.stopRecording()
                                    ttsReader.stop()
                                    val finalMetrics = speechEngine.recomputeMetrics(state.draftAnswer)
                                    viewModel.submitAnswer(
                                        answerText = state.draftAnswer,
                                        speech = finalMetrics,
                                        camera = cameraMetrics,
                                        skipped = state.draftAnswer.isBlank(),
                                        finishImmediatelyAfter = true
                                    )
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("Finish Interview Early & Generate Report")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("End Mock Interview?") },
            text = { Text("Your current unanswered question will not be saved if you exit now.") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        speechEngine.stopRecording()
                        ttsReader.stop()
                        cameraAnalyzer.unbind()
                        viewModel.resetSession()
                        onAbort()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralError)
                ) {
                    Text("Exit Session")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Resume")
                }
            }
        )
    }
}

@Composable
private fun LoadingStage(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(52.dp),
            color = IndigoPrimary,
            strokeWidth = 4.dp
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
