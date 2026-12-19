package app.kalbukas.platform.speech

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Self-check recording (SPEC.md ADR-4): one short AAC file in the cache, overwritten by each attempt and deleted
 * when the lesson closes. Nothing is kept or sent anywhere. Main thread only.
 */
@Singleton
class VoiceRecorder
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        private val file: File get() = File(context.cacheDir, "speaking/attempt.m4a")
        private var recorder: MediaRecorder? = null
        private var player: MediaPlayer? = null

        val hasRecording: Boolean get() = recorder == null && file.length() > 0

        /** @return false if the microphone could not be opened. */
        fun start(): Boolean {
            stopPlayback()
            release()
            file.parentFile?.mkdirs()
            file.delete()
            val created = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else legacy()
            return runCatching {
                created.apply {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioSamplingRate(SAMPLE_RATE)
                    setAudioEncodingBitRate(BIT_RATE)
                    setMaxDuration(MAX_DURATION_MS)
                    setOutputFile(file.absolutePath)
                    prepare()
                    start()
                }
                recorder = created
                true
            }.getOrElse {
                created.release()
                false
            }
        }

        fun stop() {
            val active = recorder ?: return
            recorder = null
            // stop() throws if nothing was captured; then there is simply no recording.
            runCatching { active.stop() }.onFailure { file.delete() }
            active.release()
        }

        fun play(onDone: () -> Unit) {
            stopPlayback()
            if (!hasRecording) return onDone()
            runCatching {
                player =
                    MediaPlayer().apply {
                        setDataSource(file.absolutePath)
                        setOnCompletionListener {
                            stopPlayback()
                            onDone()
                        }
                        setOnErrorListener { _, _, _ ->
                            stopPlayback()
                            onDone()
                            true
                        }
                        prepare()
                        start()
                    }
            }.onFailure {
                stopPlayback()
                onDone()
            }
        }

        fun stopPlayback() {
            val active = player ?: return
            player = null
            runCatching { active.release() }
        }

        /** Stops everything and deletes the recording. */
        fun clear() {
            stop()
            stopPlayback()
            file.delete()
        }

        private fun release() {
            recorder?.release()
            recorder = null
        }

        @Suppress("DEPRECATION")
        private fun legacy(): MediaRecorder = MediaRecorder()

        private companion object {
            const val SAMPLE_RATE = 44_100
            const val BIT_RATE = 64_000
            const val MAX_DURATION_MS = 15_000
        }
    }
