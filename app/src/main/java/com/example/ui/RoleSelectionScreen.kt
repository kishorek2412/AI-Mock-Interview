package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DifficultyLevel
import com.example.data.model.InterviewRole
import com.example.data.model.LanguageOption
import com.example.data.model.RoleCategory
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IndigoLight
import com.example.ui.theme.IndigoPrimary

@Composable
fun RoleSelectionScreen(
    rolesState: UiState<List<InterviewRole>>,
    profile: UserProfile?,
    preselectedRole: InterviewRole?,
    onClearPreselected: () -> Unit,
    onLaunchSession: (
        role: InterviewRole,
        difficulty: DifficultyLevel,
        companyFocus: String,
        language: LanguageOption,
        useAiGeneration: Boolean,
        saveTranscripts: Boolean,
        useCamera: Boolean
    ) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<RoleCategory?>(null) }
    var configuringRole by remember(preselectedRole) { mutableStateOf(preselectedRole) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (rolesState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(rolesState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val filtered = remember(rolesState.data, query, categoryFilter) {
                    rolesState.data.filter { role ->
                        val matchesCat = categoryFilter == null || role.category == categoryFilter?.wire
                        val matchesQuery = query.isBlank() ||
                            role.title.contains(query, ignoreCase = true) ||
                            role.description.contains(query, ignoreCase = true)
                        matchesCat && matchesQuery
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 260.dp),
                    modifier = Modifier
                        .widthIn(max = 980.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            Text(
                                text = "Choose Your Interview Track",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${rolesState.data.size} specialized technical & leadership roles ready for 10-question mock sessions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text("Search roles (Python, AI Engineer, HR...)") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("role_search_input"),
                                shape = MaterialTheme.shapes.small
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = categoryFilter == null,
                                    onClick = { categoryFilter = null },
                                    label = { Text("All (${rolesState.data.size})") }
                                )
                                FilterChip(
                                    selected = categoryFilter == RoleCategory.TECHNICAL,
                                    onClick = { categoryFilter = RoleCategory.TECHNICAL },
                                    label = { Text("Technical") }
                                )
                                FilterChip(
                                    selected = categoryFilter == RoleCategory.NON_TECHNICAL,
                                    onClick = { categoryFilter = RoleCategory.NON_TECHNICAL },
                                    label = { Text("Non-Technical") }
                                )
                            }
                        }
                    }

                    items(filtered, key = { it.id }) { role ->
                        val isTech = role.category == RoleCategory.TECHNICAL.wire
                        val accent = if (isTech) IndigoLight else EmeraldAccent
                        StudioCard(
                            modifier = Modifier.testTag("role_card_${role.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { configuringRole = role }
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isTech) Icons.Rounded.Code else Icons.Rounded.Groups,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    CategoryPill(
                                        text = if (isTech) "TECHNICAL" else "LEADERSHIP / HR",
                                        color = accent
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = role.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = role.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val selected = configuringRole
    if (selected != null) {
        SessionSetupDialog(
            role = selected,
            profile = profile,
            onDismiss = {
                configuringRole = null
                onClearPreselected()
            },
            onStart = { diff, company, lang, useAi, saveTranscripts, useCam ->
                configuringRole = null
                onClearPreselected()
                onLaunchSession(selected, diff, company, lang, useAi, saveTranscripts, useCam)
            }
        )
    }
}

@Composable
private fun SessionSetupDialog(
    role: InterviewRole,
    profile: UserProfile?,
    onDismiss: () -> Unit,
    onStart: (
        DifficultyLevel,
        String,
        LanguageOption,
        Boolean,
        Boolean,
        Boolean
    ) -> Unit
) {
    var difficulty by remember { mutableStateOf(DifficultyLevel.INTERMEDIATE) }
    var companyFocus by remember { mutableStateOf("") }
    var language by remember {
        mutableStateOf(LanguageOption.fromWire(profile?.preferredLanguage))
    }
    var useAiGeneration by remember { mutableStateOf(true) }
    var saveTranscripts by remember { mutableStateOf(profile?.consentSaveTranscripts ?: true) }
    var useCamera by remember { mutableStateOf(profile?.enableCameraPresence ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(role.title, style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "10-Question Mock Interview Setup",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Difficulty Level", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DifficultyLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = difficulty == lvl,
                            onClick = { difficulty = lvl },
                            label = { Text(lvl.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = companyFocus,
                    onValueChange = { companyFocus = it.take(60) },
                    label = { Text("Target Company (optional)") },
                    placeholder = { Text("e.g. Google, Amazon, Zoho, FinTech") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Interview Language", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguageOption.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(lang.label) }
                        )
                    }
                }

                SettingSwitchRow(
                    title = "AI Adaptive Questions",
                    subtitle = "Tailor 10 questions via Gemini AI (with curated bank fallback)",
                    checked = useAiGeneration,
                    onCheckedChange = { useAiGeneration = it }
                )
                SettingSwitchRow(
                    title = "Camera Presence Indicators",
                    subtitle = "On-device face & gaze framing cues only (no video saved)",
                    checked = useCamera,
                    onCheckedChange = { useCamera = it }
                )
                SettingSwitchRow(
                    title = "Save Answer Transcripts",
                    subtitle = "Store written/spoken answers in your private report",
                    checked = saveTranscripts,
                    onCheckedChange = { saveTranscripts = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onStart(difficulty, companyFocus, language, useAiGeneration, saveTranscripts, useCamera)
                },
                modifier = Modifier.testTag("launch_session_button"),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Start 10 Questions")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
