// android/app/src/main/java/com/rolepole/app/data/Repository.kt
package com.rolepole.app.data

import android.content.Context
import java.io.File

class Repository(context: Context) {
    private val storeFile = File(context.filesDir, "rolepole_store.json")
    private val storeBackup = File(context.filesDir, "rolepole_store.bak.json")
    private val configFile = File(context.filesDir, "rolepole_config.json")
    private val configBackup = File(context.filesDir, "rolepole_config.bak.json")

    fun loadStore(): RpStore {
        // Основной файл → резервная копия → дефолтный сид.
        readFirst(storeFile, storeBackup)?.let { raw ->
            runCatching { JsonCodec.decodeStore(raw) }.getOrNull()?.let { return it }
        }
        val seed = DefaultSeeds.defaultStore()
        saveStore(seed)
        return seed
    }

    fun saveStore(store: RpStore) {
        runCatching { writeAtomic(storeFile, storeBackup, JsonCodec.encodeStore(store)) }
    }

    fun loadConfig(): ApiConfig {
        readFirst(configFile, configBackup)?.let { raw ->
            runCatching { JsonCodec.decodeConfig(raw) }.getOrNull()?.let { return it }
        }
        val seed = DefaultSeeds.defaultConfig()
        saveConfig(seed)
        return seed
    }

    fun saveConfig(config: ApiConfig) {
        runCatching { writeAtomic(configFile, configBackup, JsonCodec.encodeConfig(config)) }
    }

    private fun readFirst(primary: File, backup: File): String? {
        if (primary.exists()) {
            runCatching { primary.readText() }.getOrNull()?.let { return it }
        }
        if (backup.exists()) {
            runCatching { backup.readText() }.getOrNull()?.let { return it }
        }
        return null
    }

    // Атомарная запись: сначала во временный файл, затем подмена.
    // Прерванная запись больше не может оставить обрезанный JSON,
    // из-за которого история уезжала в дефолт.
    private fun writeAtomic(target: File, backup: File, text: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(text)
        if (target.exists()) {
            runCatching { target.copyTo(backup, overwrite = true) }
        }
        if (!tmp.renameTo(target)) {
            target.writeText(text)
            tmp.delete()
        }
    }
}
