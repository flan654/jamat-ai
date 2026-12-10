package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ScriptPreference(val label: String, val description: String) {
    AUTO("Mirror Me (Auto)", "Follow Arabic or Arabizi automatically based on how you write"),
    ARABIC("Arabic Script (العربية)", "Reply in natural Moroccan Darija using Arabic letters"),
    ARABIZI("Arabizi (Latin)", "Reply in Latin-script Darija (e.g., labas, wakha, mzyan)");

    companion object {
        fun fromRaw(raw: String?): ScriptPreference =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

enum class ReplyLanguagePreference(val label: String) {
    DARIJA("Moroccan Darija Default"),
    MIRROR("Match My Message Language");

    companion object {
        fun fromRaw(raw: String?): ReplyLanguagePreference =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DARIJA
    }
}

enum class MemoryCategory(val label: String, val isSensitiveByDefault: Boolean) {
    PREFERENCE("Preference", false),
    INTEREST("Interest & Hobby", false),
    PROJECT("Ongoing Project", false),
    GENERAL("General Context", false),
    RELATIONSHIP("Relationship", true),
    HEALTH("Health & Wellbeing", true),
    FINANCE("Finance & Work Pay", true),
    LOCATION("Location & Identity", true);

    companion object {
        fun fromRaw(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: GENERAL
    }
}

enum class CorrectionType(val label: String) {
    WRONG_MEANING("That's not what this means"),
    BETTER_DARIJA("Use this Darija phrase"),
    REMEMBER_PREFERENCE("Remember this preference");

    companion object {
        fun fromRaw(raw: String?): CorrectionType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BETTER_DARIJA
    }
}

enum class CheckInChannel(val label: String) {
    IN_APP_ONLY("In-App Gentle Reminders Only"),
    IN_APP_AND_NOTIFICATION("Background Notification + In-App");

    companion object {
        fun fromRaw(raw: String?): CheckInChannel =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: IN_APP_ONLY
    }
}

enum class SubmissionStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    REVERTED("Reverted");

    companion object {
        fun fromRaw(raw: String?): SubmissionStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserCompanionSettings(
    @DocumentId val id: String = "companion",
    val userId: String = "",
    val onboardingCompleted: Boolean = false,
    val preferredScript: String = ScriptPreference.AUTO.name,
    val preferredReplyLanguage: String = ReplyLanguagePreference.DARIJA.name,
    val memoryEnabled: Boolean = false,
    val learningEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val speechRate: Double = 1.0,
    val checkInsEnabled: Boolean = false,
    val checkInFrequencyHours: Long = 24L,
    val checkInChannel: String = CheckInChannel.IN_APP_ONLY.name,
    val checkInTopics: List<String> = listOf("Everyday Life", "Darija Practice"),
    val allowHealthFollowUps: Boolean = false,
    val quietHoursStart: Long = 22L,
    val quietHoursEnd: Long = 8L,
    val lastCheckInAtMs: Long = 0L,
    val lastUserReplyAtMs: Long = 0L,
    val unansweredCheckInCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun scriptEnum(): ScriptPreference = ScriptPreference.fromRaw(preferredScript)
    fun replyLanguageEnum(): ReplyLanguagePreference = ReplyLanguagePreference.fromRaw(preferredReplyLanguage)
    fun checkInChannelEnum(): CheckInChannel = CheckInChannel.fromRaw(checkInChannel)
}

@Keep
@IgnoreExtraProperties
data class StructuredMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val summary: String = "",
    val category: String = MemoryCategory.GENERAL.name,
    val sensitive: Boolean = false,
    val consented: Boolean = true,
    val sourceSnippet: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): MemoryCategory = MemoryCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class UserCorrection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val originalPrompt: String = "",
    val aiResponse: String = "",
    val correctionType: String = CorrectionType.BETTER_DARIJA.name,
    val preferredPhrase: String = "",
    val explanation: String = "",
    val scriptType: String = "MIXED",
    val appliedToPersonalMemory: Boolean = true,
    val sharedCandidateStatus: String = "PRIVATE_ONLY",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun correctionTypeEnum(): CorrectionType = CorrectionType.fromRaw(correctionType)
}

@Keep
@IgnoreExtraProperties
data class CheckInLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val messageText: String = "",
    val topic: String = "Everyday Life",
    val channel: String = "IN_APP",
    val responded: Boolean = false,
    val dismissed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedDarijaEntry(
    @DocumentId val id: String = "",
    val darijaArabic: String = "",
    val arabizi: String = "",
    val meaning: String = "",
    val example: String = "",
    val region: String = "General Morocco",
    val tags: List<String> = emptyList(),
    val sourceId: String = "",
    val sourceName: String = "",
    val license: String = "",
    val attribution: String = "",
    val status: String = "APPROVED",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class KbSubmission(
    @DocumentId val id: String = "",
    val submittedByUid: String = "",
    val darijaArabic: String = "",
    val arabizi: String = "",
    val meaning: String = "",
    val exampleSentence: String = "",
    val region: String = "General Morocco",
    val tags: List<String> = emptyList(),
    val attributionType: String = "COMMUNITY_CC0",
    val safetyCheckPassed: Boolean = true,
    val reviewStatus: String = SubmissionStatus.PENDING.name,
    val reviewerNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): SubmissionStatus = SubmissionStatus.fromRaw(reviewStatus)
}

enum class SourceApprovalStatus(val label: String) {
    VERIFIED_BUNDLED("Verified & Bundled"),
    NON_COMMERCIAL_HOLD("CC BY-NC (Hold for Non-Commercial Review)"),
    GATED_MANUAL_IMPORT("Requires Manual License Acceptance")
}

data class VerifiedSourceInfo(
    val sourceId: String,
    val name: String,
    val repositoryUrl: String,
    val license: String,
    val attribution: String,
    val languageTag: String,
    val approvalStatus: SourceApprovalStatus,
    val coverageNotes: String,
    val knownGaps: String
)

data class LocalDarijaEntry(
    val id: String,
    val darijaArabic: String,
    val arabizi: String,
    val meaning: String,
    val example: String,
    val region: String,
    val tags: List<String>,
    val sourceId: String,
    val sourceName: String,
    val license: String,
    val attribution: String
)
