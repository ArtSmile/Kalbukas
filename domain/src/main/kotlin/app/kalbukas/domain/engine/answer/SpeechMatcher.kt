package app.kalbukas.domain.engine.answer

import app.kalbukas.domain.model.AnswerStrictness

/** Per-word evaluation result for a spoken phrase, keeping original display text (stress marks & punctuation). */
data class SpokenWordMatch(
    val display: String,
    val matched: Boolean,
    val scorable: Boolean = true,
)

/** Result of evaluating speech-recognition hypotheses against an expected Lithuanian phrase. */
data class SpeechMatchResult(
    val accepted: Boolean,
    val bestAlternative: String,
    val words: List<SpokenWordMatch>,
    val matchedCount: Int,
    val totalWords: Int,
) {
    val score: Float
        get() = if (totalWords == 0) 0f else matchedCount.toFloat() / totalWords
}

/**
 * Smart word-by-word matcher for Lithuanian speech recognition.
 *
 * Handles diacritic folding, Lithuanian cardinal/ordinal numbers & clock times, STT split/merged compound words,
 * and modest Levenshtein tolerance on longer words, while highlighting which words matched or differed.
 */
object SpeechMatcher {
    private const val ACCEPT_NUMERATOR = 3
    private const val ACCEPT_DENOMINATOR = 4
    private const val MAX_NUMBER_VALUE = 9999
    private const val FUZZY_1_MIN_EXP = 5
    private const val FUZZY_1_MIN_HYP = 4
    private const val FUZZY_2_MIN_EXP = 8
    private const val FUZZY_2_MIN_HYP = 7

    private val TIME_PATTERN = Regex("""\b(\d{1,2}):(\d{2})\b""")
    private val DIGITS_PATTERN = Regex("""^\d+$""")

    private val NUMBER_WORDS_0_19 =
        arrayOf(
            "nulis",
            "vienas",
            "du",
            "trys",
            "keturi",
            "penki",
            "sesi",
            "septyni",
            "astuoni",
            "devyni",
            "desimt",
            "vienuolika",
            "dvylika",
            "trylika",
            "keturiolika",
            "penkiolika",
            "sesiolika",
            "septyniolika",
            "astuoniolika",
            "devyniolika",
        )

    private val TENS_WORDS =
        arrayOf(
            "",
            "desimt",
            "dvidesimt",
            "trisdesimt",
            "keturiasdesimt",
            "penkiasdesimt",
            "sesiasdesimt",
            "septyniasdesimt",
            "astuoniasdesimt",
            "devyniasdesimt",
        )

