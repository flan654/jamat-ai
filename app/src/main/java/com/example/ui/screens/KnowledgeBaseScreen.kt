package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.KbSubmission
import com.example.data.model.SharedDarijaEntry
import com.example.data.model.SourceApprovalStatus
import com.example.data.model.SubmissionStatus
import com.example.domain.DarijaEvaluator
import com.example.domain.DarijaKnowledgeBase
import com.example.domain.SuiteCaseResult
import com.example.ui.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgeBaseScreen(
    sharedKbState: UiState<List<SharedDarijaEntry>>,
    submissionsState: UiState<List<KbSubmission>>,
    isAdmin: Boolean,
    diagnosticResults: List<SuiteCaseResult>,
    onImportJson: (String) -> Unit,
    onReviewSubmission: (KbSubmission, SubmissionStatus, String) -> Unit,
    onToggleSharedStatus: (SharedDarijaEntry) -> Unit,
    onRunDiagnostics: () -> Unit
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }

    val sharedEntries = (sharedKbState as? UiState.Success)?.data.orEmpty()
    val submissions = (submissionsState as? UiState.Success)?.data.orEmpty()
    val filteredEntries = remember(searchQuery, sharedEntries) {
        DarijaKnowledgeBase.searchEntries(searchQuery, sharedEntries, maxResults = 30)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Darija Knowledge & Quality", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Verified open-licensed Darija RAG corpus, source licensing report, community moderation, and real-world Darija evaluation.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    leadingIcon = { Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Search KB (${filteredEntries.size})") }
                )
                FilterChip(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    label = { Text("Sources & Licenses (${DarijaKnowledgeBase.verifiedSources.size})") }
                )
                FilterChip(
                    selected = selectedSection == 2,
                    onClick = { selectedSection = 2 },
                    leadingIcon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (isAdmin) "Admin & Queue (${submissions.size})" else "My Proposals (${submissions.size})") }
                )
                FilterChip(
                    selected = selectedSection == 3,
                    onClick = { selectedSection = 3 },
                    leadingIcon = { Icon(Icons.Rounded.Assessment, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Darija Evals") }
                )
            }
        }

        when (selectedSection) {
            0 -> {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        label = { Text("Search Arabic Darija, Arabizi (wa5a, 3afak), or meaning") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kb_search_input")
                    )
                }

                if (filteredEntries.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No matching Darija entries found for \"$searchQuery\". Try Arabizi variants or Arabic script.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(filteredEntries, key = { it.id }) { entry ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (entry.darijaArabic.isNotBlank()) {
                                    Text(entry.darijaArabic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                if (entry.arabizi.isNotBlank()) {
                                    Text(entry.arabizi, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(entry.meaning, style = MaterialTheme.typography.bodyMedium)
                                if (entry.example.isNotBlank()) {
                                    Text(
                                        text = "Ex: ${entry.example}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${entry.sourceName} · ${entry.license}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = entry.region,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Compliance Policy: Only explicitly verified open-licensed Moroccan Darija datasets (CC0, MIT, CC BY 2.0, CC BY-SA 4.0) are bundled or auto-retrieved. Non-commercial (CC BY-NC) and gated Hugging Face corpora are listed below for transparency and excluded from automatic bundling.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                items(DarijaKnowledgeBase.verifiedSources, key = { it.sourceId }) { src ->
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
                                Text(src.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                AssistChip(
                                    onClick = {},
                                    label = {
                                        Text(
                                            when (src.approvalStatus) {
                                                SourceApprovalStatus.VERIFIED_BUNDLED -> "Verified"
                                                SourceApprovalStatus.NON_COMMERCIAL_HOLD -> "CC BY-NC Hold"
                                                SourceApprovalStatus.GATED_MANUAL_IMPORT -> "Gated Terms"
                                            }
                                        )
                                    }
                                )
                            }
                            Text("License: ${src.license} · Lang: ${src.languageTag}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text("Attribution: ${src.attribution}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Coverage: ${src.coverageNotes}", style = MaterialTheme.typography.bodyMedium)
                            Text("Known Gaps: ${src.knownGaps}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                            Text(src.repositoryUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            2 -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isAdmin) "Verified Admin Controls Active" else "Community Moderation & Licensing",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isAdmin) {
                                    "You can import licensed JSON datasets, approve/reject community proposals, and revert published shared entries."
                                } else {
                                    "Standard users only see their own submitted proposals below. Only verified administrators can publish to or revert the shared KB."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isAdmin) {
                                Button(
                                    onClick = { showImportDialog = true },
                                    modifier = Modifier.testTag("admin_import_json_button")
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Import Licensed JSON")
                                }
                            }
                        }
                    }
                }

                items(submissions, key = { it.id }) { sub ->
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
                                Text(sub.darijaArabic.ifBlank { sub.arabizi }, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                AssistChip(onClick = {}, label = { Text(sub.statusEnum().label) })
                            }
                            if (sub.darijaArabic.isNotBlank() && sub.arabizi.isNotBlank()) {
                                Text(sub.arabizi, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(sub.meaning, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Attribution: ${sub.attributionType} · Safety filter: ${if (sub.safetyCheckPassed) "Passed" else "Flagged"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isAdmin && sub.statusEnum() == SubmissionStatus.PENDING) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onReviewSubmission(sub, SubmissionStatus.APPROVED, "Approved by admin") }) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Approve")
                                    }
                                    OutlinedButton(onClick = { onReviewSubmission(sub, SubmissionStatus.REJECTED, "Rejected by admin") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reject")
                                    }
                                }
                            }
                        }
                    }
                }

                if (isAdmin && sharedEntries.isNotEmpty()) {
                    item {
                        Text("Published Shared Entries (${sharedEntries.size})", style = MaterialTheme.typography.titleLarge)
                    }
                    items(sharedEntries, key = { "admin_${it.id}" }) { shared ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(shared.darijaArabic.ifBlank { shared.arabizi }, style = MaterialTheme.typography.titleMedium)
                                    Text("${shared.sourceName} · ${shared.status}", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = { onToggleSharedStatus(shared) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (shared.status == "APPROVED") "Revert" else "Restore")
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Moroccan Darija Real-World Test Suite", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Evaluates Arabic script, Arabizi spelling variations, French/Amazigh code-switching, ambiguous idioms, English language mirroring, and user correction priority—flagging formal Fusha drift.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onRunDiagnostics,
                                modifier = Modifier.testTag("run_darija_evals_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Run ${DarijaEvaluator.realWorldTestCases.size} Evaluation Cases")
                            }
                        }
                    }
                }

                items(diagnosticResults, key = { it.testCase.id }) { res ->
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
                                Text(res.testCase.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                AssistChip(
                                    onClick = {},
                                    label = {
                                        Text(
                                            if (res.evaluation.isNaturalMoroccan) "PASS · ${res.evaluation.score}%"
                                            else "FAIL · ${res.evaluation.score}%"
                                        )
                                    }
                                )
                            }
                            Text("Input: ${res.testCase.userInput}", style = MaterialTheme.typography.bodyMedium)
                            Text("Sample Output: ${res.sampleOutputUsed}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Lang=${res.detectedLanguage} · Script=${res.detectedScript} · RAG hits=${res.ragHitsCount} · ${res.evaluation.notes}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        var jsonInput by remember {
            mutableStateOf(
                """[{"darijaArabic":"مزيان تبارك الله","arabizi":"Mzyan tbarkellah","meaning":"Very good / well done","example":"Khedma mzyana tbarkellah 3lik!","region":"General Morocco","tags":["praise","tbarkellah"],"sourceName":"AtlasIA TerjamaBench","license":"MIT License","attribution":"AtlasIA"}]"""
            )
        }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Licensed Darija JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Every object MUST include darijaArabic or arabizi, meaning, sourceName, and license.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showImportDialog = false
                    onImportJson(jsonInput)
                }) { Text("Validate & Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }
}
