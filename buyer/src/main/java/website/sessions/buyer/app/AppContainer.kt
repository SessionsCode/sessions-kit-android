package website.sessions.buyer.app

import website.sessions.core.design.SessionsImageLoader
import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.contextual
import okhttp3.OkHttpClient
import website.sessions.core.model.Id
import website.sessions.buyer.data.TeamIcon
import website.sessions.buyer.data.absoluteAssetUrl
import website.sessions.buyer.data.OkHttpWaitingRoomTransport
import website.sessions.core.auth.AuthClient
import website.sessions.core.push.PushConfig
import website.sessions.core.push.PushRegistrar
import website.sessions.buyer.data.AccountRepository
import website.sessions.buyer.data.KeepYourMembershipRepository
import website.sessions.core.auth.TokenStore
import website.sessions.buyer.core.env.AppEnvironment
import website.sessions.core.graphql.AcceptLanguageInterceptor
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.GraphQlResponseCache
import website.sessions.core.model.InstantIso8601Serializer
import website.sessions.buyer.data.AboutRepository
import website.sessions.buyer.data.AppointmentsRepository
import website.sessions.buyer.data.AttributionStore
import website.sessions.buyer.data.HomeBlocksRepository
import website.sessions.buyer.data.BookingManagementRepository
import website.sessions.buyer.data.LeaguesRepository
import website.sessions.buyer.data.ReviewsRepository
import website.sessions.buyer.data.SessionBookingRepository
import website.sessions.buyer.data.ChallengesRepository
import website.sessions.buyer.data.SessionsRepository
import website.sessions.buyer.data.BusinessIdentities
import website.sessions.buyer.data.BusinessIdentity
import website.sessions.buyer.data.BusinessPagePreviews
import website.sessions.buyer.data.ShowtimesRepository
import website.sessions.buyer.data.SpotHolderKeys
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * What the host decides: its Firebase project, whether it is a debug build,
 * and its version — the values only the app module's `BuildConfig` knows in
 * Blueprint and Go — and, for Sessions Kit inside a business's own app, the
 * few things that differ there ([passkeys], [storagePrefix]).
 */
data class BuyerBuild(
    val push: PushConfig,
    val isDebugBuild: Boolean,
    val appVersion: String,
    /**
     * The business a branded white-label build is made for
     * (the white-label build passes it as
     * `-Psessions.whiteLabel.handle`). Null in the plain Blueprint build and in
     * Sessions Go. When set, the app always opens this business and Settings
     * hides the business picker.
     */
    val pinnedBusinessHandle: String? = null,
    /**
     * Whether sign-in offers passkeys. Off in Sessions Kit: a business's own
     * app holds its signing identity, which the server's `rpId` can't
     * associate with (the white label's `webcredentials` rule).
     */
    val passkeys: Boolean = true,
    /**
     * Put in front of every preference file and cache directory the graph
     * keeps, so two graphs in one process (Sessions Kit's businesses) keep
     * their sessions and caches apart. Empty in the apps, whose files keep
     * their names.
     */
    val storagePrefix: String = "",
    /**
     * A white-label build's own business identity (name, mark, brand), base64
     * JSON baked in by `scripts/white-label/build.ts`, so even a first launch
     * opens in the business's colours ([BusinessIdentities]). Null elsewhere.
     */
    val bakedBusinessIdentity: String? = null,
) {
    /** [name] as this host's storage names it. */
    fun storageName(name: String): String = storagePrefix + name
}

/**
 * Manual dependency graph held by each buyer app's `Application`. Keeps wiring
 * explicit and compile-time checked without an annotation-processing DI
 * framework.
 *
 * [pinsBusiness] is the white label's shape: one business, chosen by handle,
 * whose chrome themes the whole app. Sessions Go pins none — it spans
 * businesses and loads each one's chrome as it opens it ([chromes]).
 */
