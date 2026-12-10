package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MedicalInformation
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.ChatRole
import com.example.data.model.ChatTurn
import com.example.data.model.CheckInLog
import com.example.data.model.CorrectionType
import com.example.data.model.FeedbackState
import com.example.data.model.MemoryCategory
import com.example.data.model.ScriptPreference
import com.example.data.model.UserCompanionSettings
import com.example.domain.MemoryConsentCandidate
import com.example.ui.JamatUiControls
import com.example.ui.UiState
import com.example.voice.VoiceUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JamatChatScreen(
    messagesState: UiState<List<ChatTurn>>,
    settings: UserCompanionSettings,
    controls: JamatUiControls,
    voiceState: VoiceUiState,
    activeCheckIn: CheckInLog?,
    onSelectModel: (String) -> Unit,
    onChangeScript: (ScriptPreference) -> Unit,
    onSendPrompt: (String) -> Unit,
    onVerifyTurn: (ChatTurn) -> Unit,
    onSubmitCorrection: (ChatTurn, String, CorrectionType, String, String, Boolean) -> Unit,
    onConfirmMemory: (String, MemoryCategory) -> Unit,
    onDismissMemory: () -> Unit,
    onRespondCheckIn: (CheckInLog) -> Unit,
    onDismissCheckIn: (CheckInLog) -> Unit,
    onClearChat: () -> Unit,
    onStartVoiceInput: () -> Unit,
    onStopVoiceInput: () -> Unit,
    onConsumeVoiceDraft: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onDismissBanners: () -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var scriptMenuExpanded by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var correctionTarget by remember { mutableStateOf<Pair<ChatTurn, String>?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoiceInput()
        }
    }

    LaunchedEffect(controls.voiceTranscriptDraft) {
        val draft = controls.voiceTranscriptDraft
        if (!draft.isNullOrBlank()) {
            inputText = if (inputText.isBlank()) draft else "$inputText $draft"
            onConsumeVoiceDraft()
        }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Jamat AI · دارجة",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (voiceState.moroccanVoiceAvailable) {
                                "Moroccan companion · ar-MA voice ready"
                            } else {
                                "Moroccan companion · AI (non-human)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (voiceState.isSpeaking) {
                            IconButton(
                                onClick = onStopSpeaking,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop speaking",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        IconButton(
                            onClick = { showClearDialog = true },
                            enabled = messages.isNotEmpty(),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("clear_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear conversation"
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box {
                        val activeModelName = controls.availableModels
                            .firstOrNull { it.id == controls.selectedModelId }?.displayName
                            ?: controls.selectedModelId
                        AssistChip(
                            onClick = { modelMenuExpanded = true },
                            label = { Text("Model: $activeModelName") }
                        )
                        DropdownMenu(
                            expanded = modelMenuExpanded,
                            onDismissRequest = { modelMenuExpanded = false }
                        ) {
                            controls.availableModels.forEach { model ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(model.displayName, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${model.badge} · ${model.description}",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSelectModel(model.id)
                                        modelMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        AssistChip(
                            onClick = { scriptMenuExpanded = true },
                            label = { Text("Script: ${settings.scriptEnum().label}") }
                        )
                        DropdownMenu(
                            expanded = scriptMenuExpanded,
                            onDismissRequest = { scriptMenuExpanded = false }
                        ) {
                            ScriptPreference.entries.forEach { pref ->
                                DropdownMenuItem(
                                    text = { Text(pref.label) },
                                    onClick = {
                                        onChangeScript(pref)
                                        scriptMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Banners
        if (activeCheckIn != null) {
            CheckInPromptBanner(
                log = activeCheckIn,
                onReply = { onRespondCheckIn(activeCheckIn) },
                onDismiss = { onDismissCheckIn(activeCheckIn) }
            )
        }

        if (controls.pendingMemoryCandidate != null) {
            MemoryConsentBanner(
                candidate = controls.pendingMemoryCandidate,
                onSave = onConfirmMemory,
                onDecline = onDismissMemory
            )
        }

        if (controls.showHealthDisclaimerBanner) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MedicalInformation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Health note: Jamat AI is not a doctor. For symptoms or medication questions, please consult a qualified healthcare professional (Morocco emergencies: SAMU 15).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissBanners) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss notice")
                    }
                }
            }
        }

        val bannerText = controls.errorBanner ?: controls.statusBanner ?: voiceState.voiceStatusNote
        val isErrorBanner = controls.errorBanner != null
        if (!bannerText.isNullOrBlank()) {
            Surface(
                color = if (isErrorBanner) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isErrorBanner) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissBanners) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss")
                    }
                }
            }
        }

        // Messages List
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp)
                    )
                }
                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        EmptyChatStarter(
                            onPickStarter = { starter -> inputText = starter },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(messages, key = { _, item -> item.id }) { index, turn ->
                                val precedingPrompt = if (index > 0 && messages[index - 1].roleEnum() == ChatRole.USER) {
                                    messages[index - 1].content
                                } else ""
                                ChatTurnBubble(
                                    turn = turn,
                                    voiceReady = voiceState.ttsReady,
                                    onSpeak = { onSpeakText(turn.content) },
                                    onVerify = { onVerifyTurn(turn) },
                                    onCorrect = { correctionTarget = turn to precedingPrompt }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Input Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        if (voiceState.isListening) {
                            onStopVoiceInput()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) onStartVoiceInput()
                            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = if (voiceState.isListening) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape
                        )
                        .testTag("voice_input_button")
                ) {
                    Icon(
                        imageVector = if (voiceState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (voiceState.isListening) "Stop recording" else "Speak in Darija",
                        tint = if (voiceState.isListening) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text("Kteb b darija, عربية, French, or English...")
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_prompt_input")
                )

                IconButton(
                    onClick = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty()) {
                            inputText = ""
                            onSendPrompt(trimmed)
                        }
                    },
                    enabled = inputText.isNotBlank() && !controls.isSending,
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = if (inputText.isNotBlank() && !controls.isSending) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = CircleShape
                        )
                        .testTag("send_message_button")
                ) {
                    if (controls.isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message",
                            tint = if (inputText.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear this conversation?") },
            text = { Text("This clears the chat thread. Your saved memories and personal Darija corrections stay intact in the Memory tab.") },
            confirmButton = {
                Button(onClick = {
                    showClearDialog = false
                    onClearChat()
                }) { Text("Clear Chat") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }

    correctionTarget?.let { (turn, precedingPrompt) ->
        CorrectionDialog(
            assistantTurn = turn,
            onDismiss = { correctionTarget = null },
            onSubmit = { type, preferred, explanation, proposeShared ->
                correctionTarget = null
                onSubmitCorrection(turn, precedingPrompt, type, preferred, explanation, proposeShared)
            }
        )
    }
}

@Composable
private fun ChatTurnBubble(
    turn: ChatTurn,
    voiceReady: Boolean,
    onSpeak: () -> Unit,
    onVerify: () -> Unit,
    onCorrect: () -> Unit
) {
    val isUser = turn.roleEnum() == ChatRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            modifier = Modifier.fillMaxWidth(0.90f)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = turn.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )

                if (!isUser) {
                    if (turn.preFlightNote.isNotBlank() || turn.appliedRuleTitles.isNotEmpty()) {
                        val meta = buildString {
                            if (turn.preFlightNote.isNotBlank()) append(turn.preFlightNote)
                            if (turn.appliedRuleTitles.isNotEmpty()) {
                                if (isNotEmpty()) append(" · ")
                                append("KB: ${turn.appliedRuleTitles.joinToString(", ")}")
                            }
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (voiceReady) {
                            IconButton(
                                onClick = onSpeak,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "Listen to reply",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        val verified = turn.feedbackEnum() == FeedbackState.VERIFIED
                        FilterChip(
                            selected = verified,
                            onClick = onVerify,
                            label = { Text(if (verified) "Natural" else "Good Darija") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )

                        OutlinedButton(
                            onClick = onCorrect,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Correct", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyChatStarter(
    onPickStarter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val starters = listOf(
        "السلام خويا، لاباس عليك؟ اليوم عندي بزاف د الخدمة",
        "Salam cv? Wa5a t3awni n-qadd l-programme d had l-week?",
        "Azul! Rani stressé chwiya m3a l'entretien demain",
        "Hey Jamat, can you help me organize my study schedule?"
    )
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape
        ) {
            Icon(
                imageVector = Icons.Rounded.Forum,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(14.dp).size(28.dp)
            )
        }
        Text(
            text = "Marhba bik! Chno f balek l-youm?",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "Write in Moroccan Darija (Arabic or Arabizi), French, Amazigh mix, or English.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            starters.forEach { s ->
                AssistChip(
                    onClick = { onPickStarter(s) },
                    label = { Text(s, maxLines = 1) }
                )
            }
        }
    }
}

@Composable
private fun CheckInPromptBanner(
    log: CheckInLog,
    onReply: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Opt-In Gentle Check-In · ${log.topic}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            Text(
                text = log.messageText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onReply) { Text("Bring Into Chat") }
                TextButton(onClick = onDismiss) { Text("Dismiss") }
            }
        }
    }
}

@Composable
private fun MemoryConsentBanner(
    candidate: MemoryConsentCandidate,
    onSave: (String, MemoryCategory) -> Unit,
    onDecline: () -> Unit
) {
    var summaryText by remember(candidate) { mutableStateOf(candidate.suggestedSummary) }
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (candidate.sensitive) {
                        "Permission Required (${candidate.category.label} · Sensitive)"
                    } else {
                        "Save to Your Private Memory? (${candidate.category.label})"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            OutlinedTextField(
                value = summaryText,
                onValueChange = { summaryText = it },
                label = { Text("Memory summary") },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onSave(summaryText, candidate.category) },
                    modifier = Modifier.testTag("confirm_save_memory_button")
                ) {
                    Text("Save Privately")
                }
                OutlinedButton(onClick = onDecline) {
                    Text("Don't Save")
                }
            }
        }
    }
}

