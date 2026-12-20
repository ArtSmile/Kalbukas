package app.kalbukas.ui.components

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class KalbukasTablePolicyTest {
    @Test
    fun `wide 3-column prose tables choose STACKED_CARDS`() {
        val u10p2 =
            decideTableLayout(
                headers = listOf("Вопрос", "Падеж", "Ответ"),
                rows =
                    listOf(
                        listOf(
                            "Kuo važiuojate į darbą?",
                            "Įnagininkas (Тв.)",
                            "autobusu / troleibusu / automobiliu / dviračiu",
                        ),
                        listOf("Ką darote po darbo?", "po + Kilmininkas", "Po darbo grįžtu namo ir ilsiuosi."),
                        listOf("Kada darbo dienomis keliatės?", "Galininkas (Вин.)", "Keliuosi septintą valandą."),
                    ),
                availableWidthDp = 320f,
            )
        assertThat(u10p2.mode).isEqualTo(TableLayoutMode.STACKED_CARDS)

        val u11p1 =
            decideTableLayout(
                headers = listOf("Вопрос", "Сезон / место", "Типичный ответ"),
                rows =
                    listOf(
                        listOf("Ką dabar dėvite?", "сейчас", "Dėviu džinsus ir marškinėlius."),
                        listOf(
                            "Ką rengsitės į teatrą?",
                            "į teatrą (в театр)",
                            "Puošnią suknelę / elegantišką kostiumą.",
                        ),
                    ),
                availableWidthDp = 320f,
            )
        assertThat(u11p1.mode).isEqualTo(TableLayoutMode.STACKED_CARDS)

        val u12p1 =
            decideTableLayout(
                headers = listOf("Именительный", "Где? (Vietininkas)", "Тип"),
                rows =
                    listOf(
                        listOf("Klaipėda / Palanga / Nida", "Klaipėdoje / Palangoje / Nidoje", "Мест. ед. (-oje)"),
                        listOf(
                            "Trakai / Šiauliai / Druskininkai",
                            "Trakuose / Šiauliuose / Druskininkuose",
                            "Мест. мн. (-uose)",
                        ),
                    ),
                availableWidthDp = 320f,
            )
        assertThat(u12p1.mode).isEqualTo(TableLayoutMode.STACKED_CARDS)
    }

    @Test
    fun `compact 2 and 3 column tables fit grid with proportional weights summing to 1`() {
        val u02p3 =
            decideTableLayout(
                headers = listOf("Число", "Сколько? (Vardininkas)", "Kainuoja… (Galininkas)"),
                rows =
                    listOf(
                        listOf("1", "vienas euras", "vieną eurą"),
                        listOf("2", "du eurai", "du eurus"),
                        listOf("100", "šimtas eurų", "šimtą eurų"),
                    ),
                availableWidthDp = 320f,
            )
        assertThat(u02p3.mode).isEqualTo(TableLayoutMode.FIT_GRID)
        assertThat(u02p3.weights).hasSize(3)
        assertThat(u02p3.weights.sum()).isWithin(0.001f).of(1f)
        assertThat(u02p3.weights[0]).isLessThan(u02p3.weights[1])

        val u09p1 =
            decideTableLayout(
                headers = listOf("Кто?", "Naudininkas (Дат.)", "Пример"),
                rows =
                    listOf(
                        listOf("aš", "man", "Man trisdešimt metų."),
                        listOf("brolis", "broliui", "Mano broliui dvidešimt metų."),
                        listOf("duktė / dukra", "dukteriai / dukrai", "Dukrai penkeri metai."),
                    ),
                availableWidthDp = 320f,
            )
        assertThat(u09p1.mode).isEqualTo(TableLayoutMode.FIT_GRID)
        assertThat(u09p1.weights.sum()).isWithin(0.001f).of(1f)

        val twoCol =
            decideTableLayout(
                headers = listOf("Vardininkas", "Galininkas"),
                rows = listOf(listOf("kava", "kavą")),
                availableWidthDp = 320f,
            )
        assertThat(twoCol.mode).isEqualTo(TableLayoutMode.FIT_GRID)
    }

    @Test
    fun `5-column matrix and wide 4-column table choose SCROLLABLE_MATRIX`() {
        val u08p2 =
            decideTableLayout(
                headers = listOf("Vardininkas", "Kilmininkas", "Naudininkas", "Galininkas", "Įnagininkas"),
                rows =
                    listOf(
                        listOf("vanduo (вода)", "vandens", "vandeniui", "vandenį", "vandeniu"),
                        listOf("sesuo (сестра)", "sesers", "seseriai", "seserį", "seserimi"),
                    ),
                availableWidthDp = 320f,
            )
        assertThat(u08p2.mode).isEqualTo(TableLayoutMode.SCROLLABLE_MATRIX)

        val u09p2 =
            decideTableLayout(
                headers = listOf("Месяц (Им.)", "Когда? (Вин.)", "Месяц (Им.)", "Когда? (Вин.)"),
                rows =
                    listOf(
                        listOf("sausis", "sausį (янв)", "liepa", "liepą (июль)"),
                        listOf("vasaris", "vasarį (фев)", "rugpjūtis", "rugpjūtį (авг)"),
                        listOf("balandis", "balandį (апр)", "spalis", "spalį (окт)"),
                        listOf("gegužė", "gegužę (май)", "lapkritis", "lapkritį (ноя)"),
                    ),
                availableWidthDp = 320f,
            )
        assertThat(u09p2.mode).isEqualTo(TableLayoutMode.SCROLLABLE_MATRIX)
    }

    @Test
    fun `compact 4-column verb table fits at normal scale and scrolls at large font scale`() {
        val headers = listOf("Лицо", "būti", "eiti", "dirbti")
        val rows =
            listOf(
                listOf("aš", "esu", "einu", "dirbu"),
                listOf("mes", "esame", "einame", "dirbame"),
            )

        assertThat(decideTableLayout(headers, rows, availableWidthDp = 320f, fontScale = 1f).mode)
            .isEqualTo(TableLayoutMode.FIT_GRID)
        assertThat(decideTableLayout(headers, rows, availableWidthDp = 320f, fontScale = 1.5f).mode)
            .isEqualTo(TableLayoutMode.SCROLLABLE_MATRIX)
    }

    @Test
    fun `empty table returns FIT_GRID with empty weights`() {
        val decision = decideTableLayout(emptyList(), emptyList(), availableWidthDp = 320f)
        assertThat(decision.mode).isEqualTo(TableLayoutMode.FIT_GRID)
        assertThat(decision.weights).isEmpty()
    }
}
