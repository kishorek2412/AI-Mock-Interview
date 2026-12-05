package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.model.EvaluationSource
import com.example.data.model.InterviewSession
import com.example.data.model.QuestionAnswerRecord
import com.example.data.model.UiState
import com.example.report.PdfReportGenerator
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IndigoLight
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder

@Composable
fun ReportScreen(
    reportState: UiState<Pair<InterviewSession, List<QuestionAnswerRecord>>?>,
    allSessions: List<InterviewSession>,
    candidateName: String,
    onBack: () -> Unit,
    onExportMessage: (String) -> Unit
) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        when (reportState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(reportState.message, color = CoralError)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onBack) { Text("Back") }
                }
            }
            is UiState.Success -> {
                val data = reportState.data
                if (data == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Button(onClick = onBack) { Text("Back") }
                    }
                } else {
                    val (session, answers) = data
                    val priorSameRole = allSessions
                        .filter { it.id != session.id && it.roleId == session.roleId && it.status == "completed" }
                        .firstOrNull()
                    val deltaVsPrev = priorSameRole?.let { (session.overallScore - it.overallScore).toInt() }

                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 900.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Top Bar
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                                }
                                Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                    Text(
                                        text = "${session.roleTitle} Report",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = "${session.difficulty.replaceFirstChar { it.uppercase() }} • ${answers.size} Questions",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        val res = PdfReportGenerator.generateAndShareReport(
                                            context = context,
                                            candidateName = candidateName,
                                            session = session,
                                            answers = answers
                                        )
                                        res.onSuccess { intent ->
                                            context.startActivity(intent)
                                        }.onFailure { err ->
                                            onExportMessage("PDF generation failed: ${err.localizedMessage}")
                                        }
                                    },
                                    modifier = Modifier.testTag("export_pdf_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export PDF")
                                }
                            }
                        }

                        // Overall Score & Comparison
                        item {
                            StudioCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ScoreRing(
                                        score = session.overallScore.toInt(),
                                        size = 112.dp,
                                        label = "/ 100"
                                    )
                                    Spacer(modifier = Modifier.width(18.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Interview Performance",
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        if (deltaVsPrev != null) {
                                            val sign = if (deltaVsPrev >= 0) "+" else ""
                                            CategoryPill(
                                                text = "$sign$deltaVsPrev pts vs previous ${session.roleTitle}",
                                                color = if (deltaVsPrev >= 0) EmeraldAccent else AmberWarning
                                            )
                                        } else {
                                            CategoryPill(text = "BASELINE SESSION", color = IndigoLight)
                                        }
                                        DimensionBar("Technical", session.technicalScore.toInt(), IndigoLight)
                                        DimensionBar("Communication", session.communicationScore.toInt(), EmeraldAccent)
                                        DimensionBar("Relevance", session.relevanceScore.toInt(), IndigoLight)
                                        DimensionBar("Completeness", session.completenessScore.toInt(), EmeraldAccent)
                                    }
                                }
                            }
                        }

                        // Radar Chart
                        item {
                            StudioCard {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Competency Radar", style = MaterialTheme.typography.titleLarge)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    RadarBreakdownChart(
                                        dimensions = listOf(
                                            "Tech" to session.technicalScore.toInt(),
                                            "Comm" to session.communicationScore.toInt(),
                                            "Relv" to session.relevanceScore.toInt(),
                                            "Comp" to session.completenessScore.toInt(),
                                            "Clar" to session.clarityScore.toInt()
                                        )
                                    )
                                }
                            }
                        }

                        // Speech & Presence Telemetry
                        item {
                            StudioCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Speech & Visual Presence Indicators", style = MaterialTheme.typography.titleLarge)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        MetricMini("Avg Pace", "${session.avgWpm} WPM")
                                        MetricMini("Filler Words", "${session.totalFillerWords}")
                                        MetricMini("Long Pauses", "${session.longPauseCount}")
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        MetricMini("Face Visibility", "${(session.faceVisibilityRatio * 100).toInt()}%")
                                        MetricMini("Gaze Framing", "${(session.avgEyeContactRatio * 100).toInt()}%")
                                        MetricMini("Transcript", if (session.transcriptSaved) "Saved" else "Redacted")
                                    }
                                    PresenceDisclaimerBanner()
                                }
                            }
                        }

                        // Strengths, Weaknesses, Recommendations
                        item {
                            FeedbackBulletsCard("Key Strengths", session.strengths, EmeraldAccent)
                        }
                        item {
                            FeedbackBulletsCard("Improvement Areas", session.weaknesses, AmberWarning)
                        }
                        item {
                            FeedbackBulletsCard("Recommended Next Steps", session.recommendations, IndigoLight)
                        }

                        item {
                            Text(
                                text = "Question-by-Question Diagnostics",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }

                        items(answers, key = { it.id }) { record ->
                            QuestionDiagnosticCard(record)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DimensionBar(label: String, score: Int, color: androidx.compose.ui.graphics.Color) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$score%", style = MaterialTheme.typography.labelSmall, color = color)
        }
        LinearProgressIndicator(
            progress = { score.coerceIn(0, 100) / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = SlateBorder
        )
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun FeedbackBulletsCard(
    title: String,
    items: List<String>,
    accent: androidx.compose.ui.graphics.Color
) {
    if (items.isEmpty()) return
    StudioCard(borderColor = accent.copy(alpha = 0.35f)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = accent)
            items.forEach { bullet ->
                Text("• $bullet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionDiagnosticCard(record: QuestionAnswerRecord) {
    var expanded by remember { mutableStateOf(false) }
    val source = EvaluationSource.fromWire(record.evaluationSource)
    val scoreColor = when {
        record.skipped -> AmberWarning
        record.score >= 80 -> EmeraldAccent
        record.score >= 60 -> IndigoLight
        else -> CoralError
    }

    StudioCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(scoreColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (record.skipped) "—" else "${record.score}",
                            style = MaterialTheme.typography.titleMedium,
                            color = scoreColor
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Question ${record.questionNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            color = IndigoLight
                        )
                        Text(
                            text = record.questionPrompt,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = if (expanded) 10 else 2
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle details"
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CategoryPill(text = source.label, color = IndigoLight)

                    // 8 Rubric Sub-Scores
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RubricChip("Relevance ${record.relevanceScore}")
                        RubricChip("Tech ${record.technicalScore}")
                        RubricChip("Keywords ${record.keywordCoverageScore}")
                        RubricChip("Complete ${record.completenessScore}")
                        RubricChip("Comm ${record.communicationScore}")
                        RubricChip("Clarity ${record.clarityScore}")
                        RubricChip("Structure ${record.structureScore}")
                        RubricChip("Pacing ${record.speechConfidenceScore}")
                    }

                    if (record.userAnswer.isNotBlank()) {
                        DetailBlock("Your Answer", record.userAnswer)
                    }
                    DetailBlock("Expected Benchmark Answer", record.expectedAnswer)
                    DetailBlock("Suggested Improved Answer", record.improvedAnswer)

                    if (record.missingConcepts.isNotEmpty()) {
                        Text("Missing Concepts", style = MaterialTheme.typography.labelLarge, color = AmberWarning)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            record.missingConcepts.forEach { concept ->
                                CategoryPill(text = concept, color = AmberWarning)
                            }
                        }
                    }

                    if (record.strengths.isNotEmpty()) {
                        Text("Strengths", style = MaterialTheme.typography.labelLarge, color = EmeraldAccent)
                        record.strengths.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (record.weaknesses.isNotEmpty()) {
                        Text("Weaknesses", style = MaterialTheme.typography.labelLarge, color = CoralError)
                        record.weaknesses.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RubricChip(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, SlateBorder),
        color = ObsidianBg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DetailBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = IndigoLight)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
