package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MistakeCategory(val label: String, val shortTag: String) {
    LOGIC_FLAW("Logic Flaw", "LOGIC"),
    HALLUCINATION("Hallucination", "FACT"),
    INSTRUCTION_MISS("Instruction Miss", "SPEC"),
    TONE_STYLE("Tone & Clarity", "STYLE"),
    EDGE_CASE("Edge Case Blindspot", "EDGE"),
    MATH_CODE("Math & Code Bug", "CODE");

    companion object {
        fun fromRaw(raw: String?): MistakeCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LOGIC_FLAW
    }
}

enum class RuleStatus(val label: String) {
    ACTIVE("Active"),
    MASTERED("Mastered"),
    ARCHIVED("Archived");

    companion object {
        fun fromRaw(raw: String?): RuleStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

enum class RuleSource(val label: String) {
    USER_CORRECTION("User Correction"),
    AUTO_SELF_PLAY("Auto Self-Play"),
    PREFLIGHT_CRITIC("Pre-Flight Critic");

    companion object {
        fun fromRaw(raw: String?): RuleSource =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: USER_CORRECTION
    }
}

enum class ChatRole {
    USER,
    ASSISTANT;

    companion object {
        fun fromRaw(raw: String?): ChatRole =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ASSISTANT
    }
}

enum class FeedbackState {
    NONE,
    VERIFIED,
    FLAGGED;

    companion object {
        fun fromRaw(raw: String?): FeedbackState =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class MistakeOrigin {
    CHAT,
    AUTO_TRAIN;

    companion object {
        fun fromRaw(raw: String?): MistakeOrigin =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: CHAT
    }
}

@Keep
@IgnoreExtraProperties
data class LearnedRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val ruleText: String = "",
    val category: String = MistakeCategory.LOGIC_FLAW.name,
    val triggerKeywords: List<String> = emptyList(),
    val confidence: Double = 0.65,
    val timesApplied: Long = 0L,
    val timesSucceeded: Long = 0L,
    val status: String = RuleStatus.ACTIVE.name,
    val source: String = RuleSource.USER_CORRECTION.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): MistakeCategory = MistakeCategory.fromRaw(category)
    fun statusEnum(): RuleStatus = RuleStatus.fromRaw(status)
    fun sourceEnum(): RuleSource = RuleSource.fromRaw(source)
}

@Keep
@IgnoreExtraProperties
data class MistakeEpisode(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val flawedResponse: String = "",
    val correctionNote: String = "",
    val rootCause: String = "",
    val category: String = MistakeCategory.LOGIC_FLAW.name,
    val modelUsed: String = "mistral",
    val distilledRuleId: String = "",
    val distilledRuleSummary: String = "",
    val origin: String = MistakeOrigin.CHAT.name,
    val resolved: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): MistakeCategory = MistakeCategory.fromRaw(category)
    fun originEnum(): MistakeOrigin = MistakeOrigin.fromRaw(origin)
}

@Keep
@IgnoreExtraProperties
data class ChatTurn(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = ChatRole.USER.name,
    val content: String = "",
    val modelUsed: String = "",
    val appliedRuleIds: List<String> = emptyList(),
    val appliedRuleTitles: List<String> = emptyList(),
    val preFlightFixed: Boolean = false,
    val preFlightNote: String = "",
    val feedbackState: String = FeedbackState.NONE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): ChatRole = ChatRole.fromRaw(role)
    fun feedbackEnum(): FeedbackState = FeedbackState.fromRaw(feedbackState)
}

@Keep
@IgnoreExtraProperties
data class SelfPlayRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val topic: String = "",
    val challengePrompt: String = "",
    val attemptResponse: String = "",
    val judgeVerdict: String = "",
    val passed: Boolean = false,
    val scoreDelta: Long = 0L,
    val modelUsed: String = "mistral",
    val learnedRuleTitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class OpenSourceModel(
    val id: String,
    val displayName: String,
    val description: String,
    val badge: String
) {
    companion object {
        val defaultCatalog: List<OpenSourceModel> = listOf(
            OpenSourceModel(
                id = "gemini-4-hydrogen",
                displayName = "Gemini 4 Hydrogen",
                description = "Flagship speed & Moroccan Darija fluency (auto-failover enabled)",
                badge = "Default"
            ),
            OpenSourceModel(
                id = "gemini-3.5-flash-lite",
                displayName = "Gemini 3.5 Flash-Lite",
                description = "Ultra-fast lightweight conversational replies",
                badge = "Fast"
            ),
            OpenSourceModel(
                id = "gemini-3.8-flash",
                displayName = "Gemini 3.8 Flash",
                description = "Balanced Darija, French & Amazigh reasoning",
                badge = "Flash"
            )
        )
    }
}
