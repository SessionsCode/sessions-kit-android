package website.sessions.buyer.core.auth

import android.content.Context
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.publickeycredential.CreatePublicKeyCredentialDomException
import kotlinx.serialization.Serializable
import website.sessions.core.auth.PasskeyCancelled
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.execute
import website.sessions.buyer.data.AccountDocuments as Doc

/** The device already holds a passkey for this account (an excluded credential). */
class PasskeyAlreadyRegistered : Exception("Passkey already registered")

/** The server refused the ceremony, with its message. */
class PasskeyServerError(message: String) : Exception(message)

/**
 * Creates a passkey on the signed-in account: `startPasskeyCreate` for the
 * WebAuthn options, Credential Manager's registration sheet, then
 * `finishPasskeyCreate` — the web's `PasskeyCreationModel`. The Android
 * counterpart to `PasskeyRegistrar` on iOS.
 *
 * The server keeps the challenge in a cookie set on the start response and
 * read on finish. The app's client keeps no cookies, so [client] must be one
 * built for this ceremony alone ([GraphQlClient.passkeyCeremonyClient]).
 *
 * Credential Manager takes the server's options as they are, so the passkey is
 * made for the relying party the server names (its root domain) and reports
 * `android:apk-key-hash:<signing certificate>` as the origin, which the server
 * accepts for the certificates listed for this app in `ANDROID_APPS`
 * (the list `assetlinks.json` is generated from).
 */
class PasskeyCreator(context: Context, private val client: GraphQlClient) {
    private val credentialManager = CredentialManager.create(context)

    /** A credential the platform created, waiting on its name. */
    class Ceremony internal constructor(
        private val client: GraphQlClient,
        private val registrationJson: String,
    ) {
        /** Registers the credential under [name]; returns the name saved. */
        suspend fun finish(name: String): String? {
            val data: FinishData = client.execute(
                Doc.FINISH_PASSKEY_CREATE_NAME, Doc.FINISH_PASSKEY_CREATE, FinishVars(registrationJson, name),
            )
            data.finishPasskeyCreate.errors.firstOrNull()?.let { throw PasskeyServerError(it.message) }
            return data.finishPasskeyCreate.passkey?.name
        }
    }

    /**
     * @param context an Activity context — the system sheet is anchored to it.
     * @throws PasskeyCancelled when the viewer dismisses the sheet.
     */
    suspend fun begin(context: Context): Ceremony {
        val start: StartData = client.execute(Doc.START_PASSKEY_CREATE_NAME, Doc.START_PASSKEY_CREATE, Empty())
        start.startPasskeyCreate.errors.firstOrNull()?.let { throw PasskeyServerError(it.message) }
        val options = start.startPasskeyCreate.options ?: throw PasskeyServerError("No passkey options returned")
        try {
            val response = credentialManager.createCredential(context, CreatePublicKeyCredentialRequest(options))
            val json = (response as? CreatePublicKeyCredentialResponse)?.registrationResponseJson
                ?: throw IllegalStateException("Unexpected credential type")
            return Ceremony(client, json)
        } catch (e: CreateCredentialCancellationException) {
            throw PasskeyCancelled()
        } catch (e: CreatePublicKeyCredentialDomException) {
            // `InvalidStateError`: the authenticator holds an excluded credential.
            if (e.type.contains("INVALID_STATE")) throw PasskeyAlreadyRegistered()
            throw e
        }
    }

    @Serializable private class Empty
    @Serializable private data class FinishVars(val credential: String, val name: String?)
    @Serializable internal data class Message(val message: String)
    @Serializable private data class StartData(val startPasskeyCreate: Payload) {
        @Serializable data class Payload(val options: String? = null, val errors: List<Message> = emptyList())
    }
    @Serializable internal data class FinishData(val finishPasskeyCreate: Payload) {
        @Serializable data class Payload(val passkey: Passkey? = null, val errors: List<Message> = emptyList())
        @Serializable data class Passkey(val name: String? = null)
    }
}
