package app.kalbukas.data.content

import kotlinx.serialization.json.Json

/** JSON settings shared by content import and stored payloads (SPEC.md §3). */
val ContentJson: Json =
    Json {
        // Older app builds must survive newer content that adds fields.
        ignoreUnknownKeys = true
        classDiscriminator = "type"
        explicitNulls = false
    }
