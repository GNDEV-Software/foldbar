package dev.foldbar.config

import android.content.Context
import dev.foldbar.core.text.Lang
import java.util.Locale

/** [Config] kept in SharedPreferences, every value as a string. */
class ConfigStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("config", Context.MODE_PRIVATE)

    /** Reads the settings and switches the interface language to match. */
    fun load(): Config = Config.fromMap(prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap())
        .also { Lang.english = it.language.isEnglish(Locale.getDefault().language) }

    fun save(config: Config) {
        prefs.edit().apply { config.toMap().forEach { (k, v) -> putString(k, v) } }.apply()
    }
}
