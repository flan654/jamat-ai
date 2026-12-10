package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatRole
import com.example.data.model.ChatTurn
import com.example.data.model.CheckInChannel
import com.example.data.model.CheckInLog
import com.example.data.model.CorrectionType
import com.example.data.model.FeedbackState
import com.example.data.model.KbSubmission
import com.example.data.model.MemoryCategory
import com.example.data.model.OpenSourceModel
import com.example.data.model.ReplyLanguagePreference
import com.example.data.model.ScriptPreference
import com.example.data.model.SharedDarijaEntry
import com.example.data.model.StructuredMemory
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserCompanionSettings
import com.example.data.model.UserCorrection
import com.example.data.remote.OpenSourceAiService
import com.example.data.repository.BrainRepository
import com.example.data.repository.JamatRepository
import com.example.domain.DarijaEvaluator
import com.example.domain.DarijaKnowledgeBase
import com.example.domain.JamatCompanionEngine
import com.example.domain.MemoryConsentCandidate
import com.example.domain.SafetyAndConsentEngine
import com.example.domain.SuiteCaseResult
import com.example.voice.VoiceAssistantHelper
import com.example.voice.VoiceUiState
import com.example.worker.CheckInPolicy
import com.example.worker.CheckInScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JamatUiControls(
    val selectedModelId: String = OpenSourceAiService.PRIMARY_MODEL,
    val availableModels: List<OpenSourceModel> = OpenSourceModel.defaultCatalog,
    val isSending: Boolean = false,
    val isAdmin: Boolean = false,
    val pendingMemoryCandidate: MemoryConsentCandidate? = null,
    val showHealthDisclaimerBanner: Boolean = false,
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val diagnosticResults: List<SuiteCaseResult> = emptyList(),
    val lastDetectedInputLanguage: String = "DARIJA",
    val lastNaturalnessScore: Int? = null,
    val voiceTranscriptDraft: String? = null
)

