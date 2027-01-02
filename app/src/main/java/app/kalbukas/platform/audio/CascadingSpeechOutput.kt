package app.kalbukas.platform.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.annotation.MainThread
import app.kalbukas.domain.audio.ClipKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [SpeechOutput] with the cascade of SPEC.md ADR-3. Clips play through the platform [MediaPlayer] (which decodes
 * local Ogg/Opus assets natively and supports pitch-preserving speed via [PlaybackParams] without pulling in
 * network, wakelock, or virtual-device listeners). All calls come from the main thread (ViewModels and composables).
 */
@Singleton
class CascadingSpeechOutput
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val clips: ClipIndex,
    ) : SpeechOutput {
        private val speakingState = MutableStateFlow<String?>(null)
        override val speaking: StateFlow<String?> = speakingState.asStateFlow()

        private val ttsState = MutableStateFlow(SystemTtsStatus.UNKNOWN)
        override val systemTtsStatus: StateFlow<SystemTtsStatus> = ttsState.asStateFlow()

        override val bundledClipCount: Int get() = clips.size

        private var player: MediaPlayer? = null
        private var lastAppliedSpeed: Float = 1.0f
        private var tts: TextToSpeech? = null
        private var pendingTts: Pair<String, Float>? = null

        override fun sourceFor(
            text: String,
            voice: String,
        ): VoiceSource =
            when {
                clips.assetPath(text, voice) != null -> {
                    VoiceSource.INGUTE_CLIP
                }

                ttsState.value == SystemTtsStatus.READY || ttsState.value == SystemTtsStatus.UNKNOWN -> {
                    VoiceSource.SYSTEM_TTS
                }

                else -> {
                    VoiceSource.NONE
                }
            }

        @MainThread
        override fun speak(
            text: String,
            speed: Float,
            voice: String,
        ) {
            stop()
            val rate = speed.coerceIn(MIN_SPEED, MAX_SPEED)
            val asset = clips.assetPath(text, voice)
            if (asset != null) {
                playClip(text, asset, rate)
            } else {
                speakWithTts(text, rate)
            }
        }

        @MainThread
        override fun stop() {
            resetPlayer()
            runCatching { tts?.stop() }
            pendingTts = null
            speakingState.value = null
        }

        override fun probeSystemTts() {
            if (tts == null) initTts()
        }

        private fun playClip(
            text: String,
            asset: String,
            speed: Float,
        ) {
            runCatching {
                val mp =
                    player?.also { runCatching { it.reset() } }
                        ?: MediaPlayer().also { player = it }
                mp.setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                setAssetDataSource(mp, asset)
                mp.setOnCompletionListener {
                    if (player === mp) {
                        resetPlayer()
                        speakingState.compareAndSet(text, null)
                    }
                }
                mp.setOnErrorListener { _, _, _ ->
                    if (player === mp) {
                        releasePlayer()
                        speakingState.value = null
                    }
                    true
                }
                mp.prepare()
                if (speed != 1.0f || lastAppliedSpeed != 1.0f) {
                    runCatching {
                        mp.playbackParams = mp.playbackParams.setSpeed(speed).setPitch(1.0f)
                        lastAppliedSpeed = speed
                    }
                }
                if (!mp.isPlaying) mp.start()
                speakingState.value = text
            }.onFailure {
                releasePlayer()
                speakingState.value = null
                speakWithTts(text, speed)
            }
        }

        private fun setAssetDataSource(
            mp: MediaPlayer,
            asset: String,
        ) {
            val loadedFd =
                runCatching {
                    context.assets.openFd(asset).use { afd ->
                        mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    }
                }.isSuccess
            if (!loadedFd) {
                val bytes = context.assets.open(asset).use { it.readBytes() }
                mp.setDataSource(ByteArrayMediaDataSource(bytes))
            }
        }

        private fun resetPlayer() {
            val active = player ?: return
            runCatching { if (active.isPlaying) active.stop() }
            runCatching { active.reset() }
        }

        private fun releasePlayer() {
            val active = player ?: return
            player = null
            lastAppliedSpeed = 1.0f
            runCatching { active.stop() }
            runCatching { active.release() }
        }

        private fun speakWithTts(
            text: String,
            speed: Float,
        ) {
            when (ttsState.value) {
                SystemTtsStatus.READY -> {
                    val spoken =
                        runCatching {
                            tts?.setSpeechRate(speed)
                            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
                        }.isSuccess
                    speakingState.value = if (spoken) text else null
                }

                SystemTtsStatus.UNKNOWN -> {
                    pendingTts = text to speed
                    probeSystemTts()
                }

                else -> {
                    speakingState.value = null
                }
            }
        }

        private fun initTts() {
            runCatching {
                tts =
                    TextToSpeech(context) { status ->
                        val engine = tts
                        ttsState.value =
                            runCatching {
                                when {
                                    status != TextToSpeech.SUCCESS || engine == null -> {
                                        SystemTtsStatus.NO_ENGINE
                                    }

                                    engine.isLanguageAvailable(LITHUANIAN) >= TextToSpeech.LANG_AVAILABLE -> {
                                        engine.setLanguage(LITHUANIAN)
                                        SystemTtsStatus.READY
                                    }

                                    else -> {
                                        SystemTtsStatus.LANGUAGE_MISSING
                                    }
                                }
                            }.getOrDefault(SystemTtsStatus.NO_ENGINE)
                        runCatching {
                            engine?.setOnUtteranceProgressListener(
                                object : UtteranceProgressListener() {
                                    override fun onStart(utteranceId: String?) = Unit

                                    override fun onDone(utteranceId: String?) {
                                        speakingState.compareAndSet(utteranceId, null)
                                    }

                                    @Deprecated("Deprecated in Java")
                                    override fun onError(utteranceId: String?) {
                                        speakingState.compareAndSet(utteranceId, null)
                                    }
                                },
                            )
                        }
                        pendingTts?.let { (text, speed) ->
                            pendingTts = null
                            speakWithTts(text, speed)
                        }
                    }
            }.onFailure {
                tts = null
                ttsState.value = SystemTtsStatus.NO_ENGINE
                pendingTts = null
                speakingState.value = null
            }
        }

        private class ByteArrayMediaDataSource(
            private val data: ByteArray,
        ) : MediaDataSource() {
            override fun readAt(
                position: Long,
                buffer: ByteArray,
                offset: Int,
                size: Int,
            ): Int {
                if (position >= data.size) return -1
                val available = (data.size - position).toInt()
                val count = minOf(size, available)
                System.arraycopy(data, position.toInt(), buffer, offset, count)
                return count
            }

            override fun getSize(): Long = data.size.toLong()

            override fun close() = Unit
        }

        companion object {
            const val MIN_SPEED = 0.5f
            const val MAX_SPEED = 1.5f
            private val LITHUANIAN: Locale = Locale.forLanguageTag("lt-LT")
        }
    }
