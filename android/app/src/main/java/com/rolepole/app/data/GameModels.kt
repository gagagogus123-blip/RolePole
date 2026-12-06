// android/app/src/main/java/com/rolepole/app/data/GameModels.kt
package com.rolepole.app.data

import org.json.JSONArray
import org.json.JSONObject

data class RpItem(
    val id: String,
    val name: String,
    val qty: Int = 1,
    val note: String = ""
)

data class RpPhoneMsg(
    val id: String,
    val fromMe: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class RpPhoneThread(
    val id: String,
    val contact: String,
    val messages: List<RpPhoneMsg> = emptyList(),
    val unread: Int = 0
)

// Состояние «пульса» сцены: три шкалы, которые ведёт игрок.
data class RpStats(
    val drive: Int = 25,      // накал / близость
    val leverage: Int = 20,   // влияние на персонажа
    val suspicion: Int = 10   // подозрение окружающих
) {
    fun clamped(): RpStats = RpStats(
        drive = drive.coerceIn(0, 100),
        leverage = leverage.coerceIn(0, 100),
        suspicion = suspicion.coerceIn(0, 100)
    )
}

object GameJson {
    fun encodeItems(items: List<RpItem>): JSONArray = JSONArray().apply {
        items.forEach { i ->
            put(JSONObject().apply {
                put("id", i.id)
                put("name", i.name)
                put("qty", i.qty)
                put("note", i.note)
            })
        }
    }

    fun decodeItems(arr: JSONArray?): List<RpItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            if (name.isBlank()) return@mapNotNull null
            RpItem(
                id = o.optString("id", "item-$idx"),
                name = name,
                qty = o.optInt("qty", 1).coerceAtLeast(1),
                note = o.optString("note", "")
            )
        }
    }

    fun encodeThreads(threads: List<RpPhoneThread>): JSONArray = JSONArray().apply {
        threads.forEach { t ->
            put(JSONObject().apply {
                put("id", t.id)
                put("contact", t.contact)
                put("unread", t.unread)
                put("messages", JSONArray().apply {
                    t.messages.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("fromMe", m.fromMe)
                            put("text", m.text)
                            put("timestampMs", m.timestampMs)
                        })
                    }
                })
            })
        }
    }

    fun decodeThreads(arr: JSONArray?): List<RpPhoneThread> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val contact = o.optString("contact").trim()
            if (contact.isBlank()) return@mapNotNull null
            val msgs = o.optJSONArray("messages")
            RpPhoneThread(
                id = o.optString("id", "thread-$idx"),
                contact = contact,
                unread = o.optInt("unread", 0),
                messages = if (msgs == null) emptyList() else (0 until msgs.length()).map { j ->
                    val m = msgs.optJSONObject(j) ?: JSONObject()
                    RpPhoneMsg(
                        id = m.optString("id", "pm-$j"),
                        fromMe = m.optBoolean("fromMe", false),
                        text = m.optString("text", ""),
                        timestampMs = m.optLong("timestampMs", System.currentTimeMillis())
                    )
                }
            )
        }
    }

    fun encodeStats(s: RpStats): JSONObject = JSONObject().apply {
        put("drive", s.drive)
        put("leverage", s.leverage)
        put("suspicion", s.suspicion)
    }

    fun decodeStats(o: JSONObject?): RpStats {
        if (o == null) return RpStats()
        return RpStats(
            drive = o.optInt("drive", 25),
            leverage = o.optInt("leverage", 20),
            suspicion = o.optInt("suspicion", 10)
        ).clamped()
    }
}
