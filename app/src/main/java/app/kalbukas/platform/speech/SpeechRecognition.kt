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

/** How the speaking exercise can work on this device (SPEC.md ADR-4). */
enum class SpeakingMode {
    /** Lithuanian speech recognition that runs on the device. */
    ON_DEVICE_RECOGNITION,

    /** Listen → record yourself → compare → rate yourself. */
    SELF_CHECK,
}

sealed interface RecognitionEvent {
    data object Ready : RecognitionEvent

    data class Partial(val text: String) : RecognitionEvent

    data class Result(val alternatives: List<String>) : RecognitionEvent

    /** @property languageUnavailable the recognizer has no Lithuanian model: switch to self-check. */
    data class Error(val code: Int, val languageUnavailable: Boolean) : RecognitionEvent
}

/**
 * Lithuanian recognition strictly on the device: the voice never leaves the phone. API 31+ only
 * ([SpeechRecognizer.createOnDeviceSpeechRecognizer]); on API 33+ we also check that lt-LT is installed. Older
 * devices and devices without the language use [SpeakingMode.SELF_CHECK].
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
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> {
                        SpeakingMode.SELF_CHECK
                    }

                    !SpeechRecognizer.isOnDeviceRecognitionAvailable(context) -> {
                        SpeakingMode.SELF_CHECK
                    }

                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        withTimeoutOrNull(SUPPORT_CHECK_TIMEOUT_MS) { hasLithuanianModel() } != true -> {
                        SpeakingMode.SELF_CHECK
                    }

                    else -> {
                        SpeakingMode.ON_DEVICE_RECOGNITION
                    }
                }
            cachedMode = mode
            return mode
        }

        /** Remembers that recognition failed for lack of a language model, so the next exercises self-check. */
        fun markUnavailable() {
            cachedMode = SpeakingMode.SELF_CHECK
        }

        /** One recognition attempt; collect it on the main thread. Cancelling the collection stops listening. */
        @RequiresApi(Build.VERSION_CODES.S)
        fun listen(): Flow<RecognitionEvent> =
            callbackFlow {
                val recognizer =
                    runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }
                        .getOrElse {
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
                                error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                            trySend(RecognitionEvent.Error(error, missing))
                            close()
                        }

                        override fun onBeginningOfSpeech() = Unit

                        override fun onRmsChanged(rmsdB: Float) = Unit

                        override fun onBufferReceived(buffer: ByteArray?) = Unit

                        override fun onEndOfSpeech() = Unit

                        override fun onEvent(
                            eventType: Int,
                            params: Bundle?,
                        ) = Unit
                    },
                )
                runCatching { recognizer.startListening(recognizerIntent()) }
                    .onFailure {
                        trySend(RecognitionEvent.Error(SpeechRecognizer.ERROR_CLIENT, languageUnavailable = true))
                        close()
                    }
                awaitClose {
                    runCatching { recognizer.cancel() }
                    runCatching { recognizer.destroy() }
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
                        recognizerIntent(),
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

        private fun recognizerIntent(): Intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE_TAG)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_RESULTS)

        private fun Bundle?.texts(): List<String> =
            this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }

        private fun String.isLithuanian(): Boolean = equals(LANGUAGE_TAG, ignoreCase = true) || startsWith("lt")

        private companion object {
            const val LANGUAGE_TAG = "lt-LT"
            const val MAX_RESULTS = 5

            /** Some recognizers never answer the support check; then we self-check instead of waiting. */
            const val SUPPORT_CHECK_TIMEOUT_MS = 2_000L
        }
    }
