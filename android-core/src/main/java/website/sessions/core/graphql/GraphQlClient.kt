package website.sessions.core.graphql

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.serializer
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Hand-rolled GraphQL-over-HTTP client, the Kotlin counterpart to
 * `SessionsGraphQL.GraphQLClient`. One endpoint, optional bearer token fetched
 * fresh on every request so secure-storage round-trips stay async.
 *
 * A session token is only accepted for 15 minutes. When the server answers 401
 * to a request that carried one, [tokenRefresher] exchanges it for a fresh
 * token (see `AuthClient.refreshSession`) and the request is sent once more
 * with that. A 401 is returned before anything runs, so resending a mutation
 * can't apply it twice. A refresher that returns `null` means the session is
 * over, and the request fails [GraphQlException.Unauthorized].
 */
class GraphQlClient(
    private val endpoint: String,
    private val httpClient: OkHttpClient,
    private val json: Json,
    private val tokenProvider: suspend () -> String?,
    private val tokenRefresher: (suspend (rejected: String) -> String?)? = null,
    /**
     * Where answers a caller opts into caching are kept (see
     * [GraphQlResponseCache]); `null` keeps nothing. Clients of one app share
     * one cache.
     */
    private val responseCache: GraphQlResponseCache? = null,
    /** Whose answers these are: the signed-in user's id, `null` signed out. */
    private val cacheScope: suspend () -> String? = { null },
) {
    /**
     * A client to the same endpoint (a preview build's `?debug=` routing
     * included), with the same token and renewal, for one passkey ceremony.
     *
     * The server keeps a ceremony's challenge in a short-lived `pkc` cookie it
     * sets on the start call and reads back on finish, which this client —
     * cookieless by design — drops. The copy keeps cookies in a jar of its own
     * ([CeremonyCookieJar]), so make a fresh one per ceremony and let it go
     * after the finish call (which may also set an `auth` cookie that must
     * never reach the app's shared client). The counterpart to Swift's
     * `GraphQLClient.passkeyCeremonyClient()`.
     */
    fun passkeyCeremonyClient(): GraphQlClient = GraphQlClient(
        endpoint = endpoint,
        httpClient = httpClient.newBuilder().cookieJar(CeremonyCookieJar()).build(),
        json = json,
        tokenProvider = tokenProvider,
        tokenRefresher = tokenRefresher,
    )

    /** Which `Authorization` a request carries. */
    sealed interface Credential {
        /** The stored session token, renewed through `tokenRefresher` on a 401. */
        data object Session : Credential

        /**
         * No `Authorization` header — how the refresh itself is sent, since the
         * server refuses an expired Bearer before it reaches any resolver.
         */
        data object None : Credential

        /** This exact token, and no renewal on a 401. */
        data class Token(val value: String) : Credential
    }

    suspend fun <V, D> execute(
        operationName: String,
        document: String,
        variables: V,
        variablesSerializer: KSerializer<V>,
        dataSerializer: KSerializer<D>,
        credential: Credential = Credential.Session,
        /**
         * Hand back `data` when the response carries it alongside `errors`
         * (one field failed, the rest resolved) rather than failing the whole
         * request — for a screen that renders what resolved and treats a
         * null root field as its own failure, as the web's discovery page
         * does. With no `data` at all the errors still throw.
         */
        allowPartialData: Boolean = false,
        /**
         * Keep a complete answer (no `errors`) for [cached] to draw next
         * time. Only with the session's own credential.
         */
        cacheResponse: Boolean = false,
    ): D {
        val variablesJson = json.encodeToJsonElement(variablesSerializer, variables)
        val mode = currentCoroutineContext()[GraphQlCacheMode]
        val isRead = mode != null && document.trimStart().let { !it.startsWith("mutation") && !it.startsWith("subscription") }
        if (mode?.readOnly == true) {
            // Inside `fromResponseCache`: answer from the cache or not at all.
            if (!isRead || credential != Credential.Session) throw ResponseCacheMiss()
            val maxAge = currentCoroutineContext()[MaxAge]?.millis ?: GraphQlResponseCache.DEFAULT_MAX_AGE_MILLIS
            val kept = readCached(operationName, variablesJson, dataSerializer, maxAge) ?: throw ResponseCacheMiss()
            mode.hits?.incrementAndGet()
            return kept
        }
        val bodyJson = buildJsonObject {
            put("operationName", operationName)
            put("query", document)
            put("variables", variablesJson)
        }
        val body = json.encodeToString(JsonObject.serializer(), bodyJson)
        val keep = cacheResponse || isRead
        val keptScope = if (keep && responseCache != null && credential == Credential.Session) {
            (cacheScope() ?: GraphQlResponseCache.SIGNED_OUT).also { responseCache.noteScope(it) }
        } else {
            null
        }
        val cacheKey = keptScope?.let { GraphQlResponseCache.key(endpoint, it, operationName, variablesJson) }

        val token = when (credential) {
            Credential.Session -> tokenProvider()
            Credential.None -> null
            is Credential.Token -> credential.value
        }
        var response = send(body, token)
        if (
            response.code == 401 && credential == Credential.Session &&
            token != null && tokenRefresher != null
        ) {
            response.close()
            val renewed = tokenRefresher.invoke(token) ?: throw GraphQlException.Unauthorized
            response = send(body, renewed)
        }

        response.use {
            // The body streams in after the headers, so reading it is network
            // I/O: on the caller's dispatcher (usually main, from a
            // `viewModelScope`) a response that doesn't arrive in one piece
            // throws `NetworkOnMainThreadException`. Read and decode it on IO,
            // as `download` and `uploadImage` already do.
            val payload = withContext(Dispatchers.IO) { it.body?.string().orEmpty() }
            when {
                it.code == 401 -> throw GraphQlException.Unauthorized
                !it.isSuccessful -> throw GraphQlException.HttpStatus(it.code, payload)
            }

            val envelope = withContext(Dispatchers.Default) {
                try {
                    json.decodeFromString(GraphQlResponse.serializer(dataSerializer), payload)
                } catch (e: kotlinx.serialization.SerializationException) {
                    throw GraphQlException.Decoding(e.message ?: "Failed to decode response")
                } catch (e: IllegalArgumentException) {
                    throw GraphQlException.Decoding(e.message ?: "Failed to decode response")
                }
            }

            envelope.errors?.takeIf { errs -> errs.isNotEmpty() }?.let { errs ->
                if (!allowPartialData || envelope.data == null) throw GraphQlException.GraphQlErrors(errs)
            }
            val data = envelope.data ?: throw GraphQlException.MissingData
            if (cacheKey != null && envelope.errors.isNullOrEmpty()) {
                withContext(Dispatchers.IO) { responseCache?.write(cacheKey, payload, keptScope!!) }
            }
            return data
        }
    }

    /**
     * The last answer [execute] kept for this operation and these variables
     * (it was sent with `cacheResponse`), if it is at most [maxAgeMillis]
     * old and belongs to the viewer the cache knows — for a screen to draw at
     * once while it loads the fresh one. Never touches the network.
     */
    fun <V, D> cached(
        operationName: String,
        variables: V,
        variablesSerializer: KSerializer<V>,
        dataSerializer: KSerializer<D>,
        maxAgeMillis: Long = GraphQlResponseCache.DEFAULT_MAX_AGE_MILLIS,
    ): D? =
        readCached(operationName, json.encodeToJsonElement(variablesSerializer, variables), dataSerializer, maxAgeMillis)

    private fun <D> readCached(
        operationName: String,
        variables: kotlinx.serialization.json.JsonElement,
        dataSerializer: KSerializer<D>,
        maxAgeMillis: Long,
    ): D? {
        val cache = responseCache ?: return null
        val scope = cache.scope ?: return null
        val key = GraphQlResponseCache.key(endpoint, scope, operationName, variables)
        val body = cache.read(key, maxAgeMillis) ?: return null
        return runCatching { json.decodeFromString(GraphQlResponse.serializer(dataSerializer), body).data }.getOrNull()
    }

    /**
     * Notes whose answers the cache now holds, before anything has been
     * fetched — at launch, once the stored session is read.
     */
    suspend fun primeResponseCache() {
        responseCache?.noteScope(cacheScope() ?: GraphQlResponseCache.SIGNED_OUT)
    }

    /** Forgets every kept answer — sign-out. */
    fun clearResponseCache() {
        responseCache?.clear()
    }

    /** A file fetched with the session: its bytes and the server's suggested name. */
    class Download(val bytes: ByteArray, val filename: String?)

    /**
     * GETs [url] — a file this API serves, such as a report CSV — with the
     * session's Bearer, renewing it once on a 401 as [execute] does. The token
     * only ever goes to this client's own origin: a [url] on any other scheme,
     * host or port is refused before anything is sent. A preview build's
     * `?debug=` routing rides along when the URL lacks it. [Download.filename]
     * is the `filename="…"` from `Content-Disposition`, if any. A host-relative
     * [url] (`/assets/receipts/order/…`, as `Purchase.receipt.url` names it) is
     * read against this client's origin.
     */
    suspend fun download(url: String): Download {
        val home = endpoint.toHttpUrl()
        val parsed = home.resolve(url) ?: throw IllegalArgumentException("Not a URL: $url")
        require(parsed.scheme == home.scheme && parsed.host == home.host && parsed.port == home.port) {
            "Refusing to send the session to ${parsed.host}"
        }
        val target = home.queryParameter("debug")
            ?.takeIf { parsed.queryParameter("debug") == null }
            ?.let { parsed.newBuilder().addQueryParameter("debug", it).build() }
            ?: parsed

        suspend fun get(token: String?): Response = httpClient.newCall(
            Request.Builder()
                .url(target)
                .apply { if (token != null) header("Authorization", "Bearer $token") }
                .get()
                .build(),
        ).await()

        val token = tokenProvider()
        var response = get(token)
        if (response.code == 401 && token != null && tokenRefresher != null) {
            response.close()
            val renewed = tokenRefresher.invoke(token) ?: throw GraphQlException.Unauthorized
            response = get(renewed)
        }
        response.use {
            when {
                it.code == 401 -> throw GraphQlException.Unauthorized
                !it.isSuccessful -> throw GraphQlException.HttpStatus(it.code, it.body?.string().orEmpty())
            }
            val bytes = withContext(Dispatchers.IO) {
                try {
                    it.body?.bytes() ?: ByteArray(0)
                } catch (e: IOException) {
                    throw GraphQlException.Transport(e)
                }
            }
            return Download(bytes, contentDispositionFilename(it.header("Content-Disposition")))
        }
    }

    /**
     * An image minted by `POST /api/upload`, for a mutation to point at. [url]
     * comes back host-relative (`/assets/images/…`); resolve it against the
     * site's origin before drawing it.
     */
    @Serializable
    class UploadedImage(val id: String, val url: String? = null, val thumbhash: String? = null)

    /**
     * `POST upload` beside this client's GraphQL endpoint (a preview build's
     * `?debug=` routing included) — the multipart upload the web's image wells
     * send — with the session's Bearer, renewed once on a 401 as [execute]
     * does. Nothing is attached: the upload only mints an image a mutation can
     * then reference. The server takes JPEG, PNG or WebP up to 5 MB. The
     * counterpart to Swift's `GraphQLClient.uploadImage(_:contentType:)`.
     */
    suspend fun uploadImage(bytes: ByteArray, contentType: String = imageContentType(bytes)): UploadedImage {
        val home = endpoint.toHttpUrl()
        val target = home.newBuilder()
            .removePathSegment(home.pathSize - 1)
            .addPathSegment("upload")
            .build()
        val extension = when (contentType) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }

        suspend fun post(token: String?): Response = httpClient.newCall(
            Request.Builder()
                .url(target)
                .header("Accept", "application/json")
                .apply { if (token != null) header("Authorization", "Bearer $token") }
                .post(
                    MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart("file", "image.$extension", bytes.toRequestBody(contentType.toMediaType()))
                        .build(),
                )
                .build(),
        ).await()

        val token = tokenProvider()
        var response = post(token)
        if (response.code == 401 && token != null && tokenRefresher != null) {
            response.close()
            val renewed = tokenRefresher.invoke(token) ?: throw GraphQlException.Unauthorized
            response = post(renewed)
        }
        response.use {
            val payload = withContext(Dispatchers.IO) {
                try {
                    it.body?.string().orEmpty()
                } catch (e: IOException) {
                    throw GraphQlException.Transport(e)
                }
            }
            when {
                it.code == 401 -> throw GraphQlException.Unauthorized
                !it.isSuccessful -> throw GraphQlException.HttpStatus(it.code, payload)
            }
            return try {
                json.decodeFromString(UploadedImage.serializer(), payload)
            } catch (e: Exception) {
                throw GraphQlException.Decoding(e.message ?: "Failed to decode the upload")
            }
        }
    }

    private suspend fun send(body: String, token: String?): Response {
        val request = Request.Builder()
            .url(endpoint)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .post(body.toRequestBody(JSON_MEDIA))
            .build()

        return httpClient.newCall(request).await()
    }

    internal companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        /** PNG when the bytes say so, else JPEG — what the apps' crops and downscales encode. */
        fun imageContentType(bytes: ByteArray): String =
            if (bytes.size >= 4 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte()) "image/png" else "image/jpeg"

        /**
         * `attachment; filename="sales-2026-10-19.csv"` → `sales-2026-10-19.csv`; a
         * bare or quoted value, path parts (`/` or `\`) dropped. The one sanitiser a
         * download's name goes through, the same rule as Swift's
         * `GraphQLClient.attachmentFilename`; callers use [Download.filename] as is.
         */
        fun contentDispositionFilename(header: String?): String? {
            val match = Regex("""filename\s*=\s*(?:"([^"]*)"|([^;\s]+))""", RegexOption.IGNORE_CASE).find(header ?: return null)
                ?: return null
            val name = (match.groupValues[1].ifEmpty { match.groupValues[2] }).substringAfterLast('/').substringAfterLast('\\').trim()
            return name.takeIf { it.isNotEmpty() && it != "." && it != ".." }
        }
    }
}

/** Reified convenience: `client.execute<MyVars, MyData>(name, doc, vars)`. */
suspend inline fun <reified V, reified D> GraphQlClient.execute(
    operationName: String,
    document: String,
    variables: V,
    credential: GraphQlClient.Credential = GraphQlClient.Credential.Session,
    allowPartialData: Boolean = false,
    cacheResponse: Boolean = false,
): D = execute(operationName, document, variables, serializer(), serializer(), credential, allowPartialData, cacheResponse)

/** Reified convenience for [GraphQlClient.cached]. */
inline fun <reified V, reified D> GraphQlClient.cached(
    operationName: String,
    variables: V,
    maxAgeMillis: Long = GraphQlResponseCache.DEFAULT_MAX_AGE_MILLIS,
): D? = cached(operationName, variables, serializer(), serializer<D>(), maxAgeMillis)

private suspend fun Call.await(): Response = withContext(Dispatchers.IO) {
    suspendCancellableCoroutine { cont ->
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isCancelled) return
                cont.resumeWithException(GraphQlException.Transport(e))
            }

            override fun onResponse(call: Call, response: Response) {
                cont.resume(response)
            }
        })
        cont.invokeOnCancellation { runCatching { cancel() } }
    }
}
