package danilovl.gallery.util

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

data class AppLanguage(val code: String, val label: String)

/**
 * Per-app language.
 * - API 33+: the system [LocaleManager] (language also shows in system settings, no manual recreate).
 * - Older: stored in SharedPreferences and applied in attachBaseContext.
 */
object LocaleHelper {

    val languages = listOf(
        AppLanguage("en", "English"),
        AppLanguage("de", "Deutsch"),
        AppLanguage("fr", "Français"),
        AppLanguage("es", "Español"),
        AppLanguage("it", "Italiano"),
        AppLanguage("pt", "Português"),
        AppLanguage("nl", "Nederlands"),
        AppLanguage("cs", "Čeština"),
        AppLanguage("pl", "Polski"),
        AppLanguage("ru", "Русский"),
        AppLanguage("zh", "中文")
    )

    private const val PREFS = "gallery_settings"
    private const val KEY_LANGUAGE = "language"

    /** The explicitly chosen language code, or "" when following the system. */
    fun currentLanguage(context: Context): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
            if (locales.isEmpty) "" else locales[0].language
        } else {
            prefs(context).getString(KEY_LANGUAGE, "").orEmpty()
        }

    /** Language that is actually in effect, matched to one of [languages]. */
    fun effectiveLanguage(context: Context): String {
        val code = currentLanguage(context).ifEmpty { Locale.getDefault().language }
        return if (languages.any { it.code == code }) code else "en"
    }

    fun setLanguage(activity: Activity, code: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The system recreates the activity itself.
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                LocaleList.forLanguageTags(code)
        } else {
            prefs(activity).edit().putString(KEY_LANGUAGE, code).apply()
            activity.recreate()
        }
    }

    fun wrap(context: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return context
        val code = currentLanguage(context)
        if (code.isEmpty()) return context
        val locale = Locale.forLanguageTag(code)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }

    /** Moves a language saved by older app versions into the system per-app setting (API 33+). */
    fun migrateLegacySetting(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val prefs = prefs(context)
        val legacy = prefs.getString(KEY_LANGUAGE, "").orEmpty()
        if (legacy.isEmpty()) return
        val manager = context.getSystemService(LocaleManager::class.java)
        if (manager.applicationLocales.isEmpty) {
            manager.applicationLocales = LocaleList.forLanguageTags(legacy)
        }
        prefs.edit().remove(KEY_LANGUAGE).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
