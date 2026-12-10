package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CheckInChannel
import com.example.data.model.CheckInLog
import com.example.data.model.CorrectionType
import com.example.data.model.KbSubmission
import com.example.data.model.LocalDarijaEntry
import com.example.data.model.MemoryCategory
import com.example.data.model.ReplyLanguagePreference
import com.example.data.model.ScriptPreference
import com.example.data.model.SharedDarijaEntry
import com.example.data.model.StructuredMemory
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserCompanionSettings
import com.example.data.model.UserCorrection
import com.example.domain.SafetyAndConsentEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class JamatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use Jamat AI.")
    }

    fun isCurrentUserVerifiedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    fun observeSettings(userId: String): Flow<UserCompanionSettings?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/settings/companion"
        emitAll(
            db.collection("users").document(userId).collection("settings").document("companion")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserCompanionSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logFirestoreFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun getSettingsOnce(userId: String): UserCompanionSettings? {
        val docRef = db.collection("users").document(userId).collection("settings").document("companion")
        val snap = docRef.get().await()
        return if (snap.exists()) {
            snap.toObject(UserCompanionSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else null
    }

    suspend fun saveSettings(settings: UserCompanionSettings): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid).collection("settings").document("companion")
        val docPath = docRef.path
        return try {
            val safeTopics = settings.checkInTopics
                .map { it.trim().take(40) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(8)
            val freq = settings.checkInFrequencyHours.coerceIn(12L, 168L)
            val rate = settings.speechRate.coerceIn(0.5, 2.0)
            val qStart = settings.quietHoursStart.coerceIn(0L, 23L)
            val qEnd = settings.quietHoursEnd.coerceIn(0L, 23L)
            val unanswered = settings.unansweredCheckInCount.coerceIn(0L, 100L)

            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "onboardingCompleted" to settings.onboardingCompleted,
                    "preferredScript" to ScriptPreference.fromRaw(settings.preferredScript).name,
                    "preferredReplyLanguage" to ReplyLanguagePreference.fromRaw(settings.preferredReplyLanguage).name,
                    "memoryEnabled" to settings.memoryEnabled,
                    "learningEnabled" to settings.learningEnabled,
                    "voiceEnabled" to settings.voiceEnabled,
                    "speechRate" to rate,
                    "checkInsEnabled" to settings.checkInsEnabled,
                    "checkInFrequencyHours" to freq,
                    "checkInChannel" to CheckInChannel.fromRaw(settings.checkInChannel).name,
                    "checkInTopics" to safeTopics,
                    "allowHealthFollowUps" to settings.allowHealthFollowUps,
                    "quietHoursStart" to qStart,
                    "quietHoursEnd" to qEnd,
                    "lastCheckInAtMs" to settings.lastCheckInAtMs.coerceAtLeast(0L),
                    "lastUserReplyAtMs" to settings.lastUserReplyAtMs.coerceAtLeast(0L),
                    "unansweredCheckInCount" to unanswered,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "onboardingCompleted" to settings.onboardingCompleted,
                    "preferredScript" to ScriptPreference.fromRaw(settings.preferredScript).name,
                    "preferredReplyLanguage" to ReplyLanguagePreference.fromRaw(settings.preferredReplyLanguage).name,
                    "memoryEnabled" to settings.memoryEnabled,
                    "learningEnabled" to settings.learningEnabled,
                    "voiceEnabled" to settings.voiceEnabled,
                    "speechRate" to rate,
                    "checkInsEnabled" to settings.checkInsEnabled,
                    "checkInFrequencyHours" to freq,
                    "checkInChannel" to CheckInChannel.fromRaw(settings.checkInChannel).name,
                    "checkInTopics" to safeTopics,
                    "allowHealthFollowUps" to settings.allowHealthFollowUps,
                    "quietHoursStart" to qStart,
                    "quietHoursEnd" to qEnd,
                    "lastCheckInAtMs" to settings.lastCheckInAtMs.coerceAtLeast(0L),
                    "lastUserReplyAtMs" to settings.lastUserReplyAtMs.coerceAtLeast(0L),
                    "unansweredCheckInCount" to unanswered,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markUserReplied(nowMs: Long = System.currentTimeMillis()): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid).collection("settings").document("companion")
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "lastUserReplyAtMs" to nowMs.coerceAtLeast(0L),
                        "unansweredCheckInCount" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                saveSettings(
                    UserCompanionSettings(
                        userId = uid,
                        lastUserReplyAtMs = nowMs.coerceAtLeast(0L),
                        unansweredCheckInCount = 0L
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeMemories(userId: String): Flow<List<StructuredMemory>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/memories"
        emitAll(
            db.collection("users").document(userId).collection("memories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StructuredMemory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFirestoreFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveConsentedMemory(
        summary: String,
        category: MemoryCategory,
        sensitive: Boolean,
        sourceSnippet: String
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("memories").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "summary" to summary.trim().ifBlank { "Saved companion note" }.take(400),
                "category" to category.name,
                "sensitive" to (sensitive || category.isSensitiveByDefault),
                "consented" to true,
                "sourceSnippet" to sourceSnippet.trim().take(240),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        memoryId: String,
        summary: String,
        category: MemoryCategory
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("memories").document(memoryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "summary" to summary.trim().ifBlank { "Saved memory" }.take(400),
                    "category" to category.name,
                    "sensitive" to category.isSensitiveByDefault,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("memories").document(memoryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllMemories(memoryIds: List<String>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("memories")
            memoryIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> if (id.isNotBlank()) batch.delete(col.document(id)) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeCorrections(userId: String): Flow<List<UserCorrection>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/corrections"
        emitAll(
            db.collection("users").document(userId).collection("corrections")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserCorrection::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFirestoreFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveCorrection(
        originalPrompt: String,
        aiResponse: String,
        correctionType: CorrectionType,
        preferredPhrase: String,
        explanation: String,
        scriptType: String,
        appliedToPersonalMemory: Boolean,
        sharedCandidateStatus: String = "PRIVATE_ONLY"
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/corrections"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("corrections").document()
            docPath = docRef.path
            val validScript = when (scriptType.uppercase()) {
                "ARABIC", "ARABIZI", "MIXED" -> scriptType.uppercase()
                else -> "MIXED"
            }
            val payload = mapOf(
                "userId" to uid,
                "originalPrompt" to originalPrompt.trim().ifBlank { "Conversation turn" }.take(2000),
                "aiResponse" to aiResponse.trim().ifBlank { "Reply" }.take(4000),
                "correctionType" to correctionType.name,
                "preferredPhrase" to preferredPhrase.trim().ifBlank { "Use natural Darija" }.take(500),
                "explanation" to explanation.trim().take(1000),
                "scriptType" to validScript,
                "appliedToPersonalMemory" to appliedToPersonalMemory,
                "sharedCandidateStatus" to sharedCandidateStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCorrection(
        correctionId: String,
        preferredPhrase: String,
        explanation: String,
        appliedToPersonalMemory: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/corrections/$correctionId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("corrections").document(correctionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "preferredPhrase" to preferredPhrase.trim().ifBlank { "Preferred Darija" }.take(500),
                    "explanation" to explanation.trim().take(1000),
                    "appliedToPersonalMemory" to appliedToPersonalMemory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCorrection(correctionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/corrections/$correctionId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("corrections").document(correctionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeCheckInLogs(userId: String): Flow<List<CheckInLog>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/checkInLogs"
        emitAll(
            db.collection("users").document(userId).collection("checkInLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CheckInLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFirestoreFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun recordCheckInSent(
        messageText: String,
        topic: String,
        channel: String,
        currentSettings: UserCompanionSettings,
        nowMs: Long = System.currentTimeMillis()
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checkInLogs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("checkInLogs").document()
            docPath = docRef.path
            val safeChannel = if (channel == "NOTIFICATION") "NOTIFICATION" else "IN_APP"
            val payload = mapOf(
                "userId" to uid,
                "messageText" to messageText.trim().ifBlank { "Salam! Labas 3lik?" }.take(600),
                "topic" to topic.trim().ifBlank { "Everyday Life" }.take(80),
                "channel" to safeChannel,
                "responded" to false,
                "dismissed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            saveSettings(
                currentSettings.copy(
                    userId = uid,
                    lastCheckInAtMs = nowMs,
                    unansweredCheckInCount = (currentSettings.unansweredCheckInCount + 1L).coerceAtMost(100L)
                )
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCheckInLogStatus(logId: String, responded: Boolean, dismissed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checkInLogs/$logId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("checkInLogs").document(logId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "responded" to responded,
                    "dismissed" to dismissed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeSharedKb(isAdmin: Boolean): Flow<List<SharedDarijaEntry>> = flow {
        val path = "shared_darija_kb"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("status", "APPROVED")
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SharedDarijaEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFirestoreFlowError(error, OperationType.LIST, path, auth.currentUser?.uid.orEmpty())
                    throw error
                }
        )
    }

    suspend fun publishSharedKbEntry(entry: LocalDarijaEntry): Result<String> {
        var docPath = "shared_darija_kb"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("shared_darija_kb").document()
            docPath = docRef.path
            val payload = mapOf(
                "darijaArabic" to entry.darijaArabic.trim().take(400),
                "arabizi" to entry.arabizi.trim().take(400),
                "meaning" to entry.meaning.trim().ifBlank { "Moroccan Darija expression" }.take(500),
                "example" to entry.example.trim().take(600),
                "region" to entry.region.trim().ifBlank { "General Morocco" }.take(80),
                "tags" to entry.tags.map { it.trim().lowercase().take(40) }.filter { it.isNotEmpty() }.take(10),
                "sourceId" to entry.sourceId.trim().ifBlank { "admin_import" }.take(80),
                "sourceName" to entry.sourceName.trim().ifBlank { "Admin Approved Source" }.take(140),
                "license" to entry.license.trim().ifBlank { "Verified Open License" }.take(120),
                "attribution" to entry.attribution.trim().ifBlank { entry.sourceName }.take(300),
                "status" to "APPROVED",
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSharedKbStatus(entryId: String, newStatus: String): Result<Unit> {
        var docPath = "shared_darija_kb/$entryId"
        return try {
            requireUserId()
            val docRef = db.collection("shared_darija_kb").document(entryId)
            docPath = docRef.path
            val safeStatus = if (newStatus == "REVERTED") "REVERTED" else "APPROVED"
            docRef.update(
                mapOf(
                    "status" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeSubmissions(userId: String, isAdmin: Boolean): Flow<List<KbSubmission>> = flow {
        val path = "kb_submissions"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("submittedByUid", userId)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        KbSubmission::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFirestoreFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun submitSharedPhraseCandidate(
        darijaArabic: String,
        arabizi: String,
        meaning: String,
        exampleSentence: String,
        region: String = "General Morocco",
        tags: List<String> = emptyList(),
        attributionType: String = "COMMUNITY_CC0"
    ): Result<String> {
        SafetyAndConsentEngine.validateSafeSharedSubmission(
            arabic = darijaArabic,
            arabizi = arabizi,
            meaning = meaning,
            example = exampleSentence
        ).onFailure { return Result.failure(it) }

        var docPath = "kb_submissions"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("kb_submissions").document()
            docPath = docRef.path
            val payload = mapOf(
                "submittedByUid" to uid,
                "darijaArabic" to darijaArabic.trim().take(400),
                "arabizi" to arabizi.trim().take(400),
                "meaning" to meaning.trim().take(500),
                "exampleSentence" to exampleSentence.trim().take(600),
                "region" to region.trim().ifBlank { "General Morocco" }.take(80),
                "tags" to tags.map { it.trim().lowercase().take(40) }.filter { it.isNotEmpty() }.take(10),
                "attributionType" to attributionType.trim().ifBlank { "COMMUNITY_CC0" }.take(80),
                "safetyCheckPassed" to true,
                "reviewStatus" to SubmissionStatus.PENDING.name,
                "reviewerNotes" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reviewSubmission(
        submission: KbSubmission,
        newStatus: SubmissionStatus,
        reviewerNotes: String
    ): Result<Unit> {
        var docPath = "kb_submissions/${submission.id}"
        return try {
            requireUserId()
            val docRef = db.collection("kb_submissions").document(submission.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "reviewStatus" to newStatus.name,
                    "reviewerNotes" to reviewerNotes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (newStatus == SubmissionStatus.APPROVED) {
                publishSharedKbEntry(
                    LocalDarijaEntry(
                        id = submission.id,
                        darijaArabic = submission.darijaArabic,
                        arabizi = submission.arabizi,
                        meaning = submission.meaning,
                        example = submission.exampleSentence,
                        region = submission.region,
                        tags = submission.tags,
                        sourceId = "community_${submission.id.take(40)}",
                        sourceName = "Jamat AI Community Review",
                        license = submission.attributionType.ifBlank { "CC0 1.0" },
                        attribution = "Verified Jamat AI community phrase"
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun exportUserDataJson(
        settings: UserCompanionSettings,
        memories: List<StructuredMemory>,
        corrections: List<UserCorrection>
    ): String {
        val root = JSONObject()
        root.put("app", "Jamat AI")
        root.put("exportedAtMs", System.currentTimeMillis())
        root.put(
            "settings",
            JSONObject().apply {
                put("preferredScript", settings.preferredScript)
                put("preferredReplyLanguage", settings.preferredReplyLanguage)
                put("memoryEnabled", settings.memoryEnabled)
                put("learningEnabled", settings.learningEnabled)
                put("checkInsEnabled", settings.checkInsEnabled)
                put("checkInChannel", settings.checkInChannel)
            }
        )
        root.put(
            "memories",
            JSONArray().apply {
                memories.forEach { mem ->
                    put(
                        JSONObject().apply {
                            put("id", mem.id)
                            put("category", mem.category)
                            put("sensitive", mem.sensitive)
                            put("summary", mem.summary)
                            put("createdAtSeconds", mem.createdAt?.seconds ?: 0L)
                        }
                    )
                }
            }
        )
        root.put(
            "personalCorrections",
            JSONArray().apply {
                corrections.forEach { corr ->
                    put(
                        JSONObject().apply {
                            put("id", corr.id)
                            put("type", corr.correctionType)
                            put("preferredPhrase", corr.preferredPhrase)
                            put("explanation", corr.explanation)
                            put("appliedToPersonalMemory", corr.appliedToPersonalMemory)
                            put("sharedCandidateStatus", corr.sharedCandidateStatus)
                        }
                    )
                }
            }
        )
        return root.toString(2)
    }

    private fun logFirestoreFlowError(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && (expectedUid.isBlank() || auth.currentUser?.uid == expectedUid)) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    companion object {
        const val ADMIN_EMAIL = "mohamed.jammate@gmail.com"
    }
}
