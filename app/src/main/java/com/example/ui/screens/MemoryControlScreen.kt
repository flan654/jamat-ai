package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.MemoryCategory
import com.example.data.model.StructuredMemory
import com.example.data.model.UserCompanionSettings
import com.example.data.model.UserCorrection
import com.example.ui.UiState
import java.text.DateFormat
import java.util.Date

@Composable
fun MemoryControlScreen(
    settings: UserCompanionSettings,
    memoriesState: UiState<List<StructuredMemory>>,
    correctionsState: UiState<List<UserCorrection>>,
    onToggleMemoryEnabled: (Boolean) -> Unit,
    onToggleLearningEnabled: (Boolean) -> Unit,
    onAddMemory: (String, MemoryCategory) -> Unit,
    onUpdateMemory: (String, String, MemoryCategory) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAllMemories: () -> Unit,
    onUpdateCorrection: (String, String, String, Boolean) -> Unit,
    onDeleteCorrection: (String) -> Unit,
    onBuildExportJson: () -> String
) {
    val context = LocalContext.current
    val memories = (memoriesState as? UiState.Success)?.data.orEmpty()
    val corrections = (correctionsState as? UiState.Success)?.data.orEmpty()

    var showAddDialog by remember { mutableStateOf(false) }
    var editMemoryTarget by remember { mutableStateOf<StructuredMemory?>(null) }
    var editCorrectionTarget by remember { mutableStateOf<UserCorrection?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var exportPreview by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Memory & Personal Learning",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Structured notes & personal Darija preferences. Private to your account—nothing here is shared automatically.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use Saved Long-Term Memory", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "When off, Jamat will not inject saved memories into replies.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.memoryEnabled,
                            onCheckedChange = onToggleMemoryEnabled,
                            modifier = Modifier.testTag("memory_enabled_switch")
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Apply Personal Corrections", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Uses your saved Darija phrase preferences in future chats.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.learningEnabled,
                            onCheckedChange = onToggleLearningEnabled,
                            modifier = Modifier.testTag("learning_enabled_switch")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("add_memory_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Memory")
                        }
                        OutlinedButton(
                            onClick = { exportPreview = onBuildExportJson() },
                            modifier = Modifier.testTag("export_memory_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                    }

                    if (memories.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("clear_all_memories_button")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Clear All Saved Memories (${memories.size})", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Saved Memories (${memories.size})",
                style = MaterialTheme.typography.titleLarge
            )
        }

        if (memories.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No saved memories yet. Jamat only remembers details when you explicitly save or approve them.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(memories, key = { it.id }) { mem ->
                val dateLabel = mem.updatedAt?.toDate()?.let {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(it)
                } ?: mem.createdAt?.toDate()?.let {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(it)
                } ?: "Just now"

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                AssistChip(onClick = {}, label = { Text(mem.categoryEnum().label) })
                                if (mem.sensitive) {
                                    AssistChip(
                                        onClick = {},
                                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text("Sensitive") }
                                    )
                                }
                            }
                            Text(dateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(mem.summary, style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = { editMemoryTarget = mem }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit memory")
                            }
                            IconButton(onClick = { onDeleteMemory(mem.id) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete memory", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Personal Darija Corrections (${corrections.size})",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Corrections stored here guide your personal chats without retraining any shared weights.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (corrections.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No personal corrections saved yet. Tap \"Correct\" on any reply from Jamat to teach your preferred phrasing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(corrections, key = { it.id }) { corr ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AssistChip(onClick = {}, label = { Text(corr.correctionTypeEnum().label) })
                            Text(
                                text = corr.sharedCandidateStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(corr.preferredPhrase, style = MaterialTheme.typography.titleMedium)
                        if (corr.explanation.isNotBlank()) {
                            Text(corr.explanation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = corr.appliedToPersonalMemory,
                                    onCheckedChange = { enabled ->
                                        onUpdateCorrection(corr.id, corr.preferredPhrase, corr.explanation, enabled)
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Active in chats", style = MaterialTheme.typography.labelLarge)
                            }
                            Row {
                                IconButton(onClick = { editCorrectionTarget = corr }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit correction")
                                }
                                IconButton(onClick = { onDeleteCorrection(corr.id) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete correction", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        MemoryEditorDialog(
            title = "Add Private Memory",
            initialSummary = "",
            initialCategory = MemoryCategory.PREFERENCE,
            onDismiss = { showAddDialog = false },
            onSave = { summary, cat ->
                showAddDialog = false
                onAddMemory(summary, cat)
            }
        )
    }

    editMemoryTarget?.let { mem ->
        MemoryEditorDialog(
            title = "Edit Memory",
            initialSummary = mem.summary,
            initialCategory = mem.categoryEnum(),
            onDismiss = { editMemoryTarget = null },
            onSave = { summary, cat ->
                editMemoryTarget = null
                onUpdateMemory(mem.id, summary, cat)
            }
        )
    }

    editCorrectionTarget?.let { corr ->
        var phrase by remember(corr) { mutableStateOf(corr.preferredPhrase) }
        var note by remember(corr) { mutableStateOf(corr.explanation) }
        AlertDialog(
            onDismissRequest = { editCorrectionTarget = null },
            title = { Text("Edit Personal Correction") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = phrase,
                        onValueChange = { phrase = it },
                        label = { Text("Preferred Darija phrase") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Explanation") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateCorrection(corr.id, phrase, note, corr.appliedToPersonalMemory)
                        editCorrectionTarget = null
                    },
                    enabled = phrase.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editCorrectionTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Delete all memories?") },
            text = { Text("This permanently deletes all ${memories.size} saved memories from your private Jamat account.") },
            confirmButton = {
                Button(onClick = {
                    showClearConfirm = false
                    onClearAllMemories()
                }) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }

    exportPreview?.let { json ->
        AlertDialog(
            onDismissRequest = { exportPreview = null },
            title = { Text("Exported Memory & Corrections JSON") },
            text = {
                OutlinedTextField(
                    value = json,
                    onValueChange = {},
                    readOnly = true,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "Jamat AI Memory Export (${Date()})")
                        putExtra(Intent.EXTRA_TEXT, json)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Export Jamat AI Data"))
                }) { Text("Share / Save") }
            },
            dismissButton = {
                TextButton(onClick = { exportPreview = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryEditorDialog(
    title: String,
    initialSummary: String,
    initialCategory: MemoryCategory,
    onDismiss: () -> Unit,
    onSave: (String, MemoryCategory) -> Unit
) {
    var summary by remember { mutableStateOf(initialSummary) }
    var category by remember { mutableStateOf(initialCategory) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Structured summary") },
                    placeholder = { Text("e.g., Prefers Arabizi and works in software") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                if (category.isSensitiveByDefault) {
                    Text(
                        text = "Marked Sensitive: stored only with your explicit approval.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(summary, category) },
                enabled = summary.isNotBlank()
            ) { Text("Save Memory") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
