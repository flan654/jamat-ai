package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.model.CheckInChannel
import com.example.data.model.CheckInLog
import com.example.data.model.ReplyLanguagePreference
import com.example.data.model.ScriptPreference
import com.example.data.model.UserCompanionSettings
import com.example.ui.UiState
import com.example.voice.VoiceUiState
import com.example.worker.CheckInScheduler
import com.google.firebase.auth.FirebaseUser

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    currentUser: FirebaseUser,
    settings: UserCompanionSettings,
    voiceState: VoiceUiState,
    checkInLogsState: UiState<List<CheckInLog>>,
    onUpdateSettings: ((UserCompanionSettings) -> UserCompanionSettings) -> Unit,
    onPreviewCheckIn: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var notifPermissionGranted by remember {
        mutableStateOf(CheckInScheduler.hasNotificationPermission(context))
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted
        if (!granted) {
            // Gracefully stay in IN_APP_ONLY when user denies OS notifications
            onUpdateSettings { it.copy(checkInChannel = CheckInChannel.IN_APP_ONLY.name) }
        } else {
            onUpdateSettings { it.copy(checkInChannel = CheckInChannel.IN_APP_AND_NOTIFICATION.name) }
        }
    }

    val logs = (checkInLogsState as? UiState.Success)?.data.orEmpty()
    val availableTopics = listOf(
        "Everyday Life",
        "Darija Practice",
        "Work & Study",
        "Hobbies",
        "Health Reflections"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings & Wellbeing", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Signed in as ${currentUser.displayName ?: currentUser.email ?: currentUser.uid}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Language & Script
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Moroccan Darija & Script", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScriptPreference.entries.forEach { script ->
                            FilterChip(
                                selected = settings.scriptEnum() == script,
                                onClick = { onUpdateSettings { it.copy(preferredScript = script.name) } },
                                label = { Text(script.label) }
                            )
                        }
                    }
                    Text("Reply Language Mode", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReplyLanguagePreference.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.replyLanguageEnum() == lang,
                                onClick = { onUpdateSettings { it.copy(preferredReplyLanguage = lang.name) } },
                                label = { Text(lang.label) }
                            )
                        }
                    }
                }
            }
        }

        // Voice & Speech
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Voice Output (Text-to-Speech)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = voiceState.activeTtsLocaleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (voiceState.moroccanVoiceAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                            )
                        }
                        Switch(
                            checked = settings.voiceEnabled,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(voiceEnabled = enabled) } }
                        )
                    }
                    Text(
                        text = "Speech Rate: ${String.format("%.1fx", settings.speechRate)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = settings.speechRate.toFloat(),
                        onValueChange = { newRate ->
                            onUpdateSettings { it.copy(speechRate = newRate.toDouble().coerceIn(0.6, 1.8)) }
                        },
                        valueRange = 0.6f..1.8f
                    )
                    Text(
                        text = "Speech input: ${if (voiceState.speechRecognitionAvailable) "Device recognizer available (uses ar-MA)" else "No speech recognition service detected on this device; typing always works."}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Opt-In Proactive Check-Ins
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Opt-In Proactive Check-Ins", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Off by default. Pauses automatically after 1 unanswered message and respects quiet hours.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.checkInsEnabled,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(checkInsEnabled = enabled) } },
                            modifier = Modifier.testTag("settings_checkins_switch")
                        )
                    }

                    if (settings.checkInsEnabled) {
                        Text("Delivery Channel", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CheckInChannel.entries.forEach { ch ->
                                FilterChip(
                                    selected = settings.checkInChannelEnum() == ch,
                                    onClick = {
                                        if (ch == CheckInChannel.IN_APP_AND_NOTIFICATION &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !CheckInScheduler.hasNotificationPermission(context)
                                        ) {
                                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            onUpdateSettings { it.copy(checkInChannel = ch.name) }
                                        }
                                    },
                                    label = { Text(ch.label) }
                                )
                            }
                        }

                        if (!notifPermissionGranted && settings.checkInChannelEnum() == CheckInChannel.IN_APP_AND_NOTIFICATION) {
                            Text(
                                text = "Notification permission is not granted; check-ins will appear gently inside the app instead.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Text("Frequency", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(12L, 24L, 48L, 72L, 168L).forEach { hrs ->
                                FilterChip(
                                    selected = settings.checkInFrequencyHours == hrs,
                                    onClick = { onUpdateSettings { it.copy(checkInFrequencyHours = hrs) } },
                                    label = { Text(if (hrs == 168L) "Weekly" else "Every ${hrs}h") }
                                )
                            }
                        }

                        Text("Preferred Check-In Topics", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableTopics.forEach { topic ->
                                val selected = settings.checkInTopics.contains(topic)
                                val isHealth = topic.contains("Health", ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    enabled = !isHealth || settings.allowHealthFollowUps,
                                    onClick = {
                                        val updatedTopics = if (selected) {
                                            settings.checkInTopics - topic
                                        } else {
                                            (settings.checkInTopics + topic).take(8)
                                        }
                                        onUpdateSettings { it.copy(checkInTopics = updatedTopics) }
                                    },
                                    label = { Text(topic) }
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Allow Health Follow-Ups (Off by default)", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = "Unless enabled, check-ins skip any health-related memories.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.allowHealthFollowUps,
                                onCheckedChange = { allow -> onUpdateSettings { it.copy(allowHealthFollowUps = allow) } }
                            )
                        }

                        Text(
                            text = "Quiet Hours: ${settings.quietHoursStart}:00 to ${settings.quietHoursEnd}:00 (No check-ins sent)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(21L to 8L, 22L to 8L, 23L to 9L).forEach { (start, end) ->
                                FilterChip(
                                    selected = settings.quietHoursStart == start && settings.quietHoursEnd == end,
                                    onClick = { onUpdateSettings { it.copy(quietHoursStart = start, quietHoursEnd = end) } },
                                    label = { Text("$start:00–$end:00") }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = onPreviewCheckIn,
                                modifier = Modifier.testTag("preview_checkin_button")
                            ) {
                                Text("Preview Gentle Check-In")
                            }
                            AssistChip(onClick = {}, label = { Text("${logs.size} logged") })
                        }

                        Text(
                            text = "Note: Android background WorkManager schedules may be delayed by OS Doze or manufacturer battery savers; in-app check-ins remain reliable.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Wellbeing, Safety & Account
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Wellbeing & Safety Commitments", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "• Jamat AI is an artificial intelligence companion—it does not have human feelings and should not replace real people.\n• Medical questions receive general guidance only, not diagnoses.\n• Crisis support resources in Morocco: SAMU 15 · Police 19 · Protection Civile 150.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}
