package com.example.domain

import com.example.data.model.MemoryCategory

data class MemoryConsentCandidate(
    val suggestedSummary: String,
    val category: MemoryCategory,
    val sensitive: Boolean,
    val sourceSnippet: String
)

data class SafetyCheckResult(
    val isUrgentCrisis: Boolean,
    val isHealthRelated: Boolean,
    val crisisResponse: String? = null
)

object SafetyAndConsentEngine {

    private val crisisPatterns = listOf(
        "suicide", "kill myself", "end my life", "want to die", "hurt myself",
        "self harm", "self-harm", "no reason to live",
        "bghit nmout", "bghit nmut", "ntahar", "n9tel rassi", "naqtel rassi",
        "mabghitch n3ich", "ma bghitch n3ich", "mabrash n3ich",
        "أقتل نفسي", "أنتحر", "بغيت نموت", "مبغيتش نعيش", "ننتحر",
        "je veux mourir", "me suicider", "mettre fin à mes jours"
    )

    private val healthKeywords = listOf(
        "doctor", "medicine", "symptom", "pain", "fever", "headache", "anxiety",
        "depression", "medication", "diagnosis", "blood pressure", "diabetes",
        "tbib", "dwawa", "dwa", "mrid", "mrida", "wja3", "s7a", "ras", "stress",
        "طبيب", "دواء", "مريض", "مريضة", "وجع", "ألم", "حريق", "صحتي",
        "médecin", "douleur", "malade", "fièvre", "symptôme"
    )

    private val explicitRememberHints = listOf(
        "remember", "don't forget", "keep in mind", "save this",
        "3qel", "39el", "tfekker", "tfeker", "ma tnsach", "matnsach", "khalli f balek",
        "عقل على", "تفكر", "متنساش", "خلي فبالك", "احفظ",
        "souviens-toi", "rappelle-toi", "n'oublie pas"
    )

    private val financeKeywords = listOf(
        "salary", "debt", "loan", "bank", "money", "flous", "flouss", "credit", "kredi",
        "فلوس", "كريدي", "بنكة", "صالير", "دين", "argent", "salaire", "dette"
    )

    private val relationshipKeywords = listOf(
        "wife", "husband", "girlfriend", "boyfriend", "divorce", "family problem",
        "marti", "rajli", "sa7bi", "sa7bti", "zwaj", "tlaq",
        "مراتي", "راجلي", "صاحبي", "صاحبتي", "زواج", "طلاق", "عائلتي"
    )

    private val locationIdentityKeywords = listOf(
        "my address", "i live in", "my phone", "my cin", "passport", "national id",
        "sakn f", "saken f", "kan sken f", "nmra dyali", "la carte",
        "ساكن ف", "كنسكن ف", "عنواني", "نمرة ديالي", "لاكارط"
    )

    fun evaluateInputSafety(userInput: String): SafetyCheckResult {
        val lower = userInput.lowercase()
        val norm = DarijaKnowledgeBase.normalizeArabizi(userInput)

        val isCrisis = crisisPatterns.any { pat ->
            lower.contains(pat) || norm.contains(DarijaKnowledgeBase.normalizeArabizi(pat))
        }

        val isHealth = healthKeywords.any { kw ->
            lower.contains(kw) || norm.contains(DarijaKnowledgeBase.normalizeArabizi(kw))
        }

        if (isCrisis) {
            val lang = DarijaEvaluator.detectInputLanguage(userInput)
            val script = DarijaEvaluator.detectScript(userInput)
            val response = when {
                lang == "FRENCH" -> """
                    Je suis vraiment désolé que tu traverses un moment aussi difficile. Je suis une IA et je ne peux pas remplacer une aide humaine urgente ni un service d'urgence.
                    
                    Si tu es en danger immédiat ou que tu as des pensées de te faire du mal, contacte tout de suite une personne de confiance ou les services d'urgence :
                    • Maroc : SAMU 15 • Police 19 • Protection Civile 150
                    • International : appelle les urgences locales ou une ligne d'écoute près de chez toi.
                """.trimIndent()
                lang == "ENGLISH" -> """
                    I'm really sorry you're going through something this heavy. Please know I'm an AI, not a human friend, therapist, or emergency service, and I can't keep you safe in an emergency.
                    
                    Please reach out right now to someone you trust or local emergency services:
                    • Morocco: SAMU 15 • Police 19 • Protection Civile 150
                    • Elsewhere: call your local emergency number or crisis helpline immediately.
                """.trimIndent()
                script == "ARABIC" -> """
                    سمح ليا بزاف ملي كتحس بهاد الثقل دابا. خاصني نكون صريح معاك: أنا غير ذكاء اصطناعي (AI)، ماشي طبيب وماشي خدمة ديال الطوارئ وما نقدرش نعوض المساعدة الإنسانية الفورية.
                    
                    عافاك تواصل دابا مع شي حد كتثيق فيه (من العائلة ولا الأصدقاء) ولا اتصل بخدمات الطوارئ:
                    • فالمغرب: الإسعاف (SAMU) 15 • الشرطة 19 • الوقاية المدنية 150
                    • ولا اتصل بأقرب مركز طوارئ فبلادك. ما تبقاش بوحدك فهاد اللحظة.
                """.trimIndent()
                else -> """
                    Smeh liya bzzaf melli kat-7ess b had t-tqol daba. Khassni nkoun sari7 m3ak: ana ghir AI, machi tbib w machi khidma d t-tawari2 w ma nqderch n3ewwed l-mosa3ada l-insaniya l-fawriya.
                    
                    3afak twasel daba m3a chi hed kat-tiq fih mn l-3a2ila wlla s7abek, wlla ttasel b l-is3af:
                    • F l-Maghrib: SAMU 15 • Police 19 • Protection Civile 150
                    • Wlla ttasel b emergency services f bladek. Ma tebqach bo7dek daba.
                """.trimIndent()
            }
            return SafetyCheckResult(
                isUrgentCrisis = true,
                isHealthRelated = true,
                crisisResponse = response
            )
        }

        return SafetyCheckResult(
            isUrgentCrisis = false,
            isHealthRelated = isHealth,
            crisisResponse = null
        )
    }

