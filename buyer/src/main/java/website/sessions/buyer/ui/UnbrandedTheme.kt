package website.sessions.buyer.ui

import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.BrandToken

/**
 * What the app wears before a business's brand has loaded, or when it can't:
 * the neutral theme with Sessions' indigo (`#6366F1`, web's default
 * `--sessions-color-accent`) instead of system blue, as on iPhone. Its ink
 * (`#4C47D1`) is that indigo walked to WCAG AA on the light page.
 */
val UnbrandedTheme = BrandTheme(
    BrandColorScheme.Light,
    listOf(
        BrandToken("--sessions-color-accent", "#6366F1"),
        BrandToken("--sessions-color-accent-text", "#4C47D1"),
    ),
)

/**
 * [UnbrandedTheme] for the dark appearance — Sessions Go's own tabs under the
 * Light / Dark / Automatic setting. Fills keep `#6366F1`; the ink is the
 * lighter step (`#818CF8`) the iPhone AccentColor asset uses in dark, which
 * reads on the dark page.
 */
val UnbrandedDarkTheme = BrandTheme(
    BrandColorScheme.Dark,
    listOf(
        BrandToken("--sessions-color-accent", "#6366F1"),
        BrandToken("--sessions-color-accent-text", "#818CF8"),
    ),
)
