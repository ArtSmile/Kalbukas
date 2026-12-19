package app.kalbukas.platform.audio

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.content.AndroidAssetSource
import app.kalbukas.domain.audio.StoryVoices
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

    @Test
    fun `story roles resolve to distinct bundled audio clips`() {
        val index = ClipIndex(AndroidAssetSource(context.assets))
        val narratorClip = index.assetPath("Šiandien šeštadienis.", StoryVoices.NARRATOR)
        val reginuteClip = index.assetPath("Labas rytas! Ko norėtumėte?", StoryVoices.REGINUTE)
        val maleYoungClip = index.assetPath("Atsiprašau, kaip nueiti į Senamiestį?", StoryVoices.MALE_YOUNG)
        val defaultClip = index.assetPath("Labas rytas! Vieną kavą su pienu, prašom.", StoryVoices.DEFAULT)

        assertThat(narratorClip).isNotNull()
        assertThat(reginuteClip).isNotNull()
        assertThat(maleYoungClip).isNotNull()
        assertThat(defaultClip).isNotNull()
        assertThat(setOf(narratorClip, reginuteClip, maleYoungClip, defaultClip)).hasSize(4)

        speech.speak("Šiandien šeštadienis.", 1.0f, StoryVoices.NARRATOR)
        speech.speak("Labas rytas! Ko norėtumėte?", 1.0f, StoryVoices.REGINUTE)
        speech.speak("Atsiprašau, kaip nueiti į Senamiestį?", 1.0f, StoryVoices.MALE_YOUNG)
        speech.stop()
        assertThat(speech.speaking.value).isNull()
    }
}