    private val NUMERAL_VALUES: Map<String, Int> =
        buildMap {
            fun addAll(
                value: Int,
                vararg forms: String,
            ) {
                forms.forEach { put(it, value) }
            }
            addAll(0, "nulis", "nulio", "nuli", "nuliu", "nulyje", "nuliai")
            addAll(
                1,
                "vienas",
                "viena",
                "vieno",
                "vienos",
                "vienam",
                "vienai",
                "vienu",
                "viename",
                "vienoje",
                "vieni",
                "vienos",
                "vieneri",
                "vienerios",
                "pirmas",
                "pirma",
                "pirmo",
                "pirmos",
                "pirmam",
                "pirmai",
                "pirmu",
                "pirmame",
                "pirmoje",
                "pirmoji",
                "pirmasis",
            )
            addAll(
                2,
                "du",
                "dvi",
                "dvieju",
                "dviem",
                "dvejose",
                "dveji",
                "dvejos",
                "antras",
                "antra",
                "antro",
                "antros",
                "antram",
                "antrai",
                "antru",
                "antrame",
                "antroje",
                "antroji",
                "antrasis",
            )
            addAll(
                3,
                "trys",
                "triju",
                "trims",
                "tris",
                "trimis",
                "trijose",
                "treji",
                "trejos",
                "trecias",
                "trecia",
                "trecio",
                "trecios",
                "treciam",
                "treciai",
                "treciu",
                "treciame",
                "trecioje",
                "trecioji",
                "treciasis",
            )
            addAll(
                4,
                "keturi",
                "keturios",
                "keturiu",
                "keturiems",
                "keturioms",
                "keturis",
                "keturias",
                "keturiais",
                "keturiomis",
                "keturiuose",
                "keturiose",
                "ketveri",
                "ketverios",
                "ketvirtas",
                "ketvirta",
                "ketvirto",
                "ketvirtos",
                "ketvirtam",
                "ketvirtai",
                "ketvirtu",
                "ketvirtame",
                "ketvirtoje",
            )
            addAll(
                5,
                "penki",
                "penkios",
                "penkiu",
                "penkiems",
                "penkioms",
                "penkis",
                "penkias",
                "penkiais",
                "penkiomis",
                "penkiuose",
                "penkiose",
                "penkeri",
                "penkerios",
                "penktas",
                "penkta",
                "penkto",
                "penktos",
                "penktam",
                "penktai",
                "penktu",
                "penktame",
                "penktoje",
            )
            addAll(
                6,
                "sesi",
                "sesios",
                "sesiu",
                "sesiems",
                "sesioms",
                "sesis",
                "sesias",
                "sesiais",
                "sesiomis",
                "sesiuose",
                "sesiose",
                "seseri",
                "seserios",
                "sestas",
                "sesta",
                "sesto",
                "sestos",
                "sestam",
                "sestai",
                "sestu",
                "sestame",
                "sestoje",
            )
            addAll(
                7,
                "septyni",
                "septynios",
                "septyniu",
                "septyniems",
                "septynioms",
                "septynis",
                "septynias",
                "septyniais",
                "septyniomis",
                "septyniuose",
                "septyniose",
                "septyneri",
                "septynerios",
                "septintas",
                "septinta",
                "septinto",
                "septintos",
                "septintam",
                "septintai",
                "septintu",
                "septintame",
                "septintoje",
            )
            addAll(
                8,
                "astuoni",
                "astuonios",
                "astuoniu",
                "astuoniems",
                "astuonioms",
                "astuonis",
                "astuonias",
                "astuoniais",
                "astuoniomis",
                "astuoniuose",
                "astuoniose",
                "astuoneri",
                "astuonerios",
                "astuntas",
                "astunta",
                "astunto",
                "astuntos",
                "astuntam",
                "astuntai",
                "astuntu",
                "astuntame",
                "astuntoje",
            )
            addAll(
                9,
                "devyni",
                "devynios",
                "devyniu",
                "devyniems",
                "devynioms",
                "devynis",
                "devynias",
                "devyniais",
                "devyniomis",
                "devyniuose",
                "devyniose",
                "devyneri",
                "devynerios",
                "devintas",
                "devinta",
                "devinto",
                "devintos",
                "devintam",
                "devintai",
                "devintu",
                "devintame",
                "devintoje",
            )
            addAll(10, "desimt", "desimties", "desimciai", "desimti", "desimtimi", "desimtas", "desimta", "desimto")
            addAll(11, "vienuolika", "vienuolikos", "vienuolikta", "vienuoliktas")
            addAll(12, "dvylika", "dvylikos", "dvylikta", "dvyliktas")
            addAll(13, "trylika", "trylikos", "trylikta", "tryliktas")
            addAll(14, "keturiolika", "keturiolikos", "keturiolikta", "keturioliktas")
            addAll(15, "penkiolika", "penkiolikos", "penkiolikta", "penkioliktas")
            addAll(16, "sesiolika", "sesiolikos", "sesiolikta", "sesioliktas")
            addAll(17, "septyniolika", "septyniolikos", "septyniolikta", "septynioliktas")
            addAll(18, "astuoniolika", "astuoniolikos", "astuoniolikta", "astuonioliktas")
            addAll(19, "devyniolika", "devyniolikos", "devyniolikta", "devynioliktas")
            addAll(20, "dvidesimt", "dvidesimtas", "dvidesimta")
            addAll(30, "trisdesimt", "trisdesimtas", "trisdesimta")
            addAll(40, "keturiasdesimt", "keturiasdesimtas", "keturiasdesimta")
            addAll(50, "penkiasdesimt", "penkiasdesimtas", "penkiasdesimta")
            addAll(60, "sesiasdesimt", "sesiasdesimtas", "sesiasdesimta")
            addAll(70, "septyniasdesimt", "septyniasdesimtas", "septyniasdesimta")
            addAll(80, "astuoniasdesimt", "astuoniasdesimtas", "astuoniasdesimta")
            addAll(90, "devyniasdesimt", "devyniasdesimtas", "devyniasdesimta")
            addAll(100, "simtas", "simtai", "simtu", "simto", "simta", "simtui", "simtais", "simtasis")
            addAll(
                1000,
                "tukstantis",
                "tukstanciai",
                "tukstanciu",
                "tukstancio",
                "tukstanti",
                "tukstanciui",
                "tukstanciais",
                "tukstantasis",
            )
        }

