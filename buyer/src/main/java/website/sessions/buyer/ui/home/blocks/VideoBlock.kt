package website.sessions.buyer.ui.home.blocks

import android.annotation.SuppressLint
import android.media.MediaPlayer
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import website.sessions.buyer.R
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandGradientBrush
import website.sessions.buyer.data.VideoBlockConfig

/**
 * The video block. An uploaded clip shows its poster with a play button and
 * plays inline with the system controls on tap (framework `VideoView` — no
 * media library). A YouTube / Vimeo `embedUrl` shows the same play card and,
 * on tap, swaps in the provider's player inline (like iOS): a `WebView`
 * framing the embed from an HTML page whose base URL is the business's web
 * origin, so the player sees the referrer it gets on the web page. The
 * player's full-screen button lifts its custom view into a full-screen dialog
 * (back leaves it); a link out of the player opens in the browser.
 */
@Composable
internal fun VideoBlock(config: VideoBlockConfig, context: HomeBlockContext, onOpenUrl: (String) -> Unit) {
    val video = config.video
    val embed = config.embedUrl?.takeIf { it.isNotBlank() }
    if (video == null && embed == null) return
    val brand = LocalBrandTheme.current
    val title = config.title?.takeIf { it.isNotBlank() }
    val playLabel = stringResource(R.string.homeblocks_video_play)
    val playerTitle = stringResource(R.string.homeblocks_video_player_title)
    var playing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        title?.let { BlockTitle(it) }
        val ratio = (video?.aspectRatio ?: (16.0 / 9.0)).toFloat().coerceIn(0.5f, 3f)
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
                .clip(brand.radii.cardShape)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            val url = context.asset(video?.url)
            if (playing && url == null && embed != null) {
                EmbeddedVideoPlayer(embed, context.webOrigin, title ?: playerTitle, onOpenUrl, Modifier.fillMaxSize())
            } else if (playing && url != null) {
                // Black until the first frame draws: the spinner says it is
                // coming, as the embedded player's does.
                var rendering by remember(url) { mutableStateOf(false) }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        VideoView(viewContext).apply {
                            val controller = MediaController(viewContext)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoURI(Uri.parse(url))
                            setOnPreparedListener { player ->
                                player.setOnInfoListener { _, what, _ ->
                                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) rendering = true
                                    false
                                }
                                start()
                            }
                            // The system says it can't play it; back to the play card to try again.
                            setOnErrorListener { _, _, _ ->
                                playing = false
                                false
                            }
                        }
                    },
                    onRelease = { it.stopPlayback() },
                )
                if (!rendering) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(32.dp))
            } else {
                if (video != null) {
                    BlockImage(context.asset(video.poster?.url), Modifier.fillMaxSize())
                } else {
                    Box(Modifier.fillMaxSize().background(brandGradientBrush()))
                }
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(brand.radii.roundShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(role = Role.Button, onClickLabel = title ?: playerTitle) {
                            playing = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = playLabel, tint = Color.White, modifier = Modifier.size(36.dp))
                }
            }
        }
        config.caption?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
    }
}

/**
 * An inline YouTube / Vimeo player: the same framing page iOS's
 * `EmbeddedVideoPlayer` loads, with [origin] as its base URL.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedVideoPlayer(
    embedUrl: String,
    origin: String,
    title: String,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val openUrl by rememberUpdatedState(onOpenUrl)
    var fullscreen by remember { mutableStateOf<Pair<View, WebChromeClient.CustomViewCallback>?>(null) }
    var loaded by remember(embedUrl) { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        AndroidView(
            modifier = Modifier.fillMaxSize().semantics { contentDescription = title },
            factory = { viewContext ->
                WebView(viewContext).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    // The play card's tap is the gesture; start without a second one.
                    settings.mediaPlaybackRequiresUserGesture = false
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                            fullscreen = view to callback
                        }

                        override fun onHideCustomView() {
                            fullscreen = null
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        // The framing page finishes once its iframe has: drop the spinner.
                        override fun onPageFinished(view: WebView, url: String?) {
                            loaded = true
                        }

                        // "Watch on YouTube" and friends navigate the top frame: hand those
                        // to the browser instead of replacing the player.
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (!request.isForMainFrame) return false
                            openUrl(request.url.toString())
                            return true
                        }
                    }
                    loadDataWithBaseURL(origin, embedHtml(embedUrl), "text/html", "utf-8", null)
                }
            },
            onRelease = { webView ->
                webView.stopLoading()
                webView.webChromeClient = null
                webView.destroy()
            },
        )
        if (!loaded) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(32.dp))
    }
    fullscreen?.let { (view, callback) ->
        Dialog(
            onDismissRequest = {
                fullscreen = null
                callback.onCustomViewHidden()
            },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
            DisposableEffect(dialogWindow) {
                val controller = dialogWindow?.let { WindowCompat.getInsetsController(it, it.decorView) }
                controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller?.hide(WindowInsetsCompat.Type.systemBars())
                onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
            }
            AndroidView(
                modifier = Modifier.fillMaxSize().background(Color.Black),
                factory = { viewContext ->
                    FrameLayout(viewContext).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        (view.parent as? ViewGroup)?.removeView(view)
                        addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    }
                },
                onRelease = { it.removeAllViews() },
            )
        }
    }
}

/**
 * iOS's framing page: a full-bleed iframe on black, with `&` and `"` escaped
 * for the attribute. The play card's tap already asked to play, so the embed
 * autoplays (`autoplay=1`, allowed on the iframe) and stays inline.
 */
internal fun embedHtml(embedUrl: String): String {
    val src = withAutoplay(embedUrl).replace("&", "&amp;").replace("\"", "&quot;")
    return "<!doctype html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">" +
        "<style>html,body{margin:0;height:100%;background:#000}iframe{border:0;width:100%;height:100%}</style>" +
        "</head><body><iframe src=\"$src\" allow=\"autoplay; fullscreen; picture-in-picture; encrypted-media\" " +
        "allowfullscreen referrerpolicy=\"strict-origin-when-cross-origin\"></iframe></body></html>"
}

/** [embedUrl] with `autoplay=1` and `playsinline=1`, unless it already sets them. */
internal fun withAutoplay(embedUrl: String): String {
    val uri = Uri.parse(embedUrl)
    val builder = uri.buildUpon()
    for ((name, value) in listOf("autoplay" to "1", "playsinline" to "1")) {
        if (uri.getQueryParameter(name) == null) builder.appendQueryParameter(name, value)
    }
    return builder.build().toString()
}
