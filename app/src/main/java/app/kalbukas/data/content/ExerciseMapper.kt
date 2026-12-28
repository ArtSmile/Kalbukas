package app.kalbukas.data.content

import app.kalbukas.data.content.dto.CheatSheetPageDto
import app.kalbukas.data.content.dto.ExerciseDto
import app.kalbukas.domain.model.CheatSheetBlock
import app.kalbukas.domain.model.CheatSheetPage
import app.kalbukas.domain.model.ClozeExercise
import app.kalbukas.domain.model.DialogueChoiceExercise
import app.kalbukas.domain.model.DialogueLine
import app.kalbukas.domain.model.DialogueOption
import app.kalbukas.domain.model.Direction
import app.kalbukas.domain.model.Exercise
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.ListenExercise
import app.kalbukas.domain.model.ListenMode
import app.kalbukas.domain.model.MatchKind
import app.kalbukas.domain.model.MatchPairsExercise
import app.kalbukas.domain.model.ShadowingExercise
import app.kalbukas.domain.model.Situation
import app.kalbukas.domain.model.TranslateExercise
import app.kalbukas.domain.model.WordBankExercise
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** Stored exercise payload (SPEC.md §3.4) → domain exercise. */
fun decodeExercise(payloadJson: String): Exercise =
    ContentJson.decodeFromString(ExerciseDto.serializer(), payloadJson).toDomain()

fun ExerciseDto.toDomain(): Exercise =
    when (this) {
        is ExerciseDto.WordBank -> {
            WordBankExercise(
                id,
                direction(direction),
                prompt,
                answer,
                acceptedAlternatives,
                distractors,
                vocabRefs,
                grammarTag,
            )
        }

        is ExerciseDto.Translate -> {
            TranslateExercise(id, direction(direction), prompt, accepted, vocabRefs, grammarTag)
        }

        is ExerciseDto.Cloze -> {
            ClozeExercise(id, lt, ru, accepted, hint, options, vocabRefs, grammarTag)
        }

        is ExerciseDto.Listen -> {
            ListenExercise(
                id = id,
                mode = if (mode.equals("assemble", ignoreCase = true)) ListenMode.ASSEMBLE else ListenMode.TYPE,
                lt = lt,
                ru = ru,
                accepted = accepted.ifEmpty { listOf(lt) },
                vocabRefs = vocabRefs,
                grammarTag = grammarTag,
            )
        }

        is ExerciseDto.MatchPairs -> {
            MatchPairsExercise(
                id = id,
                kind = if (kind == "WORD_CASE") MatchKind.WORD_CASE else MatchKind.LT_RU,
                pairs = pairs.map { it[0] to it[1] },
                vocabRefs = vocabRefs,
                grammarTag = grammarTag,
            )
        }

        is ExerciseDto.DialogueChoice -> {
            DialogueChoiceExercise(
                id = id,
                situation = Situation.entries.firstOrNull { it.name == situation } ?: Situation.CITY,
                context = context.map { DialogueLine(it.speaker, it.lt, it.ru) },
                options = options.map { DialogueOption(it.lt, it.ru, it.correct, it.why) },
                vocabRefs = vocabRefs,
                grammarTag = grammarTag,
            )
        }

        is ExerciseDto.Shadowing -> {
            ShadowingExercise(id, lt, ru, ltStress, vocabRefs, grammarTag)
        }
    }

private fun direction(value: String): Direction = if (value == "LT_RU") Direction.LT_RU else Direction.RU_LT

/** Cheat-sheet blocks (SPEC.md §3.3); unknown block types from newer content are skipped. */
fun CheatSheetPageDto.toDomain(): CheatSheetPage =
    CheatSheetPage(
        title = title,
        blocks = blocks.mapNotNull { it.toBlock() },
        lessonIds = lessonIds,
    )

private fun JsonObject.toBlock(): CheatSheetBlock? =
    when (string("type")) {
        "text" -> {
            string("ru")?.let { CheatSheetBlock.Text(it) }
        }

        "tip" -> {
            string("ru")?.let { CheatSheetBlock.Tip(it) }
        }

        "example" -> {
            val lt = string("lt")
            val ru = string("ru")
            if (lt == null || ru == null) null else CheatSheetBlock.Example(lt, ru, strings("highlight"))
        }

        "table" -> {
            CheatSheetBlock.Table(
                header = strings("header"),
                rows = (this["rows"] as? JsonArray).orEmpty().map { row -> row.jsonArray.map { it.text() } },
                case = string("case")?.let { GrammaticalCase.fromCode(it) },
            )
        }

        else -> {
            null
        }
    }

private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.strings(key: String): List<String> = (this[key] as? JsonArray).orEmpty().map { it.text() }

private fun kotlinx.serialization.json.JsonElement.text(): String = jsonPrimitive.contentOrNull.orEmpty()
