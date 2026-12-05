// android/app/src/main/java/com/rolepole/app/ui/ProseFormatter.kt
package com.rolepole.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rolepole.app.data.RpCharacter
import com.rolepole.app.data.RpPersona
import com.rolepole.app.data.RpStory
import com.rolepole.app.ui.theme.RpColors

private val RP_TOKEN_REGEX = Regex(
    """(\(OOC:[^)]*\)|\(\([^)]*\)\)|\*{1,3}[^*\n]+\*{1,3}|"[^"\n]+"|«[^»\n]+»)""",
    RegexOption.IGNORE_CASE
)

data class CharacterHighlight(
    val pattern: Regex,
    val color: Color
)

private enum class SegmentKind { PLAIN, ACTION, DIALOGUE, OOC }

private data class ProseSegment(
    val kind: SegmentKind,
    val text: String
)

private val FALLBACK_CAST_COLORS = listOf(
    Color(0xFF7CB7FF),
    Color(0xFFFFA96B),
    Color(0xFFC39BFF),
    Color(0xFF7CE0B8),
    Color(0xFFF48FB1),
    Color(0xFFFFD57E)
)

private fun wordRegex(alternation: String): Regex =
    Regex("""(?<![А-Яа-яЁёA-Za-z0-9_])(?:$alternation)(?![А-Яа-яЁёA-Za-z0-9_])""", RegexOption.IGNORE_CASE)

fun buildCharacterHighlights(
    story: RpStory,
    character: RpCharacter,
    persona: RpPersona
): List<CharacterHighlight> {
    val list = mutableListOf<CharacterHighlight>()
    val seen = mutableSetOf<String>()

    fun addIfNew(key: String, regex: Regex, color: Color) {
        if (seen.add(key)) {
            list += CharacterHighlight(regex, color)
        }
    }

    // Lorebook cast entries (with curated or fallback pastel colors)
    var fallbackIdx = 0
    story.lorebook.forEach { entry ->
        if (entry.id == "lore-school") return@forEach
        val color = if (entry.accentHex != 0L) {
            Color(entry.accentHex)
        } else if (entry.keywords.isNotBlank()) {
            FALLBACK_CAST_COLORS[fallbackIdx++ % FALLBACK_CAST_COLORS.size]
        } else {
            return@forEach
        }

        when (entry.id) {
            "lore-aoi" -> addIfNew("aoi", wordRegex("Аой|Хаяси"), color)
            "lore-yui" -> addIfNew("yui", wordRegex("Юи|Морит[а-яё]*"), color)
            "lore-rin" -> addIfNew("rin", wordRegex("Рин|Куросав[а-яё]*"), color)
            "lore-hina" -> addIfNew("hina", wordRegex("Хин[а-яё]+|Сато"), color)
            else -> {
                val baseName = entry.title.substringBefore("(").trim()
                    .split(Regex("\\s+")).firstOrNull()?.takeIf { it.length >= 2 }
                if (baseName != null) {
                    val stem = if (baseName.length > 4) baseName.dropLast(1) + "[а-яё]*" else Regex.escape(baseName)
                    addIfNew(baseName.lowercase(), wordRegex(stem), color)
                }
            }
        }
    }

    // Active AI character (e.g., Кира, Каэль)
    val charFirst = character.name.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
    if (charFirst.length >= 2 && character.id != "char-sakura-gm" && character.id != "char-narrator") {
        val stem = if (charFirst.length > 3) charFirst.dropLast(1) + "[а-яё]*" else Regex.escape(charFirst)
        addIfNew(charFirst.lowercase(), wordRegex(stem), Color(character.accentHex))
    }

    // Player persona
    val personaFirst = persona.name.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
    if (personaFirst.length >= 2) {
        val stem = if (personaFirst.length > 2) "${Regex.escape(personaFirst)}[а-яё]*" else Regex.escape(personaFirst)
        addIfNew(personaFirst.lowercase(), wordRegex("$stem|Такахаси"), RpColors.Amber)
    }

    return list
}

