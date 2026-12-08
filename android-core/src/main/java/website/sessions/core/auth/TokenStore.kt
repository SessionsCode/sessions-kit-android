package website.sessions.core.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Where the signed-in [AuthSession] is kept; [TokenStore] on a device. */
interface SessionStore {
    suspend fun current(): AuthSession?
    suspend fun save(session: AuthSession)
    suspend fun clear()

    /**
     * Signed-out tokens whose server sign-out never got through — the device
     * was offline — so the server would still renew them. Kept apart from the
     * session, so a new sign-in doesn't overwrite them, until
     * [AuthClient.settleOwedSignOuts] ends them.
     */
    suspend fun owedSignOuts(): List<String>
    suspend fun setOwedSignOuts(tokens: List<String>)
}

/**
 * Secure, app-private store for the [AuthSession], backed by
 * [EncryptedSharedPreferences]. This is the Android counterpart to the iOS
 * Keychain `TokenStore`.
 *
 * Note: iOS shares a keychain access group between the white-label and business
 * apps so a single sign-in covers both. Android has no equivalent zero-config
 * shared store across separate packages; cross-app SSO would need a signed
 * `ContentProvider` or an account-manager authenticator and is tracked as a
 * follow-up. Within this app the session is the single source of truth.
 */
class TokenStore(
    private val json: Json,
    /**
     * The encrypted preferences file. Each app keeps the one default; Sessions
     * Kit names one per business and environment, so a host app that shows two
     * businesses keeps a session for each.
     */
    private val prefsName: String,
    /** Opens [prefsName]: encrypted on a device ([encrypted]); a test passes plain ones. */
    private val open: (name: String) -> SharedPreferences,
) : SessionStore {
    constructor(context: Context, json: Json, prefsName: String = PREFS_NAME) :
        this(json, prefsName, { name -> encrypted(context.applicationContext, name) })

    private val mutex = Mutex()
    private var cached: AuthSession? = null
    private var loaded = false

    private val prefs: SharedPreferences by lazy { open(prefsName) }

    override suspend fun current(): AuthSession? = mutex.withLock {
        if (!loaded) {
            cached = withContext(Dispatchers.IO) {
                prefs.getString(KEY_SESSION, null)?.let {
                    runCatching { json.decodeFromString<AuthSession>(it) }.getOrNull()
                }
            }
            loaded = true
        }
        cached
    }

    override suspend fun save(session: AuthSession) = mutex.withLock {
        cached = session
        loaded = true
        withContext(Dispatchers.IO) {
            prefs.edit().putString(KEY_SESSION, json.encodeToString(AuthSession.serializer(), session)).commit()
        }
        Unit
    }

    override suspend fun clear() = mutex.withLock {
        cached = null
        loaded = true
        withContext(Dispatchers.IO) { prefs.edit().remove(KEY_SESSION).commit() }
        Unit
    }

    override suspend fun owedSignOuts(): List<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            prefs.getString(KEY_OWED_SIGN_OUTS, null)?.let {
                runCatching { json.decodeFromString(ListSerializer(String.serializer()), it) }.getOrNull()
            }.orEmpty()
        }
    }

    override suspend fun setOwedSignOuts(tokens: List<String>) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val edit = prefs.edit()
            if (tokens.isEmpty()) edit.remove(KEY_OWED_SIGN_OUTS) else edit.putString(KEY_OWED_SIGN_OUTS, json.encodeToString(ListSerializer(String.serializer()), tokens))
            edit.commit()
        }
        Unit
    }

    private companion object {
        fun encrypted(context: Context, name: String): SharedPreferences {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            return EncryptedSharedPreferences.create(
                context,
                name,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }

        const val PREFS_NAME = "sessions_auth"
        const val KEY_SESSION = "authSession"
        const val KEY_OWED_SIGN_OUTS = "owedSignOuts"
    }
}
