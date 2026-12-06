// android/app/src/test/java/com/rolepole/app/CanonFactsTest.kt
package com.rolepole.app

import com.rolepole.app.network.RpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanonFactsTest {

    @Test
    fun catchesWorldSetupFromPlayerLine() {
        val text = "У нас в школе общие туалеты для мальчиков и девочек."
        val facts = RpClient.extractCanonFacts(text)
        assertEquals(1, facts.size)
        assertTrue(facts.first().contains("общие туалеты", ignoreCase = true))
    }

    @Test
    fun ignoresSmallTalk() {
        assertTrue(RpClient.extractCanonFacts("Привет, как дела?").isEmpty())
        assertTrue(RpClient.extractCanonFacts("*Я улыбаюсь и подхожу ближе.*").isEmpty())
    }

    @Test
    fun mergesWithoutDuplicatesAndKeepsOrder() {
        val first = RpClient.mergeCanonFacts(emptyList(), listOf("В школе общие туалеты."))
        val second = RpClient.mergeCanonFacts(first, listOf("в школе ОБЩИЕ туалеты!", "Комендантский час после полуночи."))
        assertEquals(2, second.size)
        assertEquals("В школе общие туалеты.", second[0])
    }

    @Test
    fun capsTheCanonList() {
        val many = (1..80).map { "Правило номер $it действует постоянно." }
        val merged = RpClient.mergeCanonFacts(emptyList(), many, limit = 60)
        assertEquals(60, merged.size)
    }
}
