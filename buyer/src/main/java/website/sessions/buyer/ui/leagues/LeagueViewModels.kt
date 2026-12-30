package website.sessions.buyer.ui.leagues

import website.sessions.core.util.loadCachedThenFresh
import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.graphql.cachingResponses
import website.sessions.core.graphql.GraphQlException
import website.sessions.core.util.suspendRunCatching
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.design.sessionsUserMessage
import website.sessions.core.design.UserFacingException
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import website.sessions.buyer.R
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.core.util.UiText
import website.sessions.core.util.orUiText
import website.sessions.core.util.toUiText
import website.sessions.buyer.data.FixtureAnswer
import website.sessions.buyer.data.FixtureDetail
import website.sessions.buyer.data.FixtureLineup
import website.sessions.buyer.data.FixtureRowAnswer
import website.sessions.buyer.data.ForfeitSide
import website.sessions.buyer.data.LineupPlayer
import website.sessions.buyer.data.LeagueDetail
import website.sessions.buyer.data.LeagueDivision
import website.sessions.buyer.data.LeagueRegistrationState
import website.sessions.buyer.data.HeldGiftCard
import website.sessions.buyer.data.HeldGiftCardSplit
import website.sessions.buyer.data.LeagueEntryResult
import website.sessions.buyer.data.LeagueFixture
import website.sessions.buyer.data.LeagueSummary
import website.sessions.buyer.data.LeagueTeamRef
import website.sessions.buyer.data.LeaguesRepository
import website.sessions.buyer.data.OperationException
import website.sessions.buyer.data.RegistrationFormState
import website.sessions.buyer.data.RegistrationType
import website.sessions.buyer.data.ScoreSheet
import website.sessions.buyer.data.TeamIcon
import website.sessions.buyer.data.TeamIconChange
import website.sessions.buyer.data.TeamAbsence
import website.sessions.buyer.data.TeamDetail
import website.sessions.buyer.data.TeamInvite
import website.sessions.buyer.data.TeamSummary
import website.sessions.buyer.ui.checkout.CheckoutOutcome

/**
 * The copy to show for a failed call: a mutation's own `errors[0]` (an
 * [OperationException]), a GraphQL error's message, or the localized
 * [fallback] — never a transport or decoding exception's technical text.
 */
internal fun Throwable.toServerUiText(@StringRes fallback: Int): UiText =
    (this as? OperationException)?.errors?.firstOrNull()?.message?.takeIf { it.isNotBlank() }?.let { UiText.Raw(it) }
        ?: toUiText(fallback)

class LeaguesSectionViewModel(private val repository: LeaguesRepository) : ViewModel() {
    private val _leagues = MutableStateFlow<List<LeagueSummary>>(emptyList())
    val leagues: StateFlow<List<LeagueSummary>> = _leagues.asStateFlow()

    fun load(handle: String) {
        // The leagues kept from the last visit draw with the page; the fresh list follows.
        if (_leagues.value.isEmpty()) fromResponseCache { repository.businessLeagues(handle) }?.let { _leagues.value = it }
        viewModelScope.launch {
            suspendRunCatching { cachingResponses { repository.businessLeagues(handle) } }.onSuccess { _leagues.value = it }
        }
    }
}

class LeagueViewModel(private val repository: LeaguesRepository) : ViewModel() {
    private val _state = MutableStateFlow<LoadStatus<LeagueDetail>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<LeagueDetail>> = _state.asStateFlow()

    data class Schedule(
        val fixtures: List<LeagueFixture> = emptyList(),
        val loading: Boolean = false,
        val hasMore: Boolean = true,
        val cursor: String? = null,
        val teamFilter: Id? = null,
        val error: UiText? = null,
        /** Fixtures whose "are you playing?" answer is on its way to the server. */
        val answering: Set<Id> = emptySet(),
    )

    private val _schedule = MutableStateFlow(Schedule())
    val schedule: StateFlow<Schedule> = _schedule.asStateFlow()

    private var leagueId: Id? = null

    /** Loads (or reloads) the league; [then] gets it once it has loaded. */
    fun load(id: String, then: ((LeagueDetail) -> Unit)? = null) {
        val league = Id(id)
        leagueId = league
        val job = _state.loadCachedThenFresh(viewModelScope, key = id) { repository.league(league) }
        viewModelScope.launch {
            job.join()
            (_state.value as? LoadStatus.Loaded)?.let { then?.invoke(it.value) }
        }
    }

    private val _roster = MutableStateFlow<LoadStatus<TeamDetail>>(LoadStatus.Idle)

    /** The viewer's team's roster, for the Overview's roster card. */
    val roster: StateFlow<LoadStatus<TeamDetail>> = _roster.asStateFlow()

