package app.kalbukas.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/** [text] with every occurrence of [parts] (case-insensitive) in bold [color] and optional soft [background]. */
fun highlighted(
    text: String,
    parts: List<String>,
    color: Color,
    background: Color = Color.Unspecified,
): AnnotatedString =
    buildAnnotatedString {
        append(text)
        val style = SpanStyle(color = color, fontWeight = FontWeight.Bold, background = background)
        parts.filter { it.isNotBlank() }.forEach { part ->
            var from = 0
            while (true) {
                val at = text.indexOf(part, from, ignoreCase = true)
                if (at < 0) break
                addStyle(style, at, at + part.length)
                from = at + part.length
            }
        }
    }
