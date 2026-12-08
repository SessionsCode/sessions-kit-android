package website.sessions.core.design

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import coil.ImageLoader
import coil.decode.SvgDecoder
import coil.imageLoader
import coil.map.Mapper
import coil.request.Options

/**
 * Coil's image loader plus an SVG decoder. Business logos are often SVG marks
 * (the web draws them with a plain `<img>`), which Coil's default bitmap
 * decoders can't read. Shares the default loader's memory and disk caches;
 * raster images decode exactly as before, since the SVG decoder only claims
 * `image/svg+xml` responses or bytes that sniff as SVG.
 *
 * It also resolves the server's host-relative upload URLs
 * (`/assets/images/…`, which is how `profileImage { url }` and most other
 * uploads arrive) against [assetOrigin], the web's `absoluteAssetUrl`. Coil
 * reads a bare `/…` string as a file path, so without it every staff photo
 * failed and the avatar fell back to initials.
 */
object SessionsImageLoader {
    @Volatile
    private var loader: ImageLoader? = null

    /**
     * The site uploads are served from (`https://host`), set once by the app
     * at start-up. Null leaves host-relative URLs alone.
     */
    @Volatile
    var assetOrigin: String? = null

    fun get(context: Context): ImageLoader =
        loader ?: synchronized(this) {
            loader ?: context.applicationContext.imageLoader.newBuilder()
                .components {
                    add(HostRelativeAssetMapper)
                    add(SvgDecoder.Factory())
                }
                .build()
                .also { loader = it }
        }

    /** [url] made absolute against [origin] when it is a host-relative upload path; otherwise unchanged. */
    fun resolve(url: String, origin: String?): String =
        if (origin != null && url.startsWith(ASSET_PREFIX)) origin.trimEnd('/') + url else url

    private const val ASSET_PREFIX = "/assets/"

    private object HostRelativeAssetMapper : Mapper<String, String> {
        override fun map(data: String, options: Options): String? =
            resolve(data, assetOrigin).takeIf { it != data }
    }
}

/** [SessionsImageLoader] for the current context. */
@Composable
fun sessionsImageLoader(): ImageLoader = SessionsImageLoader.get(LocalContext.current)
