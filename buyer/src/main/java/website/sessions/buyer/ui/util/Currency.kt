package website.sessions.buyer.ui.util

import website.sessions.buyer.ui.LocalBusiness
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import website.sessions.buyer.app.Deps

/**
 * The business's currency for a price label: the loaded chrome's
 * `localization.currency`. Every white-label screen sits under the chrome, so
 * the fallback only covers the frame before it arrives — the same default
 * `BusinessChrome` itself carries.
 */
@Composable
fun businessCurrency(): String = LocalBusiness.current.chrome?.currency ?: "CAD"
