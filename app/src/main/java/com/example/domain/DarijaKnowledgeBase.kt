package com.example.domain

import com.example.data.model.LocalDarijaEntry
import com.example.data.model.SharedDarijaEntry
import com.example.data.model.SourceApprovalStatus
import com.example.data.model.UserCorrection
import com.example.data.model.VerifiedSourceInfo
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object DarijaKnowledgeBase {

    val verifiedSources: List<VerifiedSourceInfo> = listOf(
        VerifiedSourceInfo(
            sourceId = "jamat_core_cc0",
            name = "Jamat AI Curated Conversational Core",
            repositoryUrl = "Built-in original Jamat AI lexicon",
            license = "CC0 1.0 Universal (Public Domain Dedication)",
            attribution = "Jamat AI original conversational & Arabizi variant pack",
            languageTag = "ary (Moroccan Arabic — Arabic & Arabizi)",
            approvalStatus = SourceApprovalStatus.VERIFIED_BUNDLED,
            coverageNotes = "Everyday greetings, hospitality, polite uncertainty, French/Amazigh code-switching, Arabizi numeral normalization.",
            knownGaps = "Does not exhaustively cover Hassaniya, Riffian Tarifit, or regional rural idioms."
        ),
        VerifiedSourceInfo(
            sourceId = "atlasia_terjamabench",
            name = "AtlasIA TerjamaBench",
            repositoryUrl = "https://huggingface.co/datasets/atlasia/TerjamaBench",
            license = "MIT License",
            attribution = "AtlasIA (huggingface.co/datasets/atlasia/TerjamaBench)",
            languageTag = "ary (Arabic script + Arabizi)",
            approvalStatus = SourceApprovalStatus.VERIFIED_BUNDLED,
            coverageNotes = "Culturally grounded Moroccan idioms, proverbs, and conversational translations in both Arabic and Latin scripts.",
            knownGaps = "Designed primarily as a benchmark; small sample size bundled here; admins can import additional MIT rows."
        ),
        VerifiedSourceInfo(
            sourceId = "tatoeba_ary",
            name = "Tatoeba Moroccan Arabic Corpus (ary)",
            repositoryUrl = "https://tatoeba.org/en/sentences/show_all_in/ary",
            license = "CC BY 2.0 FR",
            attribution = "Tatoeba Project contributors (CC BY 2.0 FR)",
            languageTag = "ary",
            approvalStatus = SourceApprovalStatus.VERIFIED_BUNDLED,
            coverageNotes = "Everyday spoken Moroccan sentences with clear English/French equivalents.",
            knownGaps = "Varies in orthography across contributors; Arabic script dominant."
        ),
        VerifiedSourceInfo(
            sourceId = "flores_plus_ary",
            name = "FLORES+ (openlanguagedata/flores_plus — ary_Arab)",
            repositoryUrl = "https://huggingface.co/datasets/openlanguagedata/flores_plus",
            license = "CC BY-SA 4.0",
            attribution = "Open Language Data Initiative (OLDI) FLORES+ contributors",
            languageTag = "ary_Arab",
            approvalStatus = SourceApprovalStatus.VERIFIED_BUNDLED,
            coverageNotes = "Clean, multi-domain Moroccan Arabic prose useful for formal-vs-Darija style separation.",
            knownGaps = "No Arabizi script; share-alike (CC BY-SA 4.0) applies to adapted excerpts."
        ),
        VerifiedSourceInfo(
            sourceId = "doda_nc",
            name = "DODa (Darija Open Dataset)",
            repositoryUrl = "https://github.com/darija-open-dataset/dataset",
            license = "CC BY-NC 4.0 (Non-Commercial Only)",
            attribution = "Aissam Outchakoucht & Hamza Es-Samaali (DODa)",
            languageTag = "ary",
            approvalStatus = SourceApprovalStatus.NON_COMMERCIAL_HOLD,
            coverageNotes = "Large Moroccan Darija lexical & translation corpus (~10k+ entries).",
            knownGaps = "Excluded from default bundle due to Non-Commercial (NC) license restriction; admin may import only for non-commercial deployments."
        ),
        VerifiedSourceInfo(
            sourceId = "atlasia_atlaset",
            name = "AtlasIA Atlaset",
            repositoryUrl = "https://huggingface.co/datasets/atlasia/Atlaset",
            license = "Gated Dataset Terms (Hugging Face)",
            attribution = "AtlasIA",
            languageTag = "ary",
            approvalStatus = SourceApprovalStatus.GATED_MANUAL_IMPORT,
            coverageNotes = "Large-scale 1M+ Moroccan Darija pretraining corpus.",
            knownGaps = "Requires explicit Hugging Face terms acceptance; not scraped or bundled automatically."
        )
    )

    val bundledEntries: List<LocalDarijaEntry> = listOf(
        LocalDarijaEntry(
            id = "core_1",
            darijaArabic = "السلام عليكم، شخبارك؟ لاباس عليك؟",
            arabizi = "Salam 3likom, chkhbarek? Labas 3lik?",
            meaning = "Hello, how are you? Is everything going well?",
            example = "Salam! Labas 3lik? Ash khbar l-khedma l-youm?",
            region = "General Morocco",
            tags = listOf("greeting", "salam", "labas", "chkhbarek", "how are you"),
            sourceId = "jamat_core_cc0",
            sourceName = "Jamat AI Curated Core",
            license = "CC0 1.0",
            attribution = "Jamat AI"
        ),
        LocalDarijaEntry(
            id = "core_2",
            darijaArabic = "واخا، هانية، ما كاين تا مشكل",
            arabizi = "Wakha, hanya, ma kayn ta mouchkil",
            meaning = "Okay, no problem at all / all good",
            example = "Wakha a khoya, hanya, n-chofou had l-qadiya mn be3d.",
            region = "General Morocco",
            tags = listOf("wakha", "wa5a", "hanya", "okay", "no problem", "agreement"),
            sourceId = "jamat_core_cc0",
            sourceName = "Jamat AI Curated Core",
            license = "CC0 1.0",
            attribution = "Jamat AI"
        ),
        LocalDarijaEntry(
            id = "core_3",
            darijaArabic = "بزاف، شوية، دابا، من بعد",
            arabizi = "Bzzaf, chwiya, daba, mn be3d",
            meaning = "A lot, a little, right now, later",
            example = "Shukran bzzaf! Ghadi n-kemmel daba w n-rje3 lik mn be3d.",
            region = "General Morocco",
            tags = listOf("bzzaf", "bzaf", "chwiya", "daba", "time", "quantity"),
            sourceId = "jamat_core_cc0",
            sourceName = "Jamat AI Curated Core",
            license = "CC0 1.0",
            attribution = "Jamat AI"
        ),
        LocalDarijaEntry(
            id = "core_4",
            darijaArabic = "بصحتك / الله يعطيك الصحة",
            arabizi = "Bsa7tek / Allah y3tik ssa7a",
            meaning = "Enjoy it / congratulations (new item, meal, haircut) & thank you / well done",
            example = "Bsa7tek l-qhwa! — Allah y3tik ssa7a.",
            region = "General Morocco",
            tags = listOf("bsahtek", "bsa7tek", "courtesy", "culture", "food", "thanks"),
            sourceId = "jamat_core_cc0",
            sourceName = "Jamat AI Curated Core",
            license = "CC0 1.0",
            attribution = "Jamat AI"
        ),
        LocalDarijaEntry(
            id = "core_5",
            darijaArabic = "سمح ليا، ما فهمتش مزيان هاد الكلمة. واش تقدر تشرح ليا؟",
            arabizi = "Smeh liya, ma fhemtch mzyan had l-kelma. Wach tqder tchre7 liya?",
            meaning = "Sorry, I didn't quite understand that word. Could you explain it to me?",
            example = "Smeh liya, had t-ta3bir jdid 3liya, chre7 liya chwiya 3afak.",
            region = "General Morocco",
            tags = listOf("uncertain", "clarify", "polite", "smeh", "meaning"),
            sourceId = "jamat_core_cc0",
            sourceName = "Jamat AI Curated Core",
            license = "CC0 1.0",
            attribution = "Jamat AI"
        ),
        LocalDarijaEntry(
            id = "core_6",
            darijaArabic = "أزول / تانميرت / زوين بزاف",
            arabizi = "Azul / Tanemmirt / Zwin bzzaf",
            meaning = "Amazigh greeting (hello) / thank you / very nice (code-switching common in Morocco)",
            example = "Azul! Tanemmirt bzzaf 3la l-mosa3ada dyalk, hadchi zwin bzzaf.",
            region = "Morocco (Darija-Amazigh code-switch)",
            tags = listOf("azul", "tanemmirt", "amazigh", "tamazight", "zwin", "thanks"),
            sourceId = "jamat_core_cc0",
            sourceName = "Jamat AI Curated Core",
            license = "CC0 1.0",
            attribution = "Jamat AI"
        ),
        LocalDarijaEntry(
            id = "core_7",
            darijaArabic = "عافاك / عفاك، بغيت نسولك واحد السؤال",
            arabizi = "3afak, bghit nsowlek wahed s-so2al",
            meaning = "Please, I want to ask you a question",
            example = "3afak, 3awenni f had l-projet d l-khedma.",
            region = "General Morocco",
            tags = listOf("3afak", "afak", "please", "bghit", "question", "work"),
            sourceId = "jamat_core_cc0",
            sourceName = "Jamat AI Curated Core",
            license = "CC0 1.0",
            attribution = "Jamat AI"
        ),
        LocalDarijaEntry(
            id = "core_8",
            darijaArabic = "شنو طاري؟ كاين شي باس؟ الله يدير تاويل د الخير",
            arabizi = "Chno tari? Kayn chi bas? Allah ydir tawil d l-khir",
            meaning = "What's happening? Is everything alright? May things work out for the best",
            example = "Chno tari f l-khedma l-youm? Allah ydir tawil d l-khir.",
            region = "General Morocco",
            tags = listOf("support", "empathy", "chno", "what happened", "khir"),
            sourceId = "jamat_core_cc0",
            sourceName = "Jamat AI Curated Core",
            license = "CC0 1.0",
            attribution = "Jamat AI"
        ),
        LocalDarijaEntry(
            id = "terjama_1",
            darijaArabic = "اللي زربو ماتو / بشوية عليك",
            arabizi = "Lli zerbo mato / Bchwiya 3lik",
            meaning = "Haste makes waste / Take your time, don't rush",
            example = "Ma t-tkhle3ch, bchwiya 3lik f had l-khidma.",
            region = "Morocco (Cultural Idiom)",
            tags = listOf("proverb", "patience", "stress", "bchwiya", "idiom"),
            sourceId = "atlasia_terjamabench",
            sourceName = "AtlasIA TerjamaBench",
            license = "MIT License",
            attribution = "AtlasIA (huggingface.co/datasets/atlasia/TerjamaBench)"
        ),
        LocalDarijaEntry(
            id = "terjama_2",
            darijaArabic = "على الراس والعين",
            arabizi = "3la r-ras w l-3in",
            meaning = "Gladly / With pleasure (warm Moroccan expression of willingness)",
            example = "Bghiti n-3awnek f l-plan? 3la r-ras w l-3in!",
            region = "General Morocco",
            tags = listOf("hospitality", "gladly", "help", "3la ras", "courtesy"),
            sourceId = "atlasia_terjamabench",
            sourceName = "AtlasIA TerjamaBench",
            license = "MIT License",
            attribution = "AtlasIA (huggingface.co/datasets/atlasia/TerjamaBench)"
        ),
        LocalDarijaEntry(
            id = "tatoeba_1",
            darijaArabic = "فين غادي دابا؟ راني باقي فالدار",
            arabizi = "Fin ghadi daba? Rani baqi f d-dar",
            meaning = "Where are you going now? I'm still at home",
            example = "Fin ghadi daba? Ana rani baqi f d-dar kan-tsenna.",
            region = "General Morocco",
            tags = listOf("fin", "fayn", "home", "dar", "rani", "daily"),
            sourceId = "tatoeba_ary",
            sourceName = "Tatoeba Moroccan Arabic (ary)",
            license = "CC BY 2.0 FR",
            attribution = "Tatoeba Project contributors (CC BY 2.0 FR)"
        ),
        LocalDarijaEntry(
            id = "tatoeba_2",
            darijaArabic = "ما قدرتش نجي بكري حيت كانت الطريق عامرة",
            arabizi = "Ma qdertch nji bekri 7it kanet t-triq 3amra",
            meaning = "I couldn't come early because the road was crowded",
            example = "Smeh liya t-3ettelt, kanet t-triq 3amra bzzaf.",
            region = "General Morocco",
            tags = listOf("traffic", "late", "triq", "bekri", "work", "daily"),
            sourceId = "tatoeba_ary",
            sourceName = "Tatoeba Moroccan Arabic (ary)",
            license = "CC BY 2.0 FR",
            attribution = "Tatoeba Project contributors (CC BY 2.0 FR)"
        ),
        LocalDarijaEntry(
            id = "flores_1",
            darijaArabic = "هاد الموضوع مهم بزاف وخاصنا نفكرو فيه مزيان قبل ما ناخدو قرار",
            arabizi = "Had l-mawdo3 mohim bzzaf w khassna nfekkro fih mzyan qbel ma nakhdo qarar",
            meaning = "This topic is very important and we need to think carefully before making a decision",
            example = "Khassna nfekkro fih mzyan qbel ma nakhdo qarar.",
            region = "General Morocco",
            tags = listOf("decision", "think", "mzyan", "advice", "work", "life"),
            sourceId = "flores_plus_ary",
            sourceName = "FLORES+ (ary_Arab)",
            license = "CC BY-SA 4.0",
            attribution = "OLDI FLORES+ contributors (CC BY-SA 4.0)"
        ),
        LocalDarijaEntry(
            id = "core_north_1",
            darijaArabic = "واش هايدا ولا كيفاش؟ (شمالية) / كيف داير؟",
            arabizi = "Wach hayda wlla kifach? / Kif dayr?",
            meaning = "Is it like this or how? (Northern Moroccan 'hayda') / How are you doing?",
            example = "Kif dayr a sahbi? Kolchi hayda mzyan?",
            region = "Northern Morocco (Tangier/Tetouan) & General",
            tags = listOf("regional", "hayda", "north", "tangier", "kif dayr", "variation"),
            sourceId = "jamat_core_cc0",
            sourceName = "Jamat AI Curated Core",
            license = "CC0 1.0",
            attribution = "Jamat AI"
        ),
        LocalDarijaEntry(
            id = "core_code_1",
            darijaArabic = "صافي راني ستريسي شوية مع الخدمة، خصني نرتاح",
            arabizi = "Safi rani stressé chwiya m3a l-khedma, khassni nerta7",
            meaning = "Honestly I'm a bit stressed with work, I need to rest (Darija-French code-switch)",
            example = "Rani stressé chwiya had s-simana, khassni n-dir pause.",
            region = "Urban Morocco (Darija-French)",
            tags = listOf("stress", "khedma", "work", "french", "code-switch", "safi", "rest"),
            sourceId = "jamat_core_cc0",
            sourceName = "Jamat AI Curated Core",
            license = "CC0 1.0",
            attribution = "Jamat AI"
        )
    )

    fun normalizeArabizi(input: String): String {
        return input.lowercase()
            .replace("3", "a")
            .replace("7", "h")
            .replace("9", "q")
            .replace("5", "kh")
            .replace("2", "a")
            .replace("ch", "sh")
            .replace("ou", "u")
            .replace("zz", "z")
            .replace("ss", "s")
            .replace("ll", "l")
            .replace("é", "e")
            .replace(Regex("[^a-z0-9\\u0600-\\u06FF\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun searchEntries(
        query: String,
        sharedEntries: List<SharedDarijaEntry> = emptyList(),
        maxResults: Int = 5
    ): List<LocalDarijaEntry> {
        val all = bundledEntries + sharedEntries
            .filter { it.status == "APPROVED" }
            .map {
                LocalDarijaEntry(
                    id = it.id,
                    darijaArabic = it.darijaArabic,
                    arabizi = it.arabizi,
                    meaning = it.meaning,
                    example = it.example,
                    region = it.region,
                    tags = it.tags,
                    sourceId = it.sourceId,
                    sourceName = it.sourceName,
                    license = it.license,
                    attribution = it.attribution
                )
            }

        if (query.isBlank()) return all.take(maxResults)

        val normQuery = normalizeArabizi(query)
        val queryTokens = normQuery.split(" ").filter { it.length >= 2 }.toSet()

        return all
            .map { entry ->
                val combined = normalizeArabizi(
                    "${entry.darijaArabic} ${entry.arabizi} ${entry.meaning} ${entry.tags.joinToString(" ")} ${entry.region}"
                )
                val entryTokens = combined.split(" ").filter { it.length >= 2 }.toSet()
                val exactHits = queryTokens.count { tok ->
                    entryTokens.contains(tok) || combined.contains(tok)
                }
                val rawArabicHit = if (query.any { it in '\u0600'..'\u06FF' } &&
                    entry.darijaArabic.contains(query.trim())
                ) 3 else 0
                val score = exactHits * 2 + rawArabicHit
                entry to score
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(maxResults)
            .map { it.first }
    }

    fun buildPersonalCorrectionContext(
        query: String,
        corrections: List<UserCorrection>,
        maxResults: Int = 4
    ): List<UserCorrection> {
        if (corrections.isEmpty()) return emptyList()
        val normQuery = normalizeArabizi(query)
        val tokens = normQuery.split(" ").filter { it.length >= 2 }.toSet()

        return corrections
            .sortedByDescending { corr ->
                val text = normalizeArabizi("${corr.preferredPhrase} ${corr.explanation} ${corr.originalPrompt}")
                val overlap = tokens.count { text.contains(it) }
                overlap * 2 + 1
            }
            .take(maxResults)
    }

    /**
     * Parses admin-imported JSON array of Darija entries.
     * Requires explicit `sourceName` and `license` fields on every imported entry so unverified
     * or unlicensed material cannot be silently injected.
     */
    fun parseApprovedImportJson(rawJson: String): Result<List<LocalDarijaEntry>> {
        return try {
            val trimmed = rawJson.trim()
            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            val listType = Types.newParameterizedType(List::class.java, mapType)

            val rawItems: List<Map<String, Any?>> = if (trimmed.startsWith("[")) {
                val adapter = moshi.adapter<List<Map<String, Any?>>>(listType)
                adapter.fromJson(trimmed).orEmpty()
            } else {
                val adapter = moshi.adapter<Map<String, Any?>>(mapType)
                listOfNotNull(adapter.fromJson(trimmed))
            }

            val parsed = mutableListOf<LocalDarijaEntry>()
            rawItems.forEachIndexed { i, obj ->
                val arabic = (obj["darijaArabic"] as? String)?.trim().orEmpty()
                val arabizi = (obj["arabizi"] as? String)?.trim().orEmpty()
                val meaning = (obj["meaning"] as? String)?.trim().orEmpty()
                val sourceName = (obj["sourceName"] as? String)?.trim().orEmpty()
                val license = (obj["license"] as? String)?.trim().orEmpty()
                val attribution = (obj["attribution"] as? String)?.trim().orEmpty().ifBlank { sourceName }

                if (arabic.isBlank() && arabizi.isBlank()) {
                    return Result.failure(IllegalArgumentException("Entry #${i + 1} needs darijaArabic or arabizi."))
                }
                if (meaning.isBlank()) {
                    return Result.failure(IllegalArgumentException("Entry #${i + 1} is missing meaning."))
                }
                if (sourceName.isBlank() || license.isBlank()) {
                    return Result.failure(IllegalArgumentException("Entry #${i + 1} must specify both sourceName and license."))
                }
                val rawTags = obj["tags"] as? List<*>
                val tags = rawTags.orEmpty()
                    .mapNotNull { (it as? String)?.trim()?.lowercase()?.takeIf { t -> t.isNotBlank() } }
                    .take(10)

                parsed += LocalDarijaEntry(
                    id = "import_${System.currentTimeMillis()}_$i",
                    darijaArabic = arabic,
                    arabizi = arabizi,
                    meaning = meaning,
                    example = (obj["example"] as? String)?.trim().orEmpty(),
                    region = (obj["region"] as? String)?.trim().orEmpty().ifBlank { "General Morocco" },
                    tags = tags,
                    sourceId = sourceName.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(60),
                    sourceName = sourceName,
                    license = license,
                    attribution = attribution
                )
            }
            if (parsed.isEmpty()) {
                Result.failure(IllegalArgumentException("No entries found in JSON."))
            } else {
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid JSON format: ${e.message}"))
        }
    }
}
