package app.kalbukas.platform.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import androidx.compose.runtime.staticCompositionLocalOf
import app.kalbukas.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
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
 * [SoundPool]-backed implementation using [AudioAttributes.USAGE_MEDIA] so feedback chimes follow the media
 * volume stream (matching speech playback even when the device ringer is silent or on vibrate) and mix cleanly
 * with voice playback without stealing audio focus.
 */
@Singleton
class SoundPoolSoundEffects
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : SoundEffects {
        private val loadedIds = ConcurrentHashMap.newKeySet<Int>()
        private val pendingSampleId = AtomicInteger(0)

        private val soundPool: SoundPool? =
            runCatching {
                SoundPool
                    .Builder()
                    .setMaxStreams(2)
                    .setAudioAttributes(
                        AudioAttributes
                            .Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    ).build()
                    .apply {
                        setOnLoadCompleteListener { pool, sampleId, status ->
                            if (status == 0) {
                                loadedIds.add(sampleId)
                                if (pendingSampleId.compareAndSet(sampleId, 0)) {
                                    runCatching {
                                        pool.play(sampleId, SFX_VOLUME, SFX_VOLUME, 1, 0, 1f)
                                    }.onFailure { err ->
                                        Log.w(TAG, "Failed playing deferred sound $sampleId", err)
                                    }
                                }
                            } else {
                                Log.w(TAG, "Failed loading sound sample $sampleId (status=$status)")
                            }
                        }
                    }
            }.onFailure { err ->
                Log.w(TAG, "Failed creating SoundPool", err)
            }.getOrNull()

        private val correctId: Int =
            runCatching { soundPool?.load(context, R.raw.sfx_correct, 1) ?: 0 }
                .onFailure { err -> Log.w(TAG, "Failed loading sfx_correct", err) }
                .getOrDefault(0)

        private val wrongId: Int =
            runCatching { soundPool?.load(context, R.raw.sfx_wrong, 1) ?: 0 }
                .onFailure { err -> Log.w(TAG, "Failed loading sfx_wrong", err) }
                .getOrDefault(0)

        override fun playCorrect() = play(correctId)

        override fun playWrong() = play(wrongId)

        private fun play(sampleId: Int) {
            if (sampleId == 0) return
            val pool = soundPool ?: return
            if (sampleId !in loadedIds) {
                pendingSampleId.set(sampleId)
                return
            }
            runCatching {
                pool.play(sampleId, SFX_VOLUME, SFX_VOLUME, 1, 0, 1f)
            }.onFailure { err ->
                Log.w(TAG, "Failed playing sound $sampleId", err)
            }
        }

        private companion object {
            const val TAG = "SoundEffects"
            const val SFX_VOLUME = 1.0f
        }
    }
