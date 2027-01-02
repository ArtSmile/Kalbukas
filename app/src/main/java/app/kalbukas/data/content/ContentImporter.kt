package app.kalbukas.data.content

import androidx.room.withTransaction
import app.kalbukas.data.content.dto.AchievementsFileDto
import app.kalbukas.data.content.dto.BotBehaviourDto
import app.kalbukas.data.content.dto.BotsFileDto
import app.kalbukas.data.content.dto.CaseDrillsFileDto
import app.kalbukas.data.content.dto.CasesFileDto
import app.kalbukas.data.content.dto.ExerciseDto
import app.kalbukas.data.content.dto.LeagueRulesDto
import app.kalbukas.data.content.dto.LeaguesFileDto
import app.kalbukas.data.content.dto.ManifestDto
import app.kalbukas.data.content.dto.ManifestEntryDto
import app.kalbukas.data.content.dto.QuestsFileDto
import app.kalbukas.data.content.dto.ShopFileDto
import app.kalbukas.data.content.dto.StoryDto
import app.kalbukas.data.content.dto.UnitDto
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.AchievementDefEntity
import app.kalbukas.data.db.entity.BotProfileEntity
import app.kalbukas.data.db.entity.CaseDrillEntity
import app.kalbukas.data.db.entity.CaseInfoEntity
import app.kalbukas.data.db.entity.CheatSheetEntity
import app.kalbukas.data.db.entity.ContentConfigEntity
import app.kalbukas.data.db.entity.ContentMetaEntity
import app.kalbukas.data.db.entity.ExerciseEntity
import app.kalbukas.data.db.entity.LeagueDefEntity
import app.kalbukas.data.db.entity.LessonEntity
import app.kalbukas.data.db.entity.QuestTemplateEntity
import app.kalbukas.data.db.entity.ShopItemEntity
import app.kalbukas.data.db.entity.StoryEntity
import app.kalbukas.data.db.entity.StoryLineEntity
import app.kalbukas.data.db.entity.StoryQuestionEntity
import app.kalbukas.data.db.entity.UnitEntity
import app.kalbukas.data.db.entity.VocabItemEntity
import app.kalbukas.di.IoDispatcher
import app.kalbukas.domain.model.ContentSyncReport
import app.kalbukas.domain.repository.ContentSync
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Imports curriculum JSON from assets into Room (SPEC.md ADR-6, §3.2).
 *
 * Each manifest entry is imported in its own transaction when its version differs from `content_meta`.
 * Only content tables are rewritten, so user progress that references stable ids survives every re-import.
 */
