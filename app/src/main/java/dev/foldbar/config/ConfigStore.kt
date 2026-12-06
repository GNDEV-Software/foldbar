package dev.foldbar.config

import android.content.Context

/** [Config] kept in SharedPreferences, every value as a string. */
class ConfigStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("config", Context.MODE_PRIVATE)

    fun load(): Config = Config.fromMap(prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap())

    fun save(config: Config) {
        prefs.edit().apply { config.toMap().forEach { (k, v) -> putString(k, v) } }.apply()
    }
}