class JamatViewModel(
    private val appContext: Context,
    private val chatRepository: BrainRepository,
    private val jamatRepository: JamatRepository,
    private val aiService: OpenSourceAiService,
    private val companionEngine: JamatCompanionEngine,
    private val voiceHelper: VoiceAssistantHelper,
    private val currentUserId: String
) : ViewModel() {

    private val isAdminFlag = jamatRepository.isCurrentUserVerifiedAdmin()

    private val _controls = MutableStateFlow(
        JamatUiControls(isAdmin = isAdminFlag)
    )
    val controls: StateFlow<JamatUiControls> = _controls.asStateFlow()

    val voiceState: StateFlow<VoiceUiState> = voiceHelper.state

    val settingsState: StateFlow<UiState<UserCompanionSettings?>> =
        jamatRepository.observeSettings(currentUserId)
            .map<UserCompanionSettings?, UiState<UserCompanionSettings?>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to load companion settings")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatTurn>>> =
        chatRepository.observeMessages(currentUserId)
            .map<List<ChatTurn>, UiState<List<ChatTurn>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to load conversation")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val memoriesState: StateFlow<UiState<List<StructuredMemory>>> =
        jamatRepository.observeMemories(currentUserId)
            .map<List<StructuredMemory>, UiState<List<StructuredMemory>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to load memories")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val correctionsState: StateFlow<UiState<List<UserCorrection>>> =
        jamatRepository.observeCorrections(currentUserId)
            .map<List<UserCorrection>, UiState<List<UserCorrection>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to load personal corrections")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val checkInLogsState: StateFlow<UiState<List<CheckInLog>>> =
        jamatRepository.observeCheckInLogs(currentUserId)
            .map<List<CheckInLog>, UiState<List<CheckInLog>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to load check-in history")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val sharedKbState: StateFlow<UiState<List<SharedDarijaEntry>>> =
        jamatRepository.observeSharedKb(isAdmin = isAdminFlag)
            .map<List<SharedDarijaEntry>, UiState<List<SharedDarijaEntry>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to load shared Darija KB")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val submissionsState: StateFlow<UiState<List<KbSubmission>>> =
        jamatRepository.observeSubmissions(userId = currentUserId, isAdmin = isAdminFlag)
            .map<List<KbSubmission>, UiState<List<KbSubmission>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to load phrase submissions")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            val discovered = aiService.fetchAvailableModels()
            _controls.update { state ->
                val chosen = if (discovered.any { it.id == state.selectedModelId }) {
                    state.selectedModelId
                } else {
                    discovered.firstOrNull()?.id ?: state.selectedModelId
                }
                state.copy(availableModels = discovered, selectedModelId = chosen)
            }
        }
    }

    private fun currentSettingsOrDefault(): UserCompanionSettings {
        return (settingsState.value as? UiState.Success)?.data
            ?: UserCompanionSettings(userId = currentUserId)
    }

    private fun unwrapFirestoreError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return UiState.Error(rootError.message ?: fallback)
    }

    fun selectModel(modelId: String) {
        _controls.update { it.copy(selectedModelId = modelId, errorBanner = null) }
    }

    fun dismissBanners() {
        _controls.update { it.copy(statusBanner = null, errorBanner = null, showHealthDisclaimerBanner = false) }
        voiceHelper.clearStatusNote()
    }

    fun clearVoiceDraft() {
        _controls.update { it.copy(voiceTranscriptDraft = null) }
    }

    fun completeOnboarding(
        scriptPreference: ScriptPreference,
        replyLanguagePreference: ReplyLanguagePreference,
        memoryEnabled: Boolean,
        checkInsEnabled: Boolean
    ) {
        val updated = currentSettingsOrDefault().copy(
            userId = currentUserId,
            onboardingCompleted = true,
            preferredScript = scriptPreference.name,
            preferredReplyLanguage = replyLanguagePreference.name,
            memoryEnabled = memoryEnabled,
            learningEnabled = true,
            checkInsEnabled = checkInsEnabled
        )
        viewModelScope.launch {
            val res = jamatRepository.saveSettings(updated)
            if (res.isSuccess) {
                CheckInScheduler.syncSchedule(appContext, updated)
            } else {
                _controls.update {
                    it.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Failed to save onboarding settings.")
                }
            }
        }
    }

    fun updateSettings(transform: (UserCompanionSettings) -> UserCompanionSettings) {
        val updated = transform(currentSettingsOrDefault()).copy(userId = currentUserId)
        viewModelScope.launch {
            val res = jamatRepository.saveSettings(updated)
            if (res.isSuccess) {
                CheckInScheduler.syncSchedule(appContext, updated)
                _controls.update { it.copy(statusBanner = "Preferences saved.") }
            } else {
                _controls.update {
                    it.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Failed to save preferences.")
                }
            }
        }
    }

    fun sendPrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank() || _controls.value.isSending) return

        val settings = currentSettingsOrDefault()
        val recentHistory = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val memories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        val corrections = (correctionsState.value as? UiState.Success)?.data.orEmpty()
        val sharedKb = (sharedKbState.value as? UiState.Success)?.data.orEmpty()
        val modelId = _controls.value.selectedModelId

        val candidate = SafetyAndConsentEngine.detectMemoryConsentCandidate(prompt)
        val shouldAskConsent = candidate != null && (settings.memoryEnabled || candidate.sensitive ||
            prompt.lowercase().let { it.contains("remember") || it.contains("3qel") || it.contains("عقل") })

        viewModelScope.launch {
            _controls.update {
                it.copy(
                    isSending = true,
                    errorBanner = null,
                    statusBanner = null,
                    pendingMemoryCandidate = if (shouldAskConsent) candidate else it.pendingMemoryCandidate
                )
            }

            jamatRepository.markUserReplied()

            val activeCheckIn = (checkInLogsState.value as? UiState.Success)?.data
                ?.firstOrNull { !it.responded && !it.dismissed }
            if (activeCheckIn != null) {
                jamatRepository.updateCheckInLogStatus(activeCheckIn.id, responded = true, dismissed = false)
            }

            val saveUserRes = chatRepository.createChatTurn(
                role = ChatRole.USER.name,
                content = prompt,
                modelUsed = modelId
            )
            if (saveUserRes.isFailure) {
                _controls.update {
                    it.copy(
                        isSending = false,
                        errorBanner = saveUserRes.exceptionOrNull()?.localizedMessage ?: "Could not save message."
                    )
                }
                return@launch
            }

            val replyResult = companionEngine.generateCompanionReply(
                userInput = prompt,
                recentHistory = recentHistory,
                settings = settings,
                memories = memories,
                corrections = corrections,
                sharedKb = sharedKb,
                modelId = modelId
            )

            replyResult.fold(
                onSuccess = { reply ->
                    chatRepository.createChatTurn(
                        role = ChatRole.ASSISTANT.name,
                        content = reply.content,
                        modelUsed = if (reply.isCrisisOverride) "safety-protocol" else modelId,
                        appliedRuleTitles = reply.ragSourcesUsed.take(4),
                        preFlightFixed = reply.isHealthNotice || reply.isCrisisOverride,
                        preFlightNote = when {
                            reply.isCrisisOverride -> "Crisis support info provided (Moroccan emergency contacts included)."
                            reply.isHealthNotice -> "Health reminder: Jamat AI does not diagnose or replace medical advice."
                            reply.appliedCorrectionCount > 0 -> "Applied ${reply.appliedCorrectionCount} of your personal Darija preferences."
                            else -> ""
                        }
                    )
                    _controls.update {
                        it.copy(
                            isSending = false,
                            showHealthDisclaimerBanner = reply.isHealthNotice,
                            lastDetectedInputLanguage = reply.detectedInputLanguage,
                            lastNaturalnessScore = reply.naturalnessScore
                        )
                    }
                    if (settings.voiceEnabled && voiceHelper.state.value.ttsReady) {
                        // Do not auto-play unexpectedly unless user taps Listen; keeps control with user.
                    }
                },
                onFailure = { err ->
                    _controls.update {
                        it.copy(
                            isSending = false,
                            errorBanner = "Couldn't reach AI service: ${err.localizedMessage ?: "Check connection and retry."}"
                        )
                    }
                }
            )
        }
    }

    fun confirmSavePendingMemory(editedSummary: String, category: MemoryCategory) {
        val candidate = _controls.value.pendingMemoryCandidate ?: return
        val settings = currentSettingsOrDefault()
        viewModelScope.launch {
            if (!settings.memoryEnabled) {
                jamatRepository.saveSettings(settings.copy(userId = currentUserId, memoryEnabled = true))
            }
            val res = jamatRepository.saveConsentedMemory(
                summary = editedSummary.ifBlank { candidate.suggestedSummary },
                category = category,
                sensitive = category.isSensitiveByDefault || candidate.sensitive,
                sourceSnippet = candidate.sourceSnippet
            )
            _controls.update {
                if (res.isSuccess) {
                    it.copy(pendingMemoryCandidate = null, statusBanner = "Memory saved privately with your permission.")
                } else {
                    it.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Failed to save memory.")
                }
            }
        }
    }

    fun dismissPendingMemory() {
        _controls.update { it.copy(pendingMemoryCandidate = null) }
    }

    fun addManualMemory(summary: String, category: MemoryCategory) {
        if (summary.isBlank()) return
        val settings = currentSettingsOrDefault()
        viewModelScope.launch {
            if (!settings.memoryEnabled) {
                jamatRepository.saveSettings(settings.copy(userId = currentUserId, memoryEnabled = true))
            }
            val res = jamatRepository.saveConsentedMemory(
                summary = summary,
                category = category,
                sensitive = category.isSensitiveByDefault,
                sourceSnippet = "Added manually"
            )
            _controls.update {
                if (res.isSuccess) it.copy(statusBanner = "Memory added.")
                else it.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Could not add memory.")
            }
        }
    }

    fun updateMemory(memoryId: String, summary: String, category: MemoryCategory) {
        viewModelScope.launch {
            val res = jamatRepository.updateMemory(memoryId, summary, category)
            if (res.isFailure) {
                _controls.update { it.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Update failed.") }
            } else {
                _controls.update { it.copy(statusBanner = "Memory updated.") }
            }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            val res = jamatRepository.deleteMemory(memoryId)
            if (res.isFailure) {
                _controls.update { it.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Delete failed.") }
            }
        }
    }

    fun clearAllMemories() {
        val ids = (memoriesState.value as? UiState.Success)?.data?.map { it.id }.orEmpty()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val res = jamatRepository.clearAllMemories(ids)
            _controls.update {
                if (res.isSuccess) it.copy(statusBanner = "All saved memories cleared.")
                else it.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Failed to clear memories.")
            }
        }
    }

    fun verifyAssistantTurn(turn: ChatTurn) {
        if (turn.feedbackEnum() == FeedbackState.VERIFIED) return
        viewModelScope.launch {
            chatRepository.updateChatFeedback(turn.id, FeedbackState.VERIFIED)
            _controls.update { it.copy(statusBanner = "Marked reply as helpful Darija.") }
        }
    }

    fun submitCorrection(
        assistantTurn: ChatTurn,
        precedingUserPrompt: String,
        correctionType: CorrectionType,
        preferredPhrase: String,
        explanation: String,
        alsoProposeShared: Boolean
    ) {
        if (preferredPhrase.isBlank()) return
        val script = DarijaEvaluator.detectScript(preferredPhrase)
        viewModelScope.launch {
            chatRepository.updateChatFeedback(assistantTurn.id, FeedbackState.FLAGGED)

            var sharedStatus = "PRIVATE_ONLY"
            if (alsoProposeShared) {
                val subRes = jamatRepository.submitSharedPhraseCandidate(
                    darijaArabic = if (script == "ARABIC") preferredPhrase else "",
                    arabizi = if (script == "ARABIZI") preferredPhrase else "",
                    meaning = explanation.ifBlank { "Community-suggested Darija phrase" },
                    exampleSentence = preferredPhrase,
                    attributionType = "COMMUNITY_CC0"
                )
                if (subRes.isSuccess) {
                    sharedStatus = "PENDING_REVIEW"
                } else {
                    _controls.update {
                        it.copy(
                            errorBanner = subRes.exceptionOrNull()?.localizedMessage
                                ?: "Shared proposal blocked by privacy/safety check; saved privately only."
                        )
                    }
                }
            }

            val corrRes = jamatRepository.saveCorrection(
                originalPrompt = precedingUserPrompt.ifBlank { "Conversation turn" },
                aiResponse = assistantTurn.content,
                correctionType = correctionType,
                preferredPhrase = preferredPhrase,
                explanation = explanation,
                scriptType = script,
                appliedToPersonalMemory = true,
                sharedCandidateStatus = sharedStatus
            )

            _controls.update {
                if (corrRes.isSuccess) {
                    val msg = if (sharedStatus == "PENDING_REVIEW") {
                        "Saved to your personal Darija context and submitted (sanitized) for KB review."
                    } else {
                        "Saved to your personal Darija preferences for future chats."
                    }
                    it.copy(statusBanner = msg)
                } else {
                    it.copy(errorBanner = corrRes.exceptionOrNull()?.localizedMessage ?: "Failed to save correction.")
                }
            }
        }
    }

    fun updateCorrection(correctionId: String, preferredPhrase: String, explanation: String, active: Boolean) {
        viewModelScope.launch {
            val res = jamatRepository.updateCorrection(correctionId, preferredPhrase, explanation, active)
            if (res.isFailure) {
                _controls.update { it.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Update failed.") }
            }
        }
    }

    fun deleteCorrection(correctionId: String) {
        viewModelScope.launch {
            jamatRepository.deleteCorrection(correctionId)
        }
    }

    fun clearChat() {
        val ids = (messagesState.value as? UiState.Success)?.data?.map { it.id }.orEmpty()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            chatRepository.clearChatHistory(ids)
        }
    }

    fun respondToCheckIn(log: CheckInLog) {
        viewModelScope.launch {
            jamatRepository.updateCheckInLogStatus(log.id, responded = true, dismissed = false)
            jamatRepository.markUserReplied()
            chatRepository.createChatTurn(
                role = ChatRole.ASSISTANT.name,
                content = log.messageText,
                modelUsed = "checkin-companion",
                appliedRuleTitles = listOf("Opt-in Check-In · ${log.topic}")
            )
        }
    }

    fun dismissCheckIn(log: CheckInLog) {
        viewModelScope.launch {
            jamatRepository.updateCheckInLogStatus(log.id, responded = false, dismissed = true)
        }
    }

    fun triggerPreviewCheckIn() {
        val settings = currentSettingsOrDefault()
        if (!settings.checkInsEnabled) {
            _controls.update {
                it.copy(errorBanner = "Enable Opt-In Check-Ins first before previewing.")
            }
            return
        }
        val memories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        val (topic, msg) = CheckInPolicy.generateGentleCheckInMessage(settings, memories)
        viewModelScope.launch {
            val notified = if (settings.checkInChannelEnum() == CheckInChannel.IN_APP_AND_NOTIFICATION) {
                CheckInScheduler.postNotificationIfPermitted(
                    context = appContext,
                    title = "Jamat AI · $topic",
                    body = msg
                )
            } else {
                false
            }
            jamatRepository.recordCheckInSent(
                messageText = msg,
                topic = topic,
                channel = if (notified) "NOTIFICATION" else "IN_APP",
                currentSettings = settings
            )
            _controls.update {
                it.copy(
                    statusBanner = if (notified) {
                        "Gentle check-in notification sent & logged."
                    } else {
                        "Gentle in-app check-in created (no OS notification needed)."
                    }
                )
            }
        }
    }

    fun importLicensedKbJson(rawJson: String) {
        if (!isAdminFlag) {
            _controls.update { it.copy(errorBanner = "Admin verification required to import shared KB material.") }
            return
        }
        val parsed = DarijaKnowledgeBase.parseApprovedImportJson(rawJson)
        parsed.fold(
            onSuccess = { entries ->
                viewModelScope.launch {
                    var count = 0
                    entries.forEach { entry ->
                        if (jamatRepository.publishSharedKbEntry(entry).isSuccess) count++
                    }
                    _controls.update {
                        it.copy(statusBanner = "Imported $count verified entry(ies) into shared Darija KB.")
                    }
                }
            },
            onFailure = { err ->
                _controls.update { it.copy(errorBanner = err.localizedMessage ?: "Import rejected.") }
            }
        )
    }

    fun reviewSubmission(submission: KbSubmission, newStatus: SubmissionStatus, notes: String) {
        if (!isAdminFlag) return
        viewModelScope.launch {
            val res = jamatRepository.reviewSubmission(submission, newStatus, notes)
            _controls.update {
                if (res.isSuccess) it.copy(statusBanner = "Submission marked ${newStatus.label}.")
                else it.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Review action failed.")
            }
        }
    }

    fun toggleSharedEntryStatus(entry: SharedDarijaEntry) {
        if (!isAdminFlag) return
        val next = if (entry.status == "APPROVED") "REVERTED" else "APPROVED"
        viewModelScope.launch {
            val res = jamatRepository.toggleSharedKbStatus(entry.id, next)
            if (res.isSuccess) {
                _controls.update { it.copy(statusBanner = "Entry marked $next.") }
            }
        }
    }

    fun runDiagnosticSuite() {
        val corrections = (correctionsState.value as? UiState.Success)?.data.orEmpty()
        val results = DarijaEvaluator.runStaticDiagnosticSuite(corrections)
        _controls.update {
            it.copy(
                diagnosticResults = results,
                statusBanner = "Evaluated ${results.size} Darija real-world test cases."
            )
        }
    }

    fun buildExportJson(): String {
        val settings = currentSettingsOrDefault()
        val memories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        val corrections = (correctionsState.value as? UiState.Success)?.data.orEmpty()
        return jamatRepository.exportUserDataJson(settings, memories, corrections)
    }

    fun startVoiceListening() {
        val settings = currentSettingsOrDefault()
        val localeTag = when (settings.replyLanguageEnum()) {
            ReplyLanguagePreference.DARIJA -> "ar-MA"
            ReplyLanguagePreference.MIRROR -> "ar-MA"
        }
        voiceHelper.startListening(localeTag) { spoken ->
            _controls.update { it.copy(voiceTranscriptDraft = spoken) }
        }
    }

    fun stopVoiceListening() {
        voiceHelper.stopListening()
    }

    fun speakMessage(text: String) {
        val settings = currentSettingsOrDefault()
        val lang = DarijaEvaluator.detectInputLanguage(text)
        voiceHelper.speak(text, speechRate = settings.speechRate.toFloat(), detectedLanguage = lang)
    }

    fun stopSpeaking() {
        voiceHelper.stopSpeaking()
    }

    override fun onCleared() {
        voiceHelper.release()
        super.onCleared()
    }

    private companion object {
        const val TAG = "JamatViewModel"
    }
}