    /**
     * Loads [team]'s roster with the Team page's own query, once per team: a
     * failure leaves it [LoadStatus.Failed] and the card hides.
     */
    private var rosterTeam: Id? = null
    private var rosterJob: Job? = null

    /**
     * Load [team]'s roster for the Overview, once per team: a load for another
     * team replaces one in flight, and a failed load is tried again.
     */
    fun loadRoster(team: Id) {
        val current = _roster.value
        if (rosterTeam == team && (current is LoadStatus.Loading || current is LoadStatus.Loaded)) return
        rosterJob?.cancel()
        rosterTeam = team
        _roster.value = LoadStatus.Loading
        rosterJob = viewModelScope.launch {
            _roster.value = try {
                LoadStatus.Loaded(repository.team(team))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                LoadStatus.Failed(e.message ?: "Couldn’t load the roster")
            }
        }
    }

    fun setTeamFilter(team: Id?) {
        _schedule.value = Schedule(teamFilter = team)
        loadMore()
    }

    fun loadMore() {
        val current = _schedule.value
        val league = leagueId
        if (current.loading || !current.hasMore || league == null) return
        _schedule.update { it.copy(loading = true) }
        viewModelScope.launch {
            try {
                val page = repository.schedule(league, current.cursor, current.teamFilter)
                _schedule.update {
                    it.copy(
                        fixtures = it.fixtures + page.fixtures,
                        cursor = page.endCursor,
                        hasMore = page.hasNextPage,
                        loading = false,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _schedule.update { it.copy(loading = false, error = e.toServerUiText(R.string.leagues_schedule_error)) }
            }
        }
    }

    private val _feedback = MutableStateFlow<LeaguesFeedback?>(null)
    /** A failed answer from a schedule row, for the toast. */
    val feedback: StateFlow<LeaguesFeedback?> = _feedback.asStateFlow()

    fun clearFeedback() { _feedback.value = null }

    /**
     * The viewer's own answer from a schedule row. The row shows it at once
     * and keeps it — no refetch, which would drop every page after the first
     * (the web's `#ownAnswers`) — and goes back to what it said before, with
     * the server's message, when the answer isn't recorded.
     */
    fun answer(fixture: LeagueFixture, answer: FixtureAnswer) {
        val id = fixture.id
        val current = _schedule.value
        if (id in current.answering) return
        val previous = current.fixtures.firstOrNull { it.id == id }?.viewerEntry ?: return
        if (previous.answer == answer) return
        _schedule.update { schedule ->
            schedule.copy(
                fixtures = schedule.fixtures.withViewerEntry(id, previous.copy(answer = answer, relayed = false)),
                answering = schedule.answering + id,
            )
        }
        viewModelScope.launch {
            try {
                repository.respond(id, answer, null)
                _schedule.update { it.copy(answering = it.answering - id) }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _schedule.update { schedule ->
                    schedule.copy(
                        fixtures = schedule.fixtures.withViewerEntry(id, previous),
                        answering = schedule.answering - id,
                    )
                }
                _feedback.value = LeaguesFeedback.error(e.toServerUiText(R.string.design_generic_error))
            }
        }
    }

    private fun List<LeagueFixture>.withViewerEntry(id: Id, entry: FixtureRowAnswer) =
        map { if (it.id == id) it.copy(viewerEntry = entry) else it }
}

/**
 * Enters a team or free agent into a division: draft the team when it's new,
 * mint the entry through `checkout`, present Stripe when money is owed, then
 * `completePurchase` — the web's `PublicLeagueSheet` sequence.
 */
class LeagueSignUpViewModel(
    private val repository: LeaguesRepository,
    val detail: LeagueDetail,
    /** Uploads a drafted team's icon; null where the host can't upload. */
    private val uploadIcon: (suspend (ByteArray) -> TeamIcon)? = null,
) : ViewModel() {
    enum class Mode { Team, Individual }

    sealed interface TeamChoice {
        data class Existing(val id: Id) : TeamChoice
        data object New : TeamChoice
    }

    data class State(
        val divisionId: Id?,
        val mode: Mode,
        val teamChoice: TeamChoice,
        val newTeamName: String = "",
        /** The drafted team's icon, uploaded but not attached until `createTeam`. */
        val newTeamIcon: TeamIcon? = null,
        val uploadingIcon: Boolean = false,
        val form: RegistrationFormState,
        val draftedTeams: List<LeagueTeamRef> = emptyList(),
        val submitting: Boolean = false,
        val error: UiText? = null,
        val completed: Boolean = false,
        val completedTeamId: Id? = null,
        /** The gift cards the signed-in buyer holds at the league's business that can pay. */
        val heldGiftCards: List<HeldGiftCard> = emptyList(),
        /** The buyer's pick: true pays with the held gift card, false with the card; null until they pick. */
        val giftCardChosen: Boolean? = null,
        /**
         * The last refusal was a division's, and the server found another of the league's
         * divisions that could still take the entry. "Pick a different one" shows under it while
         * this sheet has one to offer — see [offersOtherDivision].
         */
        val refusalOffersOtherDivision: Boolean = false,
        /**
         * The entry modes checkout turned away from each division while the sheet was up. The
         * division stays in the picker, unavailable for those modes only: a division out of team
         * places can still take a free agent.
         */
        val refusedModes: Map<Id, Set<Mode>> = emptyMap(),
        /**
         * The divisions as the league read after a refusal, on fresh capacity and team counts — as
         * the web sheet re-reads the league when it goes back to its divisions. Empty until that
         * read lands (or when it fails).
         */
        val freshDivisions: Map<Id, LeagueDivision> = emptyMap(),
    )

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Paid for but not fulfilled; the next submit only completes it — minting again would charge twice. */
    private var paidPurchaseId: Id? = null
    private var paidTeamId: Id? = null

    /**
     * Every division, as the web sheet's picker lists them: one that can't take the entry stays,
     * tagged. After a refusal, as the league read again — so the division that just filled doesn't
     * read "Full" beside the team count the sheet opened on.
     */
    fun pickerDivisions(state: State = _state.value): List<LeagueDivision> =
        detail.divisions.map { state.freshDivisions[it.id] ?: it }

    /**
     * Why a division can't be picked for the entry being made — [LeagueRegistrationState.Full]
     * or [LeagueRegistrationState.Closed], the web sheet's tags — or null while it can be. A
     * division stays pickable while it takes the other kind of entry (choosing it switches the
     * mode, as before), unless checkout turned this kind of entry away from it.
     */
    fun unavailability(division: LeagueDivision, state: State = _state.value): LeagueRegistrationState? {
        val availability = availability(division, state)
        val refused = state.mode in state.refusedModes[division.id].orEmpty()
        if (!refused && availability.acceptsEntries) return null
        // Turned away while, as last read, it still takes entries — the other kind, or the league
        // couldn't be read again: out of places, the refusal a sheet left open meets most.
        return if (availability.acceptsEntries || availability.isFull) LeagueRegistrationState.Full else LeagueRegistrationState.Closed
    }

    /** Whether the division takes this kind of entry now: as last read, less what checkout turned away. */
    private fun accepts(division: LeagueDivision, mode: Mode, state: State): Boolean {
        if (mode in state.refusedModes[division.id].orEmpty()) return false
        val availability = availability(division, state)
        return if (mode == Mode.Team) availability.acceptsTeams else availability.acceptsIndividuals
    }

    private fun availability(division: LeagueDivision, state: State) =
        state.freshDivisions[division.id]?.availability ?: division.availability

    /** The divisions "Pick a different one" can hand the entry to. */
    private fun otherDivisions(state: State) =
        detail.divisions.filter { unavailability(it, state) == null && accepts(it, state.mode, state) }

    /** "Pick a different one" shows under the refusal: the server found a division that can take the entry, and this sheet has one. */
    fun offersOtherDivision(state: State = _state.value): Boolean =
        state.error != null && state.refusalOffersOtherDivision && otherDivisions(state).isNotEmpty()

    /** The division picker is drawn: more than one division, or none chosen. */
    fun showsDivisionPicker(state: State = _state.value): Boolean =
        detail.divisions.isNotEmpty() && (detail.divisions.size > 1 || state.divisionId == null)

    /**
     * "Pick a different one": puts the refusal away and hands the choice of division back to the
     * buyer — the one other division that can take the entry is chosen for them, several are left
     * for them to pick. The refused division stays in the picker, tagged.
     */
    fun pickDifferentDivision() {
        val remaining = otherDivisions(_state.value)
        _state.update { it.copy(error = null, refusalOffersOtherDivision = false, divisionId = null) }
        remaining.singleOrNull()?.let { selectDivision(it.id) }
    }

    /**
     * Re-reads the league after a division turned the entry away, so the picker tags it (and
     * every other division) on fresh capacity. A failed read leaves the picker as it was, the
     * refused division still tagged.
     */
    private suspend fun refreshDivisionAvailability() {
        val fresh = try {
            repository.league(detail.id)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            return
        }
        _state.update { current ->
            val updated = current.copy(freshDivisions = fresh.divisions.associateBy { it.id })
            // The chosen division may have closed meanwhile: settle the mode against what it takes now.
            updated.divisionId?.let { reconciled(updated, it) } ?: updated
        }
    }

    private fun initialState(): State {
        val division = detail.divisions.firstOrNull { it.availability.acceptsEntries }
        val mode = if (division != null && !division.availability.acceptsTeams && division.availability.acceptsIndividuals) Mode.Individual else Mode.Team
        val teams = detail.viewerTeams.filter { team -> division == null || team.id !in division.teamIds }
        return State(
            divisionId = division?.id,
            mode = mode,
            teamChoice = teams.firstOrNull()?.let { TeamChoice.Existing(it.id) } ?: TeamChoice.New,
            form = RegistrationFormState(detail.blocks, registrationType = mode.registrationType),
        )
    }

    private val Mode.registrationType get() = if (this == Mode.Team) RegistrationType.Team else RegistrationType.Individual

    fun division(state: State = _state.value) = detail.divisions.firstOrNull { it.id == state.divisionId }

    /** The viewer's teams not already entered in the chosen division, plus any drafted here. */
    fun teamOptions(state: State = _state.value): List<LeagueTeamRef> {
        val division = division(state)
        val eligible = detail.viewerTeams.filter { division == null || it.id !in division.teamIds }
        return eligible + state.draftedTeams.filter { drafted -> eligible.none { it.id == drafted.id } }
    }

    fun price(state: State = _state.value): Int? =
        if (state.mode == Mode.Team) detail.teamPriceSubunits else detail.individualPriceSubunits

    /**
     * The gift card the buyer holds at the league's business that this entry offers — the best of
     * them, as a product's checkout picks — on a paid entry only.
     */
    fun heldGiftCard(state: State = _state.value): HeldGiftCard? {
        val price = price(state) ?: return null
        if (price <= 0) return null
        return HeldGiftCard.preferred(state.heldGiftCards, price)
    }

    /** Paying with the held gift card: chosen by default, even when it covers only part. */
    fun paysWithGiftCard(state: State = _state.value): Boolean = heldGiftCard(state) != null && (state.giftCardChosen ?: true)

    /** What the held gift card pays of the price and leaves to the card, while it pays. */
    fun giftCardSplit(state: State = _state.value): HeldGiftCardSplit? =
        heldGiftCard(state)?.takeIf { paysWithGiftCard(state) }?.split(price(state) ?: 0)

    /** What the card is charged: the price, less what the gift card pays while it does. */
    fun amountDue(state: State = _state.value): Int? = giftCardSplit(state)?.remainder ?: price(state)

    /** Reads the gift cards the signed-in buyer holds at the league's business; none signed out. */
    fun loadHeldGiftCards() {
        val business = detail.businessId ?: return
        viewModelScope.launch {
            val cards = repository.heldGiftCards(business)
            _state.update { it.copy(heldGiftCards = cards) }
        }
    }

    /** Pays with the held gift card ([giftCard] true) or the card. */
    fun choosePayment(giftCard: Boolean) = _state.update { if (it.submitting) it else it.copy(giftCardChosen = giftCard) }

    fun selectDivision(id: Id) = _state.update { current -> reconciled(current, id) }

    /** [current] with division [id] chosen and the mode switched to one it takes. */
    private fun reconciled(current: State, id: Id): State {
        val division = detail.divisions.firstOrNull { it.id == id } ?: return current
        if (unavailability(division, current) != null) return current
        val team = accepts(division, Mode.Team, current)
        val individual = accepts(division, Mode.Individual, current)
        val mode = when {
            current.mode == Mode.Team && !team && individual -> Mode.Individual
            current.mode == Mode.Individual && !individual && team -> Mode.Team
            else -> current.mode
        }
        return current.copy(divisionId = id, mode = mode, form = current.form.copy(registrationType = mode.registrationType))
    }

    fun selectMode(mode: Mode) = _state.update { it.copy(mode = mode, form = it.form.copy(registrationType = mode.registrationType)) }
    fun selectTeam(choice: TeamChoice) = _state.update { it.copy(teamChoice = choice) }
    fun setNewTeamName(name: String) = _state.update { it.copy(newTeamName = name) }
    fun removeNewTeamIcon() = _state.update { it.copy(newTeamIcon = null) }

    /** Uploads a picked picture as the drafted team's icon; null [bytes] couldn't be read. */
    fun uploadNewTeamIcon(bytes: ByteArray?) {
        val uploadIcon = uploadIcon ?: return
        // The icon's own error (or none) replaces a division's refusal, so "Pick a different one"
        // isn't left under a message about the icon.
        if (bytes == null) {
            _state.update { it.copy(error = UiText.Res(R.string.community_icon_upload_failed), refusalOffersOtherDivision = false) }
            return
        }
        _state.update { it.copy(uploadingIcon = true, error = null, refusalOffersOtherDivision = false) }
        viewModelScope.launch {
            try {
                val icon = uploadIcon(bytes)
                _state.update { it.copy(newTeamIcon = icon) }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _state.update { it.copy(error = UiText.Res(uploadFailureRes(e))) }
            } finally {
                _state.update { it.copy(uploadingIcon = false) }
            }
        }
    }
    fun updateForm(form: RegistrationFormState) = _state.update { it.copy(form = form) }

    fun canSubmit(state: State = _state.value): Boolean {
        val division = division(state) ?: return false
        if (state.submitting || state.completed || state.uploadingIcon) return false
        // Turned away while the sheet was up: Pay waits for another pick.
        if (!accepts(division, state.mode, state)) return false
        if (state.mode == Mode.Team && state.teamChoice is TeamChoice.New && state.newTeamName.isBlank()) return false
        return state.form.isComplete
    }

    /**
     * [pay] presents Stripe for a minted intent. The caller owns the sheet
     * because the Stripe launcher is bound to a composable.
     */
    fun submit(pay: suspend (clientSecret: String, stripeAccountId: String?) -> CheckoutOutcome) {
        val start = _state.value
        val division = division(start) ?: return
        if (!canSubmit(start)) return
        _state.update { it.copy(submitting = true, error = null, refusalOffersOtherDivision = false) }
        paidPurchaseId?.let { purchase ->
            viewModelScope.launch { fulfil(start, purchase, paidTeamId) }
            return
        }
        viewModelScope.launch {
            try {
                var teamId: Id? = null
                if (start.mode == Mode.Team) {
                    teamId = when (val choice = start.teamChoice) {
                        is TeamChoice.Existing -> choice.id
                        TeamChoice.New -> {
                            val team = repository.createTeam(start.newTeamName.trim(), start.newTeamIcon?.id)
                            // The team exists now even if the entry fails, so a
                            // retry picks it instead of drafting a duplicate.
                            _state.update {
                                it.copy(
                                    draftedTeams = it.draftedTeams + team,
                                    teamChoice = TeamChoice.Existing(team.id),
                                    newTeamName = "",
                                    newTeamIcon = null,
                                )
                            }
                            team.id
                        }
                    }
                }
                val giftCardCode = heldGiftCard(start)?.code?.takeIf { paysWithGiftCard(start) }
                when (val result = repository.enter(division.id, teamId, start.form.formData(), giftCardCode)) {
                    is LeagueEntryResult.Failed -> {
                        // The division couldn't take this kind of entry but another can: the way
                        // out the web sheet links to, offered under the refusal. The division
                        // stays in the picker, unavailable for this kind of entry only.
                        if (result.offersOtherDivisions) {
                            _state.update {
                                val refused = it.refusedModes[division.id].orEmpty() + start.mode
                                it.copy(refusalOffersOtherDivision = true, refusedModes = it.refusedModes + (division.id to refused))
                            }
                        }
                        fail(result.message.orUiText(R.string.design_generic_error))
                        if (result.offersOtherDivisions) refreshDivisionAvailability()
                    }
                    is LeagueEntryResult.Completed -> finish(start, teamId)
                    is LeagueEntryResult.NeedsPayment -> when (val outcome = pay(result.clientSecret, result.stripeAccountId)) {
                        is CheckoutOutcome.Completed -> fulfil(start, result.purchaseId, teamId)
                        is CheckoutOutcome.Canceled -> _state.update { it.copy(submitting = false) }
                        is CheckoutOutcome.Failed -> fail(outcome.message.orUiText(R.string.common_payment_failed))
                    }
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                fail(e.toServerUiText(R.string.design_generic_error))
            }
        }
    }

    private suspend fun fulfil(start: State, purchaseId: Id, teamId: Id?) {
        try {
            repository.completeEntry(purchaseId)
            paidPurchaseId = null
            finish(start, teamId)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            paidPurchaseId = purchaseId
            paidTeamId = teamId
            fail(e.toServerUiText(R.string.leagues_signup_unfinished))
        }
    }

    private suspend fun finish(start: State, teamId: Id?) {
        val business = detail.businessId
        if (start.form.hasEmailMarketingBlock && start.form.emailMarketingConsent && business != null) {
            // Best effort: the entry stands whether or not the opt-in lands.
            suspendRunCatching { repository.grantMarketingConsent(business) }
        }
        _state.update { it.copy(submitting = false, completed = true, completedTeamId = teamId) }
    }

    private fun fail(message: UiText) = _state.update { it.copy(submitting = false, error = message) }
}

/** The server refused the picture: say what it takes. A dropped connection gets its own message. */
private fun uploadFailureRes(e: Exception): Int =
    if (e is java.io.IOException || e is GraphQlException.Transport) R.string.community_icon_upload_network else R.string.community_icon_upload_failed

class FixtureViewModel(private val repository: LeaguesRepository) : ViewModel() {
    private val _state = MutableStateFlow<LoadStatus<FixtureDetail>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<FixtureDetail>> = _state.asStateFlow()

    private val _working = MutableStateFlow(false)
    val working: StateFlow<Boolean> = _working.asStateFlow()

    private val _actionError = MutableStateFlow<UiText?>(null)
    val actionError: StateFlow<UiText?> = _actionError.asStateFlow()

    private var fixtureId = Id("")

    fun load(id: String) {
        fixtureId = Id(id)
        _state.loadCachedThenFresh(viewModelScope, key = id) { repository.fixture(fixtureId) }
    }

    private val _feedback = MutableStateFlow<LeaguesFeedback?>(null)
    /** What the last action did, for the toast. */
    val feedback: StateFlow<LeaguesFeedback?> = _feedback.asStateFlow()

    fun clearFeedback() { _feedback.value = null }
    fun clearActionError() { _actionError.value = null }

    /** The viewer's own answer, or a teammate's for a captain. */
    fun respond(player: LineupPlayer, answer: FixtureAnswer) = perform(
        onDone = {
            _feedback.value = if (player.isViewer) {
                LeaguesFeedback(R.string.leagues_answer_saved, answerArg = answer)
            } else {
                LeaguesFeedback(R.string.leagues_answer_saved_for, args = listOf(player.name), answerArg = answer)
            }
        },
        onError = { _feedback.value = LeaguesFeedback.error(it) },
    ) { repository.respond(fixtureId, answer, if (player.isViewer) null else player.participantId) }

    fun addSubstitute(lineup: FixtureLineup, name: String, email: String, onDone: () -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        perform(onDone = {
            _feedback.value = LeaguesFeedback(R.string.leagues_substitute_added, args = listOf(trimmed))
            onDone()
        }) { repository.addSubstitute(fixtureId, lineup.teamId, trimmed, email.trim().takeIf { it.isNotEmpty() }) }
    }

    /**
     * Run behind the shared confirmation, which reports the outcome: removes
     * the substitute and refetches, or throws the server's message.
     */
    suspend fun removeSubstitute(player: LineupPlayer) {
        try {
            repository.removeSubstitute(player.bookingId)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            throw e.sessionsUserMessage()?.let { UserFacingException(it) } ?: e
        }
        suspendRunCatching { repository.fixture(fixtureId) }.onSuccess { _state.value = LoadStatus.Loaded(it) }
    }

    /** "Something else": the captain's own words, which the organizer needs. */
    fun dispute(reason: String, onDone: () -> Unit) {
        val trimmed = reason.trim()
        if (trimmed.isEmpty()) {
            _actionError.value = UiText.Res(R.string.community_dispute_need_reason)
            return
        }
        perform(onDone = {
            _feedback.value = LeaguesFeedback(R.string.leagues_dispute_sent)
            onDone()
        }) { repository.dispute(fixtureId, trimmed) }
    }

    /**
     * "The score is wrong": a corrected scoreline staff can apply verbatim,
     * and an optional note. Refuses a grid that decides nothing, and one
     * identical to the recorded result, as the web does.
     */
    fun disputeScore(sheet: ScoreSheet, note: String, onDone: () -> Unit) {
        val payload = sheet.payload()
        when {
            payload == null -> _actionError.value = UiText.Res(R.string.community_dispute_need_score)
            !sheet.isDirty -> _actionError.value = UiText.Res(R.string.community_dispute_need_different_score)
            else -> perform(onDone = {
                _feedback.value = LeaguesFeedback(R.string.leagues_dispute_sent)
                onDone()
            }) { repository.dispute(fixtureId, note.trim(), payload.second) }
        }
    }

    fun reportScore(sheet: ScoreSheet, onDone: () -> Unit) = perform(onDone) { repository.reportScore(fixtureId, sheet) }
    fun reportForfeit(side: ForfeitSide, onDone: () -> Unit) = perform(onDone) { repository.reportForfeit(fixtureId, side) }
    fun setPostponed(postponed: Boolean, onDone: () -> Unit) = perform(onDone) { repository.setPostponed(fixtureId, postponed) }

    private fun perform(onDone: () -> Unit, onError: (UiText) -> Unit = {}, action: suspend () -> Unit) {
        _working.value = true
        _actionError.value = null
        viewModelScope.launch {
            try {
                action()
                _state.value = LoadStatus.Loaded(repository.fixture(fixtureId))
                onDone()
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                val message = e.toServerUiText(R.string.design_generic_error)
                _actionError.value = message
                onError(message)
            } finally {
                _working.value = false
            }
        }
    }
}

class MyTeamsViewModel(private val repository: LeaguesRepository) : ViewModel() {
    private val _teams = MutableStateFlow<List<TeamSummary>>(emptyList())
    val teams: StateFlow<List<TeamSummary>> = _teams.asStateFlow()

    fun load(businessHandle: String?) {
        if (_teams.value.isEmpty()) fromResponseCache { repository.myTeams(businessHandle) }?.let { _teams.value = it }
        viewModelScope.launch {
            suspendRunCatching { cachingResponses { repository.myTeams(businessHandle) } }.onSuccess { _teams.value = it }
        }
    }
}

class TeamViewModel(
    private val repository: LeaguesRepository,
    /** Uploads a picked team icon; null where the host can't upload. */
    private val uploadIcon: (suspend (ByteArray) -> TeamIcon)? = null,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadStatus<TeamDetail>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<TeamDetail>> = _state.asStateFlow()

    private val _inviteUrl = MutableStateFlow<String?>(null)
    val inviteUrl: StateFlow<String?> = _inviteUrl.asStateFlow()

    private val _creatingInvite = MutableStateFlow(false)
    val creatingInvite: StateFlow<Boolean> = _creatingInvite.asStateFlow()

    private val _error = MutableStateFlow<UiText?>(null)
    val error: StateFlow<UiText?> = _error.asStateFlow()

    private val _saving = MutableStateFlow(false)
    /** A save in flight from one of the roster's sheets. */
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _actionError = MutableStateFlow<UiText?>(null)
    /** The open sheet's error, shown beside its fields. */
    val actionError: StateFlow<UiText?> = _actionError.asStateFlow()

    private val _uploadingIcon = MutableStateFlow(false)
    /** A picked team icon on its way up, from the branding sheet. */
    val uploadingIcon: StateFlow<Boolean> = _uploadingIcon.asStateFlow()

    /** Whether this screen can upload a team icon at all. */
    val canUploadIcon: Boolean get() = uploadIcon != null

    /**
     * Uploads a picked picture for the branding sheet. Nothing is saved until
     * the sheet's Save runs. Null (with the sheet's error set) on failure.
     */
    suspend fun uploadIcon(bytes: ByteArray?): TeamIcon? {
        val uploadIcon = uploadIcon ?: return null
        if (bytes == null) {
            _actionError.value = UiText.Res(R.string.community_icon_upload_failed)
            return null
        }
        _uploadingIcon.value = true
        _actionError.value = null
        return try {
            uploadIcon(bytes)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            _actionError.value = UiText.Res(uploadFailureRes(e))
            null
        } finally {
            _uploadingIcon.value = false
        }
    }

    fun reportActionError(message: UiText) { _actionError.value = message }

    private val _feedback = MutableStateFlow<LeaguesFeedback?>(null)
    val feedback: StateFlow<LeaguesFeedback?> = _feedback.asStateFlow()

    private var teamId = Id("")

    fun load(id: String) {
        teamId = Id(id)
        // A failed refetch after a save keeps the team on screen.
        _state.loadCachedThenFresh(viewModelScope, key = id) { repository.team(Id(id)) }
    }

    fun clearFeedback() { _feedback.value = null }
    fun clearActionError() { _actionError.value = null }

    /**
     * The sheet closes and the row shows the absence as soon as the mutation
     * answers. The roster used to wait on a refetch of the whole team first,
     * so a slow read left Save spinning (#5436); that refetch now runs behind.
     */
    fun setAvailability(member: TeamDetail.Member, out: Boolean, reason: String?, note: String, expectedReturn: LocalDate?, onDone: () -> Unit) =
        save(refetch = Refetch.Afterward, onDone = {
            val absence = if (out) {
                TeamAbsence(
                    reason = reason,
                    note = note.trim().takeIf { it.isNotEmpty() },
                    expectedReturn = expectedReturn,
                    // An absence that was already running keeps the day it began.
                    since = member.absence?.since ?: Instant.now(),
                )
            } else {
                null
            }
            _state.update { status ->
                if (status !is LoadStatus.Loaded) return@update status
                LoadStatus.Loaded(
                    status.value.copy(
                        members = status.value.members.map {
                            if (it.participantId == member.participantId) it.copy(absence = absence) else it
                        },
                    ),
                )
            }
            _feedback.value = when {
                member.isViewer && out -> LeaguesFeedback(R.string.leagues_availability_saved_own_out)
                member.isViewer -> LeaguesFeedback(R.string.leagues_availability_saved_own_available)
                out -> LeaguesFeedback(R.string.leagues_availability_saved_out, args = listOf(member.name))
                else -> LeaguesFeedback(R.string.leagues_availability_saved_available, args = listOf(member.name))
            }
            onDone()
        }) { repository.setAvailability(teamId, member.participantId, out, reason, note, expectedReturn) }

    fun transferCaptaincy(member: TeamDetail.Member, leagues: List<TeamDetail.CaptainedLeague>, onDone: () -> Unit) {
        if (leagues.isEmpty()) return
        save(onDone = {
            _feedback.value = if (leagues.size == 1) {
                LeaguesFeedback(R.string.leagues_hand_over_success, args = listOf(leagues[0].name, member.name))
            } else {
                LeaguesFeedback(R.string.leagues_hand_over_success_many, args = listOf(leagues.size.toString(), member.name))
            }
            onDone()
        }) { repository.transferCaptaincy(teamId, leagues.map { it.id }, member.participantId) }
    }

    /** [icon] is what the sheet shows; it is sent only when it differs from the saved one. */
    fun updateBranding(
        icon: TeamIcon?,
        abbreviation: String,
        primary: List<String>,
        homeJersey: List<String>,
        awayJersey: List<String>,
        onDone: () -> Unit,
    ) {
        val saved = (_state.value as? LoadStatus.Loaded)?.value?.branding?.icon?.id
        val change = when {
            icon?.id == saved -> TeamIconChange.Unchanged
            icon == null -> TeamIconChange.Remove
            else -> TeamIconChange.Set(icon.id)
        }
        save(onDone = {
            _feedback.value = LeaguesFeedback(R.string.leagues_branding_saved)
            onDone()
        }) { repository.updateBranding(teamId, abbreviation, primary, homeJersey, awayJersey, change) }
    }

    /** When a save reads the team again: before its sheet closes, or behind it. */
    private enum class Refetch { First, Afterward }

    /** Runs a roster mutation, then refetches so every row reflects it. */
    private fun save(refetch: Refetch = Refetch.First, onDone: () -> Unit, action: suspend () -> Unit) {
        _saving.value = true
        _actionError.value = null
        viewModelScope.launch {
            try {
                action()
                if (refetch == Refetch.First) refreshTeam()
                onDone()
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _actionError.value = e.toServerUiText(R.string.design_generic_error)
                return@launch
            } finally {
                _saving.value = false
            }
            if (refetch == Refetch.Afterward) refreshTeam()
        }
    }

    private suspend fun refreshTeam() {
        suspendRunCatching { repository.team(teamId) }.onSuccess { _state.value = LoadStatus.Loaded(it) }
    }

    fun createInvite(team: Id) {
        _creatingInvite.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                _inviteUrl.value = repository.createInviteLink(team)
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _error.value = e.toServerUiText(R.string.leagues_team_invite_error)
            } finally {
                _creatingInvite.value = false
            }
        }
    }
}

/**
 * The accept screen for a team invite link: the invite read anonymously, then
 * again as the viewer once they sign in, and `acceptTeamInvite`.
 */
class TeamInviteViewModel(private val repository: LeaguesRepository) : ViewModel() {
    sealed interface Status {
        data object Loading : Status
        data object Failed : Status
        data object NotFound : Status
        data class Loaded(val invite: TeamInvite) : Status
    }

