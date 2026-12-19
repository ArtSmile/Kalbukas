package app.kalbukas.domain.model

/** The seven Lithuanian cases. [code] matches the codes used in curriculum JSON (SPEC.md §3.1). */
enum class GrammaticalCase(val code: String) {
    NOMINATIVE("NOM"),
    GENITIVE("GEN"),
    DATIVE("DAT"),
    ACCUSATIVE("ACC"),
    INSTRUMENTAL("INS"),
    LOCATIVE("LOC"),
    VOCATIVE("VOC"),
    ;

    companion object {
        fun fromCode(code: String): GrammaticalCase? = entries.firstOrNull { it.code == code }
    }
}

data class CaseEnding(val paradigm: String, val singular: String, val plural: String)

/** Reference card of one case, imported from grammar/cases.json. */
data class CaseInfo(
    val case: GrammaticalCase,
    val name: String,
    val nameRu: String,
    val questions: List<String>,
    val usageRu: List<String>,
    val endings: List<CaseEnding>,
    val drillCount: Int,
)
