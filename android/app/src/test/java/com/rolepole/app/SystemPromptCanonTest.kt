// android/app/src/test/java/com/rolepole/app/SystemPromptCanonTest.kt
package com.rolepole.app

import com.rolepole.app.data.RpCharacter
import com.rolepole.app.data.RpMessage
import com.rolepole.app.data.RpPersona
import com.rolepole.app.data.RpScene
import com.rolepole.app.data.RpStory
import com.rolepole.app.network.RpClient
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemPromptCanonTest {

    private fun story(canon: List<String>) = RpStory(
        id = "story-test",
        title = "Тест",
        genre = "Тест",
        characterId = "char",
        personaId = "persona",
        style = "balanced",
        lengthPref = "balanced",
        authorsNote = "",
        scene = RpScene("Школа", "Утро", "Тишина", 30, ""),
        lorebook = emptyList(),
        messages = listOf(
            RpMessage("m1", "assistant", "Аой", "*Аой стоит у двери.*", 0L),
            RpMessage("m2", "user", "Рэн", "*Я подхожу.*", 1L)
        ),
        canonFacts = canon
    )

    private val character = RpCharacter("char", "Аой", "староста", "АХ", 0xFF7CB7FF, "", "", "")
    private val persona = RpPersona("persona", "Рэн", "", "", "")

    @Test
    fun canonBlockGoesIntoSystemPrompt() {
        val prompt = RpClient.buildSystemPrompt(
            story(listOf("В школе общие туалеты для всех учеников.")),
            character,
            persona,
            "send"
        )
        assertTrue(prompt.contains("КАНОН МИРА — НЕ ПЕРЕПИСЫВАЕТСЯ"))
        assertTrue(prompt.contains("общие туалеты", ignoreCase = true))
        assertTrue(prompt.contains("ПАМЯТЬ И ЛОГИКА"))
    }

    @Test
    fun canonBlockOmittedWhenEmpty() {
        val prompt = RpClient.buildSystemPrompt(story(emptyList()), character, persona, "send")
        assertTrue(!prompt.contains("КАНОН МИРА — НЕ ПЕРЕПИСЫВАЕТСЯ"))
    }
}
