package app.kalbukas.platform.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.annotation.MainThread
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [SpeechOutput] with the cascade of SPEC.md ADR-3. Clips play through Media3 with Sonic time stretching, so a
 * slower speed keeps the pitch. All calls come from the main thread (ViewModels and composables).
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

        private var player: ExoPlayer? = null
        private var tts: TextToSpeech? = null
        private var pendingTts: Pair<String, Float>? = null

        override fun sourceFor(text: String): VoiceSource =
            when {
                clips.assetPath(text) != null -> {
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
        ) {
            stop()
            val rate = speed.coerceIn(MIN_SPEED, MAX_SPEED)
            val asset = clips.assetPath(text)
            if (asset != null) {
                playClip(text, asset, rate)
            } else {
                speakWithTts(text, rate)
            }
        }

        @MainThread
        override fun stop() {
            player?.stop()
            tts?.stop()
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
            val exo = player ?: createPlayer().also { player = it }
            exo.setMediaItem(MediaItem.fromUri("asset:///$asset"))
            exo.playbackParameters = PlaybackParameters(speed)
            exo.prepare()
            exo.play()
            speakingState.value = text
        }

        @OptIn(UnstableApi::class) // DefaultBandwidthMeter.Builder is marked unstable in Media3
        private fun createPlayer(): ExoPlayer =
            ExoPlayer
                .Builder(context)
                // Local assets only: no bandwidth estimation, so nothing watches the network state.
                .setBandwidthMeter(DefaultBandwidthMeter.Builder(context).setResetOnNetworkTypeChange(false).build())
                .build()
                .apply {
                    setAudioAttributes(
                        AudioAttributes
                            .Builder()
                            .setUsage(C.USAGE_MEDIA)
                            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                            .build(),
                        true,
                    )
                    addListener(
                        object : Player.Listener {
                            override fun onPlaybackStateChanged(playbackState: Int) {
                                if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                                    speakingState.value = null
                                }
                            }
                        },
                    )
                }

        private fun speakWithTts(
            text: String,
            speed: Float,
        ) {
            when (ttsState.value) {
                SystemTtsStatus.READY -> {
                    tts?.setSpeechRate(speed)
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
                    speakingState.value = text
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
            tts =
                TextToSpeech(context) { status ->
                    val engine = tts
                    ttsState.value =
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
                    pendingTts?.let { (text, speed) ->
                        pendingTts = null
                        speakWithTts(text, speed)
                    }
                }
        }

        companion object {
            const val MIN_SPEED = 0.5f
            const val MAX_SPEED = 1.5f
            private val LITHUANIAN: Locale = Locale.forLanguageTag("lt-LT")
        }
    }
