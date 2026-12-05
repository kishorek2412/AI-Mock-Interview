package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BankQuestion
import com.example.data.model.DifficultyLevel
import com.example.data.model.InterviewRole
import com.example.data.model.LanguageOption
import com.example.data.model.QuestionType
import com.example.data.model.RoleCategory
import com.example.data.model.UiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IndigoLight
import com.example.ui.theme.IndigoPrimary
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminScreen(
    viewModel: AdminViewModel
) {
    val context = LocalContext.current
    val rolesState by viewModel.allRolesState.collectAsStateWithLifecycle()
    val questionsState by viewModel.questionsState.collectAsStateWithLifecycle()
    val usersState by viewModel.usersState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showRoleDialog by remember { mutableStateOf(false) }
    var editingRole by remember { mutableStateOf<InterviewRole?>(null) }
    var showQuestionDialog by remember { mutableStateOf(false) }
    var editingQuestion by remember { mutableStateOf<BankQuestion?>(null) }

    val allRoles = (rolesState as? UiState.Success)?.data.orEmpty()
    val allQuestions = (questionsState as? UiState.Success)?.data.orEmpty()
    val allUsers = (usersState as? UiState.Success)?.data.orEmpty()

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val maxBytes = 5 * 1024 * 1024
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(8192)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > maxBytes) {
                            throw IllegalArgumentException("Import file exceeds 5 MB safety limit.")
                        }
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                } ?: ByteArray(0)
                viewModel.importQuestionsFromJson(bytes.toString(Charsets.UTF_8), allQuestions)
            } catch (e: Exception) {
                viewModel.setError(e.localizedMessage ?: "Failed to read JSON file.")
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = viewModel.exportQuestionsToJson(allQuestions)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
            } catch (_: Exception) {
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 980.dp)
                .fillMaxSize()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Admin Control Center", style = MaterialTheme.typography.headlineLarge)
                Text(
                    text = "Manage platform users, interview tracks, and scalable question bank (6,000+ ready).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (statusMsg != null) {
                StudioCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    borderColor = EmeraldAccent.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.clearMessage() }) { Text("Dismiss") }
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Stats & Users") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Roles (${allRoles.size})") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Questions (${allQuestions.size})") })
            }

            when (selectedTab) {
                0 -> {
                    val totalSessions = allUsers.sumOf { it.totalInterviews.toInt() }
                    val avgScore = if (allUsers.isEmpty()) 0 else allUsers.map { it.averageScore }.average().toInt()
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StudioCard(modifier = Modifier.weight(1f)) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text("Users", style = MaterialTheme.typography.bodySmall)
                                        Text("${allUsers.size}", style = MaterialTheme.typography.headlineMedium)
                                    }
                                }
                                StudioCard(modifier = Modifier.weight(1f)) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text("Interviews", style = MaterialTheme.typography.bodySmall)
                                        Text("$totalSessions", style = MaterialTheme.typography.headlineMedium)
                                    }
                                }
                                StudioCard(modifier = Modifier.weight(1f)) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text("Avg Score", style = MaterialTheme.typography.bodySmall)
                                        Text("$avgScore%", style = MaterialTheme.typography.headlineMedium, color = EmeraldAccent)
                                    }
                                }
                            }
                        }
                        if (usersState is UiState.Loading) {
                            item { CircularProgressIndicator() }
                        } else {
                            items(allUsers, key = { it.userId }) { user ->
                                StudioCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${user.email} • ${user.totalInterviews} sessions • Avg ${user.averageScore.toInt()}%",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(onClick = { viewModel.toggleUserStatus(user) }) {
                                            Text(
                                                text = if (user.accountStatus == "active") "Active" else "Suspended",
                                                color = if (user.accountStatus == "active") EmeraldAccent else CoralError
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Button(
                                onClick = {
                                    editingRole = null
                                    showRoleDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add Interview Role")
                            }
                        }
                        items(allRoles, key = { it.id }) { role ->
                            StudioCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(role.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${role.category} • ${if (role.active) "Active" else "Hidden"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = {
                                        editingRole = role
                                        showRoleDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit role")
                                    }
                                    IconButton(onClick = { viewModel.deleteRole(role.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete role", tint = CoralError)
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            editingQuestion = null
                                            showQuestionDialog = true
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Question")
                                    }
                                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) }) {
                                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Import JSON")
                                    }
                                    OutlinedButton(
                                        onClick = { exportLauncher.launch("preppulse_questions.json") },
                                        enabled = allQuestions.isNotEmpty()
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Export")
                                    }
                                }
                                Text(
                                    text = "Batch JSON import automatically computes SHA-256 content hashes to prevent duplicate questions across 6,000+ bank items.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(allQuestions, key = { it.id }) { q ->
                            StudioCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${q.roleId} • ${q.difficulty} • ${q.questionType}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IndigoLight
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(q.promptText, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                    }
                                    IconButton(onClick = {
                                        editingQuestion = q
                                        showQuestionDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit question")
                                    }
                                    IconButton(onClick = { viewModel.deleteQuestion(q.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete question", tint = CoralError)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRoleDialog) {
        RoleEditorDialog(
            initial = editingRole,
            onDismiss = { showRoleDialog = false },
            onSave = { title, cat, desc, active ->
                showRoleDialog = false
                viewModel.saveRole(editingRole?.id, title, cat, desc, active)
            }
        )
    }

    if (showQuestionDialog) {
        QuestionEditorDialog(
            initial = editingQuestion,
            roles = allRoles,
            onDismiss = { showQuestionDialog = false },
            onSave = { roleId, diff, type, prompt, expected, concepts, lang ->
                showQuestionDialog = false
                viewModel.saveQuestion(editingQuestion?.id, roleId, diff, type, prompt, expected, concepts, lang)
            }
        )
    }
}

@Composable
private fun RoleEditorDialog(
    initial: InterviewRole?,
    onDismiss: () -> Unit,
    onSave: (String, RoleCategory, String, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var category by remember { mutableStateOf(RoleCategory.fromWire(initial?.category)) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Interview Role" else "Edit Role") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Role Title") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoleCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(400) },
                    label = { Text("Description") },
                    minLines = 2
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Visible to Candidates")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, category, description, active) },
                enabled = title.trim().length >= 2
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun QuestionEditorDialog(
    initial: BankQuestion?,
    roles: List<InterviewRole>,
    onDismiss: () -> Unit,
    onSave: (String, DifficultyLevel, QuestionType, String, String, String, LanguageOption) -> Unit
) {
    var roleId by remember { mutableStateOf(initial?.roleId ?: roles.firstOrNull()?.id ?: "python_dev") }
    var difficulty by remember { mutableStateOf(DifficultyLevel.fromWire(initial?.difficulty)) }
    var questionType by remember { mutableStateOf(QuestionType.fromWire(initial?.questionType)) }
    var prompt by remember { mutableStateOf(initial?.promptText.orEmpty()) }
    var expected by remember { mutableStateOf(initial?.expectedAnswer.orEmpty()) }
    var concepts by remember { mutableStateOf(initial?.keyConcepts?.joinToString(", ").orEmpty()) }
    var language by remember { mutableStateOf(LanguageOption.fromWire(initial?.language)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Bank Question" else "Edit Question") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = roleId,
                    onValueChange = { roleId = it.take(64) },
                    label = { Text("Role ID (e.g. python_dev)") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DifficultyLevel.entries.forEach { d ->
                        FilterChip(
                            selected = difficulty == d,
                            onClick = { difficulty = d },
                            label = { Text(d.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(QuestionType.TECHNICAL, QuestionType.CODING, QuestionType.SCENARIO, QuestionType.HR).forEach { qt ->
                        FilterChip(
                            selected = questionType == qt,
                            onClick = { questionType = qt },
                            label = { Text(qt.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it.take(1500) },
                    label = { Text("Question Prompt (min 10 chars)") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = expected,
                    onValueChange = { expected = it.take(3000) },
                    label = { Text("Expected Model Answer (min 10 chars)") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = concepts,
                    onValueChange = { concepts = it },
                    label = { Text("Key Concepts (comma-separated)") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguageOption.entries.forEach { l ->
                        FilterChip(
                            selected = language == l,
                            onClick = { language = l },
                            label = { Text(l.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(roleId, difficulty, questionType, prompt, expected, concepts, language) },
                enabled = prompt.trim().length >= 10 && expected.trim().length >= 10 && roleId.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