    fun evaluate(
        expected: String,
        alternatives: List<String>,
    ): SpeechMatchResult {
        val displayChunks = expected.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val expectedTokens = mutableListOf<String>()
        val chunkTokenRanges = mutableListOf<IntRange?>()

        for (chunk in displayChunks) {
            val expanded = tokenizeWithNumbers(chunk)
            if (expanded.isEmpty()) {
                chunkTokenRanges += null
            } else {
                val start = expectedTokens.size
                expectedTokens += expanded
                chunkTokenRanges += start until (start + expanded.size)
            }
        }

        val totalWords = expectedTokens.size
        val nonBlank = alternatives.map { it.trim() }.filter { it.isNotEmpty() }
        if (nonBlank.isEmpty() || totalWords == 0) {
            val words =
                displayChunks.mapIndexed { idx, display ->
                    val scorable = chunkTokenRanges[idx] != null
                    SpokenWordMatch(display = display, matched = !scorable, scorable = scorable)
                }
            return SpeechMatchResult(
                accepted = false,
                bestAlternative = nonBlank.firstOrNull().orEmpty(),
                words = words,
                matchedCount = 0,
                totalWords = totalWords,
            )
        }

        // Fast path: full-phrase soft match via AnswerChecker.
        nonBlank
            .firstOrNull { alt ->
                AnswerChecker
                    .check(alt, listOf(expected), AnswerStrictness.SOFT, allowTypo = true)
                    .accepted
            }?.let { exact ->
                val words =
                    displayChunks.mapIndexed { idx, display ->
                        SpokenWordMatch(display = display, matched = true, scorable = chunkTokenRanges[idx] != null)
                    }
                return SpeechMatchResult(
                    accepted = true,
                    bestAlternative = exact,
                    words = words,
                    matchedCount = totalWords,
                    totalWords = totalWords,
                )
            }

        var bestAlt = nonBlank.first()
        var bestMatched = BooleanArray(totalWords)
        var bestCount = -1

        for (alt in nonBlank) {
            val hypTokens = tokenizeWithNumbers(alt)
            val matched = alignTokens(expectedTokens, hypTokens)
            val count = matched.count { it }
            if (count > bestCount) {
                bestCount = count
                bestMatched = matched
                bestAlt = alt
            }
        }

        val matchedCount = bestCount.coerceAtLeast(0)
        val words =
            displayChunks.mapIndexed { idx, display ->
                val range = chunkTokenRanges[idx]
                if (range == null) {
                    SpokenWordMatch(display = display, matched = true, scorable = false)
                } else {
                    SpokenWordMatch(display = display, matched = range.all { bestMatched[it] }, scorable = true)
                }
            }
        val accepted = totalWords > 0 && matchedCount * ACCEPT_DENOMINATOR >= totalWords * ACCEPT_NUMERATOR
        return SpeechMatchResult(
            accepted = accepted,
            bestAlternative = bestAlt,
            words = words,
            matchedCount = matchedCount,
            totalWords = totalWords,
        )
    }

