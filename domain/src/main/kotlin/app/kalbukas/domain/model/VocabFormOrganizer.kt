package app.kalbukas.domain.model

enum class VocabFormSectionKind {
    DECLENSION,
    CONJUGATION_INFINITIVE,
    CONJUGATION_PRESENT,
    CONJUGATION_PAST,
    CONJUGATION_PAST_FREQ,
    CONJUGATION_FUTURE,
    CONJUGATION_IMPERATIVE,
    CONJUGATION_CONDITIONAL,
    OTHER,
}

enum class VerbSlot {
    INF,
    SG1,
    SG2,
    P3,
    PL1,
    PL2,
    NEG_P3,
}

enum class FormNumber {
    SG,
    PL,
}

enum class FormGender {
    M,
    F,
}

sealed interface VocabFormLabel {
    data class CaseForm(
        val case: GrammaticalCase,
        val number: FormNumber?,
        val gender: FormGender?,
    ) : VocabFormLabel

    data class GenderOnly(
        val gender: FormGender,
    ) : VocabFormLabel

    data class VerbForm(
        val slot: VerbSlot,
    ) : VocabFormLabel

    data class Raw(
        val key: String,
    ) : VocabFormLabel
}

data class VocabFormEntry(
    val key: String,
    val label: VocabFormLabel,
    val value: String,
    val sortOrder: Int,
)

data class VocabFormGroup(
    val kind: VocabFormSectionKind,
    val entries: List<VocabFormEntry>,
)

/**
 * Parses curriculum vocabulary `forms` maps into ordered declension and conjugation groups so UI can render
 * structured paradigm rows instead of unordered abbreviated pills.
 */
object VocabFormOrganizer {
    fun organize(
        forms: Map<String, String>,
        headword: String? = null,
    ): List<VocabFormGroup> {
        if (forms.isEmpty()) return emptyList()
        val trimmedHeadword = headword?.trim()?.takeIf(String::isNotEmpty)

        return forms.entries
            .mapNotNull { (rawKey, rawValue) ->
                val value = rawValue.trim()
                if (value.isEmpty()) return@mapNotNull null
                val upper = rawKey.trim().uppercase()
                if (upper == "INF" && trimmedHeadword != null && value.equals(trimmedHeadword, ignoreCase = true)) {
                    return@mapNotNull null
                }
                val (section, label, sortOrder) = classify(rawKey.trim(), upper)
                section to VocabFormEntry(key = rawKey, label = label, value = value, sortOrder = sortOrder)
            }.groupBy(keySelector = { it.first }, valueTransform = { it.second })
            .entries
            .sortedBy { it.key.ordinal }
            .map { (kind, entries) ->
                VocabFormGroup(
                    kind = kind,
                    entries = entries.sortedWith(compareBy<VocabFormEntry> { it.sortOrder }.thenBy { it.key }),
                )
            }
    }

    private fun classify(
        rawKey: String,
        upper: String,
    ): Triple<VocabFormSectionKind, VocabFormLabel, Int> {
        verbMapping(upper)?.let { return it }
        when (upper) {
            "F" -> {
                return Triple(VocabFormSectionKind.DECLENSION, VocabFormLabel.GenderOnly(FormGender.F), 0)
            }

            "M" -> {
                return Triple(VocabFormSectionKind.DECLENSION, VocabFormLabel.GenderOnly(FormGender.M), 0)
            }
        }
        val parts = upper.split('.')
        val case = parts.firstOrNull()?.let(GrammaticalCase::fromCode)
        if (case != null) {
            val number =
                when {
                    "PL" in parts -> FormNumber.PL
                    "SG" in parts -> FormNumber.SG
                    else -> null
                }
            val gender =
                when {
                    "M" in parts -> FormGender.M
                    "F" in parts -> FormGender.F
                    else -> null
                }
            val numberOffset = if (number == FormNumber.PL) 4 else 0
            val genderOffset =
                when (gender) {
                    FormGender.M -> 1
                    FormGender.F -> 2
                    null -> 0
                }
            return Triple(
                VocabFormSectionKind.DECLENSION,
                VocabFormLabel.CaseForm(case = case, number = number, gender = gender),
                10 + case.ordinal * 10 + numberOffset + genderOffset,
            )
        }
        return Triple(VocabFormSectionKind.OTHER, VocabFormLabel.Raw(rawKey), 1000)
    }