    private val _status = MutableStateFlow<Status>(Status.Loading)
    val status: StateFlow<Status> = _status.asStateFlow()

    private val _accepting = MutableStateFlow(false)
    val accepting: StateFlow<Boolean> = _accepting.asStateFlow()

    /** The team the viewer just joined. */
    private val _joined = MutableStateFlow<Pair<Id, String>?>(null)
    val joined: StateFlow<Pair<Id, String>?> = _joined.asStateFlow()

    private val _error = MutableStateFlow<UiText?>(null)
    val error: StateFlow<UiText?> = _error.asStateFlow()

    private var token = ""

    fun load(token: String) {
        this.token = token
        if (_status.value !is Status.Loaded) _status.value = Status.Loading
        viewModelScope.launch {
            try {
                _status.value = repository.teamInvite(token)?.let { Status.Loaded(it) } ?: Status.NotFound
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (_status.value !is Status.Loaded) _status.value = Status.Failed
            }
        }
    }

    fun accept() {
        val invite = (_status.value as? Status.Loaded)?.invite ?: return
        if (_accepting.value) return
        _accepting.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                _joined.value = repository.acceptInvite(token) ?: (invite.teamId to invite.teamName)
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _error.value = e.toServerUiText(R.string.design_generic_error)
            } finally {
                _accepting.value = false
            }
        }
    }
}
