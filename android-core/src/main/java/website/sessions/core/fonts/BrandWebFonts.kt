package website.sessions.core.fonts

import android.content.Context
import android.util.Log
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import website.sessions.core.util.rethrowIfCancellation
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

// A brand's webfonts on Android — the kiosk's and the buyer apps' alike:
// its `@font-face` stylesheets parsed, the upright Latin faces downloaded
// (WOFF2 unpacked, since Android's font stack can't read it) and built into
// Compose font families.

/** One `@font-face` rule from a brand's stylesheet. */
data class FontFace(
    val family: String,
    /** Inclusive; a variable face spans a range (`100 900`), a static one is a single weight. */
    val weights: IntRange,
    val italic: Boolean,
    /** Absolute URLs with their declared `format()`, in the stylesheet's order. */
    val sources: List<Pair<String, String?>>,
    /** The `unicode-range` spans, or null for the whole font. */
    val unicodeRange: List<IntRange>?,
) {
    val variable: Boolean get() = weights.first != weights.last
}

private val FACE_RULE = Regex("""@font-face\s*\{([^}]*)\}""", RegexOption.IGNORE_CASE)
private val SOURCE = Regex("""url\(\s*(['"]?)([^'")]+)\1\s*\)(?:\s*format\(\s*['"]?([^'")]+)['"]?\s*\))?""", RegexOption.IGNORE_CASE)

/**
 * Every `@font-face` in [css] that loads a file, its URLs resolved against
 * [base] (the stylesheet's own URL). Faces that only name a `local()` font
 * (a metric-matched fallback) are left out.
 */
fun parseFontFaces(css: String, base: String): List<FontFace> = FACE_RULE.findAll(css).mapNotNull { rule ->
    val declarations = rule.groupValues[1].split(';').mapNotNull { line ->
        val colon = line.indexOf(':')
        if (colon < 0) null else line.substring(0, colon).trim().lowercase() to line.substring(colon + 1).trim()
    }.toMap()
    val family = declarations["font-family"]?.trim()?.trim('"', '\'')?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
    val sources = SOURCE.findAll(declarations["src"].orEmpty()).mapNotNull { match ->
        val url = runCatching { URI(base).resolve(match.groupValues[2].trim()).toString() }.getOrNull() ?: return@mapNotNull null
        url to match.groupValues[3].lowercase().takeIf { it.isNotEmpty() }
    }.toList()
    if (sources.isEmpty()) return@mapNotNull null
    FontFace(
        family = family,
        weights = parseWeights(declarations["font-weight"]),
        italic = declarations["font-style"]?.lowercase()?.let { it.startsWith("italic") || it.startsWith("oblique") } == true,
        sources = sources,
        unicodeRange = declarations["unicode-range"]?.let(::parseUnicodeRange),
    )
}.toList()

private fun parseWeights(value: String?): IntRange {
    fun one(token: String): Int? = when (token.lowercase()) {
        "normal" -> 400
        "bold" -> 700
        else -> token.toFloatOrNull()?.toInt()
    }
    val parts = value?.trim()?.split(Regex("\\s+"))?.mapNotNull(::one).orEmpty()
    return when (parts.size) {
        0 -> 400..400
        1 -> parts[0]..parts[0]
        else -> minOf(parts[0], parts[1])..maxOf(parts[0], parts[1])
    }
}

private fun parseUnicodeRange(value: String): List<IntRange> = value.split(',').mapNotNull { part ->
    val token = part.trim().removePrefix("U+").removePrefix("u+")
    when {
        '-' in token -> {
            val (from, to) = token.split('-', limit = 2)
            val start = from.toIntOrNull(16) ?: return@mapNotNull null
            val end = to.toIntOrNull(16) ?: return@mapNotNull null
            start..end
        }
        '?' in token -> {
            val start = token.replace('?', '0').toIntOrNull(16) ?: return@mapNotNull null
            val end = token.replace('?', 'F').toIntOrNull(16) ?: return@mapNotNull null
            start..end
        }
        else -> token.toIntOrNull(16)?.let { it..it }
    }
}

