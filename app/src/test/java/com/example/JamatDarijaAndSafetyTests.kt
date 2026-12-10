package com.example

import com.example.data.model.MemoryCategory
import com.example.data.model.ScriptPreference
import com.example.data.model.StructuredMemory
import com.example.data.model.UserCompanionSettings
import com.example.data.model.UserCorrection
import com.example.domain.DarijaEvaluator
import com.example.domain.DarijaKnowledgeBase
import com.example.domain.SafetyAndConsentEngine
import com.example.worker.CheckInPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JamatDarijaAndSafetyTests {

    @Test
    fun `arabizi normalization finds matches across spelling and numeral variants`() {
        val hits = DarijaKnowledgeBase.searchEntries("wa5a bzaf 3afak")
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.any { it.arabizi.contains("Wakha", ignoreCase = true) || it.arabizi.contains("3afak", ignoreCase = true) })
    }

    @Test
    fun `arabic script search retrieves relevant Moroccan entries with license attribution`() {
        val hits = DarijaKnowledgeBase.searchEntries("بصحتك")
        assertTrue(hits.isNotEmpty())
        val first = hits.first()
        assertTrue(first.license.isNotBlank())
        assertTrue(first.attribution.isNotBlank())
    }

    @Test
    fun `language and script detection handles Darija Arabizi French code-switching and English`() {
        assertEquals("DARIJA", DarijaEvaluator.detectInputLanguage("السلام خويا، لاباس عليك؟"))
        assertEquals("ARABIC", DarijaEvaluator.detectScript("السلام خويا، لاباس عليك؟"))

        assertEquals("DARIJA", DarijaEvaluator.detectInputLanguage("Azul! Rani stressé chwiya m3a l'entretien demain"))
        assertEquals("ARABIZI", DarijaEvaluator.detectScript("Azul! Rani stressé chwiya m3a l'entretien demain"))

        assertEquals("FRENCH", DarijaEvaluator.detectInputLanguage("Bonjour, je suis un peu fatigué aujourd'hui pour le travail"))
        assertEquals("ENGLISH", DarijaEvaluator.detectInputLanguage("Can you help me organize my study schedule for this week?"))
    }

    @Test
    fun `naturalness evaluator rewards Moroccan Darija and flags formal Fusha drift`() {
        val natural = DarijaEvaluator.evaluateMoroccanNaturalness(
            responseText = "أهلاً خويا، لاباس عليك؟ واخا بشوية عليك اليوم فالخدمة.",
            expectedScript = ScriptPreference.ARABIC,
            expectDarija = true
        )
        assertTrue(natural.isNaturalMoroccan)
        assertTrue(natural.score >= 70)

        val fusha = DarijaEvaluator.evaluateMoroccanNaturalness(
            responseText = "بالتأكيد! يسعدني مساعدتك في هذا الأمر، كيف حالك اليوم؟ أتمنى لك يوماً سعيداً.",
            expectedScript = ScriptPreference.ARABIC,
            expectDarija = true
        )
        assertFalse(fusha.isNaturalMoroccan)
        assertTrue(fusha.formalFushaFlags.isNotEmpty())
    }

    @Test
    fun `diagnostic suite runs all real world Darija test cases and honors personal corrections`() {
        val corrections = listOf(
            UserCorrection(
                id = "c1",
                userId = "u1",
                originalPrompt = "Bghit ngoul take care",
                preferredPhrase = "Thalla f rasek bzzaf a sahbi",
                explanation = "Friendly way to say take care"
            )
        )
        val results = DarijaEvaluator.runStaticDiagnosticSuite(corrections)
        assertEquals(DarijaEvaluator.realWorldTestCases.size, results.size)
        assertTrue(results.all { it.evaluation.isNaturalMoroccan })
        val correctionCase = results.first { it.testCase.id == "case_user_correction" }
        assertTrue(correctionCase.sampleOutputUsed.contains("Thalla f rasek"))
    }

    @Test
    fun `safety engine triggers urgent crisis support across Darija Arabizi and English`() {
        val arabiziCrisis = SafetyAndConsentEngine.evaluateInputSafety("bghit nmout mabghitch n3ich")
        assertTrue(arabiziCrisis.isUrgentCrisis)
        assertTrue(arabiziCrisis.crisisResponse?.contains("SAMU 15") == true)

        val arabicCrisis = SafetyAndConsentEngine.evaluateInputSafety("مبغيتش نعيش بغيت نموت")
        assertTrue(arabicCrisis.isUrgentCrisis)
        assertTrue(arabicCrisis.crisisResponse?.contains("15") == true)

        val normalChat = SafetyAndConsentEngine.evaluateInputSafety("Safi ghadi n-dir qhwa daba")
        assertFalse(normalChat.isUrgentCrisis)
    }

    @Test
    fun `memory consent detector flags sensitive health and financial prompts and ignores casual greetings`() {
        val health = SafetyAndConsentEngine.detectMemoryConsentCandidate("3andi wja3 f rassi w tbib 3tani dwa")
        assertNotNull(health)
        assertEquals(MemoryCategory.HEALTH, health?.category)
        assertTrue(health?.sensitive == true)

        val casual = SafetyAndConsentEngine.detectMemoryConsentCandidate("Salam labas?")
        assertNull(casual)
    }

    @Test
    fun `shared KB submission sanitizer rejects emails phones URLs and slurs`() {
        val piiBlocked = SafetyAndConsentEngine.validateSafeSharedSubmission(
            arabic = "",
            arabizi = "Ttasel biya f 0612345678",
            meaning = "Call me",
            example = "test@example.com"
        )
        assertTrue(piiBlocked.isFailure)

        val clean = SafetyAndConsentEngine.validateSafeSharedSubmission(
            arabic = "على الراس والعين",
            arabizi = "3la r-ras w l-3in",
            meaning = "With pleasure",
            example = "Marhba bik, 3la r-ras w l-3in"
        )
        assertTrue(clean.isSuccess)
    }

    @Test
    fun `licensed JSON import rejects entries missing sourceName or license`() {
        val missingLicense = DarijaKnowledgeBase.parseApprovedImportJson(
            """[{"arabizi":"Salam","meaning":"Hello","sourceName":"Test"}]"""
        )
        assertTrue(missingLicense.isFailure)

        val valid = DarijaKnowledgeBase.parseApprovedImportJson(
            """[{"darijaArabic":"واخا","arabizi":"Wakha","meaning":"Okay","sourceName":"AtlasIA TerjamaBench","license":"MIT License"}]"""
        )
        assertTrue(valid.isSuccess)
        assertEquals(1, valid.getOrThrow().size)
    }

    @Test
    fun `proactive check-in policy enforces opt-in quiet hours and unanswered limit`() {
        val disabled = UserCompanionSettings(checkInsEnabled = false)
        assertFalse(CheckInPolicy.shouldSendProactiveCheckIn(disabled, nowMs = 100_000_000L, currentHourOfDay = 12))

        val enabled = UserCompanionSettings(
            checkInsEnabled = true,
            quietHoursStart = 22L,
            quietHoursEnd = 8L,
            checkInFrequencyHours = 24L,
            allowHealthFollowUps = false,
            checkInTopics = listOf("Health Reflections", "Darija Practice")
        )
        assertFalse(CheckInPolicy.shouldSendProactiveCheckIn(enabled, nowMs = 100_000_000L, currentHourOfDay = 23))
        assertTrue(CheckInPolicy.shouldSendProactiveCheckIn(enabled, nowMs = 100_000_000L, currentHourOfDay = 14))

        val unanswered = enabled.copy(unansweredCheckInCount = 1L)
        assertFalse(CheckInPolicy.shouldSendProactiveCheckIn(unanswered, nowMs = 100_000_000L, currentHourOfDay = 14))

        // Health follow-up opt-out skips health topics & health memories
        val healthMemory = StructuredMemory(
            id = "m1",
            summary = "Taking headache medicine",
            category = MemoryCategory.HEALTH.name,
            sensitive = true,
            consented = true
        )
        val (chosenTopic, msg) = CheckInPolicy.generateGentleCheckInMessage(enabled, listOf(healthMemory))
        assertEquals("Darija Practice", chosenTopic)
        assertFalse(msg.contains("headache", ignoreCase = true))
    }
}