class AppContainer(
    context: Context,
    val build: BuyerBuild,
    val environment: AppEnvironment = AppEnvironment.Production,
    val pinsBusiness: Boolean = true,
) {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule {
            contextual(Instant::class, InstantIso8601Serializer)
        }
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(AcceptLanguageInterceptor())
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val tokenStore = TokenStore(context, json, build.storageName("sessions_auth"))

    /**
     * The last answers the key screens loaded — home, the account, the
     * business's brand, who's signed in — so they draw at once on the next
     * visit and refresh behind it. Shared by every client below.
     */
    val responseCache = GraphQlResponseCache(java.io.File(context.cacheDir, build.storageName("graphql-responses")))

    /** The public API's root endpoint, for an app's own documents (Go's discovery). */
    val rootClient = GraphQlClient(
        endpoint = environment.rootGraphQlEndpoint,
        httpClient = httpClient,
        json = json,
        tokenProvider = { authClient.token() },
        tokenRefresher = { rejected -> authClient.refreshSession(rejected) },
        responseCache = responseCache,
        cacheScope = { authClient.current()?.userId?.raw },
    )

    /**
     * The buyer's marketing touches: every link that opens the app is offered
     * to [AttributionStore.capture], and each checkout below sends them back.
     */
    val attribution: AttributionStore = context.getSharedPreferences(build.storageName("sessions_attribution"), Context.MODE_PRIVATE).let { prefs ->
        AttributionStore(
            read = { prefs.getString(it, null) },
            write = { key, value -> prefs.edit().putString(key, value).apply() },
            remove = { prefs.edit().remove(it).apply() },
        )
    }

    /**
     * Each business's name, mark and brand as this device last saw it, kept
     * whoever is signed in and never expiring, so a business opens in its own
     * colours from the first frame. Every chrome load refreshes it.
     */
    val identities = BusinessIdentities(
        java.io.File(context.filesDir, build.storageName("business-identities")),
        baked = build.bakedBusinessIdentity,
    )

    /** Each business home's profile header as it last drew, for the next open's skeleton. */
    val pagePreviews = BusinessPagePreviews(java.io.File(context.cacheDir, build.storageName("business-page-previews")))

    val repository = SessionsRepository(
        rootClient,
        onChrome = { identities.save(BusinessIdentity.of(it)) },
    ) { attribution.input() }
    val challenges = ChallengesRepository(rootClient)
    val leagues = LeaguesRepository(rootClient, webOrigin = "https://${environment.host}") { attribution.input() }
    val appointments = AppointmentsRepository(rootClient) { attribution.input() }
    val showtimes = ShowtimesRepository(rootClient, webOrigin = "https://${environment.host}")
    val sessionBooking = SessionBookingRepository(
        rootClient,
        connectWaitingRoom = { url -> OkHttpWaitingRoomTransport(httpClient, url) },
        attribution = { attribution.input() },
    )
    val about = AboutRepository(rootClient)
    val reviews = ReviewsRepository(rootClient)
    /** A studio's move to Sessions: the member's Keep your membership step. */
    val keepYourMembership = KeepYourMembershipRepository(rootClient)

    /**
     * The home page blocks. Its lead-capture mutation is business-scoped on the
     * server, so it goes to the business's own `/@handle/api/graphql`.
     */
    val homeBlocks = HomeBlocksRepository(rootClient) { handle -> businessClient(handle) }

    /**
     * A client for one business's own `/@handle/api/graphql`, for what the server scopes to the
     * business a request names (a lead capture, the viewer's calendar feed there). Carries the
     * preview's `?debug=` as the root endpoint does.
     */
    private fun businessClient(handle: String) = GraphQlClient(
        endpoint = "https://${environment.host}/@${java.net.URLEncoder.encode(handle, "UTF-8")}/api/graphql" +
            (environment.previewToken?.let { "?debug=${java.net.URLEncoder.encode(it, "UTF-8")}" } ?: ""),
        httpClient = httpClient,
        json = json,
        tokenProvider = { authClient.token() },
        tokenRefresher = { rejected -> authClient.refreshSession(rejected) },
    )
    val bookingManagement = BookingManagementRepository(rootClient)
    val spotHolderKeys: SpotHolderKeys = context.getSharedPreferences(build.storageName("sessions_spot_holds"), Context.MODE_PRIVATE).let { prefs ->
        SpotHolderKeys(read = { prefs.getString(it, null) }, write = { key, value -> prefs.edit().putString(key, value).apply() })
    }
    val authClient: AuthClient = AuthClient(rootClient, tokenStore)

    val account = AccountRepository(rootClient) { handle -> businessClient(handle) }
    val push = PushRegistrar(
        context = context.applicationContext,
        client = rootClient,
        config = build.push,
        isDebugBuild = build.isDebugBuild,
        appVersion = build.appVersion,
    )

    /** Each business's chrome, loaded once per handle (Sessions Go). */
    val chromes = BusinessChromes(repository)

    /** Each business's location-switcher pick (per-location pages), shared across its screens. */
    val locationSelections = LocationSelections()

    /** The filter a business's Schedule opens on when its home page asks (an activity, an instructor). */
    val scheduleRequests = ScheduleRequests()

    /** The site's origin, for host-relative asset URLs. */
    val origin: String get() = "https://${environment.host}"

    init {
        // Staff photos and other uploads arrive host-relative; avatars resolve them here.
        SessionsImageLoader.assetOrigin = origin
    }

    /** `POST /api/upload` with the session — see [GraphQlClient.uploadImage]. */
    suspend fun uploadImage(bytes: ByteArray): GraphQlClient.UploadedImage = rootClient.uploadImage(bytes)

    /** Uploads a picked team icon, its URL made absolute for drawing. */
    suspend fun uploadTeamIcon(bytes: ByteArray): TeamIcon =
        uploadImage(bytes).let { TeamIcon(Id(it.id), it.url?.let { url -> absoluteAssetUrl(origin, url) }) }

    /**
     * A client for one passkey ceremony: the server keeps its challenge in a
     * cookie between start and finish, which the shared client never stores.
     */
    fun passkeyCeremonyClient() = rootClient.passkeyCeremonyClient()

    val session = AppSession(this, context)
}
