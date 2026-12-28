package website.sessions.core.util

import android.icu.text.ListFormatter
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import website.sessions.core.R
import java.util.Locale

/**
 * [language] (the one the app's strings are drawn in) with the [device] locale's region, as
 * iPhone's `Locale.strings(language:region:)`: "en" on a German phone is `en-DE`. A formatter that
 * builds a string around the app's strings (a list's "and") takes this, never the device's first
 * locale, which on that phone would join English copy's names with "und".
 */
fun stringsLocale(language: String, device: Locale): Locale =
    if (device.language == language) device else Locale.Builder().setLanguage(language).setRegion(device.country).build()

/**
 * The locale the app's strings are drawn in. Read back from the resources (`strings_language` in
 * `values`, `values-fr` and `values-es`) rather than worked out from the device's languages:
 * Android picks the first of them the whole APK has, and the libraries' own translations make that
 * German on a German-then-French phone, whose app strings then fall back to English.
 */
@Composable
fun stringsLocale(): Locale {
    val language = stringResource(R.string.strings_language)
    val device = LocalConfiguration.current.locales[0]
    return remember(language, device) { stringsLocale(language, device) }
}

/**
 * People's names as one list in the app's language: "Noor Haddad", "Noor Haddad and Priya Anand".
 * [narrow] is the schedule rows' tighter list where the platform can say it (API 33+, iPhone's
 * `.narrow` width); below that the standard list. iPhone's `listedNames(width:locale:)`.
 */
@Composable
fun listedNames(names: List<String>, narrow: Boolean = false): String {
    val locale = stringsLocale()
    return remember(names, locale, narrow) { listedNames(names, locale, narrow) }
}

/** [listedNames] in [locale], for code outside composition. */
fun listedNames(names: List<String>, locale: Locale, narrow: Boolean = false): String {
    val formatter = if (narrow && Build.VERSION.SDK_INT >= 33) {
        ListFormatter.getInstance(locale, ListFormatter.Type.AND, ListFormatter.Width.NARROW)
    } else {
        ListFormatter.getInstance(locale)
    }
    return formatter.format(names)
}
