package app.kalbukas.platform.audio

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.content.AndroidAssetSource
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class CascadingSpeechOutputTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val speech = CascadingSpeechOutput(context, ClipIndex(AndroidAssetSource(context.assets)))

    @Test
    fun `recognizes bundled Ingute clip`() {
        assertThat(speech.sourceFor("Labas!")).isEqualTo(VoiceSource.INGUTE_CLIP)
        assertThat(speech.bundledClipCount).isGreaterThan(200)
    }

    @Test
    fun `speak and stop handle bundled clips without crashing`() {
        speech.speak("Labas!", 1.0f)
        speech.speak("Labas rytas!", 0.7f)
        speech.stop()
        assertThat(speech.speaking.value).isNull()
    }

    @Test
    fun `speak handles missing phrase without crashing`() {
        speech.speak("nonexistent_phrase_xyz", 1.0f)
        speech.stop()
        assertThat(speech.speaking.value).isNull()
    }
}