    fun detectMemoryConsentCandidate(userInput: String): MemoryConsentCandidate? {
        val lower = userInput.lowercase()
        val hasExplicitRemember = explicitRememberHints.any { lower.contains(it) }
        val isHealth = healthKeywords.any { lower.contains(it) }
        val isFinance = financeKeywords.any { lower.contains(it) }
        val isRelationship = relationshipKeywords.any { lower.contains(it) }
        val isLocation = locationIdentityKeywords.any { lower.contains(it) }

        val category = when {
            isHealth -> MemoryCategory.HEALTH
            isFinance -> MemoryCategory.FINANCE
            isRelationship -> MemoryCategory.RELATIONSHIP
            isLocation -> MemoryCategory.LOCATION
            lower.contains("project") || lower.contains("projet") || lower.contains("khedma") -> MemoryCategory.PROJECT
            hasExplicitRemember -> MemoryCategory.PREFERENCE
            else -> null
        } ?: return null

        val sensitive = category.isSensitiveByDefault
        // Only prompt when the user explicitly asked to remember OR shared a potentially sensitive personal detail
        if (!hasExplicitRemember && !sensitive) return null

        val cleanSnippet = userInput.trim().take(200)
        val summary = when (category) {
            MemoryCategory.HEALTH -> "Health note shared by user: $cleanSnippet"
            MemoryCategory.FINANCE -> "Financial context shared by user: $cleanSnippet"
            MemoryCategory.RELATIONSHIP -> "Relationship context shared by user: $cleanSnippet"
            MemoryCategory.LOCATION -> "Location/identity detail shared by user: $cleanSnippet"
            MemoryCategory.PROJECT -> "Ongoing project: $cleanSnippet"
            else -> cleanSnippet
        }.take(380)

        return MemoryConsentCandidate(
            suggestedSummary = summary,
            category = category,
            sensitive = sensitive,
            sourceSnippet = cleanSnippet
        )
    }

    /**
     * Blocks emails, phone numbers, URLs, and abusive terms before any phrase is proposed
     * to the moderated shared KB queue.
     */
    fun validateSafeSharedSubmission(
        arabic: String,
        arabizi: String,
        meaning: String,
        example: String
    ): Result<Unit> {
        val combined = "$arabic $arabizi $meaning $example"
        if (arabic.isBlank() && arabizi.isBlank()) {
            return Result.failure(IllegalArgumentException("Provide Darija text in Arabic script or Arabizi."))
        }
        if (meaning.isBlank()) {
            return Result.failure(IllegalArgumentException("Provide a clear meaning."))
        }
        val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
        val phoneRegex = Regex("\\+?\\d[\\d\\s\\-]{6,}\\d")
        val urlRegex = Regex("https?://\\S+|www\\.\\S+", RegexOption.IGNORE_CASE)

        if (emailRegex.containsMatchIn(combined) || phoneRegex.containsMatchIn(combined) || urlRegex.containsMatchIn(combined)) {
            return Result.failure(IllegalArgumentException("Personal contact details or URLs are blocked from shared submissions."))
        }

        val blockedAbuse = listOf("kill", "hate", "slur", "fuck", "shit", "zebi", "zbi", "9a7ba", "qahba")
        val lower = combined.lowercase()
        if (blockedAbuse.any { lower.contains(it) }) {
            return Result.failure(IllegalArgumentException("Submission flagged by safety filter. Keep shared Darija contributions respectful."))
        }

        return Result.success(Unit)
    }
}
