package website.sessions.buyer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import website.sessions.buyer.app.Deps
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.LocalSessionsHeadingFontFamily
import website.sessions.core.fonts.brandFontStylesheets
import website.sessions.core.fonts.loadBrandFonts

/**
 * The business's heading webfont on its headings below here, as its web
 * pages draw them: the brand's font stylesheets are fetched once per process
 * (and their files kept on disk), and until they land — or for a brand on the
 * system stack, or a font this Android can't read — headings stay in the
 * system font. The twin of iOS `brandHeadingFont`.
 */
@Composable
fun BrandHeadingFonts(brand: BrandTheme, content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val origin = Deps.current.origin
    val tokens = brand.tokenValues
    val stylesheets = remember(tokens, origin) { brandFontStylesheets(tokens, origin) }
    // Two brands can share stylesheets yet name different heading families.
    val key = LoadedBrandFonts.Key(stylesheets, tokens[HEADING_FAMILY_TOKEN])
    var heading by remember(key) { mutableStateOf(LoadedBrandFonts.heading[key]) }
    LaunchedEffect(key) {
        if (stylesheets.isEmpty() || LoadedBrandFonts.heading.containsKey(key)) return@LaunchedEffect
        // A failed load isn't kept: the next screen tries again.
        val loaded = loadBrandFonts(context, stylesheets, tokens).heading ?: return@LaunchedEffect
        LoadedBrandFonts.heading[key] = loaded
        heading = loaded
    }
    CompositionLocalProvider(LocalSessionsHeadingFontFamily provides heading, content = content)
}

private const val HEADING_FAMILY_TOKEN = "--sessions-typography-heading-family"

/**
 * Heading families already built this process, by the stylesheets they came
 * from and the heading stack that picked one of their families.
 */
private object LoadedBrandFonts {
    data class Key(val stylesheets: List<String>, val headingFamily: String?)

    val heading = java.util.concurrent.ConcurrentHashMap<Key, FontFamily>()
}