@Composable
private fun CorrectionDialog(
    assistantTurn: ChatTurn,
    onDismiss: () -> Unit,
    onSubmit: (CorrectionType, String, String, Boolean) -> Unit
) {
    var selectedType by remember { mutableStateOf(CorrectionType.BETTER_DARIJA) }
    var preferredPhrase by remember { mutableStateOf("") }
    var explanation by remember { mutableStateOf("") }
    var proposeShared by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Correct Jamat AI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Saved to your private conversation preferences first. Jamat won't modify shared data unless you opt in below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CorrectionType.entries.forEach { type ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RadioButton(
                            selected = selectedType == type,
                            onClick = { selectedType = type }
                        )
                        Text(text = type.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = preferredPhrase,
                    onValueChange = { preferredPhrase = it },
                    label = { Text("Preferred Darija phrase / rule") },
                    placeholder = { Text("e.g., B darija ngoulo: 'Thalla f rasek'") },
                    modifier = Modifier.fillMaxWidth().testTag("correction_phrase_input")
                )
                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = { Text("Meaning / context note") },
                    placeholder = { Text("Optional context or English/French meaning") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = proposeShared,
                        onCheckedChange = { proposeShared = it }
                    )
                    Text(
                        text = "Propose as sanitized shared Darija KB entry for admin review (emails, phones & personal info blocked).",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Text(
                    text = "Replying to: \"${assistantTurn.content.take(70)}...\"",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedType, preferredPhrase, explanation, proposeShared) },
                enabled = preferredPhrase.isNotBlank(),
                modifier = Modifier.testTag("submit_correction_button")
            ) {
                Text("Save Correction")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
