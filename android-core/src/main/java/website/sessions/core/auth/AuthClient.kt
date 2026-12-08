package website.sessions.core.auth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.GraphQlException
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.model.Id
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.util.suspendRunCatching

/** Thrown when an auth mutation returns field/validation errors. */
class AuthException(val errors: List<OperationError>) :
    Exception(errors.firstOrNull()?.message ?: "Sign-in failed")

/**
 * Sign-in orchestration over the public auth mutations, mirroring
 * `SessionsAuth.AuthClient`. On success the resolved [AuthSession] is persisted
 * to the [SessionStore].
 *
 * A session token is accepted for 15 minutes; [token] renews it shortly before
 * that, and [refreshSession] after the server refuses one that lapsed anyway.
 */
class AuthClient(
    private val client: GraphQlClient,
    private val tokens: SessionStore,
    private val now: () -> Long = System::currentTimeMillis,
) : SignInBackend {
    suspend fun current(): AuthSession? = tokens.current()

    /** Request a magic code by email; returns any validation errors. */
    override suspend fun requestMagicCode(email: String): List<OperationError> {
        val data: RequestCodeData = client.execute(
            "RequestAuthCode", REQUEST_CODE, RequestCodeVars(email),
        )
        return data.signIn.errors
    }

    /** Redeem an emailed code, persisting and returning the session. */
    suspend fun redeemMagicCode(email: String, code: String): AuthSession = redeemCode(email, code, passkey = null).session

    /**
     * Redeem an emailed code, persisting the session. [passkey] is a
     * [finishSignUpPasskey] token: a passkey made while the code was on its
     * way, which the server attaches only when the code is for the same
     * address. The result says whether the account now has a passkey, so a
     * code sign-in can offer to add one.
     */
    override suspend fun redeemCode(email: String, code: String, passkey: String?): CodeSignIn {
        val data: RedeemData = client.execute(
            "RedeemAuthCode", REDEEM_CODE, RedeemVars(email, code, passkey),
        )
        val payload = data.redeemAuthCode
        val session = finalize(payload.token, payload.user?.id, payload.errors)
        return CodeSignIn(session, payload.hasPasskey)
    }

    /**
     * Ask for a new account: the server emails a code to confirm [email], and
     * answers the same whether or not the address already has an account. Use
     * this rather than [requestMagicCode] for a new address, which gets no code.
     */
    override suspend fun createAccount(email: String, name: String?): List<OperationError> {
        val data: CreateAccountData = client.execute(
            "CreateAccount", CREATE_ACCOUNT, CreateAccountVars(email, name),
        )
        return data.createAccount.errors
    }

    /**
     * Begin a passkey for an account being created by email, before the
     * address is confirmed. No session and no cookie: the challenge lives in
     * the returned token.
     */
    override suspend fun startSignUpPasskey(email: String, name: String?): SignUpPasskeyChallenge {
        val data: StartSignUpPasskeyData = client.execute(
            "StartSignUpPasskey", START_SIGN_UP_PASSKEY, StartSignUpPasskeyVars(email, name),
            credential = GraphQlClient.Credential.None,
        )
        val payload = data.startSignUpPasskey
        if (payload.errors.isNotEmpty()) throw AuthException(payload.errors)
        val options = payload.options
        val token = payload.token
        if (options == null || token == null) {
            throw AuthException(listOf(OperationError(message = "No passkey challenge returned")))
        }
        return SignUpPasskeyChallenge(options, token)
    }

    /**
     * Verify the registration response for [startSignUpPasskey]'s [token];
     * returns the sealed passkey to pass to [redeemCode] with the code.
     */
    override suspend fun finishSignUpPasskey(token: String, credential: String): String {
        val data: FinishSignUpPasskeyData = client.execute(
            "FinishSignUpPasskey", FINISH_SIGN_UP_PASSKEY, FinishSignUpPasskeyVars(token, credential),
            credential = GraphQlClient.Credential.None,
        )
        val payload = data.finishSignUpPasskey
        if (payload.errors.isNotEmpty()) throw AuthException(payload.errors)
        return payload.token ?: throw AuthException(listOf(OperationError(message = "No passkey returned")))
    }

    /**
     * Begin a passkey sign-in on a client of its own, so two can be in flight
     * at once — the email field's autofill keeps one armed while the
     * "Use passkey" button runs another — and each finishes against the
     * challenge cookie it was given.
     */
    override suspend fun beginPasskeySignIn(email: String?): PasskeySignInCeremony {
        val ceremony = client.passkeyCeremonyClient()
        val data: StartPasskeyData = ceremony.execute(
            "StartPasskeySignIn", START_PASSKEY, StartPasskeyVars(email),
        )
        if (data.startPasskeySignIn.errors.isNotEmpty()) throw AuthException(data.startPasskeySignIn.errors)
        val requestOptions = data.startPasskeySignIn.options
            ?: throw AuthException(listOf(OperationError(message = "No passkey challenge returned")))
        return object : PasskeySignInCeremony {
            override val options = requestOptions
            override suspend fun finish(credential: String): AuthSession = finishPasskeySignIn(ceremony, credential)
        }
    }

    /**
     * Begin adding a passkey to the signed-in account (`startPasskeyCreate`),
     * on a ceremony client so the challenge cookie comes back on the finish.
     */
    override suspend fun beginPasskeyCreate(): PasskeyCreateCeremony {
        val ceremony = client.passkeyCeremonyClient()
        val data: StartPasskeyCreateData = ceremony.execute(
            "StartPasskeyCreate", START_PASSKEY_CREATE, NoVars(),
        )
        if (data.startPasskeyCreate.errors.isNotEmpty()) throw AuthException(data.startPasskeyCreate.errors)
        val creationOptions = data.startPasskeyCreate.options
            ?: throw AuthException(listOf(OperationError(message = "No passkey options returned")))
        return object : PasskeyCreateCeremony {
            override val options = creationOptions
            override suspend fun finish(credential: String, name: String?) {
                val finish: FinishPasskeyCreateData = ceremony.execute(
                    "FinishPasskeyCreate", FINISH_PASSKEY_CREATE, FinishPasskeyCreateVars(credential, name),
                )
                if (finish.finishPasskeyCreate.errors.isNotEmpty()) throw AuthException(finish.finishPasskeyCreate.errors)
            }
        }
    }

    /**
     * Debug builds only: redeems a sign-in link token (the
     * part after `/auth/sign-in/redeem/`) for a session, the way following
     * the link signs a browser in. See `DebugLaunch`.
     */
    suspend fun redeemAgentSandboxSignInLink(token: String): AuthSession {
        check(website.sessions.core.BuildConfig.DEBUG)
        val data: RedeemLinkData = client.execute(
            "RedeemAgentSandboxSignInLink", REDEEM_SANDBOX_LINK, RedeemLinkVars(token),
        )
        val payload = data.redeemAgentSandboxSignInLink
        return finalize(payload.token, payload.user?.id, payload.errors)
    }

    /**
     * The client the passkey sign-in in progress runs through, from its start
     * call to its finish: the server's challenge cookie lives only in it (see
     * [GraphQlClient.passkeyCeremonyClient]). One at a time: a second start
     * replaces the first, whose finish then fails closed.
     */
    @Volatile private var passkeyCeremony: GraphQlClient? = null

    /**
     * Begin a passkey ceremony; returns the WebAuthn request options JSON,
     * whose `rpId` (the server's root domain) Credential Manager signs for.
     */
    suspend fun startPasskeySignIn(email: String?): String {
        val ceremony = client.passkeyCeremonyClient()
        passkeyCeremony = ceremony
        val data: StartPasskeyData = ceremony.execute(
            "StartPasskeySignIn", START_PASSKEY, StartPasskeyVars(email),
        )
        if (data.startPasskeySignIn.errors.isNotEmpty()) throw AuthException(data.startPasskeySignIn.errors)
        return data.startPasskeySignIn.options
            ?: throw AuthException(listOf(OperationError(message = "No passkey challenge returned")))
    }

    /**
     * Finish the passkey ceremony [startPasskeySignIn] began, with the platform
     * credential response JSON, on the same client so the server reads back
     * the challenge it issued.
     */
    suspend fun finishPasskeySignIn(credential: String): AuthSession {
        val ceremony = passkeyCeremony ?: client.passkeyCeremonyClient()
        passkeyCeremony = null
        return finishPasskeySignIn(ceremony, credential)
    }

    private suspend fun finishPasskeySignIn(ceremony: GraphQlClient, credential: String): AuthSession {
        val data: FinishPasskeyData = ceremony.execute(
            "FinishPasskeySignIn", FINISH_PASSKEY, FinishPasskeyVars(credential),
        )
        return finalize(data.finishPasskeySignIn.token, data.finishPasskeySignIn.user?.id, data.finishPasskeySignIn.errors)
    }

    private val refreshing = Mutex()

    /**
     * Called when a host-owned session ([AuthSession.hostOwned]) is forgotten
     * because it lapsed or was refused, so whoever shows the viewer shows them
     * signed out.
     */
    @Volatile var onHostSessionForgotten: (() -> Unit)? = null

    /**
     * Keeps a Sessions token the host already holds — Sessions Kit's
     * `setAuthToken`, the embeds' `auth` attribute — as a HOST-OWNED session:
     * sent as it is and never renewed (a token renews once, so renewing would
     * burn the host's copy and sign the person out everywhere). When it
     * lapses or a request is refused it is forgotten here and the host hands
     * in a fresh one. Handing in the token already held changes nothing and
     * returns null; otherwise the kept session. The user comes from the
     * token's `sub` claim; no server call is made.
     */
    suspend fun adoptToken(token: String): AuthSession? {
        val userId = SessionToken.subject(token)
            ?: throw AuthException(listOf(OperationError(message = "Not a Sessions session token")))
        val session = AuthSession(token = token, userId = Id(userId), hostOwned = true)
        refreshing.withLock {
            val current = tokens.current()
            if (current?.token == token) return null
            // Another viewer's kept answers go before anything draws them.
            if (current != null) client.clearResponseCache()
            tokens.save(session)
        }
        client.primeResponseCache()
        return session
    }

    /**
     * Forgets the session on this device only — the token and every kept
     * answer — with no call to the server: Sessions Kit's `setAuthToken(null)`
     * and the sign-out of a host-owned session, whose lifetime is the host's.
     */
    suspend fun forgetLocally() {
        refreshing.withLock {
            tokens.clear()
            client.clearResponseCache()
        }
    }

    /**
     * The token to send, renewed first when it's within a minute of its
     * `exp` — the [GraphQlClient]'s `tokenProvider`. Renewing ahead saves every
     * request that would otherwise lapse together a 401 and a resend. If the
     * renewal can't reach the server the current token is sent as it is, and a
     * 401 renews it again.
     */
    suspend fun token(): String? {
        val current = tokens.current() ?: return null
        val expiresAt = SessionToken.expiresAtMillis(current.token)
        if (current.hostOwned) {
            // Never renewed: past its `exp` it is forgotten, and the host hands in a fresh one.
            if (expiresAt != null && expiresAt <= now()) {
                forgetHostSession(current.token)
                return null
            }
            return current.token
        }
        if (expiresAt == null || expiresAt - now() > RENEW_AHEAD_MILLIS) return current.token
        return try {
            // Refused (`null`): still send the lapsed token, so the server
            // answers 401 and the request fails Unauthorized. Sending nothing
            // would run it as a signed-out guest instead.
            refreshSession(current.token) ?: current.token
        } catch (e: GraphQlException.Transport) {
            current.token
        }
    }

    /**
     * Exchanges [rejected] — a token that lapsed or is about to — for a fresh
     * one, persists it, and returns it; also the [GraphQlClient]'s
     * `tokenRefresher` on a 401. One refresh at a time: requests that lapsed
     * together wait here, then reuse the token the first one got instead of
     * each presenting the old one again (a token renews once; past a
     * one-minute grace, presenting it again signs the session out everywhere).
     *
     * Returns `null` and forgets the session when the server refuses it —
     * signed out, revoked, or unused for 30 days. A network failure throws and
     * keeps the token.
     */
    suspend fun refreshSession(rejected: String): String? = refreshing.withLock {
        val current = tokens.current() ?: return@withLock null
        if (current.token != rejected) return@withLock current.token
        if (current.hostOwned) {
            // Refused: forgotten here, never renewed and never ended on the server.
            tokens.clear()
            client.clearResponseCache()
            onHostSessionForgotten?.invoke()
            return@withLock null
        }

        val renewed = renewRetryingOnce(rejected)

        // A sign-in may have landed while the renewal was out; it wins over
        // the session renewed here.
        val latest = tokens.current()
        if (latest?.token != rejected) return@withLock latest?.token

        if (renewed == null) {
            tokens.clear()
            // The session is over: nothing of the account stays to draw.
            client.clearResponseCache()
            return@withLock null
        }
        tokens.save(current.copy(token = renewed))
        renewed
    }

    private suspend fun forgetHostSession(token: String) {
        val forgot = refreshing.withLock {
            if (tokens.current()?.token != token) return@withLock false
            tokens.clear()
            client.clearResponseCache()
            true
        }
        if (forgot) onHostSessionForgotten?.invoke()
    }

    /**
     * A renewal whose response is lost may still have rotated the session, so
     * the token this app holds is now its *previous* generation — accepted for
     * one minute, then treated as stolen. Trying again straight away lands
     * inside that minute and gets the renewal back; leaving it to the next 401
     * risks signing the viewer out everywhere.
     */
    private suspend fun renewRetryingOnce(token: String): String? = try {
        renew(token)
    } catch (e: GraphQlException.Transport) {
        renew(token)
    }

    /**
     * Forgets the session here, then ends it on the server. A token that's
     * only deleted locally stays renewable for 30 days, so a copy of it would
     * outlive the sign-out. The token is kept as a sign-out owed
     * ([SessionStore.owedSignOuts]) until the server ends it, so a sign-out
     * made offline — or cut off part way — is ended by [settleOwedSignOuts]
     * once the server can be reached.
     */
    suspend fun signOut() {
        // A host-owned session is the host's to end: forgotten here only.
        if (tokens.current()?.hostOwned == true) {
            forgetLocally()
            return
        }
        // Under the refresh lock, so a renewal already in flight lands first
        // and is the token revoked — not saved back after the clear.
        val session = refreshing.withLock {
            tokens.current()?.also { session ->
                tokens.clear()
                client.clearResponseCache()
                suspendRunCatching {
                    val owed = tokens.owedSignOuts().toMutableList()
                    if (session.token !in owed) owed += session.token
                    tokens.setOwedSignOuts(owed.takeLast(OWED_SIGN_OUT_LIMIT))
                }
            }
        } ?: return

        val ending = end(session.token)
        suspendRunCatching { updateOwedSignOuts { record(ending, session.token, it) } }
        // Reached the server, so any earlier offline sign-out can be settled
        // now too.
        if (ending == Ending.Ended) settleOwedSignOuts()
    }

    // The owed sign-out logic below is also in ScoreKeep's `SessionsAuth.kt`, and in
    // the iOS core's `SessionRenewal`: change them together.
    private val settling = Mutex()

    /**
     * Ends on the server every sign-out that couldn't reach it before — the
     * apps call this at launch, and a sign-out that gets through does too.
     * Each owed token is forgotten once the server ends it or refuses it as
     * already over; one that still can't reach the server stays owed, along
     * with the rest, for the next try.
     */
    suspend fun settleOwedSignOuts() {
        // One at a time, so a second call doesn't revoke the same tokens.
        if (!settling.tryLock()) return
        try {
            val owed = suspendRunCatching { tokens.owedSignOuts() }.getOrNull().orEmpty()
            if (owed.isEmpty()) return
            val endings = mutableListOf<Pair<String, Ending>>()
            for (token in owed) {
                val ending = end(token)
                endings += token to ending
                // Offline again: leave the rest for the next try.
                if (ending is Ending.Owed && ending.offline) break
            }
            suspendRunCatching {
                updateOwedSignOuts { list -> endings.forEach { (token, ending) -> record(ending, token, list) } }
            }
        } finally {
            settling.unlock()
        }
    }

    /** Updates the owed sign-outs with how ending [token] went. */
    private fun record(ending: Ending, token: String, owed: MutableList<String>) {
        when {
            ending == Ending.Ended -> owed.removeAll { it == token }
            ending is Ending.Owed && ending.token != token -> {
                // A renewal got through and rotated the session: [token] is
                // spent, and it's the renewal that still needs ending.
                owed.removeAll { it == token }
                if (ending.token !in owed) owed += ending.token
            }
            else -> if (token !in owed) owed += token
        }
    }

    /**
     * Edits the owed sign-outs under the refresh lock, so a sign-out and a
     * settle finishing together don't each write over the other's change.
     */
    private suspend fun updateOwedSignOuts(change: (MutableList<String>) -> Unit) = refreshing.withLock {
        val owed = tokens.owedSignOuts().toMutableList()
        change(owed)
        tokens.setOwedSignOuts(owed.takeLast(OWED_SIGN_OUT_LIMIT))
    }

    private sealed interface Ending {
        /**
         * Signed out on the server, or the server refused to renew it: the
         * session is over.
         */
        data object Ended : Ending

        /**
         * Anything else — offline, a server error, an answer that isn't the
         * server's (a captive portal, an edge challenge). [token] still needs
         * ending; [offline] when the server couldn't be reached at all.
         */
        data class Owed(val token: String, val offline: Boolean) : Ending
    }

    /**
     * Signs [token]'s session out on the server. Only a sign-out the server
     * confirms, or a renewal it refuses, ends a session; every other outcome
     * leaves it owed, since forgetting a token the server still accepts is the
     * one thing this mustn't do.
     */
    private suspend fun end(token: String): Ending {
        try {
            revoke(token)
            return Ending.Ended
        } catch (e: GraphQlException.Unauthorized) {
            // Lapsed: the server only reads a token it still accepts, so renew
            // it once and sign out the renewal. Refused means the session is
            // already over.
            val renewed = try {
                renewRetryingOnce(token)
            } catch (e: Exception) {
                return Ending.Owed(token, isOffline(e))
            }
            if (renewed == null) return Ending.Ended
            return try {
                revoke(renewed)
                Ending.Ended
            } catch (e: Exception) {
                Ending.Owed(renewed, isOffline(e))
            }
        } catch (e: Exception) {
            return Ending.Owed(token, isOffline(e))
        }
    }

    private suspend fun renew(token: String): String? {
        val data: RefreshData = client.execute(
            "RefreshSession", REFRESH_SESSION, RefreshVars(token),
            credential = GraphQlClient.Credential.None,
        )
        return data.refreshSession.token
    }

    /**
     * Throws unless the server confirms the sign-out: a payload error leaves
     * the token owed rather than forgotten.
     */
    private suspend fun revoke(token: String) {
        val data = client.execute<NoVars, SignOutData>(
            "SignOut", SIGN_OUT, NoVars(),
            credential = GraphQlClient.Credential.Token(token),
        )
        if (data.signOut.errors.isNotEmpty()) throw AuthException(data.signOut.errors)
    }

    private suspend fun finalize(token: String?, userId: Id?, errors: List<OperationError>): AuthSession {
        if (errors.isNotEmpty()) throw AuthException(errors)
        if (token == null || userId == null) {
            throw AuthException(listOf(OperationError(message = "Sign-in did not return a session")))
        }
        val session = AuthSession(token = token, userId = userId)
        tokens.save(session)
        // Another account's kept answers go before anything draws them.
        client.primeResponseCache()
        return session
    }

    // region Operation payloads
    @Serializable private data class RequestCodeVars(val email: String)
    @Serializable private data class RequestCodeData(val signIn: ErrorsPayload)

    @Serializable private data class RedeemVars(val email: String, val code: String, val passkey: String? = null)
    @Serializable private data class RedeemData(val redeemAuthCode: TokenPayload)

    @Serializable private data class CreateAccountVars(val email: String, val name: String?)
    @Serializable private data class CreateAccountData(val createAccount: ErrorsPayload)

    @Serializable private data class StartSignUpPasskeyVars(val email: String, val name: String?)
    @Serializable private data class StartSignUpPasskeyData(val startSignUpPasskey: SignUpOptionsPayload)
    @Serializable private data class SignUpOptionsPayload(
        val options: String? = null,
        val token: String? = null,
        val errors: List<OperationError> = emptyList(),
    )

    @Serializable private data class FinishSignUpPasskeyVars(val token: String, val credential: String)
    @Serializable private data class FinishSignUpPasskeyData(val finishSignUpPasskey: SealedPasskeyPayload)
    @Serializable private data class SealedPasskeyPayload(
        val token: String? = null,
        val errors: List<OperationError> = emptyList(),
    )

    @Serializable private data class StartPasskeyCreateData(val startPasskeyCreate: OptionsPayload)
    @Serializable private data class FinishPasskeyCreateVars(val credential: String, val name: String?)
    @Serializable private data class FinishPasskeyCreateData(val finishPasskeyCreate: ErrorsPayload)

    @Serializable private data class RedeemLinkVars(val token: String)
    @Serializable private data class RedeemLinkData(val redeemAgentSandboxSignInLink: TokenPayload)

    @Serializable private data class StartPasskeyVars(val email: String?)
    @Serializable private data class StartPasskeyData(val startPasskeySignIn: OptionsPayload)

    @Serializable private data class FinishPasskeyVars(val credential: String)
    @Serializable private data class FinishPasskeyData(val finishPasskeySignIn: TokenPayload)

    @Serializable private data class RefreshVars(val token: String)
    @Serializable private data class RefreshData(val refreshSession: RefreshPayload)
    @Serializable private data class RefreshPayload(
        val token: String? = null,
        val errors: List<OperationError> = emptyList(),
    )

    @Serializable private class NoVars
    @Serializable private data class SignOutData(val signOut: ErrorsPayload)

    @Serializable private data class ErrorsPayload(val errors: List<OperationError> = emptyList())
    @Serializable private data class OptionsPayload(
        val options: String? = null,
        val errors: List<OperationError> = emptyList(),
    )
    @Serializable private data class TokenPayload(
        val token: String? = null,
        val user: UserRef? = null,
        /** `redeemAuthCode` only: whether the account has a passkey now. */
        val hasPasskey: Boolean? = null,
        val errors: List<OperationError> = emptyList(),
    )
    @Serializable private data class UserRef(val id: Id)
    // endregion

    private companion object {
        /** Renew this long before `exp`, inside the server's one-minute grace. */
        const val RENEW_AHEAD_MILLIS = 60_000L

        /** Most owed sign-outs kept; past it, the oldest lapse on their own. */
        const val OWED_SIGN_OUT_LIMIT = 10

        /**
         * The server couldn't be reached at all, so the rest of the owed
         * sign-outs wouldn't reach it either. Cancellation is rethrown.
         */
        fun isOffline(e: Exception): Boolean {
            e.rethrowIfCancellation()
            return e is GraphQlException.Transport
        }

        val REQUEST_CODE = """
            mutation RequestAuthCode(${'$'}email: String!) {
              signIn(email: ${'$'}email) { errors { field message } }
            }
        """

        val REDEEM_CODE = """
            mutation RedeemAuthCode(${'$'}email: String!, ${'$'}code: String!, ${'$'}passkey: String) {
              redeemAuthCode(email: ${'$'}email, code: ${'$'}code, passkey: ${'$'}passkey) {
                token
                user { id }
                hasPasskey
                errors { field message }
              }
            }
        """

        val CREATE_ACCOUNT = """
            mutation CreateAccount(${'$'}email: String!, ${'$'}name: String) {
              createAccount(email: ${'$'}email, name: ${'$'}name) { errors { field message } }
            }
        """

        val START_SIGN_UP_PASSKEY = """
            mutation StartSignUpPasskey(${'$'}email: String!, ${'$'}name: String) {
              startSignUpPasskey(email: ${'$'}email, name: ${'$'}name) {
                options
                token
                errors { field message }
              }
            }
        """

        val FINISH_SIGN_UP_PASSKEY = """
            mutation FinishSignUpPasskey(${'$'}token: String!, ${'$'}credential: String!) {
              finishSignUpPasskey(token: ${'$'}token, credential: ${'$'}credential) {
                token
                errors { field message }
              }
            }
        """

        val START_PASSKEY_CREATE = """
            mutation StartPasskeyCreate {
              startPasskeyCreate {
                options
                errors { field message }
              }
            }
        """

        val FINISH_PASSKEY_CREATE = """
            mutation FinishPasskeyCreate(${'$'}credential: String!, ${'$'}name: String) {
              finishPasskeyCreate(credential: ${'$'}credential, name: ${'$'}name) {
                passkey { id }
                errors { field message }
              }
            }
        """

        val REDEEM_SANDBOX_LINK = """
            mutation RedeemAgentSandboxSignInLink(${'$'}token: String!) {
              redeemAgentSandboxSignInLink(token: ${'$'}token) {
                token
                user { id }
                errors { field message }
              }
            }
        """

        val START_PASSKEY = """
            mutation StartPasskeySignIn(${'$'}email: String) {
              startPasskeySignIn(email: ${'$'}email) {
                options
                errors { field message }
              }
            }
        """

        val REFRESH_SESSION = """
            mutation RefreshSession(${'$'}token: String!) {
              refreshSession(token: ${'$'}token) {
                token
                errors { field message }
              }
            }
        """

        val SIGN_OUT = """
            mutation SignOut {
              signOut { errors { message } }
            }
        """

        val FINISH_PASSKEY = """
            mutation FinishPasskeySignIn(${'$'}credential: String!) {
              finishPasskeySignIn(credential: ${'$'}credential) {
                token
                user { id }
                errors { field message }
              }
            }
        """
    }
}
