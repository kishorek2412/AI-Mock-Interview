package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.InterviewRole
import com.example.data.model.InterviewSession
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IndigoLight
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.ObsidianBg
import com.example.viewmodel.DashboardKpis
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun DashboardScreen(
    profileState: UiState<UserProfile?>,
    interviewsState: UiState<List<InterviewSession>>,
    roles: List<InterviewRole>,
    kpis: DashboardKpis,
    onStartPracticeClick: () -> Unit,
    onQuickLaunchRole: (InterviewRole) -> Unit,
    onOpenReport: (String) -> Unit,
    onOpenHistory: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val sessions = (interviewsState as? UiState.Success)?.data.orEmpty()
    val completedSessions = sessions.filter { it.status == "completed" }
    val recommendedRole = roles.firstOrNull { it.id == kpis.recommendedRoleId } ?: roles.firstOrNull()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                // Hero Welcome Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.hero_studio_1796440099520),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ObsidianBg.copy(alpha = 0.94f),
                                        ObsidianBg.copy(alpha = 0.72f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        val firstName = profile?.displayName?.split(" ")?.firstOrNull().orEmpty().ifBlank { "Candidate" }
                        CategoryPill(text = "INTERVIEW READINESS STUDIO", color = EmeraldAccent)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Welcome back, $firstName",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Run a timed 10-question mock interview with real-time speech & AI rubric scoring.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onStartPracticeClick,
                            modifier = Modifier.testTag("dashboard_start_interview_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start Mock Interview")
                        }
                    }
                }
            }

            // 2x2 KPI Grid
            item {
                val deltaText = when {
                    kpis.improvementDelta > 0 -> "+${kpis.improvementDelta}% vs baseline"
                    kpis.improvementDelta < 0 -> "${kpis.improvementDelta}% vs baseline"
                    else -> "Baseline building"
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KpiMetricCard(
                            title = "Interviews Done",
                            value = "${kpis.completedCount}",
                            subtitle = if (kpis.completedCount > 0) "10-Q sessions" else "Start first session",
                            icon = Icons.Rounded.EmojiEvents,
                            accentColor = IndigoLight,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Average Score",
                            value = "${kpis.averageScore}%",
                            subtitle = deltaText,
                            icon = Icons.Rounded.Timeline,
                            accentColor = if (kpis.improvementDelta >= 0) EmeraldAccent else AmberWarning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KpiMetricCard(
                            title = "Technical Depth",
                            value = "${kpis.technicalScore}%",
                            subtitle = "Concepts & correctness",
                            icon = Icons.Rounded.Code,
                            accentColor = IndigoLight,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Communication",
                            value = "${kpis.communicationScore}%",
                            subtitle = "Clarity & delivery",
                            icon = Icons.Rounded.RecordVoiceOver,
                            accentColor = EmeraldAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Weekly Performance Chart
            item {
                StudioCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Performance Trend",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            CategoryPill(text = "LAST 7 SESSIONS", color = IndigoLight)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        WeeklyTrendChart(points = kpis.recentTrendScores)
                    }
                }
            }

            // Recommended Practice Card
            if (recommendedRole != null) {
                item {
                    StudioCard(borderColor = IndigoPrimary.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onQuickLaunchRole(recommendedRole) }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(IndigoPrimary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = AmberWarning,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Recommended Practice: ${recommendedRole.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = kpis.recommendedReason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Start recommended role",
                                tint = IndigoLight
                            )
                        }
                    }
                }
            }

            // Recent Interview History
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Sessions",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (completedSessions.isNotEmpty()) {
                        Text(
                            text = "View all",
                            style = MaterialTheme.typography.labelLarge,
                            color = IndigoLight,
                            modifier = Modifier
                                .clickable(onClick = onOpenHistory)
                                .padding(8.dp)
                        )
                    }
                }
            }

            when (interviewsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        StudioCard {
                            Text(
                                text = interviewsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (completedSessions.isEmpty()) {
                        item {
                            StudioCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "No completed interviews yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Pick any of 19+ technical or leadership roles in Practice to generate your first AI report.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(completedSessions.take(4), key = { it.id }) { session ->
                            RecentSessionCard(
                                session = session,
                                onClick = { onOpenReport(session.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecentSessionCard(
    session: InterviewSession,
    onClick: () -> Unit
) {
    val dateLabel = session.completedAt?.toDate()?.let {
        SimpleDateFormat("MMM d • HH:mm", Locale.US).format(it)
    } ?: "Just now"
    val scoreColor: Color = when {
        session.overallScore >= 80 -> EmeraldAccent
        session.overallScore >= 60 -> IndigoLight
        else -> AmberWarning
    }

    StudioCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(scoreColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${session.overallScore}",
                    style = MaterialTheme.typography.titleLarge,
                    color = scoreColor
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.roleTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${session.difficulty.replaceFirstChar { it.uppercase() }} • Tech ${session.technicalScore}% • Comm ${session.communicationScore}% • $dateLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open report",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
