package app.kalbukas.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class AppThemeStyleTest {
    @Test
    fun `fromId resolves modern and maps legacy ids to classic`() {
        assertThat(AppThemeStyle.fromId("modern")).isEqualTo(AppThemeStyle.MODERN)
        assertThat(AppThemeStyle.fromId("classic")).isEqualTo(AppThemeStyle.CLASSIC)
        assertThat(AppThemeStyle.fromId("default")).isEqualTo(AppThemeStyle.CLASSIC)
        assertThat(AppThemeStyle.fromId("theme.baltic_night")).isEqualTo(AppThemeStyle.CLASSIC)
        assertThat(AppThemeStyle.fromId("theme.linen_meadow")).isEqualTo(AppThemeStyle.CLASSIC)
        assertThat(AppThemeStyle.fromId(null)).isEqualTo(AppThemeStyle.CLASSIC)
    }
}
