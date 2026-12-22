package app.kalbukas.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class VocabFormOrganizerTest {
    @Test
    fun `pronoun declension sorts canonically by Lithuanian case order`() {
        val forms =
            linkedMapOf(
                "LOC.SG" to "manyje",
                "INS.SG" to "manimi",
                "GEN.SG" to "manęs",
                "ACC.SG" to "mane",
                "DAT.SG" to "man",
            )

        val groups = VocabFormOrganizer.organize(forms, headword = "aš")

        assertThat(groups).hasSize(1)
        assertThat(groups.single().kind).isEqualTo(VocabFormSectionKind.DECLENSION)
        assertThat(groups.single().entries.map { (it.label as VocabFormLabel.CaseForm).case })
            .containsExactly(
                GrammaticalCase.GENITIVE,
                GrammaticalCase.DATIVE,
                GrammaticalCase.ACCUSATIVE,
                GrammaticalCase.INSTRUMENTAL,
                GrammaticalCase.LOCATIVE,
            ).inOrder()
        assertThat(groups.single().entries.map { it.value })
            .containsExactly(
                "manęs",
                "man",
                "mane",
                "manimi",
                "manyje",
            ).inOrder()
    }

    @Test
    fun `verb conjugation drops redundant infinitive and groups by tense`() {
        val forms =
            linkedMapOf(
                "INF" to "būti",
                "NEG.PRES.3" to "nėra",
                "PAST.3" to "buvo",
                "PRES.2PL" to "esate",
                "PRES.1SG" to "esu",
                "PRES.3" to "yra",
                "PRES.1PL" to "esame",
                "PRES.2SG" to "esi",
            )

        val groups = VocabFormOrganizer.organize(forms, headword = "būti")

        assertThat(groups.map { it.kind })
            .containsExactly(
                VocabFormSectionKind.CONJUGATION_PRESENT,
                VocabFormSectionKind.CONJUGATION_PAST,
            ).inOrder()
        assertThat(groups[0].entries.map { (it.label as VocabFormLabel.VerbForm).slot })
            .containsExactly(
                VerbSlot.SG1,
                VerbSlot.SG2,
                VerbSlot.P3,
                VerbSlot.PL1,
                VerbSlot.PL2,
                VerbSlot.NEG_P3,
            ).inOrder()
        assertThat(groups[1].entries.map { it.value }).containsExactly("buvo")
    }

    @Test
    fun `infinitive is kept when it differs from headword`() {
        val groups = VocabFormOrganizer.organize(mapOf("INF" to "eiti"), headword = "einu")

        assertThat(groups).hasSize(1)
        assertThat(groups.single().kind).isEqualTo(VocabFormSectionKind.CONJUGATION_INFINITIVE)
        assertThat(
            groups
                .single()
                .entries
                .single()
                .value,
        ).isEqualTo("eiti")
    }

    @Test
    fun `adjective forms parse gender and number without Raw fallback`() {
        val forms =
            mapOf(
                "F" to "didelė",
                "ACC.SG.M" to "didelį",
                "ACC.SG.F" to "didelę",
                "NOM.PL.M" to "nauji",
                "NOM.PL.F" to "naujos",
                "INS.PL.F" to "gražiomis",
            )

        val groups = VocabFormOrganizer.organize(forms, headword = "didelis")

        assertThat(groups).hasSize(1)
        val entries = groups.single().entries
        assertThat(entries.none { it.label is VocabFormLabel.Raw }).isTrue()
        assertThat(entries.first().label).isEqualTo(VocabFormLabel.GenderOnly(FormGender.F))
        assertThat(entries.map { it.key })
            .containsExactly(
                "F",
                "NOM.PL.M",
                "NOM.PL.F",
                "ACC.SG.M",
                "ACC.SG.F",
                "INS.PL.F",
            ).inOrder()
    }

    @Test
    fun `all 50 curriculum form keys parse without Raw fallback`() {
        val allKnownKeys =
            listOf(
                "GEN.SG",
                "ACC.SG",
                "LOC.SG",
                "INS.SG",
                "PRES.3",
                "NOM.PL",
                "GEN.PL",
                "ACC.PL",
                "PRES.1",
                "PRES.1SG",
                "PAST.3",
                "F",
                "NOM.SG.F",
                "DAT.SG",
                "PAST.1",
                "INF",
                "PRES.2",
                "PRES.2SG",
                "LOC.PL",
                "PRES.2PL",
                "NOM.F",
                "ACC",
                "DAT.PL",
                "ACC.SG.F",
                "FUT.1",
                "INS.PL",
                "VOC.SG",
                "ACC.SG.M",
                "NOM.PL.M",
                "IMP.2",
                "FUT.3",
                "PRES.1PL",
                "IMP.2.PL",
                "PAST.2PL",
                "FUT.2PL",
                "IMP.2PL",
                "PAST_FREQ.1",
                "NOM.SG.M",
                "FUT.1PL",
                "NEG.PRES.3",
                "COND.1SG",
                "COND.2PL",
                "GEN.SG.M",
                "ACC.PL.M",
                "INS.PL.F",
                "LOC.SG.M",
                "PAST.1SG",
                "FUT.1SG",
                "LOC.PL.F",
                "NOM.PL.F",
            )
        val forms = allKnownKeys.associateWith { "forma" }

        val groups = VocabFormOrganizer.organize(forms, headword = "galva")

        val allEntries = groups.flatMap { it.entries }
        assertThat(allEntries).hasSize(allKnownKeys.size)
        assertThat(allEntries.filter { it.label is VocabFormLabel.Raw }).isEmpty()
        assertThat(groups.none { it.kind == VocabFormSectionKind.OTHER }).isTrue()
    }
}
