package website.sessions.core.auth

import android.content.Context
import website.sessions.core.BuildConfig
import website.sessions.core.env.DebugLaunch
import website.sessions.core.util.rethrowIfCancellation
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import androidx.credentials.SignalUnknownCredentialRequest
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Raised when the user dismisses the system passkey sheet. */
class PasskeyCancelled : Exception("Passkey sign-in cancelled")

/** The device has no passkey for this site, so the system sheet had nothing to offer. */
class PasskeyNoCredential : Exception("No passkey available")

/**
 * Bridges the server's WebAuthn request options to the platform via
 * [CredentialManager] and returns the authenticator response JSON to hand back
 * to `finishPasskeySignIn`. The Android counterpart to the iOS
 * `PasskeyCoordinator` (ASAuthorization).
 */
class PasskeyCoordinator(context: Context) {
    private val credentialManager = CredentialManager.create(context)

    /** The platform half of a sign-in flow, anchored to [activityContext]. */
    fun authenticator(activityContext: Context): PasskeyAuthenticator = object : PasskeyAuthenticator {
        override suspend fun assert(requestJson: String) = signIn(activityContext, requestJson)
        override suspend fun register(optionsJson: String) = create(activityContext, optionsJson)
        override suspend fun signalUnknownCredential(rpId: String, credentialId: String) =
            this@PasskeyCoordinator.signalUnknownCredential(rpId, credentialId)
    }

    /**
     * Makes a passkey from the server's creation options (`startSignUpPasskey`,
     * `startPasskeyCreate`) and returns the `registrationResponseJson` to hand
     * back to the matching finish.
     *
     * @throws PasskeyCancelled when the viewer dismisses the system sheet.
     */
    suspend fun create(context: Context, optionsJson: String): String {
        try {
            val response = credentialManager.createCredential(context, CreatePublicKeyCredentialRequest(optionsJson))
            return (response as? CreatePublicKeyCredentialResponse)?.registrationResponseJson
                ?: throw IllegalStateException("Unexpected credential type")
        } catch (e: CreateCredentialCancellationException) {
            throw PasskeyCancelled()
        }
    }

    /**
     * Tells the device's passkey provider that the server no longer knows
     * [credentialId] (the account or the passkey was deleted), so it stops
     * offering it. Best effort: a provider that can't take signals is fine.
     */
    suspend fun signalUnknownCredential(rpId: String, credentialId: String) {
        val request = buildJsonObject {
            put("rpId", rpId)
            put("credentialId", credentialId)
        }
        runCatching { credentialManager.signalCredentialState(SignalUnknownCredentialRequest(request.toString())) }
            .onFailure { it.rethrowIfCancellation() }
    }

    /**
     * @param context an Activity context — the system UI is anchored to it.
     * @param requestJson the `options` string from `startPasskeySignIn`.
     * @return the `authenticationResponseJson` to pass to `finishPasskeySignIn`.
     */
    suspend fun signIn(context: Context, requestJson: String): String {
        if (BuildConfig.DEBUG) {
            when (DebugLaunch.simulatedPasskeyFailure) {
                "none" -> throw PasskeyNoCredential()
                "failed" -> throw IllegalStateException("Simulated passkey failure")
            }
        }
        val request = GetCredentialRequest(
            listOf(GetPublicKeyCredentialOption(requestJson = requestJson)),
        )
        try {
            val result = credentialManager.getCredential(context, request)
            val credential = result.credential as? PublicKeyCredential
                ?: throw IllegalStateException("Unexpected credential type")
            return credential.authenticationResponseJson
        } catch (e: GetCredentialCancellationException) {
            throw PasskeyCancelled()
        } catch (e: NoCredentialException) {
            throw PasskeyNoCredential()
        }
    }
}

/**
 * The platform's passkey ceremonies, as a sign-in flow uses them: a seam so
 * [SignInFlow] runs without an Activity in tests.
 */
interface PasskeyAuthenticator {
    /** Returns the `authenticationResponseJson`; throws [PasskeyCancelled] or [PasskeyNoCredential]. */
    suspend fun assert(requestJson: String): String

    /** Returns the `registrationResponseJson`; throws [PasskeyCancelled]. */
    suspend fun register(optionsJson: String): String

    /** Best effort: the server has no account for this passkey any more. */
    suspend fun signalUnknownCredential(rpId: String, credentialId: String)
}

/** The passkey a Credential Manager response carries, as `finishPasskeySignIn` takes it. */
fun GetCredentialResponse.passkeyResponseJson(): String? =
    (credential as? PublicKeyCredential)?.authenticationResponseJson
