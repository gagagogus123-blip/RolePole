// android/app/src/main/java/com/rolepole/app/data/Repository.kt
package com.rolepole.app.data

import android.content.Context
import java.io.File

class Repository(context: Context) {
    private val storeFile = File(context.filesDir, "rolepole_store.json")
    private val configFile = File(context.filesDir, "rolepole_config.json")

    fun loadStore(): RpStore {
        return try {
            if (!storeFile.exists()) {
                val seed = DefaultSeeds.defaultStore()
                saveStore(seed)
                seed
            } else {
                JsonCodec.decodeStore(storeFile.readText())
            }
        } catch (_: Exception) {
            val seed = DefaultSeeds.defaultStore()
            saveStore(seed)
            seed
        }
    }

    fun saveStore(store: RpStore) {
        storeFile.writeText(JsonCodec.encodeStore(store))
    }

    fun loadConfig(): ApiConfig {
        return try {
            if (!configFile.exists()) {
                val seed = DefaultSeeds.defaultConfig()
                saveConfig(seed)
                seed
            } else {
                JsonCodec.decodeConfig(configFile.readText())
            }
        } catch (_: Exception) {
            val seed = DefaultSeeds.defaultConfig()
            saveConfig(seed)
            seed
        }
    }

    fun saveConfig(config: ApiConfig) {
        configFile.writeText(JsonCodec.encodeConfig(config))
    }
}
