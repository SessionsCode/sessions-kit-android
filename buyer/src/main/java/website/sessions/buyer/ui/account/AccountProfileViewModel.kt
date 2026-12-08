package website.sessions.buyer.ui.account

import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.graphql.cachingResponses
import website.sessions.core.util.suspendRunCatching
import website.sessions.core.util.rethrowIfCancellation
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import website.sessions.buyer.R
import website.sessions.buyer.app.AppContainer
import website.sessions.buyer.core.auth.PasskeyAlreadyRegistered
import website.sessions.core.auth.PasskeyCancelled
import website.sessions.buyer.core.auth.PasskeyCreator
import website.sessions.buyer.core.auth.PasskeyServerError
import website.sessions.core.util.LoadStatus
import website.sessions.buyer.data.AccountPasskey
import website.sessions.buyer.data.AccountProfile
import website.sessions.buyer.data.MarketingBusiness
import website.sessions.buyer.data.MetadataEdits
import website.sessions.buyer.data.ProfileDraft
import website.sessions.buyer.data.ProfileEdits
import java.io.ByteArrayOutputStream

/**
 * The account settings page's profile, email, language, passkeys, marketing
 * and calendar state — the Kotlin counterpart to `AccountProfileModel` in
 * SessionsVerticals.
 */
class AccountProfileViewModel(
    private val container: AppContainer,
    private val appContext: Context,
    private val businessId: String?,
) : ViewModel() {
    private val repo = container.account

    private val _state = MutableStateFlow<LoadStatus<AccountProfile>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<AccountProfile>> = _state.asStateFlow()

    private val _notice = MutableStateFlow<AccountNotice?>(null)
    val notice: StateFlow<AccountNotice?> = _notice.asStateFlow()

    private val _uploading = MutableStateFlow(false)
    val uploading: StateFlow<Boolean> = _uploading.asStateFlow()

    private val _creatingPasskey = MutableStateFlow(false)
    val creatingPasskey: StateFlow<Boolean> = _creatingPasskey.asStateFlow()

    private val _localeError = MutableStateFlow<String?>(null)
    val localeError: StateFlow<String?> = _localeError.asStateFlow()

    private fun s(id: Int, vararg args: Any) = appContext.getString(id, *args)

    fun clearNotice() { _notice.value = null }

    /** The profile as this app shows it: its photo absolute, marketing for this business only. */
    private fun shown(profile: AccountProfile) = profile.copy(
        avatarUrl = profile.avatarUrl?.let(::absolute),
        marketing = profile.marketing.filter { businessId == null || it.id.raw == businessId },
    )

    fun load() {
        if (_state.value !is LoadStatus.Loaded) {
            // The profile kept from the last visit draws at once.
            _state.value = fromResponseCache { repo.profile() }?.let { LoadStatus.Loaded(shown(it)) } ?: LoadStatus.Loading
        }
        viewModelScope.launch { reload() }
    }

    private suspend fun reload() {
        suspendRunCatching { cachingResponses { repo.profile() } }
            .onSuccess { profile -> shown(profile).takeIf { it != _state.value.valueOrNull }?.let { _state.value = LoadStatus.Loaded(it) } }
            .onFailure { if (_state.value !is LoadStatus.Loaded) _state.value = LoadStatus.Failed(it.message ?: "") }
    }

    private fun absolute(url: String) = if (url.startsWith("/")) container.origin + url else url

    private fun edit(change: (AccountProfile) -> AccountProfile) {
        (_state.value as? LoadStatus.Loaded)?.let { _state.value = LoadStatus.Loaded(change(it.value)) }
    }

    private val profile get() = (_state.value as? LoadStatus.Loaded)?.value

    private fun failure(e: Throwable) = e.accountMessage(s(R.string.acct_common_generic_error))

    // region Profile
    /** Saves what changed; returns the message for the sheet, or null when done. */
    suspend fun saveProfile(draft: ProfileDraft): String? {
        val current = profile ?: return null
        if (draft.name.isBlank()) return s(R.string.acct_profile_name_required)
        val changes = ProfileEdits.changes(current, draft)
        if (changes.isEmpty) return null
        return try {
            repo.updateMe(changes)
            reload()
            container.session.refreshUser()
            _notice.value = AccountNotice(s(R.string.acct_profile_saved))
            null
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            failure(e)
        }
    }

    fun uploadPhoto(uri: Uri) {
        _uploading.value = true
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { squareJpeg(uri) } ?: error("Unreadable image")
                val id = container.uploadImage(bytes).id
                repo.updateMe(avatarId = id)
                reload()
                _notice.value = AccountNotice(s(R.string.acct_profile_photo_updated))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _notice.value = AccountNotice(s(R.string.acct_profile_photo_failed), critical = true)
            } finally {
                _uploading.value = false
            }
        }
    }

    fun removePhoto() {
        _uploading.value = true
        viewModelScope.launch {
            try {
                repo.removeAvatar()
                reload()
                _notice.value = AccountNotice(s(R.string.acct_profile_photo_removed))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _notice.value = AccountNotice(failure(e), critical = true)
            } finally {
                _uploading.value = false
            }
        }
    }

    /** Downscales to at most 1024px and re-encodes as JPEG, under the 5 MB cap. */
    private fun squareJpeg(uri: Uri): ByteArray? {
        val source = appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        val scale = minOf(1f, 1024f / maxOf(source.width, source.height))
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(source, (source.width * scale).toInt(), (source.height * scale).toInt(), true)
        } else source
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
    }

    // endregion

    // region Metadata
    /** Writes only what changed in [rows]; returns the message to show inline, or null when saved. */
    suspend fun saveMetadata(rows: List<MetadataEdits.Row>): String? {
        val current = profile ?: return null
        val writes = MetadataEdits.writes(current.metadata, rows)
        if (writes.isEmpty()) return null
        return try {
            repo.updateMetadata(writes)
            reload()
            _notice.value = AccountNotice(s(R.string.commerce_metadata_saved))
            null
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            failure(e)
        }
    }
    // endregion

    // region Language
    fun languageName(locale: String) = s(
        when (locale) {
            "fr" -> R.string.acct_language_fr
            "es" -> R.string.acct_language_es
            else -> R.string.acct_language_en
        },
    )

    fun setLocale(locale: String) {
        val previous = profile?.locale ?: return
        if (previous == locale) return
        _localeError.value = null
        edit { it.copy(locale = locale) }
        viewModelScope.launch {
            try {
                repo.updateMe(locale = locale)
                _notice.value = AccountNotice(s(R.string.acct_language_changed, languageName(previous), languageName(locale)))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _localeError.value = e.accountMessage(s(R.string.acct_language_save_error))
                edit { it.copy(locale = previous) }
            }
        }
    }
    // endregion

    // region Email
    suspend fun requestEmailChange(email: String): String? {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) return s(R.string.acct_email_sheet_required)
        if (trimmed.equals(profile?.email, ignoreCase = true)) return s(R.string.acct_email_sheet_unchanged)
        return try {
            repo.requestEmailChange(trimmed); null
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            failure(e)
        }
    }

    suspend fun confirmEmailChange(email: String, code: String): String? = try {
        val updated = repo.confirmEmailChange(email.trim(), code.trim())
        reload()
        container.session.refreshUser()
        _notice.value = AccountNotice(s(R.string.acct_email_changed, updated ?: email.trim()))
        null
    } catch (e: Exception) {
        e.rethrowIfCancellation()
        failure(e)
    }
    // endregion

    // region Passkeys
    /** Runs the platform ceremony; null when it was cancelled or failed (and reported). */
    suspend fun beginPasskey(activity: Context): PasskeyCreator.Ceremony? {
        _creatingPasskey.value = true
        return try {
            PasskeyCreator(activity, container.passkeyCeremonyClient()).begin(activity)
        } catch (e: PasskeyCancelled) {
            _creatingPasskey.value = false
            null
        } catch (e: PasskeyAlreadyRegistered) {
            _creatingPasskey.value = false
            _notice.value = AccountNotice(s(R.string.acct_passkeys_already_registered))
            null
        } catch (e: PasskeyServerError) {
            _creatingPasskey.value = false
            _notice.value = AccountNotice(failure(e), critical = true)
            null
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            _creatingPasskey.value = false
            _notice.value = AccountNotice(s(R.string.acct_passkeys_create_failed), critical = true)
            null
        }
    }

    /** Registers the credential; dismissing the name prompt still finishes, with the default name. */
    fun finishPasskey(ceremony: PasskeyCreator.Ceremony, name: String) {
        val label = name.trim().ifEmpty { s(R.string.acct_passkeys_default_name) }
        viewModelScope.launch {
            try {
                val saved = ceremony.finish(label)
                _notice.value = AccountNotice(s(R.string.acct_passkeys_added_toast, saved ?: label))
                reload()
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _notice.value = AccountNotice(failure(e), critical = true)
            } finally {
                _creatingPasskey.value = false
            }
        }
    }

    fun displayName(passkey: AccountPasskey) = passkey.name?.takeIf { it.isNotBlank() } ?: s(R.string.acct_passkeys_default_name)

    fun rename(passkey: AccountPasskey, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed == passkey.name) return
        viewModelScope.launch {
            try {
                repo.renamePasskey(passkey.id, trimmed)
                reload()
                _notice.value = AccountNotice(s(R.string.acct_passkeys_renamed, trimmed))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _notice.value = AccountNotice(failure(e), critical = true)
            }
        }
    }

    /** Behind the shared confirmation, which reports the outcome; throws on failure. */
    suspend fun delete(passkey: AccountPasskey) {
        userFacing { repo.deletePasskey(passkey.id) }
        edit { p -> p.copy(passkeys = p.passkeys.filterNot { it.id == passkey.id }) }
        reload()
    }
    // endregion

    // region Marketing and calendar
    fun setSubscribed(business: MarketingBusiness, subscribed: Boolean) {
        fun set(value: Boolean) = edit { p ->
            p.copy(marketing = p.marketing.map { if (it.id == business.id) it.copy(subscribed = value) else it })
        }
        set(subscribed)
        viewModelScope.launch {
            try {
                repo.setMarketingConsent(business.id, subscribed)
                // The grant lifted the email's unsubscribe, so a later "off" is this toggle's own.
                if (subscribed) {
                    edit { p ->
                        p.copy(marketing = p.marketing.map { if (it.id == business.id) it.copy(unsubscribedFromEmail = false) else it })
                    }
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                set(!subscribed)
                _notice.value = AccountNotice(e.accountMessage(s(R.string.acct_marketing_update_error)), critical = true)
            }
        }
    }

    /** The line under the row saying why its toggle is off, when an email's unsubscribe link turned it off. */
    fun withdrawalHint(business: MarketingBusiness): String? =
        if (business.unsubscribedFromEmail && !business.subscribed) s(R.string.acct_marketing_email_unsubscribe_hint) else null

    fun disclosure(business: MarketingBusiness) = business.descriptor
        ?.let { s(R.string.acct_marketing_disclosure_with_descriptor, it, business.name) }
        ?: s(R.string.acct_marketing_disclosure, business.name)

    /** Behind the shared confirmation; throws on failure. */
    suspend fun resetCalendar() {
        val (url, google) = userFacing { repo.resetCalendarFeed() }
        edit { it.copy(calendarUrl = url, googleCalendarUrl = google) }
    }
    // endregion

    fun notify(notice: AccountNotice) = _notice.update { notice }
}
