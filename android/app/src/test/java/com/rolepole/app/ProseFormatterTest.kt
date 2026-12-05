// android/app/src/test/java/com/rolepole/app/ProseFormatterTest.kt
package com.rolepole.app

import androidx.compose.ui.graphics.Color
import com.rolepole.app.ui.CharacterHighlight
import com.rolepole.app.ui.formatRpProse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProseFormatterTest {

    @Test
    fun stripsAsterisksAndAddsSpacingBetweenSpeechAndAction() {
        val input = "\"Привет,\" *она тихо улыбается.* \"Как дела?\""
        val rendered = formatRpProse(input).text
        assertFalse(rendered.contains("*"))
        assertEquals("\"Привет,\"\n\nона тихо улыбается.\n\n\"Как дела?\"", rendered)
    }

    @Test
    fun preservesSingleBreakBetweenAdjacentActionAndSpeech() {
        val input = "*Дождь бьёт в стекло.*\n\"Заходи быстрее.\""
        val rendered = formatRpProse(input).text
        assertFalse(rendered.contains("*"))
        assertEquals("Дождь бьёт в стекло.\n\n\"Заходи быстрее.\"", rendered)
    }

    @Test
    fun handlesStreamingPartialAsteriskWithoutFlicker() {
        val input = "\"Подожди.\" *Он медленно оборачивается"
        val rendered = formatRpProse(input, isStreaming = true).text
        assertFalse(rendered.contains("*"))
        assertEquals("\"Подожди.\"\n\nОн медленно оборачивается", rendered)
    }

    @Test
    fun colorsCharacterNamesAndTheirDialogue() {
        val aoiColor = Color(0xFF7CB7FF)
        val yuiColor = Color(0xFFFFA96B)
        val highlights = listOf(
            CharacterHighlight(Regex("Аой", RegexOption.IGNORE_CASE), aoiColor),
            CharacterHighlight(Regex("Юи", RegexOption.IGNORE_CASE), yuiColor)
        )
        val input = "*Аой улыбается.* \"Привет!\"\n\n*Юи машет рукой.* \"Пошли!\""
        val formatted = formatRpProse(input, characterHighlights = highlights)

        val aoiNameIdx = formatted.text.indexOf("Аой")
        val aoiSpeechIdx = formatted.text.indexOf("\"Привет!\"")
        val yuiNameIdx = formatted.text.indexOf("Юи")
        val yuiSpeechIdx = formatted.text.indexOf("\"Пошли!\"")

        assertTrue(formatted.spanStyles.any { it.start == aoiNameIdx && it.item.color == aoiColor })
        assertTrue(formatted.spanStyles.any { it.start == aoiSpeechIdx && it.item.color == aoiColor })
        assertTrue(formatted.spanStyles.any { it.start == yuiNameIdx && it.item.color == yuiColor })
        assertTrue(formatted.spanStyles.any { it.start == yuiSpeechIdx && it.item.color == yuiColor })
    }
}
