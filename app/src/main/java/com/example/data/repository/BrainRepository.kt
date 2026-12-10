package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ChatTurn
import com.example.data.model.FeedbackState
import com.example.data.model.LearnedRule
import com.example.data.model.MistakeCategory
import com.example.data.model.MistakeEpisode
import com.example.data.model.MistakeOrigin
import com.example.data.model.RuleSource
import com.example.data.model.RuleStatus
import com.example.data.model.SelfPlayRun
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

class BrainRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeRules(userId: String): Flow<List<LearnedRule>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/rules"
        emitAll(
            db.collection("users").document(userId).collection("rules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LearnedRule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMistakes(userId: String): Flow<List<MistakeEpisode>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/mistakes"
        emitAll(
            db.collection("users").document(userId).collection("mistakes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MistakeEpisode::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String): Flow<List<ChatTurn>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/messages"
        emitAll(
            db.collection("users").document(userId).collection("messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatTurn::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTrainingRuns(userId: String): Flow<List<SelfPlayRun>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/trainingRuns"
        emitAll(
            db.collection("users").document(userId).collection("trainingRuns")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SelfPlayRun::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRule(
        title: String,
        ruleText: String,
        category: MistakeCategory,
        triggerKeywords: List<String>,
        source: RuleSource,
        confidence: Double = 0.65
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rules"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("rules").document()
            docPath = docRef.path
            val safeKeywords = triggerKeywords
                .map { it.trim().lowercase().take(60) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(10)

            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Distilled Guardrail" }.take(140),
                "ruleText" to ruleText.trim().ifBlank { "Verify reasoning and constraints carefully." }.take(600),
                "category" to category.name,
                "triggerKeywords" to safeKeywords,
                "confidence" to confidence.coerceIn(0.0, 1.0),
                "timesApplied" to 0L,
                "timesSucceeded" to 0L,
                "status" to RuleStatus.ACTIVE.name,
                "source" to source.name,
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

    suspend fun updateRuleOutcome(
        rule: LearnedRule,
        succeeded: Boolean,
        mutatedRuleText: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rules/${rule.id}"
        return try {
            val uid = requireUserId()
            require(rule.id.isNotBlank()) { "Rule ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("rules").document(rule.id)
            docPath = docRef.path

            val newApplied = (rule.timesApplied + 1L).coerceAtMost(1_000_000L)
            val newSucceeded = if (succeeded) (rule.timesSucceeded + 1L).coerceAtMost(1_000_000L) else rule.timesSucceeded
            val newConfidence = if (succeeded) {
                (rule.confidence + 0.10).coerceIn(0.0, 1.0)
            } else {
                (rule.confidence - 0.08).coerceIn(0.15, 1.0)
            }
            val newStatus = if (newConfidence >= 0.85 && newSucceeded >= 3L) {
                RuleStatus.MASTERED.name
            } else if (rule.statusEnum() == RuleStatus.ARCHIVED) {
                RuleStatus.ARCHIVED.name
            } else {
                RuleStatus.ACTIVE.name
            }

            val updates = mutableMapOf<String, Any>(
                "timesApplied" to newApplied,
                "timesSucceeded" to newSucceeded,
                "confidence" to newConfidence,
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!mutatedRuleText.isNullOrBlank()) {
                updates["ruleText"] = mutatedRuleText.trim().take(600)
            }

            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRuleDetails(
        ruleId: String,
        title: String,
        ruleText: String,
        status: RuleStatus
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rules/$ruleId"
        return try {
            val uid = requireUserId()
            require(ruleId.isNotBlank()) { "Rule ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("rules").document(ruleId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to title.trim().ifBlank { "Guardrail Rule" }.take(140),
                    "ruleText" to ruleText.trim().ifBlank { "Follow verified constraints." }.take(600),
                    "status" to status.name,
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

    suspend fun deleteRule(ruleId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rules/$ruleId"
        return try {
            val uid = requireUserId()
            require(ruleId.isNotBlank()) { "Rule ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("rules").document(ruleId)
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

    suspend fun createMistakeEpisode(
        prompt: String,
        flawedResponse: String,
        correctionNote: String,
        rootCause: String,
        category: MistakeCategory,
        modelUsed: String,
        distilledRuleId: String,
        distilledRuleSummary: String,
        origin: MistakeOrigin,
        resolved: Boolean = true
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/mistakes"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("mistakes").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "prompt" to prompt.trim().ifBlank { "Prompt" }.take(2000),
                "flawedResponse" to flawedResponse.trim().ifBlank { "Response" }.take(4000),
                "correctionNote" to correctionNote.trim().take(1500),
                "rootCause" to rootCause.trim().ifBlank { "Reasoning error identified." }.take(800),
                "category" to category.name,
                "modelUsed" to modelUsed.trim().ifBlank { "mistral" }.take(80),
                "distilledRuleId" to distilledRuleId.trim().take(128),
                "distilledRuleSummary" to distilledRuleSummary.trim().take(300),
                "origin" to origin.name,
                "resolved" to resolved,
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

    suspend fun createChatTurn(
        role: String,
        content: String,
        modelUsed: String = "",
        appliedRuleIds: List<String> = emptyList(),
        appliedRuleTitles: List<String> = emptyList(),
        preFlightFixed: Boolean = false,
        preFlightNote: String = "",
        feedbackState: FeedbackState = FeedbackState.NONE
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/messages"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("messages").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "role" to role,
                "content" to content.trim().ifBlank { "..." }.take(8000),
                "modelUsed" to modelUsed.trim().take(80),
                "appliedRuleIds" to appliedRuleIds.map { it.take(128) }.take(10),
                "appliedRuleTitles" to appliedRuleTitles.map { it.take(140) }.take(10),
                "preFlightFixed" to preFlightFixed,
                "preFlightNote" to preFlightNote.trim().take(400),
                "feedbackState" to feedbackState.name,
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

    suspend fun updateChatFeedback(messageId: String, feedbackState: FeedbackState): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(messageId.isNotBlank()) { "Message ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("messages").document(messageId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "feedbackState" to feedbackState.name,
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

    suspend fun clearChatHistory(messageIds: List<String>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/messages"
        return try {
            val uid = requireUserId()
            val collectionRef = db.collection("users").document(uid).collection("messages")
            messageIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    if (id.isNotBlank()) {
                        batch.delete(collectionRef.document(id))
                    }
                }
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

    suspend fun createSelfPlayRun(
        topic: String,
        challengePrompt: String,
        attemptResponse: String,
        judgeVerdict: String,
        passed: Boolean,
        scoreDelta: Long,
        modelUsed: String,
        learnedRuleTitle: String
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/trainingRuns"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("trainingRuns").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "topic" to topic.trim().ifBlank { "Reasoning Challenge" }.take(160),
                "challengePrompt" to challengePrompt.trim().ifBlank { "Challenge" }.take(2000),
                "attemptResponse" to attemptResponse.trim().ifBlank { "Attempt" }.take(4000),
                "judgeVerdict" to judgeVerdict.trim().ifBlank { "Evaluated" }.take(1500),
                "passed" to passed,
                "scoreDelta" to scoreDelta.coerceIn(-100L, 100L),
                "modelUsed" to modelUsed.trim().ifBlank { "mistral" }.take(80),
                "learnedRuleTitle" to learnedRuleTitle.trim().take(200),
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
}
