package website.sessions.buyer.ui.checkout

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.LocalBrandTheme
import website.sessions.buyer.data.BotChallengeMessage

/**
 * The bot challenge for a guest checkout. A native request has no Origin, so
 * the server treats it as first-party and requires a challenge token — and the
 * provider (Cloudflare Turnstile) only validates on Sessions' own hosts. So
 * this loads the go host's `/native/bot-challenge` page and takes the token the page
 * posts to its `SessionsBotChallenge` bridge. The page runs
 * `interaction-only`, reporting its height, so this stays zero-height unless
 * the challenge needs a tap. [generation] reloads it for a fresh token.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BotChallengeWebView(url: String, generation: Int, onToken: (String?) -> Unit) {
    val currentOnToken by rememberUpdatedState(onToken)
    var height by remember { mutableIntStateOf(0) }
    // The brand's light/dark, so the provider's box draws dark on a dark
    // business — the web view's own `prefers-color-scheme` follows the device.
    val theme = if (LocalBrandTheme.current.colorScheme == BrandColorScheme.Dark) "dark" else "light"
    key(generation, theme) {
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(height.dp),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(Color.TRANSPARENT)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    val main = Handler(Looper.getMainLooper())
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun postMessage(json: String) {
                                // The bridge calls in on a WebView thread.
                                main.post {
                                    when (val message = BotChallengeMessage.parse(json)) {
                                        is BotChallengeMessage.Token -> currentOnToken(message.token)
                                        is BotChallengeMessage.Size -> height = message.height
                                        null -> Unit
                                    }
                                }
                            }
                        },
                        "SessionsBotChallenge",
                    )
                    loadUrl("$url&theme=$theme")
                }
            },
        )
    }
}
