package app.kalbukas.platform.audio

import app.kalbukas.data.content.AssetSource
import app.kalbukas.data.content.ContentJson
import app.kalbukas.domain.audio.ClipKey
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

/** `assets/audio/index.json`, written by `tools/audio/render.py` (SPEC.md ADR-3). */
@Serializable
data class ClipIndexDto(
    val version: Int,
    val voice: String,
    val format: String,
    val clips: Map<String, ClipEntryDto> = emptyMap(),
)

@Serializable
data class ClipEntryDto(
    val f: String,
    val t: String,
)

/** Which Lithuanian texts have a pre-rendered Ingutė clip. Loaded once, on first use. */
@Singleton
class ClipIndex
    @Inject
    constructor(private val assets: AssetSource) {
        private val clips: Map<String, ClipEntryDto> by lazy {
            runCatching {
                ContentJson.decodeFromString(ClipIndexDto.serializer(), assets.readText(INDEX)).clips
            }.getOrDefault(emptyMap())
        }

        val size: Int get() = clips.size

        /** Asset paths of all indexed clips. */
        val assetPaths: List<String> get() = clips.values.map { "$ROOT${it.f}" }

        /** Asset path (under `assets/`) of the clip for [text], or null when there is none. */
        fun assetPath(text: String): String? = clips[ClipKey.of(text)]?.let { "$ROOT${it.f}" }

        private companion object {
            const val ROOT = "audio/"
            const val INDEX = "audio/index.json"
        }
    }