@Singleton
class ContentImporter
    @Inject
    constructor(
        private val assets: AssetSource,
        private val db: KalbukasDatabase,
        private val clock: Clock,
        @param:IoDispatcher private val io: CoroutineDispatcher,
    ) : ContentSync {
        private val dao get() = db.contentDao()
        private val json = ContentJson

        override suspend fun sync(): ContentSyncReport =
            withContext(io) {
                val manifest = json.decodeFromString<ManifestDto>(assets.readText(ROOT + MANIFEST))
                if (manifest.schemaVersion > SUPPORTED_SCHEMA_VERSION) {
                    val all = manifest.allEntries().map { it.second.id }
                    return@withContext ContentSyncReport(manifest.contentVersion, emptyList(), emptyList(), all)
                }
                val installed = dao.getAllMeta().associateBy { it.fileId }
                val imported = mutableListOf<String>()
                val upToDate = mutableListOf<String>()
                val skipped = mutableListOf<String>()
                manifest.allEntries().forEachIndexed { index, (section, entry) ->
                    if (installed[entry.id]?.version == entry.version) {
                        upToDate += entry.id
                        return@forEachIndexed
                    }
                    val text = assets.readText(ROOT + entry.file)
                    val handled =
                        db.withTransaction {
                            val ok = importEntry(section, entry, text, index)
                            if (ok) {
                                dao.upsertMeta(ContentMetaEntity(entry.id, entry.version, entry.sha256, clock.millis()))
                            }
                            ok
                        }
                    if (handled) imported += entry.id else skipped += entry.id
                }
                ContentSyncReport(manifest.contentVersion, imported, upToDate, skipped)
            }

        private suspend fun importEntry(section: Section, entry: ManifestEntryDto, text: String, order: Int): Boolean =
            when (section) {
                Section.MODULE -> {
                    importUnit(json.decodeFromString(text))
                }

                Section.STORY -> {
                    importStory(json.decodeFromString(text), order)
                }

                Section.GRAMMAR -> {
                    when (entry.id) {
                        "cases" -> importCases(json.decodeFromString(text))
                        "case_drills" -> importDrills(json.decodeFromString(text))
                        else -> false
                    }
                }

                Section.GAMIFICATION -> {
                    when (entry.id) {
                        "bots" -> importBots(json.decodeFromString(text))
                        "leagues" -> importLeagues(json.decodeFromString(text))
                        "achievements" -> importAchievements(json.decodeFromString(text))
                        "quests" -> importQuests(json.decodeFromString(text))
                        "shop" -> importShop(json.decodeFromString(text))
                        else -> false
                    }
                }
            }

        private suspend fun importUnit(unit: UnitDto): Boolean {
            dao.deleteExercisesOfUnit(unit.id)
            dao.deleteLessonsOfUnit(unit.id)
            dao.deleteVocabOfUnit(unit.id)
            dao.deleteCheatSheetOfUnit(unit.id)
            dao.deleteUnit(unit.id)

            dao.insertUnit(
                UnitEntity(unit.id, unit.order, unit.level, unit.title, unit.titleRu, unit.icon, unit.standalone),
            )
            val pagesJson = json.encodeToString(unit.cheatSheet.pages)
            dao.insertCheatSheet(CheatSheetEntity(unit.cheatSheet.id, unit.id, pagesJson))
            dao.insertVocab(
                unit.vocabulary.map { v ->
                    VocabItemEntity(
                        id = v.id,
                        unitId = unit.id,
                        lt = v.lt,
                        ltStress = v.ltStress,
                        ru = v.ru,
                        pos = v.pos,
                        gender = v.gender,
                        formsJson = json.encodeToString(v.forms),
                        exampleLt = v.example?.lt,
                        exampleRu = v.example?.ru,
                        exampleHighlightJson = json.encodeToString(v.example?.highlight.orEmpty()),
                    )
                },
            )
            dao.insertLessons(
                unit.lessons.map { l ->
                    LessonEntity(l.id, unit.id, l.order, l.title, l.titleRu, json.encodeToString(l.newVocab))
                },
            )
            dao.insertExercises(
                unit.lessons.flatMap { l ->
                    l.exercises.mapIndexed { i, e ->
                        ExerciseEntity(
                            id = e.id,
                            lessonId = l.id,
                            unitId = unit.id,
                            order = i,
                            type = e.typeName(),
                            payloadJson = json.encodeToString(ExerciseDto.serializer(), e),
                        )
                    }
                },
            )
            return true
        }

        private suspend fun importStory(story: StoryDto, order: Int): Boolean {
            dao.deleteStoryLines(story.id)
            dao.deleteStoryQuestions(story.id)
            dao.deleteStory(story.id)
            dao.insertStory(
                StoryEntity(story.id, order, story.level, story.title, story.titleRu, story.requiresUnit),
            )
            dao.insertStoryLines(
                story.lines.mapIndexed { i, l ->
                    StoryLineEntity(l.id, story.id, i, l.speaker, l.lt, l.ru, json.encodeToString(l.tokens))
                },
            )
            dao.insertStoryQuestions(
                story.questions.mapIndexed { i, q ->
                    StoryQuestionEntity(q.id, story.id, i, q.ru, json.encodeToString(q.options), q.correctIndex)
                },
            )
            return true
        }

        private suspend fun importCases(file: CasesFileDto): Boolean {
            dao.clearCases()
            dao.insertCases(
                file.cases.mapIndexed { i, c ->
                    CaseInfoEntity(
                        code = c.code,
                        order = i,
                        name = c.name,
                        nameRu = c.nameRu,
                        questionsJson = json.encodeToString(c.questions),
                        usageJson = json.encodeToString(c.usageRu),
                        endingsJson = json.encodeToString(c.endings),
                    )
                },
            )
            return true
        }

        private suspend fun importDrills(file: CaseDrillsFileDto): Boolean {
            dao.clearDrills()
            dao.insertDrills(
                file.drills.map { d ->
                    CaseDrillEntity(
                        id = d.id,
                        caseCode = d.case,
                        lemma = d.lemma,
                        lt = d.lt,
                        ru = d.ru,
                        acceptedJson = json.encodeToString(d.accepted),
                        optionsJson = json.encodeToString(d.options),
                        level = d.level,
                        noteRu = d.noteRu,
                    )
                },
            )
            return true
        }

        private suspend fun importBots(file: BotsFileDto): Boolean {
            dao.clearBots()
            dao.insertBots(file.namePool.map { BotProfileEntity(it.id, it.name, it.avatar) })
            dao.upsertConfig(
                ContentConfigEntity(
                    CONFIG_BOT_BEHAVIOUR,
                    json.encodeToString(BotBehaviourDto(file.archetypes, file.groupComposition)),
                ),
            )
            return true
        }

        private suspend fun importLeagues(file: LeaguesFileDto): Boolean {
            dao.clearLeagues()
            dao.insertLeagues(
                file.leagues.map {
                    LeagueDefEntity(it.tier, it.id, it.name, it.nameRu, it.botDailyXp[0], it.botDailyXp[1])
                },
            )
            val rules = LeagueRulesDto(file.promoteTop, file.demoteBottom, file.groupSize, file.rewards)
            dao.upsertConfig(ContentConfigEntity(CONFIG_LEAGUE_RULES, json.encodeToString(rules)))
            return true
        }

        private suspend fun importAchievements(file: AchievementsFileDto): Boolean {
            dao.clearAchievements()
            dao.insertAchievements(
                file.achievements.mapIndexed { i, a ->
                    AchievementDefEntity(
                        id = a.id,
                        order = i,
                        titleRu = a.titleRu,
                        descriptionRu = a.descriptionRu,
                        metric = a.metric,
                        tiersJson = json.encodeToString(a.tiers),
                        rewardsJson = json.encodeToString(a.rewardGintarai),
                        icon = a.icon,
                    )
                },
            )
            return true
        }

        private suspend fun importQuests(file: QuestsFileDto): Boolean {
            dao.clearQuestTemplates()
            dao.insertQuestTemplates(
                file.templates.map {
                    QuestTemplateEntity(it.id, it.difficulty, it.metric, json.encodeToString(it.targets), it.textRu)
                },
            )
            dao.upsertConfig(ContentConfigEntity(CONFIG_QUEST_REWARDS, json.encodeToString(file.rewardGintarai)))
            return true
        }

        private suspend fun importShop(file: ShopFileDto): Boolean {
            dao.clearShopItems()
            dao.insertShopItems(
                file.items.mapIndexed { i, s ->
                    ShopItemEntity(
                        id = s.id,
                        order = i,
                        kind = s.kind,
                        price = s.price,
                        titleRu = s.titleRu,
                        descriptionRu = s.descriptionRu,
                        maxOwned = s.maxOwned,
                        multiplier = s.multiplier,
                        durationMin = s.durationMin,
                        slot = s.slot,
                    )
                },
            )
            return true
        }

        private fun ManifestDto.allEntries(): List<Pair<Section, ManifestEntryDto>> =
            modules.map { Section.MODULE to it } +
                stories.map { Section.STORY to it } +
                grammar.map { Section.GRAMMAR to it } +
                gamification.map { Section.GAMIFICATION to it }

        private enum class Section { MODULE, STORY, GRAMMAR, GAMIFICATION }

        companion object {
            const val ROOT = "curriculum/"
            const val MANIFEST = "manifest.json"
            const val SUPPORTED_SCHEMA_VERSION = 1
            const val CONFIG_BOT_BEHAVIOUR = "bots.behaviour"
            const val CONFIG_LEAGUE_RULES = "leagues.rules"
            const val CONFIG_QUEST_REWARDS = "quests.rewards"
        }
    }

/** The JSON `type` value of an exercise, kept in its own column for filtering. */
fun ExerciseDto.typeName(): String =
    when (this) {
        is ExerciseDto.WordBank -> "word_bank"
        is ExerciseDto.Translate -> "translate"
        is ExerciseDto.Cloze -> "cloze"
        is ExerciseDto.Listen -> "listen"
        is ExerciseDto.MatchPairs -> "match_pairs"
        is ExerciseDto.DialogueChoice -> "dialogue_choice"
        is ExerciseDto.Shadowing -> "shadowing"
    }