private fun parseAndSpaceRpProse(raw: String, isStreaming: Boolean = false): List<Pair<SegmentKind, String>> {
    val segments = mutableListOf<ProseSegment>()
    var cursor = 0

    for (match in RP_TOKEN_REGEX.findAll(raw)) {
        if (match.range.first > cursor) {
            segments += ProseSegment(SegmentKind.PLAIN, raw.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("(") -> segments += ProseSegment(SegmentKind.OOC, token)
            token.startsWith("*") -> {
                val stripped = token.trim('*')
                if (stripped.isNotEmpty()) {
                    segments += ProseSegment(SegmentKind.ACTION, stripped)
                }
            }
            else -> segments += ProseSegment(SegmentKind.DIALOGUE, token)
        }
        cursor = match.range.last + 1
    }

    if (cursor < raw.length) {
        val tail = raw.substring(cursor)
        val starIdx = tail.indexOf('*')
        if (isStreaming && starIdx >= 0 && !tail.substring(starIdx).contains("\n")) {
            val prefix = tail.substring(0, starIdx)
            if (prefix.isNotEmpty()) {
                segments += ProseSegment(SegmentKind.PLAIN, prefix)
            }
            val stripped = tail.substring(starIdx).trimStart('*')
            if (stripped.isNotEmpty()) {
                segments += ProseSegment(SegmentKind.ACTION, stripped)
            }
        } else {
            segments += ProseSegment(SegmentKind.PLAIN, tail)
        }
    }

    val result = mutableListOf<Pair<SegmentKind, String>>()
    var i = 0
    while (i < segments.size) {
        val current = segments[i]
        if (current.kind == SegmentKind.PLAIN && current.text.isBlank() && i > 0 && i < segments.lastIndex) {
            val prevKind = segments[i - 1].kind
            val nextKind = segments[i + 1].kind
            val isTransition = (prevKind == SegmentKind.DIALOGUE && nextKind == SegmentKind.ACTION) ||
                (prevKind == SegmentKind.ACTION && nextKind == SegmentKind.DIALOGUE)
            if (isTransition) {
                result += SegmentKind.PLAIN to "\n\n"
                i++
                continue
            }
        }

        if (i > 0) {
            val prevNonSpace = result.lastOrNull { it.second.isNotBlank() }?.first
            val directTransition = (prevNonSpace == SegmentKind.DIALOGUE && current.kind == SegmentKind.ACTION) ||
                (prevNonSpace == SegmentKind.ACTION && current.kind == SegmentKind.DIALOGUE)
            val alreadySeparated = result.lastOrNull()?.let { it.first == SegmentKind.PLAIN && it.second.contains("\n") } == true
            if (directTransition && !alreadySeparated) {
                result += SegmentKind.PLAIN to "\n\n"
            }
        }

        result += current.kind to current.text
        i++
    }

    return result
}

private fun findLastMentionedColor(text: String, highlights: List<CharacterHighlight>): Color? {
    var bestPos = -1
    var bestColor: Color? = null
    for (h in highlights) {
        for (m in h.pattern.findAll(text)) {
            if (m.range.first >= bestPos) {
                bestPos = m.range.first
                bestColor = h.color
            }
        }
    }
    return bestColor
}

private fun findFirstMentionedColor(text: String, highlights: List<CharacterHighlight>): Color? {
    var bestPos = Int.MAX_VALUE
    var bestColor: Color? = null
    for (h in highlights) {
        val m = h.pattern.find(text)
        if (m != null && m.range.first < bestPos) {
            bestPos = m.range.first
            bestColor = h.color
        }
    }
    return bestColor
}

fun formatRpProse(
    raw: String,
    isStreaming: Boolean = false,
    defaultDialogueColor: Color = RpColors.DialogueProse,
    characterHighlights: List<CharacterHighlight> = emptyList()
): AnnotatedString = buildAnnotatedString {
    val parts = parseAndSpaceRpProse(raw, isStreaming)
    var currentSpeakerColor: Color? = null

    for (idx in parts.indices) {
        val (kind, text) = parts[idx]
        val start = length
        append(text)
        val end = length

        when (kind) {
            SegmentKind.OOC -> addStyle(
                SpanStyle(
                    color = RpColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                ),
                start,
                end
            )
            SegmentKind.ACTION -> {
                addStyle(
                    SpanStyle(
                        color = RpColors.ActionProse,
                        fontStyle = FontStyle.Italic
                    ),
                    start,
                    end
                )
                for (h in characterHighlights) {
                    for (m in h.pattern.findAll(text)) {
                        addStyle(
                            SpanStyle(color = h.color, fontWeight = FontWeight.SemiBold),
                            start + m.range.first,
                            start + m.range.last + 1
                        )
                    }
                }
                findLastMentionedColor(text, characterHighlights)?.let { currentSpeakerColor = it }
            }
            SegmentKind.DIALOGUE -> {
                val peekNextColor = if (currentSpeakerColor == null) {
                    val nextActionOrPlain = parts.drop(idx + 1)
                        .firstOrNull { it.second.isNotBlank() && (it.first == SegmentKind.ACTION || it.first == SegmentKind.PLAIN) }
                        ?.second
                    if (nextActionOrPlain != null) findFirstMentionedColor(nextActionOrPlain, characterHighlights) else null
                } else null

                val speakerColor = currentSpeakerColor ?: peekNextColor ?: defaultDialogueColor
                if (currentSpeakerColor == null && peekNextColor != null) {
                    currentSpeakerColor = peekNextColor
                }
                addStyle(
                    SpanStyle(
                        color = speakerColor,
                        fontWeight = FontWeight.Medium
                    ),
                    start,
                    end
                )
            }
            SegmentKind.PLAIN -> {
                if (text.isNotBlank()) {
                    for (h in characterHighlights) {
                        for (m in h.pattern.findAll(text)) {
                            addStyle(
                                SpanStyle(color = h.color, fontWeight = FontWeight.SemiBold),
                                start + m.range.first,
                                start + m.range.last + 1
                            )
                        }
                    }
                    findLastMentionedColor(text, characterHighlights)?.let { currentSpeakerColor = it }
                }
            }
        }
    }
}
