package website.sessions.kit

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import website.sessions.buyer.app.LocalAppContainer
import website.sessions.buyer.app.LocalBuyerEvents
import website.sessions.buyer.ui.BrandHeadingFonts
import website.sessions.buyer.ui.BusinessScope
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.UnbrandedDarkTheme
import website.sessions.buyer.ui.UnbrandedTheme
import website.sessions.buyer.ui.checkout.GooglePayOption
import website.sessions.buyer.ui.checkout.LocalGooglePay
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.LocalSessionsAccountCardTone
import website.sessions.core.design.SessionsAccountCardTone
import website.sessions.core.design.LocalSessionsFontFamily
import website.sessions.core.vocabulary.LocalVocabulary
import website.sessions.core.vocabulary.Vocabulary
import website.sessions.core.design.SessionsTheme as CoreSessionsTheme

/** A theme source resolved to what the shared screens draw with. */
internal class KitLook(val brand: BrandTheme, val typography: Typography?, val shapes: Shapes?, val fontFamily: FontFamily?)

/**
 * [source] as the shared screens draw it. Reads the host's `MaterialTheme`
 * for [SessionsTheme.App], so it has to run where the host's theme is.
 */
@Composable
internal fun rememberKitLook(scope: KitScope, source: SessionsTheme): KitLook {
    val chrome by scope.container.session.chrome.collectAsState()
    val systemDark = isSystemInDarkTheme()
    return when (source) {
        SessionsTheme.Business -> {
            // As Blueprint draws it: the business's brand (kept from the last visit, then fresh), the
            // neutral Sessions theme in the system's appearance until it has loaded once.
            KitLook(chrome?.brand ?: if (systemDark) UnbrandedDarkTheme else UnbrandedTheme, null, null, null)
        }
        SessionsTheme.App -> {
            val scheme = MaterialTheme.colorScheme
            val shapes = MaterialTheme.shapes
            val typography = MaterialTheme.typography
            val density = LocalDensity.current
            val brand = remember(scheme, shapes, density) { ThemeTokens.app(scheme, shapes, density) }
            KitLook(brand, typography, shapes, typography.bodyLarge.fontFamily)
        }
        is SessionsTheme.Custom -> {
            val brand = remember(source, systemDark) { ThemeTokens.custom(source, systemDark) }
            val family = source.font.family()
            val typography = remember(family) { family?.let { Typography().inFamily(it) } }
            KitLook(brand, typography, null, family)
        }
    }
}

/**
 * Everything a shared buyer screen reads, for [scope]'s business in [theme]
 * (the provider's when null): the graph, the business and its vocabulary,
 * the brand as a Material theme, and the host's listeners and Google Pay.
 */
@Composable
internal fun KitThemed(scope: KitScope, theme: SessionsTheme?, content: @Composable () -> Unit) {
    val look = rememberKitLook(scope, theme ?: scope.settings.theme)
    val chrome by scope.container.session.chrome.collectAsState()
    val googlePay = scope.settings.googlePayMerchant?.let { remember(it) { GooglePayOption(it) } }
    CoreSessionsTheme(brand = look.brand, typography = look.typography, shapes = look.shapes) {
        CompositionLocalProvider(
            LocalAppContainer provides scope.container,
            LocalBusiness provides BusinessScope(scope.settings.handle, chrome),
            LocalVocabulary provides (chrome?.vocabulary ?: Vocabulary.General),
            // The business's own app: the account card wears its colours, not Sessions' purple.
            LocalSessionsAccountCardTone provides SessionsAccountCardTone.Brand,
            LocalBuyerEvents provides scope.events,
            LocalGooglePay provides googlePay,
            // The theme's type family on every Sessions text role, for this element and its sheets only.
            LocalSessionsFontFamily provides look.fontFamily,
        ) {
            // The business's heading webfont on its headings, as Blueprint draws them — unless the
            // host set a type family of its own (its app font, or a custom theme's), which keeps
            // every role, headings included.
            if (look.fontFamily == null) BrandHeadingFonts(look.brand, content) else content()
        }
    }
}

private fun SessionsFont.family(): FontFamily? = when (this) {
    SessionsFont.System -> null
    SessionsFont.Serif -> FontFamily.Serif
    is SessionsFont.Family -> fontFamily
}

/** Material's type scale, every role in [family]. */
internal fun Typography.inFamily(family: FontFamily): Typography {
    fun TextStyle.f() = copy(fontFamily = family)
    return Typography(
        displayLarge = displayLarge.f(),
        displayMedium = displayMedium.f(),
        displaySmall = displaySmall.f(),
        headlineLarge = headlineLarge.f(),
        headlineMedium = headlineMedium.f(),
        headlineSmall = headlineSmall.f(),
        titleLarge = titleLarge.f(),
        titleMedium = titleMedium.f(),
        titleSmall = titleSmall.f(),
        bodyLarge = bodyLarge.f(),
        bodyMedium = bodyMedium.f(),
        bodySmall = bodySmall.f(),
        labelLarge = labelLarge.f(),
        labelMedium = labelMedium.f(),
        labelSmall = labelSmall.f(),
    )
}
