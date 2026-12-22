package app.kalbukas.platform.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** How the speaking exercise can work on this device. */
enum class SpeakingMode {
    /** Lithuanian speech recognition that runs locally on the device. */
    ON_DEVICE_RECOGNITION,

    /** System SpeechRecognizer (supports lt-LT via Google/Android Speech Services). */
    SYSTEM_RECOGNITION,

    /** Listen → record yourself → compare → rate yourself. */
    SELF_CHECK,
}

val SpeakingMode.supportsRecognition: Boolean
    get() = this != SpeakingMode.SELF_CHECK

sealed interface RecognitionEvent {
    data object Ready : RecognitionEvent

    data class Partial(val text: String) : RecognitionEvent

    data class Rms(val level: Float) : RecognitionEvent

    data class Result(val alternatives: List<String>) : RecognitionEvent

    /** @property languageUnavailable the recognizer has no Lithuanian model: fall back to the next mode. */
    data class Error(
        val code: Int,
        val languageUnavailable: Boolean,
        val networkError: Boolean = false,
        val noSpeech: Boolean = false,
    ) : RecognitionEvent
}

/**
 * Lithuanian speech recognition with graceful fallback:
 * 1. On-device recognition (API 31+, plus installed `lt-LT` check on API 33+).
 * 2. System [SpeechRecognizer] (works online on API 26+ when Speech Services are available).
 * 3. [SpeakingMode.SELF_CHECK] when no recognizer is available.
 */
@Singleton
class SpeechRecognition
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        private var cachedMode: SpeakingMode? = null

        suspend fun mode(): SpeakingMode {
            cachedMode?.let { return it }
            val mode =
                when {
                    hasOnDeviceLithuanian() -> SpeakingMode.ON_DEVICE_RECOGNITION
                    SpeechRecognizer.isRecognitionAvailable(context) -> SpeakingMode.SYSTEM_RECOGNITION
                    else -> SpeakingMode.SELF_CHECK
                }
            cachedMode = mode
            return mode
        }

        /** Moves to the next available mode after a language-unavailable error. */
        fun fallbackMode(): SpeakingMode {
            val next =
                if (cachedMode == SpeakingMode.ON_DEVICE_RECOGNITION &&
                    SpeechRecognizer.isRecognitionAvailable(context)
                ) {
                    SpeakingMode.SYSTEM_RECOGNITION
                } else {
                    SpeakingMode.SELF_CHECK
                }
            cachedMode = next
            return next
        }

        /** One recognition attempt; collect it on the main thread. Cancelling the collection stops listening. */
        fun listen(mode: SpeakingMode): Flow<RecognitionEvent> =
            callbackFlow {
                val useOnDevice =
                    mode == SpeakingMode.ON_DEVICE_RECOGNITION && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                val recognizer =
                    runCatching {
                        if (useOnDevice) {
                            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                        } else {
                            SpeechRecognizer.createSpeechRecognizer(context)
                        }
                    }.getOrElse {
                        trySend(RecognitionEvent.Error(SpeechRecognizer.ERROR_CLIENT, languageUnavailable = true))
                        close()
                        return@callbackFlow
                    }
                recognizer.setRecognitionListener(
                    object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            trySend(RecognitionEvent.Ready)
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            partialResults.texts().firstOrNull()?.let { trySend(RecognitionEvent.Partial(it)) }
                        }

                        override fun onResults(results: Bundle?) {
                            trySend(RecognitionEvent.Result(results.texts()))
                            close()
                        }

                        override fun onError(error: Int) {
                            val missing =
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    (
                                        error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                                            error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                                    )
                            val networkError =
                                error == SpeechRecognizer.ERROR_NETWORK ||
                                    error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT
                            val noSpeech =
                                error == SpeechRecognizer.ERROR_NO_MATCH ||
                                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                            trySend(
                                RecognitionEvent.Error(
                                    code = error,
                                    languageUnavailable = missing,
                                    networkError = networkError,
                                    noSpeech = noSpeech,
                                ),
                            )
                            close()
                        }

                        override fun onBeginningOfSpeech() = Unit

                        override fun onRmsChanged(rmsdB: Float) {
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                            trySend(RecognitionEvent.Rms(normalized))
                        }

                        override fun onBufferReceived(buffer: ByteArray?) = Unit

                        override fun onEndOfSpeech() = Unit

                        override fun onEvent(
                            eventType: Int,
                            params: Bundle?,
                        ) = Unit
                    },
                )
                runCatching { recognizer.startListening(recognizerIntent(preferOffline = useOnDevice)) }
                    .onFailure {
                        trySend(RecognitionEvent.Error(SpeechRecognizer.ERROR_CLIENT, languageUnavailable = true))
                        close()
                    }
                awaitClose {
                    runCatching { recognizer.cancel() }
                    runCatching { recognizer.destroy() }
                }
            }

        private suspend fun hasOnDeviceLithuanian(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
            if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(SUPPORT_CHECK_TIMEOUT_MS) { hasLithuanianModel() } == true
            } else {
                true
            }
        }

        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        private suspend fun hasLithuanianModel(): Boolean =
            suspendCancellableCoroutine { cont ->
                val recognizer =
                    runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }
                        .getOrElse {
                            if (cont.isActive) cont.resume(false)
                            return@suspendCancellableCoroutine
                        }
                val done = { result: Boolean ->
                    runCatching { recognizer.destroy() }
                    if (cont.isActive) cont.resume(result)
                }
                val direct = Executor { it.run() }
                runCatching {
                    recognizer.checkRecognitionSupport(
                        recognizerIntent(preferOffline = true),
                        direct,
                        object : RecognitionSupportCallback {
                            override fun onSupportResult(recognitionSupport: RecognitionSupport) {
                                done(recognitionSupport.installedOnDeviceLanguages.any { it.isLithuanian() })
                            }

                            override fun onError(error: Int) {
                                done(false)
                            }
                        },
                    )
                }.onFailure {
                    done(false)
                }
                cont.invokeOnCancellation { runCatching { recognizer.destroy() } }
            }

        private fun recognizerIntent(preferOffline: Boolean): Intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE_TAG)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, LANGUAGE_TAG)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_RESULTS)

        private fun Bundle?.texts(): List<String> =
            this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }

        private fun String.isLithuanian(): Boolean = equals(LANGUAGE_TAG, ignoreCase = true) || startsWith("lt")

        private companion object {
            const val LANGUAGE_TAG = "lt-LT"
            const val MAX_RESULTS = 5

            /** Some recognizers never answer the support check; then we fall back instead of waiting. */
            const val SUPPORT_CHECK_TIMEOUT_MS = 2_000L
        }
    }