    internal fun tokenizeWithNumbers(text: String): List<String> {
        val withTimesExpanded =
            TIME_PATTERN.replace(text) { match ->
                val hour = match.groupValues[1].toIntOrNull()
                val minute = match.groupValues[2].toIntOrNull()
                if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
                    val hourWords = expandNumber(hour).joinToString(" ")
                    if (minute == 0) hourWords else "$hourWords ${expandNumber(minute).joinToString(" ")}"
                } else {
                    match.value
                }
            }
        val normalized = LtNormalizer.foldDiacritics(LtNormalizer.normalize(withTimesExpanded))
        return LtNormalizer.tokens(normalized).flatMap { token ->
            if (DIGITS_PATTERN.matches(token)) {
                val number = token.toIntOrNull()
                if (number != null && number in 0..MAX_NUMBER_VALUE) expandNumber(number) else listOf(token)
            } else {
                listOf(token)
            }
        }
    }

    internal fun expandNumber(value: Int): List<String> {
        if (value !in 0..MAX_NUMBER_VALUE) return listOf(value.toString())
        if (value < 20) return listOf(NUMBER_WORDS_0_19[value])
        val result = mutableListOf<String>()
        var remainder = value
        if (remainder >= 1000) {
            val thousands = remainder / 1000
            if (thousands > 1) result += NUMBER_WORDS_0_19[thousands]
            result += "tukstantis"
            remainder %= 1000
        }
        if (remainder >= 100) {
            val hundreds = remainder / 100
            if (hundreds > 1) result += NUMBER_WORDS_0_19[hundreds]
            result += "simtas"
            remainder %= 100
        }
        if (remainder >= 20) {
            result += TENS_WORDS[remainder / 10]
            remainder %= 10
        }
        if (remainder > 0) {
            result += NUMBER_WORDS_0_19[remainder]
        }
        return result
    }

    internal fun wordsMatch(
        expected: String,
        hypothesis: String,
    ): Boolean {
        if (expected == hypothesis) return true
        val expNum = NUMERAL_VALUES[expected]
        val hypNum = NUMERAL_VALUES[hypothesis]
        if (expNum != null && expNum == hypNum) return true
        val distance = AnswerChecker.levenshtein(expected, hypothesis)
        if (expected.length >= FUZZY_1_MIN_EXP && hypothesis.length >= FUZZY_1_MIN_HYP && distance <= 1) return true
        if (expected.length >= FUZZY_2_MIN_EXP && hypothesis.length >= FUZZY_2_MIN_HYP && distance <= 2) return true
        return false
    }

    /**
     * Order-preserving DP alignment between expected and hypothesis tokens.
     * Supports 1-to-1, 1-to-2 (split compound), and 2-to-1 (merged compound) matches.
     */
    private fun alignTokens(
        expected: List<String>,
        hypothesis: List<String>,
    ): BooleanArray {
        val n = expected.size
        val m = hypothesis.size
        if (n == 0 || m == 0) return BooleanArray(n)

        val dp = Array(n + 1) { IntArray(m + 1) }
        val step = Array(n + 1) { ByteArray(m + 1) }

        for (i in 1..n) {
            for (j in 1..m) {
                var best = dp[i - 1][j]
                var chosen: Byte = STEP_SKIP_EXP

                if (dp[i][j - 1] > best) {
                    best = dp[i][j - 1]
                    chosen = STEP_SKIP_HYP
                }
                if (wordsMatch(expected[i - 1], hypothesis[j - 1])) {
                    val candidate = dp[i - 1][j - 1] + 1
                    if (candidate >= best) {
                        best = candidate
                        chosen = STEP_MATCH_1_1
                    }
                }
                if (j >= 2 && wordsMatch(expected[i - 1], hypothesis[j - 2] + hypothesis[j - 1])) {
                    val candidate = dp[i - 1][j - 2] + 1
                    if (candidate > best) {
                        best = candidate
                        chosen = STEP_MATCH_1_2
                    }
                }
                if (i >= 2 && wordsMatch(expected[i - 2] + expected[i - 1], hypothesis[j - 1])) {
                    val candidate = dp[i - 2][j - 1] + 2
                    if (candidate > best) {
                        best = candidate
                        chosen = STEP_MATCH_2_1
                    }
                }

                dp[i][j] = best
                step[i][j] = chosen
            }
        }

        val matched = BooleanArray(n)
        var i = n
        var j = m
        while (i > 0 && j > 0) {
            when (step[i][j]) {
                STEP_MATCH_1_1 -> {
                    matched[i - 1] = true
                    i--
                    j--
                }

                STEP_MATCH_1_2 -> {
                    matched[i - 1] = true
                    i--
                    j -= 2
                }

                STEP_MATCH_2_1 -> {
                    matched[i - 1] = true
                    matched[i - 2] = true
                    i -= 2
                    j--
                }

                STEP_SKIP_EXP -> {
                    i--
                }

                STEP_SKIP_HYP -> {
                    j--
                }
            }
        }
        return matched
    }

    private const val STEP_SKIP_EXP: Byte = 0
    private const val STEP_SKIP_HYP: Byte = 1
    private const val STEP_MATCH_1_1: Byte = 2
    private const val STEP_MATCH_1_2: Byte = 3
    private const val STEP_MATCH_2_1: Byte = 4
}
