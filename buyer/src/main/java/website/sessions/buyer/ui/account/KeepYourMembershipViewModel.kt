package website.sessions.buyer.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.buyer.data.KeepYourMembership
import website.sessions.buyer.data.KeepYourMembershipCardIntent
import website.sessions.buyer.data.KeepYourMembershipRepository
import website.sessions.buyer.data.OperationException
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.rethrowIfCancellation

/**
 * The Keep your membership step at one studio — the web's `KeepYourMembershipPageModel`: the
 * move loads once there is someone signed in, Keep this card is a confirmation that sends
 * nothing, and a different card is prepared here, collected by Stripe's sheet (the screen
 * presents it), then put on file with [completeCard]. Loaded with null is "No membership to move".
 */
class KeepYourMembershipViewModel(
    private val repository: KeepYourMembershipRepository,
    /** The business's id from its handle, when the screen doesn't know it yet. */
    private val resolveBusiness: suspend (handle: String) -> Id,
) : ViewModel() {
    /** Where the card step stands. The card form itself is Stripe's sheet, over [Step.Review]. */
    enum class Step { Review, Kept, Saved }

    /** A prepare or complete that didn't go through, with the server's own message when it gave one. */
    data class Failure(val serverMessage: String?)

    private val _status = MutableStateFlow<LoadStatus<KeepYourMembership?>>(LoadStatus.Idle)
    val status: StateFlow<LoadStatus<KeepYourMembership?>> = _status.asStateFlow()

    private val _step = MutableStateFlow(Step.Review)
    val step: StateFlow<Step> = _step.asStateFlow()

    private val _preparing = MutableStateFlow(false)
    val preparing: StateFlow<Boolean> = _preparing.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    /** What a finished step reports once, as a toast: the card is on file, or it isn't. */
    sealed interface Notice {
        data object Saved : Notice
        data class SaveFailed(val serverMessage: String?) : Notice
    }

    private val _notice = MutableStateFlow<Notice?>(null)
    val notice: StateFlow<Notice?> = _notice.asStateFlow()

    private var business: Id? = null

    /**
     * The SetupIntent Stripe's sheet is collecting against, held here rather than in the screen so
     * the completion that follows survives the screen being recreated (a rotation mid-sheet).
     */
    private var pendingCard: KeepYourMembershipCardIntent? = null
    private var loadJob: Job? = null

    /** Loads [handle]'s move ([known] its id when the screen has it), or again with [force]. */
    fun load(handle: String, known: Id?, force: Boolean = false) {
        if (!force && _status.value !is LoadStatus.Idle && _status.value !is LoadStatus.Failed) return
        loadJob?.cancel()
        _status.value = LoadStatus.Loading
        loadJob = viewModelScope.launch {
            _status.value = try {
                val id = known ?: business ?: resolveBusiness(handle)
                business = id
                LoadStatus.Loaded(repository.load(id))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                LoadStatus.Failed(e.message ?: "Couldn't load")
            }
        }
    }

    /** Back to the start once the viewer changes (signed out, or in as someone else). */
    fun reset() {
        loadJob?.cancel()
        _status.value = LoadStatus.Idle
        _step.value = Step.Review
    }

    /** Keep this card: client-only, as the web's — the card is already on file at the studio. */
    fun keepCard() {
        _step.value = Step.Kept
    }

    /** The SetupIntent for a new card, or the [Failure] to report. */
    suspend fun prepareCard(): Result<KeepYourMembershipCardIntent> {
        val id = business ?: return Result.failure(FailureException(Failure(null)))
        _preparing.value = true
        return try {
            Result.success(repository.prepareCard(id).also { pendingCard = it })
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Result.failure(FailureException(Failure(e.serverMessage())))
        } finally {
            _preparing.value = false
        }
    }

    /**
     * Stripe's sheet confirmed the card: put it on file in [viewModelScope], so nothing the screen
     * does (recomposing away, being recreated) drops it, then report it through [notice].
     */
    fun onCheckoutCompleted() {
        val intent = pendingCard ?: return
        pendingCard = null
        viewModelScope.launch {
            val failure = completeCard(intent)
            _notice.value = if (failure == null) Notice.Saved else Notice.SaveFailed(failure.serverMessage)
        }
    }

    /** The sheet closed without a card (backed out, or failed): the review stays as it was. */
    fun onCheckoutEnded() {
        pendingCard = null
    }

    /** The screen has shown [notice]. */
    fun noticeShown() {
        _notice.value = null
    }

    /**
     * Puts the card Stripe just confirmed on file; on success the step reads "Card saved" and the
     * screen redraws from the move the server returned. Null on success, else the [Failure].
     */
    private suspend fun completeCard(intent: KeepYourMembershipCardIntent): Failure? {
        val id = business ?: return Failure(null)
        _saving.value = true
        return try {
            repository.completeCard(id, intent.setupIntentId)?.let { _status.value = LoadStatus.Loaded(it) }
            _step.value = Step.Saved
            null
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Failure(e.serverMessage())
        } finally {
            _saving.value = false
        }
    }

    /** The server's own sentence for a refused mutation; a network failure has none. */
    private fun Exception.serverMessage(): String? =
        (this as? OperationException)?.errors?.firstOrNull()?.message?.takeIf { it.isNotBlank() }

    class FailureException(val failure: Failure) : Exception(failure.serverMessage)
}
