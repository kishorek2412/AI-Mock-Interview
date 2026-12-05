package com.example.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.InterviewSession
import com.example.data.model.UiState
import com.example.ui.theme.CoralError
import com.example.ui.theme.IndigoLight

@Composable
fun HistoryScreen(
    interviewsState: UiState<List<InterviewSession>>,
    onOpenReport: (String) -> Unit,
    onDeleteSession: (String, List<InterviewSession>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (interviewsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(interviewsState.message, color = CoralError)
                }
            }
            is UiState.Success -> {
                val all = interviewsState.data
                val filtered = remember(all, search) {
                    all.filter {
                        search.isBlank() ||
                            it.roleTitle.contains(search, ignoreCase = true) ||
                            it.difficulty.contains(search, ignoreCase = true)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 900.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column {
                            Text("Interview History", style = MaterialTheme.typography.headlineLarge)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Compare past performance, revisit feedback, or export PDF reports.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                placeholder = { Text("Filter by role or difficulty...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            StudioCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = IndigoLight,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("No matching sessions found", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { session ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    RecentSessionCard(
                                        session = session,
                                        onClick = { onOpenReport(session.id) }
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDeleteId = session.id },
                                    modifier = Modifier.padding(start = 4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete interview",
                                        tint = CoralError
                                    )
                                }
                            }
                        }
                    }
                }

                val deleteId = pendingDeleteId
                if (deleteId != null) {
                    AlertDialog(
                        onDismissRequest = { pendingDeleteId = null },
                        title = { Text("Delete Interview Record?") },
                        text = { Text("This permanently deletes the session and its question evaluations.") },
                        confirmButton = {
                            Button(
                                onClick = {
                                    pendingDeleteId = null
                                    onDeleteSession(deleteId, all)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CoralError)
                            ) {
                                Text("Delete")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingDeleteId = null }) {
                                Text("Cancel")
                            }
                        }
                    )
                }
            }
        }
    }
}
