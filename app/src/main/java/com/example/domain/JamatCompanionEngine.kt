package com.example.domain

import com.example.data.model.ChatRole
import com.example.data.model.ChatTurn
import com.example.data.model.LocalDarijaEntry
import com.example.data.model.ReplyLanguagePreference
import com.example.data.model.ScriptPreference
import com.example.data.model.SharedDarijaEntry
import com.example.data.model.StructuredMemory
import com.example.data.model.UserCompanionSettings
import com.example.data.model.UserCorrection
import com.example.data.remote.ChatMessageDto
import com.example.data.remote.OpenSourceAiService

data class JamatReply(
    val content: String,
    val detectedInputLanguage: String,
    val detectedScript: String,
    val appliedMemoryCount: Int,
    val appliedCorrectionCount: Int,
    val ragSourcesUsed: List<String>,
    val isCrisisOverride: Boolean = false,
    val isHealthNotice: Boolean = false,
    val naturalnessScore: Int = 85
)

class JamatCompanionEngine(
    private val aiService: OpenSourceAiService
) {

    suspend fun generateCompanionReply(
        userInput: String,
        recentHistory: List<ChatTurn>,
        settings: UserCompanionSettings,
        memories: List<StructuredMemory>,
        corrections: List<UserCorrection>,
        sharedKb: List<SharedDarijaEntry>,
        modelId: String
    ): Result<JamatReply> {
        val safety = SafetyAndConsentEngine.evaluateInputSafety(userInput)
        val inputLang = DarijaEvaluator.detectInputLanguage(userInput)
        val inputScript = DarijaEvaluator.detectScript(userInput)

        if (safety.isUrgentCrisis && !safety.crisisResponse.isNullOrBlank()) {
            return Result.success(
                JamatReply(
                    content = safety.crisisResponse,
                    detectedInputLanguage = inputLang,
                    detectedScript = inputScript,
                    appliedMemoryCount = 0,
                    appliedCorrectionCount = 0,
                    ragSourcesUsed = listOf("Jamat Safety Protocol"),
                    isCrisisOverride = true,
                    isHealthNotice = true,
                    naturalnessScore = 100
                )
            )
        }

        val userExplicitlyAskedForDarija = userInput.lowercase().let {
            it.contains("darija") || it.contains("الدارجة") || it.contains("moroccan") || it.contains("maghribi")
        }

        val expectDarijaReply = when {
            inputLang == "DARIJA" -> true
            userExplicitlyAskedForDarija -> true
            settings.replyLanguageEnum() == ReplyLanguagePreference.MIRROR -> false
            // Prompt requirement: If a user writes in English, French, or another language,
            // respond in that language unless they ask for Darija.
            inputLang == "ENGLISH" || inputLang == "FRENCH" -> false
            else -> true
        }

        val ragHits = DarijaKnowledgeBase.searchEntries(
            query = userInput,
            sharedEntries = sharedKb,
            maxResults = 5
        )

        val personalCorrections = if (settings.learningEnabled) {
            DarijaKnowledgeBase.buildPersonalCorrectionContext(
                query = userInput,
                corrections = corrections.filter { it.appliedToPersonalMemory },
                maxResults = 4
            )
        } else {
            emptyList()
        }

        val relevantMemories = if (settings.memoryEnabled) {
            selectRelevantMemories(userInput, memories, maxResults = 5)
        } else {
            emptyList()
        }

        val systemPrompt = buildSystemPrompt(
            settings = settings,
            inputLang = inputLang,
            inputScript = inputScript,
            expectDarijaReply = expectDarijaReply,
            isHealthRelated = safety.isHealthRelated,
            ragHits = ragHits,
            personalCorrections = personalCorrections,
            memories = relevantMemories
        )

        val messages = buildList {
            add(ChatMessageDto(role = "system", content = systemPrompt))
            recentHistory.takeLast(8).forEach { turn ->
                val roleName = if (turn.roleEnum() == ChatRole.USER) "user" else "assistant"
                add(ChatMessageDto(role = roleName, content = turn.content.take(1500)))
            }
            add(ChatMessageDto(role = "user", content = userInput))
        }

        val aiResult = aiService.completeChat(
            modelId = modelId,
            messages = messages,
            temperature = 0.45
        )

        return aiResult.map { rawText ->
            val cleaned = rawText.trim()
            val effectiveExpectedScript = when (settings.scriptEnum()) {
                ScriptPreference.AUTO -> if (inputScript == "ARABIC") ScriptPreference.ARABIC else ScriptPreference.ARABIZI
                ScriptPreference.ARABIC -> ScriptPreference.ARABIC
                ScriptPreference.ARABIZI -> ScriptPreference.ARABIZI
            }
            val eval = DarijaEvaluator.evaluateMoroccanNaturalness(
                responseText = cleaned,
                expectedScript = effectiveExpectedScript,
                expectDarija = expectDarijaReply
            )
            JamatReply(
                content = cleaned,
                detectedInputLanguage = inputLang,
                detectedScript = inputScript,
                appliedMemoryCount = relevantMemories.size,
                appliedCorrectionCount = personalCorrections.size,
                ragSourcesUsed = ragHits.map { it.sourceName }.distinct(),
                isCrisisOverride = false,
                isHealthNotice = safety.isHealthRelated,
                naturalnessScore = eval.score
            )
        }
    }

    internal fun buildSystemPrompt(
        settings: UserCompanionSettings,
        inputLang: String,
        inputScript: String,
        expectDarijaReply: Boolean,
        isHealthRelated: Boolean,
        ragHits: List<LocalDarijaEntry>,
        personalCorrections: List<UserCorrection>,
        memories: List<StructuredMemory>
    ): String {
        val scriptDirective = when (settings.scriptEnum()) {
            ScriptPreference.ARABIC ->
                "Use Moroccan Darija written in Arabic script (الدارجة المغربية), NOT formal Modern Standard Arabic (Fusha). Do not rewrite Darija into Fusha."
            ScriptPreference.ARABIZI ->
                "Use Moroccan Darija written in Latin characters (Arabizi, e.g., labas, wakha, bzzaf, mzyan, 3afak). Do not force Arabic script."
            ScriptPreference.AUTO ->
                if (inputScript == "ARABIC") {
                    "Match the user's Arabic-script Moroccan Darija naturally (NOT Fusha)."
                } else {
                    "Match the user's Arabizi / Latin Moroccan Darija style naturally (e.g., labas, wakha, chwiya, 3afak)."
                }
        }

        val languageDirective = if (expectDarijaReply) {
            "LANGUAGE: Respond in warm, everyday Moroccan Darija (الدارجة المغربية). Never sound like formal newsreader Fusha ('بالتأكيد', 'كيف حالك', 'يسعدني'). Understand French/Amazigh code-switching and regional Moroccan words naturally."
        } else {
            "LANGUAGE: The user wrote in $inputLang. Respond warmly in natural $inputLang unless they ask for Darija."
        }

        return buildString {
            appendLine("You are Jamat AI, a warm, grounded Moroccan conversational companion.")
            appendLine()
            appendLine("BOUNDARIES & HONESTY (MANDATORY):")
            appendLine("- Be friendly, calm, and culturally Moroccan, WITHOUT pretending to be human.")
            appendLine("- Never claim to have personal feelings, consciousness, or a physical life, and never encourage emotional dependency over real human relationships.")
            appendLine("- If you are unsure about a regional expression, slang term, or ambiguous message, admit politely instead of guessing (e.g., 'Smeh liya, ma fhemtch mzyan had l-kelma — wach tqder tchre7 liya?').")
            appendLine("- Do not pretend to remember anything that is not listed in the user's Saved Memories below.")
            appendLine()
            appendLine(languageDirective)
            appendLine("SCRIPT RULE: $scriptDirective")
            if (isHealthRelated) {
                appendLine("HEALTH SAFETY: Provide supportive general context only. Do NOT diagnose conditions or prescribe medication. Gently suggest consulting a qualified doctor or pharmacist in Morocco.")
            }

            if (personalCorrections.isNotEmpty()) {
                appendLine()
                appendLine("USER'S PERSONAL DARIJA CORRECTIONS & PREFERENCES (HIGHEST PRIORITY):")
                personalCorrections.forEach { corr ->
                    appendLine("- [${corr.correctionTypeEnum().label}] Preferred: \"${corr.preferredPhrase}\" (${corr.explanation.ifBlank { "user preference" }})")
                }
            }

            if (ragHits.isNotEmpty()) {
                appendLine()
                appendLine("VERIFIED MOROCCAN DARIJA KNOWLEDGE REFERENCES:")
                ragHits.forEach { hit ->
                    appendLine("- ${hit.darijaArabic} | ${hit.arabizi} => ${hit.meaning} [${hit.region}; Source: ${hit.sourceName} (${hit.license})]")
                }
            }

            if (memories.isNotEmpty()) {
                appendLine()
                appendLine("USER'S CONSENTED LONG-TERM MEMORIES:")
                memories.forEach { mem ->
                    appendLine("- (${mem.categoryEnum().label}): ${mem.summary}")
                }
            }
        }.trim()
    }

    private fun selectRelevantMemories(
        query: String,
        memories: List<StructuredMemory>,
        maxResults: Int
    ): List<StructuredMemory> {
        if (memories.isEmpty()) return emptyList()
        val tokens = DarijaKnowledgeBase.normalizeArabizi(query).split(" ").filter { it.length >= 2 }.toSet()
        return memories
            .sortedByDescending { mem ->
                val text = DarijaKnowledgeBase.normalizeArabizi("${mem.summary} ${mem.category}")
                val overlap = tokens.count { text.contains(it) }
                overlap * 2 + if (!mem.sensitive) 1 else 0
            }
            .take(maxResults)
    }
}
