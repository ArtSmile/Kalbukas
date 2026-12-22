package app.kalbukas.platform.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.staticCompositionLocalOf
import app.kalbukas.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Short non-blocking UI sound effects for exercise grading feedback. */
interface SoundEffects {
    fun playCorrect()

    fun playWrong()

    companion object {
        val NoOp: SoundEffects =
            object : SoundEffects {
                override fun playCorrect() = Unit

                override fun playWrong() = Unit
            }
    }
}

val LocalSoundEffects = staticCompositionLocalOf<SoundEffects> { SoundEffects.NoOp }

/**
 * [SoundPool]-backed implementation using [AudioAttributes.USAGE_ASSISTANCE_SONIFICATION] so short
 * feedback chimes mix cleanly with voice playback without stealing audio focus.
 */
@Singleton
class SoundPoolSoundEffects
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : SoundEffects {
        private val loadedIds = ConcurrentHashMap.newKeySet<Int>()

        private val soundPool: SoundPool? =
            runCatching {
                SoundPool
                    .Builder()
                    .setMaxStreams(2)
                    .setAudioAttributes(
                        AudioAttributes
                            .Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    ).build()
                    .apply {
                        setOnLoadCompleteListener { _, sampleId, status ->
                            if (status == 0) loadedIds.add(sampleId)
                        }
                    }
            }.getOrNull()

        private val correctId: Int =
            runCatching { soundPool?.load(context, R.raw.sfx_correct, 1) ?: 0 }.getOrDefault(0)

        private val wrongId: Int =
            runCatching { soundPool?.load(context, R.raw.sfx_wrong, 1) ?: 0 }.getOrDefault(0)

        override fun playCorrect() = play(correctId)

        override fun playWrong() = play(wrongId)

        private fun play(sampleId: Int) {
            if (sampleId == 0 || sampleId !in loadedIds) return
            runCatching {
                soundPool?.play(sampleId, SFX_VOLUME, SFX_VOLUME, 1, 0, 1f)
            }
        }

        private companion object {
            const val SFX_VOLUME = 0.6f
        }
    }
