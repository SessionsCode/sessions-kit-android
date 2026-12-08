package website.sessions.core.auth

import kotlinx.serialization.Serializable
import website.sessions.core.model.Id

/**
 * Persisted auth state. The token is opaque to the client; [userId] lets the
 * UI short-circuit a `me` round-trip on cold start. Mirrors
 * `SessionsAuth.AuthSession`.
 */
@Serializable
data class AuthSession(
    val token: String,
    val userId: Id,
    val businessId: Id? = null,
    /**
     * Handed in by the host (Sessions Kit's `setAuthToken`), not signed in
     * here: never renewed — a token renews once, so renewing would burn the
     * host's copy — and forgotten locally, with no server call, when it
     * lapses, a request is refused, or the host or viewer signs out.
     */
    val hostOwned: Boolean = false,
)