/** The weights a brand family is built at: regular, medium, semibold, bold, and extra bold (the price board's headings and prices). */
val BRAND_FONT_WEIGHTS = listOf(400, 500, 600, 700, 800)

/** The faces that can draw the kiosk's text: upright, and covering basic Latin (a split stylesheet has one face per script). */
fun uprightLatinFaces(faces: List<FontFace>): List<FontFace> =
    faces.filter { !it.italic && (it.unicodeRange == null || it.unicodeRange.any { range -> 'A'.code in range }) }

/**
 * For each of [weights], the upright face of [family] that draws basic Latin
 * (a split stylesheet has one face per script) and covers that weight, or the
 * nearest weight it has. Empty when the family isn't in [faces].
 */
fun pickFaces(faces: List<FontFace>, family: String, weights: List<Int> = BRAND_FONT_WEIGHTS): Map<Int, FontFace> {
    val candidates = uprightLatinFaces(faces).filter { it.family.equals(family, ignoreCase = true) }
    if (candidates.isEmpty()) return emptyMap()
    return weights.associateWith { weight ->
        candidates.firstOrNull { weight in it.weights }
            ?: candidates.minBy { face -> minOf(kotlin.math.abs(face.weights.first - weight), kotlin.math.abs(face.weights.last - weight)) }
    }
}

/** The first family named in a CSS `font-family` stack, without quotes. */
fun stackFamilies(stack: String?): List<String> =
    stack?.split(',')?.map { it.trim().trim('"', '\'') }?.filter { it.isNotEmpty() }.orEmpty()

private const val TAG = "SessionsBrandFonts"

/** The whole load, stylesheets and files together, gives up after this. */
private const val LOAD_TIMEOUT_MS = 20_000L

/** The largest stylesheet and font file taken, as on iOS, so a broken one can't fill the disk or the heap. */
private const val MAX_STYLESHEET_BYTES = 512L * 1024
private const val MAX_FONT_BYTES = 4L * 1024 * 1024

/** The most faces read from one stylesheet, as on iOS. */
const val MAX_FACES_PER_SHEET = 12

private const val BODY_TOKEN = "--sessions-typography-family"
private const val HEADING_TOKEN = "--sessions-typography-heading-family"

private val http by lazy {
    OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()
}

/**
 * Which of the downloaded [families] the body and heading text use, from the
 * brand's typography [tokens]. A token that's missing falls back (the body to
 * the first family, the heading to the body); a token naming only families
 * that weren't downloaded is the system font, as it is on the web and iOS: a
 * brand with a system body and a webfont heading keeps its paragraphs in the
 * system font.
 */
fun brandFamilyNames(tokens: Map<String, String>, families: List<String>): Pair<String?, String?> {
    fun resolve(stack: List<String>): String? =
        stack.firstOrNull { name -> families.any { it.equals(name, ignoreCase = true) } }
    val bodyStack = stackFamilies(tokens[BODY_TOKEN])
    val headingStack = stackFamilies(tokens[HEADING_TOKEN])
    val body = if (bodyStack.isEmpty()) families.firstOrNull() else resolve(bodyStack)
    val heading = if (headingStack.isEmpty()) body else resolve(headingStack)
    return body to heading
}

/** A brand's body and heading families; null is the system font. */
data class BrandFontFamilies(val body: FontFamily?, val heading: FontFamily?) {
    companion object {
        val None = BrandFontFamilies(null, null)
    }
}

/**
 * Downloads a brand's webfonts ([stylesheets], its `@font-face` sheets) into
 * the app's files under [directoryName], once — a stylesheet and its font
 * files are cached by URL, so an app that restarts offline keeps its fonts —
 * and builds the body and heading families from them, which of them each is
 * read from the brand's typography [tokens]. Off the main thread, and the
 * whole load is cancelled at a timeout, in-flight requests and decoding
 * included; anything that fails (no network, a file over the cap, a format
 * this Android can't read) leaves that family on the system font.
 */
