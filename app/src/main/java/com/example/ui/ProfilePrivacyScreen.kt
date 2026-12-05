package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.core.LocalUiSettings
import com.example.core.signOut
import com.example.data.model.ExperienceLevel
import com.example.data.model.InterviewRole
import com.example.data.model.LanguageOption
import com.example.data.model.UserProfile
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IndigoPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilePrivacyScreen(
    profile: UserProfile?,
    roles: List<InterviewRole>,
    localSettings: LocalUiSettings,
    isAdmin: Boolean,
    onSaveProfile: (
        displayName: String,
        experienceLevel: ExperienceLevel,
        targetRoleId: String,
        preferredLanguage: LanguageOption,
        consentSaveTranscripts: Boolean,
        enableCameraPresence: Boolean
    ) -> Unit,
    onUpdateAutoRead: (Boolean) -> Unit,
    onUpdateTimer: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var displayName by remember(profile?.displayName) {
        mutableStateOf(profile?.displayName ?: "Candidate")
    }
    var experience by remember(profile?.experienceLevel) {
        mutableStateOf(ExperienceLevel.fromWire(profile?.experienceLevel))
    }
    var targetRoleId by remember(profile?.targetRoleId) {
        mutableStateOf(profile?.targetRoleId ?: "software_engineer")
    }
    var language by remember(profile?.preferredLanguage) {
        mutableStateOf(LanguageOption.fromWire(profile?.preferredLanguage))
    }
    var consentTranscripts by remember(profile?.consentSaveTranscripts) {
        mutableStateOf(profile?.consentSaveTranscripts ?: true)
    }
    var enableCamera by remember(profile?.enableCameraPresence) {
        mutableStateOf(profile?.enableCameraPresence ?: true)
    }
    var roleMenuExpanded by remember { mutableStateOf(false) }
    var sliderSec by remember(localSettings.questionTimerSeconds) {
        mutableIntStateOf(localSettings.questionTimerSeconds)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Profile & Privacy", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = profile?.email.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isAdmin) {
                    CategoryPill(text = "VERIFIED ADMIN", color = EmeraldAccent)
                }
            }

            StudioCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Candidate Profile", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(80) },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Experience Level", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExperienceLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = experience == lvl,
                                onClick = { experience = lvl },
                                label = { Text(lvl.label) }
                            )
                        }
                    }

                    val selectedRoleTitle = roles.firstOrNull { it.id == targetRoleId }?.title ?: "Software Engineer"
                    ExposedDropdownMenuBox(
                        expanded = roleMenuExpanded,
                        onExpandedChange = { roleMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedRoleTitle,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Primary Target Role") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = roleMenuExpanded,
                            onDismissRequest = { roleMenuExpanded = false }
                        ) {
                            roles.forEach { role ->
                                DropdownMenuItem(
                                    text = { Text(role.title) },
                                    onClick = {
                                        targetRoleId = role.id
                                        roleMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Text("Speech & Question Language", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LanguageOption.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = { language = lang },
                                label = { Text(lang.label) }
                            )
                        }
                    }
                }
            }

            StudioCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = EmeraldAccent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Privacy & Security Controls", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        text = "PrepPulse AI never records or uploads raw webcam video or raw microphone audio. Visual indicators are computed transiently in memory only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SettingSwitchRow(
                        title = "Save Answer Transcripts",
                        subtitle = "Allow saving text transcripts inside your private Firestore reports",
                        checked = consentTranscripts,
                        onCheckedChange = { consentTranscripts = it }
                    )
                    SettingSwitchRow(
                        title = "Camera Presence Indicators",
                        subtitle = "Enable optional on-device face & gaze framing cues during interviews",
                        checked = enableCamera,
                        onCheckedChange = { enableCamera = it }
                    )
                    SettingSwitchRow(
                        title = "Auto-Read Questions Aloud (TTS)",
                        subtitle = "Automatically read each new prompt via device Text-to-Speech",
                        checked = localSettings.autoReadQuestions,
                        onCheckedChange = onUpdateAutoRead
                    )
                    Column {
                        Text(
                            text = "Question Countdown Timer: ${sliderSec}s",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Slider(
                            value = sliderSec.toFloat(),
                            onValueChange = { sliderSec = it.toInt() },
                            onValueChangeFinished = { onUpdateTimer(sliderSec) },
                            valueRange = 60f..240f,
                            steps = 5
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onSaveProfile(
                        displayName,
                        experience,
                        targetRoleId,
                        language,
                        consentTranscripts,
                        enableCamera
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Profile & Privacy Preferences")
            }

            OutlinedButton(
                onClick = { signOut(credentialManager, scope) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_btn"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}