    private fun verbMapping(upper: String): Triple<VocabFormSectionKind, VocabFormLabel, Int>? =
        when (upper) {
            "INF" -> {
                verb(VocabFormSectionKind.CONJUGATION_INFINITIVE, VerbSlot.INF, 0)
            }

            "PRES.1", "PRES.1SG" -> {
                verb(VocabFormSectionKind.CONJUGATION_PRESENT, VerbSlot.SG1, 0)
            }

            "PRES.2", "PRES.2SG" -> {
                verb(VocabFormSectionKind.CONJUGATION_PRESENT, VerbSlot.SG2, 1)
            }

            "PRES.3" -> {
                verb(VocabFormSectionKind.CONJUGATION_PRESENT, VerbSlot.P3, 2)
            }

            "PRES.1PL" -> {
                verb(VocabFormSectionKind.CONJUGATION_PRESENT, VerbSlot.PL1, 3)
            }

            "PRES.2PL" -> {
                verb(VocabFormSectionKind.CONJUGATION_PRESENT, VerbSlot.PL2, 4)
            }

            "NEG.PRES.3" -> {
                verb(VocabFormSectionKind.CONJUGATION_PRESENT, VerbSlot.NEG_P3, 5)
            }

            "PAST.1", "PAST.1SG" -> {
                verb(VocabFormSectionKind.CONJUGATION_PAST, VerbSlot.SG1, 0)
            }

            "PAST.2", "PAST.2SG" -> {
                verb(VocabFormSectionKind.CONJUGATION_PAST, VerbSlot.SG2, 1)
            }

            "PAST.3" -> {
                verb(VocabFormSectionKind.CONJUGATION_PAST, VerbSlot.P3, 2)
            }

            "PAST.1PL" -> {
                verb(VocabFormSectionKind.CONJUGATION_PAST, VerbSlot.PL1, 3)
            }

            "PAST.2PL" -> {
                verb(VocabFormSectionKind.CONJUGATION_PAST, VerbSlot.PL2, 4)
            }

            "PAST_FREQ.1" -> {
                verb(VocabFormSectionKind.CONJUGATION_PAST_FREQ, VerbSlot.SG1, 0)
            }

            "FUT.1", "FUT.1SG" -> {
                verb(VocabFormSectionKind.CONJUGATION_FUTURE, VerbSlot.SG1, 0)
            }

            "FUT.2", "FUT.2SG" -> {
                verb(VocabFormSectionKind.CONJUGATION_FUTURE, VerbSlot.SG2, 1)
            }

            "FUT.3" -> {
                verb(VocabFormSectionKind.CONJUGATION_FUTURE, VerbSlot.P3, 2)
            }

            "FUT.1PL" -> {
                verb(VocabFormSectionKind.CONJUGATION_FUTURE, VerbSlot.PL1, 3)
            }

            "FUT.2PL" -> {
                verb(VocabFormSectionKind.CONJUGATION_FUTURE, VerbSlot.PL2, 4)
            }

            "IMP.2" -> {
                verb(VocabFormSectionKind.CONJUGATION_IMPERATIVE, VerbSlot.SG2, 0)
            }

            "IMP.2PL", "IMP.2.PL" -> {
                verb(VocabFormSectionKind.CONJUGATION_IMPERATIVE, VerbSlot.PL2, 1)
            }

            "COND.1", "COND.1SG" -> {
                verb(VocabFormSectionKind.CONJUGATION_CONDITIONAL, VerbSlot.SG1, 0)
            }

            "COND.2PL" -> {
                verb(VocabFormSectionKind.CONJUGATION_CONDITIONAL, VerbSlot.PL2, 1)
            }

            else -> {
                null
            }
        }

    private fun verb(
        kind: VocabFormSectionKind,
        slot: VerbSlot,
        sortOrder: Int,
    ) = Triple(kind, VocabFormLabel.VerbForm(slot), sortOrder)
}