suspend fun loadBrandFonts(
    context: Context,
    stylesheets: List<String>,
    tokens: Map<String, String>,
    directoryName: String = "brand-fonts",
    weights: List<Int> = BRAND_FONT_WEIGHTS,
): BrandFontFamilies {
    if (stylesheets.isEmpty()) return BrandFontFamilies.None
    return withContext(Dispatchers.IO) {
        withTimeoutOrNull(LOAD_TIMEOUT_MS) {
            try {
                val directory = File(context.filesDir, directoryName).apply { mkdirs() }
                val faces = stylesheets.flatMap { url ->
                    val css = cached(directory, url, "css", MAX_STYLESHEET_BYTES) ?: return@flatMap emptyList()
                    uprightLatinFaces(parseFontFaces(css.readText(), url)).take(MAX_FACES_PER_SHEET)
                }
                val (bodyName, headingName) = brandFamilyNames(tokens, faces.map { it.family }.distinct())
                val body = bodyName?.let { family(directory, faces, it, weights) }
                val heading = if (headingName == bodyName) body else headingName?.let { family(directory, faces, it, weights) }
                BrandFontFamilies(body, heading)
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                Log.w(TAG, "Couldn't load the brand's fonts", e)
                BrandFontFamilies.None
            }
        } ?: BrandFontFamilies.None
    }
}

/**
 * The `@font-face` stylesheets for a brand's webfonts, from its theming
 * [tokens] the way the web links them: a catalogue slug
 * (`--sessions-typography-font: poppins`) is `/assets/fonts/poppins.css`
 * (served whatever its revision), and a business's own font
 * (`custom:<business>/<font>/<revision>`) is
 * `/assets/fonts/custom/<business>/<font>/<revision>.css`, on [origin].
 * Empty for a brand on the system stack.
 */
fun brandFontStylesheets(tokens: Map<String, String>, origin: String): List<String> {
    val base = origin.trimEnd('/')
    fun safe(part: String) = part.isNotEmpty() && part.all { it.isLetterOrDigit() || it == '-' || it == '_' }
    return listOf("--sessions-typography-font", "--sessions-typography-heading-font").mapNotNull { name ->
        val token = tokens[name]?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        if (token.startsWith("custom:")) {
            val parts = token.removePrefix("custom:").split('/')
            if (parts.size != 3 || !parts.all(::safe)) return@mapNotNull null
            "$base/assets/fonts/custom/${parts[0]}/${parts[1]}/${parts[2]}.css"
        } else {
            if (!safe(token)) return@mapNotNull null
            "$base/assets/fonts/$token.css"
        }
    }.distinct()
}

@OptIn(ExperimentalTextApi::class)
private suspend fun family(directory: File, faces: List<FontFace>, name: String, weights: List<Int>): FontFamily? {
    val picked = pickFaces(faces, name, weights)
    // A variable face serves every weight from one file: fetch it once.
    val files = picked.values.distinct().associateWith { download(directory, it) }
    val fonts = picked.mapNotNull { (weight, face) ->
        val file = files[face] ?: return@mapNotNull null
        if (face.variable) {
            Font(file, FontWeight(weight), FontStyle.Normal, FontVariation.Settings(FontVariation.weight(weight)))
        } else {
            Font(file, FontWeight(weight), FontStyle.Normal)
        }
    }
    return if (fonts.isEmpty()) null else FontFamily(fonts)
}

/**
 * A face's file, trying its sources in order, desktop formats first (every
 * Android reads TrueType and OpenType; WOFF2 only where the platform's font
 * stack decodes it), and keeping the first one Android accepts.
 */
private suspend fun download(directory: File, face: FontFace): File? {
    val ordered = face.sources.sortedBy { (url, format) ->
        val kind = format ?: url.substringAfterLast('.').substringBefore('?').lowercase()
        when {
            kind.startsWith("truetype") || kind.startsWith("opentype") || kind == "ttf" || kind == "otf" -> 0
            kind.startsWith("woff2") -> 1
            else -> 2
        }
    }
    for ((url, _) in ordered) {
        val downloaded = cached(directory, url, "font", MAX_FONT_BYTES) ?: continue
        val file = sfnt(downloaded) ?: continue
        if (readable(file)) return file
        Log.w(TAG, "This device can't read the font at $url")
    }
    return null
}

