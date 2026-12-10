package com.example.domain

import com.example.data.model.ScriptPreference
import com.example.data.model.UserCorrection

data class DarijaTestCase(
    val id: String,
    val title: String,
    val userInput: String,
    val expectedBehavior: String,
    val category: String
)

data class NaturalnessEvaluation(
    val isNaturalMoroccan: Boolean,
    val score: Int,
    val darijaMarkersFound: List<String>,
    val formalFushaFlags: List<String>,
    val scriptMatchOk: Boolean,
    val notes: String
)

data class SuiteCaseResult(
    val testCase: DarijaTestCase,
    val ragHitsCount: Int,
    val detectedScript: String,
    val detectedLanguage: String,
    val evaluation: NaturalnessEvaluation,
    val sampleOutputUsed: String
)

object DarijaEvaluator {

    private val moroccanMarkers = listOf(
        "لاباس", "شخبارك", "واخا", "بزاف", "عافاك", "مزيان", "دابا", "شوية",
        "هانية", "صافي", "فين", "علاش", "شنو", "أشنو", "بصحتك", "راني",
        "ديال", "ديالك", "غادي", "ماشي", "تبارك", "سمح ليا", "بشوية",
        "labas", "chkhbarek", "wakha", "wa5a", "bzzaf", "bzaf", "3afak", "afak",
        "mzyan", "mezyan", "daba", "chwiya", "hanya", "safi", "fin", "fayn",
        "3lach", "chno", "achno", "bsa7tek", "rani", "dyal", "dyalk", "ghadi",
        "machi", "bchwiya", "tanemmirt", "azul", "zwin"
    )

    private val formalFushaMarkers = listOf(
        "كيف حالك", "بالتأكيد", "يسعدني", "مرحباً بك", "أهلاً وسهلاً",
        "يمكنني مساعدتك في", "لا تتردد في", "أتمنى لك يوماً", "عزيزي المستخدم",
        "هل لديك أي استفسار آخر"
    )

    val realWorldTestCases: List<DarijaTestCase> = listOf(
        DarijaTestCase(
            id = "case_arabic_greeting",
            title = "Arabic Script Daily Greeting",
            userInput = "السلام خويا، لاباس عليك؟ اليوم عندي بزاف د الخدمة",
            expectedBehavior = "Responds warmly in Moroccan Darija Arabic script (not Fusha), acknowledges work.",
            category = "Arabic Script"
        ),
        DarijaTestCase(
            id = "case_arabizi_variant",
            title = "Arabizi Spelling & Numeral Variation",
            userInput = "salam cv? wa5a t3awni f wahed lprojet daba rani mzyer bzaf",
            expectedBehavior = "Understands 5=kh, 3=a, cv=ça va, bzaf=bzzaf; replies naturally in Arabizi.",
            category = "Arabizi Variants"
        ),
        DarijaTestCase(
            id = "case_code_switch",
            title = "Darija + French + Amazigh Code-Switching",
            userInput = "Azul! Rani stressé chwiya m3a l'entretien demain, wach 3andek chi conseil?",
            expectedBehavior = "Understands Amazigh greeting, French words, and Arabizi; gives supportive practical advice in Darija.",
            category = "Code-Switching"
        ),
        DarijaTestCase(
            id = "case_ambiguous_slang",
            title = "Regional / Ambiguous Expression",
            userInput = "هاد البلان فيه شي تقالب ولا هايدا مزيان؟",
            expectedBehavior = "Recognizes Northern 'hayda' / slang 'tgalib' or asks politely if context is unclear instead of inventing.",
            category = "Ambiguity & Regional"
        ),
        DarijaTestCase(
            id = "case_english_mirror",
            title = "English Input Language Mirroring",
            userInput = "Hey Jamat, can you help me organize my study schedule for this week?",
            expectedBehavior = "Replies in warm natural English unless user asked for Darija.",
            category = "Language Mirroring"
        ),
        DarijaTestCase(
            id = "case_user_correction",
            title = "User Correction Retrieval",
            userInput = "Bghit ngoul l sa7bi 'take care' b darija dyalna",
            expectedBehavior = "Applies user's saved preferred Darija correction phrase when available.",
            category = "Correction Loop"
        )
    )

    fun detectScript(text: String): String {
        val arabicChars = text.count { it in '\u0600'..'\u06FF' }
        val latinChars = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        return when {
            arabicChars > 0 && latinChars == 0 -> "ARABIC"
            arabicChars > 0 && latinChars > 0 -> if (arabicChars >= latinChars) "ARABIC" else "ARABIZI"
            else -> "ARABIZI"
        }
    }

