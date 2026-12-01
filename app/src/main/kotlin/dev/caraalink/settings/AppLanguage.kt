package dev.caraalink.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import dev.caraalink.R

/**
 * The app's own language, picked in Settings. Uses Android's per-app language: on Android 13+ the
 * system keeps it (and shows it in Settings → Apps → DriveCast → Language); on older phones AppCompat
 * stores it (see AppLocalesMetadataHolderService in the manifest).
 */
enum class AppLanguage(val tag: String, val label: Int) {
    SYSTEM("", R.string.language_system),
    ENGLISH("en", R.string.language_english),
    // Android names Indonesian "in" in resource folders; phones may report either "in" or "id".
    INDONESIAN("in", R.string.language_indonesian);

    companion object {
        fun current(): AppLanguage = fromTags(AppCompatDelegate.getApplicationLocales().toLanguageTags())

        fun fromTags(tags: String): AppLanguage {
            val first = tags.substringBefore(',').substringBefore('-').substringBefore('_').lowercase()
            return when (first) {
                "en" -> ENGLISH
                "in", "id" -> INDONESIAN
                else -> SYSTEM
            }
        }

        /** Switches the app's language; open screens redraw in it. */
        fun apply(language: AppLanguage) {
            AppCompatDelegate.setApplicationLocales(
                if (language == SYSTEM) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(language.tag),
            )
        }
    }
}