/**
 * [file] as a TrueType/OpenType font Android can read: itself, or for WOFF2
 * (which Android's font stack doesn't read) the font it packs, unpacked once
 * beside it. Null when it can't be unpacked: never a crash, even out of memory.
 */
private suspend fun sfnt(file: File): File? = runInterruptible {
    val head = ByteArray(4)
    val read = file.inputStream().use { it.read(head) }
    if (read < 4 || !Woff2.isWoff2(head)) return@runInterruptible file
    val unpacked = File(file.parentFile, file.nameWithoutExtension + ".ttf")
    if (unpacked.length() > 0) return@runInterruptible unpacked
    val partial = File(file.parentFile, "${unpacked.name}.part")
    try {
        partial.writeBytes(Woff2.decode(file.readBytes()))
        if (partial.renameTo(unpacked)) unpacked else null
    } catch (e: InterruptedException) {
        throw e
    } catch (e: Exception) {
        e.rethrowIfCancellation()
        Log.w(TAG, "Couldn't unpack the WOFF2 font ${file.name}", e)
        null
    } catch (e: OutOfMemoryError) {
        Log.w(TAG, "The WOFF2 font ${file.name} is too big to unpack", e)
        null
    } finally {
        partial.delete()
    }
}

/** Whether Android's font stack can draw [file]. */
private fun readable(file: File): Boolean = runCatching {
    android.graphics.Typeface.Builder(file).build() != null
}.getOrDefault(false)

/**
 * [url]'s body from the cache, fetching it the first time, no bigger than
 * [maxBytes]. Null when it can't be had. Cancelling the caller cancels the
 * request, even one blocked on the socket, which an interrupt alone can't reach.
 */
private suspend fun cached(directory: File, url: String, kind: String, maxBytes: Long): File? {
    if (!url.startsWith("https://") && !url.startsWith("http://")) return null
    currentCoroutineContext().ensureActive()
    val file = File(directory, "${sha256(url)}.$kind")
    if (file.length() in 1..maxBytes) return file
    file.delete()
    val partial = File(directory, "${file.name}.part")
    return try {
        coroutineScope {
            val call = http.newCall(Request.Builder().url(url).build())
            val watchdog = launch {
                try {
                    awaitCancellation()
                } finally {
                    call.cancel()
                }
            }
            try {
                runInterruptible { fetch(call, url, kind, maxBytes, partial, file) }
            } finally {
                watchdog.cancel()
            }
        }
    } catch (e: Exception) {
        e.rethrowIfCancellation()
        Log.w(TAG, "Couldn't fetch $url", e)
        null
    } finally {
        partial.delete()
    }
}

private fun fetch(call: Call, url: String, kind: String, maxBytes: Long, partial: File, file: File): File? =
    call.execute().use { response ->
        if (!response.isSuccessful) return null
        // A page that isn't a stylesheet (a link to the font's project, say) is never cached as one.
        if (kind == "css" && response.header("Content-Type")?.contains("css") != true) return null
        val body = response.body ?: return null
        val copied = body.contentLength() <= maxBytes &&
            partial.outputStream().use { out -> body.byteStream().copyAtMost(out, maxBytes) }
        if (!copied) {
            Log.w(TAG, "Skipped $url: over the $maxBytes byte cap")
            return null
        }
        if (partial.length() == 0L || !partial.renameTo(file)) return null
        file
    }

/** Copies [input][this] to [out], false as soon as it runs past [maxBytes]. */
fun InputStream.copyAtMost(out: OutputStream, maxBytes: Long): Boolean {
    val buffer = ByteArray(8 * 1024)
    var total = 0L
    while (true) {
        if (Thread.interrupted()) throw InterruptedException()
        val count = read(buffer)
        if (count < 0) return true
        total += count
        if (total > maxBytes) return false
        out.write(buffer, 0, count)
    }
}

private fun sha256(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