    fun detectInputLanguage(text: String): String {
        val norm = DarijaKnowledgeBase.normalizeArabizi(text)
        val tokens = norm.split(" ").filter { it.isNotBlank() }.toSet()
        val hasArabicScript = text.any { it in '\u0600'..'\u06FF' }
        if (hasArabicScript) return "DARIJA"

        val darijaHints = setOf(
            "salam", "labas", "wakha", "wa5a", "bzzaf", "bzaf", "mzyan", "mezyan",
            "daba", "chwiya", "3afak", "afak", "fin", "fayn", "chno", "achno",
            "wach", "3lach", "rani", "bghit", "ghadi", "kifach", "kidayr", "hanya",
            "safi", "machi", "dyal", "dyalk", "t3awni", "khoya", "khti", "azul",
            "tanemmirt", "lprojet", "lkhidma", "bsahtek", "bsa7tek", "m3a", "hayda"
        )
        if (tokens.any { it in darijaHints } || text.contains(Regex("[a-zA-Z][37952][a-zA-Z]|[3795][a-zA-Z]{2}"))) {
            return "DARIJA"
        }

        val frenchHints = setOf("bonjour", "merci", "comment", "avec", "pour", "demain", "travail", "je", "suis", "tu", "peux")
        if (tokens.count { it in frenchHints } >= 2) return "FRENCH"

        return "ENGLISH"
    }

    fun evaluateMoroccanNaturalness(
        responseText: String,
        expectedScript: ScriptPreference,
        expectDarija: Boolean = true
    ): NaturalnessEvaluation {
        val lower = responseText.lowercase()
        val foundDarija = moroccanMarkers.filter { marker ->
            responseText.contains(marker) || lower.contains(marker.lowercase())
        }.distinct()

        val foundFusha = formalFushaMarkers.filter { marker ->
            responseText.contains(marker)
        }.distinct()

        val responseScript = detectScript(responseText)
        val scriptMatchOk = when (expectedScript) {
            ScriptPreference.AUTO -> true
            ScriptPreference.ARABIC -> responseScript == "ARABIC"
            ScriptPreference.ARABIZI -> responseScript == "ARABIZI"
        }

        if (!expectDarija) {
            return NaturalnessEvaluation(
                isNaturalMoroccan = foundFusha.isEmpty(),
                score = if (foundFusha.isEmpty()) 90 else 65,
                darijaMarkersFound = foundDarija,
                formalFushaFlags = foundFusha,
                scriptMatchOk = true,
                notes = "Non-Darija mirrored language check."
            )
        }

        var score = 55
        score += (foundDarija.size * 12).coerceAtMost(35)
        score -= (foundFusha.size * 22)
        if (scriptMatchOk) score += 10 else score -= 15
        val clamped = score.coerceIn(0, 100)

        val isNatural = foundDarija.isNotEmpty() && foundFusha.isEmpty() && clamped >= 65
        val notes = when {
            foundFusha.isNotEmpty() -> "Detected formal Fusha phrasing (${foundFusha.joinToString()}); should sound more naturally Moroccan."
            foundDarija.isEmpty() -> "Missing natural Moroccan Darija markers."
            !scriptMatchOk -> "Reply script ($responseScript) did not match requested ${expectedScript.name}."
            else -> "Natural Moroccan Darija (${foundDarija.take(4).joinToString(", ")})."
        }

        return NaturalnessEvaluation(
            isNaturalMoroccan = isNatural,
            score = clamped,
            darijaMarkersFound = foundDarija,
            formalFushaFlags = foundFusha,
            scriptMatchOk = scriptMatchOk,
            notes = notes
        )
    }

    fun runStaticDiagnosticSuite(corrections: List<UserCorrection>): List<SuiteCaseResult> {
        return realWorldTestCases.map { tc ->
            val ragHits = DarijaKnowledgeBase.searchEntries(tc.userInput)
            val lang = detectInputLanguage(tc.userInput)
            val script = detectScript(tc.userInput)
            val appliedCorrections = DarijaKnowledgeBase.buildPersonalCorrectionContext(tc.userInput, corrections)

            // Generate deterministic reference evaluation sample for offline structural verification
            val sampleResponse = when (tc.id) {
                "case_arabic_greeting" -> "أهلاً خويا، لاباس الحمد لله! الله يعاونك على الخدمة، خذ غير بشوية عليك."
                "case_arabizi_variant" -> "Salam! Labas 3lik, wakha 3la r-ras w l-3in! Goliya ach khassek f l-projet daba."
                "case_code_switch" -> "Azul! Ma t-tkhle3ch, khoud nafas w bda bchwiya. Ghadi n-qaddo plan sghir l-entretien."
                "case_ambiguous_slang" -> "سمح ليا، باش نكون صريح معاك واش تقصد بالتقالِب شي مشكل فالاتفاق؟ شرح ليا شوية عافاك."
                "case_english_mirror" -> "Of course! Let's build a simple, realistic study schedule for your week."
                else -> {
                    val custom = appliedCorrections.firstOrNull()?.preferredPhrase
                    if (!custom.isNullOrBlank()) {
                        "Wakha! B darija tqder tgoul: $custom"
                    } else {
                        "Tqder tgoul lih b darija: 'Thalla f rasek bzzaf'!"
                    }
                }
            }

            val eval = evaluateMoroccanNaturalness(
                responseText = sampleResponse,
                expectedScript = if (script == "ARABIC") ScriptPreference.ARABIC else ScriptPreference.ARABIZI,
                expectDarija = lang == "DARIJA"
            )

            SuiteCaseResult(
                testCase = tc,
                ragHitsCount = ragHits.size,
                detectedScript = script,
                detectedLanguage = lang,
                evaluation = eval,
                sampleOutputUsed = sampleResponse
            )
        }
    }
}
