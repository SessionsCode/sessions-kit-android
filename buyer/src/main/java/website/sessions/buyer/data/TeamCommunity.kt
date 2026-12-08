package website.sessions.buyer.data

import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import website.sessions.core.graphql.OperationError
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import java.net.URI
import java.time.Instant
import java.time.LocalDate

/*
 * What a player does with their team and its fixtures — accepting an invite,
 * answering a fixture, substitutes, disputing a result, availability,
 * branding and handing over captaincy. The Kotlin twin of the iOS
 * `TeamCommunityModels.swift`, read from the same web documents.
 */

// region Domain

/** Whether a player expects to be at a fixture — `FixtureResponseStatus`. */
enum class FixtureAnswer(val wire: String) {
    Playing("playing"),
    NotPlaying("notPlaying"),
    Unsure("unsure"),
    ;

    companion object {
        fun of(wire: String?): FixtureAnswer? = entries.firstOrNull { it.wire == wire }
    }
}

/** A rostered player's standing absence: why, until when, and what they said. */
data class TeamAbsence(
    /** `injured`, `away`, `other`, or null for no reason given. */
    val reason: String?,
    val note: String?,
    val expectedReturn: LocalDate?,
    val since: Instant?,
)

data class LineupPlayer(
    /** The place they hold — what removing a substitute cancels. */
    val bookingId: Id,
    val participantId: Id,
    val name: String,
    val photoUrl: String?,
    val isSubstitute: Boolean,
    /** Out for this fixture: the reason (null when none given). */
    val isOut: Boolean,
    val absenceReason: String?,
    val expectedReturn: LocalDate?,
    val isViewer: Boolean,
    /** Their own answer, or a teammate's for a captain of this side. */
    val canRespond: Boolean,
    val answer: FixtureAnswer?,
    /** A captain wrote the answer down on the player's behalf. */
    val relayed: Boolean,
) {
    /** Not playing — said so, or out with no answer since — recedes. */
    val isSubdued: Boolean get() = answer == FixtureAnswer.NotPlaying || (answer == null && isOut)
}

/** One side of a fixture as the viewer may see it. */
/** One count in a lineup's attendance line. */
enum class AttendanceKind { Playing, Out, Unsure, ToAnswer }

/** A heading in the team sheet's grouped list, in its order. */
enum class AnswerGroup { Playing, Unsure, NotPlaying, NoAnswer }

data class FixtureLineup(
    val teamId: Id,
    val teamName: String,
    val viewerIsMember: Boolean,
    /** A captain of this side may add and remove substitutes. */
    val viewerCanEdit: Boolean,
    val playingCount: Int,
    val notPlayingCount: Int,
    val unsureCount: Int,
    val awaitingCount: Int,
    val players: List<LineupPlayer>,
) {
    val viewerPlayer: LineupPlayer? get() = players.firstOrNull { it.isViewer }
    val substituteCount: Int get() = players.count { it.isSubstitute }

    /**
     * The side's attendance line: only the counts that aren't zero, in order
     * — playing, out, unsure, still to answer — counted across the whole
     * side, so they add up even where the names are not shared. "5 to
     * answer" alone when nobody has answered; empty with no one to count.
     */
    val attendance: List<Pair<AttendanceKind, Int>>
        get() = listOf(
            AttendanceKind.Playing to playingCount,
            AttendanceKind.Out to notPlayingCount,
            AttendanceKind.Unsure to unsureCount,
            AttendanceKind.ToAnswer to awaitingCount,
        ).filter { it.second > 0 }

    /**
     * The viewer may read what each player has said: their own side, or staff
     * (who may edit either side). An opposing captain sees only the other
     * side's captain, so that side stays a plain list.
     */
    val showsAnswers: Boolean get() = viewerIsMember || viewerCanEdit

    /**
     * The players grouped by answer — Playing, Unsure, Not playing, No answer
     * — leaving out an empty group, each in the side's own order. Someone out
     * with no answer since sits under Not playing, as the counts have them.
     */
    val answerGroups: List<Pair<AnswerGroup, List<LineupPlayer>>>
        get() {
            fun groupOf(player: LineupPlayer): AnswerGroup = when (player.answer) {
                FixtureAnswer.Playing -> AnswerGroup.Playing
                FixtureAnswer.Unsure -> AnswerGroup.Unsure
                FixtureAnswer.NotPlaying -> AnswerGroup.NotPlaying
                null -> if (player.isOut) AnswerGroup.NotPlaying else AnswerGroup.NoAnswer
            }
            return AnswerGroup.entries.mapNotNull { group ->
                players.filter { groupOf(it) == group }.takeIf { it.isNotEmpty() }?.let { group to it }
            }
        }

    companion object {
        /** Who can play first, then substitutes, last who is out — the web's `orderLineupPlayers`. */
        fun order(players: List<LineupPlayer>): List<LineupPlayer> =
            players.sortedBy { if (it.isOut) 2 else if (it.isSubstitute) 1 else 0 }

        /** The viewer's side leads. */
        fun ordered(lineups: List<FixtureLineup>): List<FixtureLineup> =
            lineups.sortedBy { if (it.viewerIsMember) 0 else 1 }
    }
}

data class SubstitutePolicy(
    val allowed: Boolean,
    val maxPerGame: Int?,
    val maxGamesPerPerson: Int?,
    val allowOtherRosters: Boolean,
)

/** Whether a side has room for another substitute, and which rule stops it. */
sealed interface SubstituteRoom {
    data object Open : SubstituteRoom
    data object NotAllowed : SubstituteRoom
    data class PerGame(val max: Int) : SubstituteRoom

    companion object {
        fun check(policy: SubstitutePolicy?, substitutesOnSide: Int): SubstituteRoom {
            policy ?: return Open
            if (!policy.allowed) return NotAllowed
            val max = policy.maxPerGame
            if (max != null && substitutesOnSide >= max) return PerGame(max)
            return Open
        }
    }
}

/** A team's abbreviation and its three colour sets, as `#rrggbb`. */
/** A team's uploaded square icon; [url] is already absolute. */
data class TeamIcon(val id: Id, val url: String?)

/** What a branding save does to the icon: leave it, clear it, or point it at an upload. */
sealed interface TeamIconChange {
    data object Unchanged : TeamIconChange
    data object Remove : TeamIconChange
    data class Set(val id: Id) : TeamIconChange
}

data class TeamBranding(
    /** The uploaded icon, when there is one. */
    val icon: TeamIcon? = null,
    val abbreviation: String = "",
    val authoredAbbreviation: String? = null,
    val primary: List<String> = emptyList(),
    val homeJersey: List<String> = emptyList(),
    val awayJersey: List<String> = emptyList(),
) {
    companion object {
        /** The server caps each set at four colours. */
        const val MAX_COLORS = 4
    }
}

/** The invite a shared link names, as the accept screen reads it. */
data class TeamInvite(
    val teamId: Id,
    val teamName: String,
    val inviterName: String?,
    /** `pending`, `accepted`, `declined`. */
    val status: String,
    val email: String?,
    val leagues: List<String>,
    val roster: List<Teammate>,
    val rosterOverflow: Int,
    val viewerIsMember: Boolean,
    val viewerEmail: String?,
) {
    data class Teammate(
        val id: Id,
        val name: String,
        val isCaptain: Boolean,
        val isSubstitute: Boolean,
        val photoUrl: String?,
    )

    /** The invite was addressed to someone else; the server refuses that accept. */
    val signedInAsSomeoneElse: Boolean
        get() {
            if (status != "pending" || email == null || viewerEmail == null) return false
            return email.trim().lowercase() != viewerEmail.trim().lowercase()
        }

    companion object {
        /** How many teammates the invite screen lists before folding the rest. */
        const val ROSTER_LIMIT = 6
    }
}

/** Reads a team invite out of the link a captain shares: `/teams/invite/<token>`, or `/@handle/teams/invite/<token>`. */
object TeamInviteLink {
    fun token(url: String, hosts: List<String>): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return null
        val host = uri.host?.lowercase() ?: return null
        if (hosts.none { it.lowercase() == host }) return null
        var segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        if (segments.firstOrNull()?.startsWith("@") == true) segments = segments.drop(1)
        if (segments.size != 3 || segments[0] != "teams" || segments[1] != "invite") return null
        return segments[2].trim().takeIf { it.isNotEmpty() }
    }
}

// endregion

// region Wire

@Serializable internal data class PhotoDto(val id: Id? = null, val url: String? = null, val thumbhash: String? = null)
@Serializable internal data class PersonDto(val id: Id, val name: String = "", val avatar: PhotoDto? = null)
@Serializable internal data class AvailabilityDto(
    val status: String = "available",
    val reason: String? = null,
    val note: String? = null,
    val expectedReturn: String? = null,
    @Contextual val since: Instant? = null,
)
@Serializable internal data class SubstitutePolicyDto(
    val allowed: Boolean = true,
    val maxPerGame: Int? = null,
    val maxGamesPerPerson: Int? = null,
    val allowOtherRosters: Boolean = true,
)
@Serializable internal data class FixtureActivityDto(val id: Id, val name: String = "", val substitutePolicy: SubstitutePolicyDto? = null)
@Serializable internal data class ResponseDto(val id: Id, val status: String, val note: String? = null, val recordedBy: IdOnlyDto? = null)
@Serializable internal data class LineupPlayerDto(
    val booking: IdOnlyDto,
    val participant: PersonDto,
    val role: String = "regular",
    val availability: AvailabilityDto? = null,
    val isViewer: Boolean = false,
    val viewerCanRespond: Boolean = false,
    val response: ResponseDto? = null,
)
@Serializable internal data class LineupDto(
    val team: NamedRefDto,
    val viewerIsMember: Boolean = false,
    val viewerCanEdit: Boolean = false,
    val playingCount: Int = 0,
    val notPlayingCount: Int = 0,
    val unsureCount: Int = 0,
    val awaitingCount: Int = 0,
    val players: List<LineupPlayerDto> = emptyList(),
)

@Serializable internal data class AbbreviationDto(val display: String = "", val authored: String? = null)
@Serializable internal data class ColorSetDto(val values: List<String> = emptyList())
@Serializable internal data class TeamColorsDto(
    val primary: ColorSetDto = ColorSetDto(),
    val homeJersey: ColorSetDto = ColorSetDto(),
    val awayJersey: ColorSetDto = ColorSetDto(),
)
@Serializable internal data class CaptainedDivisionDto(val id: Id, val name: String = "", val activity: NamedRefDto? = null)
@Serializable internal data class ViewerMemberDto(val id: Id, val role: String = "regular", val participant: IdOnlyDto? = null)

@Serializable internal data class TeamInviteData(val me: InviteMeDto? = null, val teamInvite: TeamInviteDto? = null)
@Serializable internal data class InviteMeDto(val user: InviteUserDto? = null)
@Serializable internal data class InviteUserDto(val id: Id, val email: String? = null)
@Serializable internal data class InviterNameDto(val full: String? = null)
@Serializable internal data class InviterDto(val id: Id, val name: InviterNameDto? = null)
@Serializable internal data class InviteMemberDto(val id: Id, val role: String = "regular", val status: String? = null, val participant: PersonDto)
@Serializable internal data class InviteBusinessDto(val id: Id, val name: String = "")
@Serializable internal data class InviteActivityDto(val id: Id, val name: String = "", val business: InviteBusinessDto? = null)
@Serializable internal data class InviteDivisionDto(val id: Id, val name: String = "", val activity: InviteActivityDto? = null)
@Serializable internal data class InviteTeamDto(
    val id: Id,
    val name: String,
    val playerCount: Int = 0,
    val viewerMember: IdOnlyDto? = null,
    val members: List<InviteMemberDto> = emptyList(),
    val divisions: List<InviteDivisionDto> = emptyList(),
)
@Serializable internal data class TeamInviteDto(
    val id: Id,
    val status: String,
    val email: String? = null,
    val invitedBy: InviterDto? = null,
    val team: InviteTeamDto,
)
@Serializable internal data class AcceptInviteData(val acceptTeamInvite: AcceptInvitePayload)
@Serializable internal data class AcceptInvitePayload(val team: NamedRefDto? = null, val errors: List<OperationError> = emptyList())

@Serializable internal data class RecordResponseData(val recordFixtureResponse: ErrorsOnlyPayload)
@Serializable internal data class AddSubstituteData(val addMatchSubstitute: ErrorsOnlyPayload)
@Serializable internal data class RemoveSubstituteData(val removeMatchSubstitute: ErrorsOnlyPayload)
@Serializable internal data class DisputeMatchData(val disputeMatch: ErrorsOnlyPayload)
@Serializable internal data class SetAvailabilityData(val setTeamMemberAvailability: ErrorsOnlyPayload)
@Serializable internal data class TransferCaptaincyData(val transferTeamCaptaincy: ErrorsOnlyPayload)
@Serializable internal data class UpdateTeamData(val updateTeam: UpdateTeamPayload)
@Serializable internal data class UpdateTeamPayload(val team: IdOnlyDto? = null, val errors: List<OperationError> = emptyList())

@Serializable internal data class TeamInviteTokenVars(val token: String)
/** `participant` null answers for the viewer; `explicitNulls = false` leaves it out. */
@Serializable internal data class RecordResponseVars(val session: EntityRef, val status: String, val participant: EntityRef?)
@Serializable internal data class MatchSubstituteInput(val name: String, val email: String?)
@Serializable internal data class AddSubstituteVars(val session: EntityRef, val team: EntityRef, val player: MatchSubstituteInput)
@Serializable internal data class BookingRefVars(val booking: EntityRef)
/** `sets` null (a "something else" complaint) is left out by `explicitNulls = false`. */
@Serializable internal data class DisputeVars(val session: EntityRef, val reason: String, val sets: List<MatchSetInput>? = null)
@Serializable internal data class SetAvailabilityVars(
    val team: EntityRef,
    val participant: EntityRef,
    val status: String,
    val reason: String?,
    val note: String?,
    val expectedReturn: String?,
)
@Serializable internal data class TeamColorsInput(val primary: List<String>, val homeJersey: List<String>, val awayJersey: List<String>)
/**
 * `icon` must be omitted to leave it, and an explicit `null` to remove it —
 * which `explicitNulls = false` can't say — so these are encoded by hand.
 */
@Serializable(with = UpdateTeamVarsSerializer::class)
internal data class UpdateTeamVars(val id: String, val abbreviation: String, val colors: TeamColorsInput, val icon: TeamIconChange)

internal object UpdateTeamVarsSerializer : kotlinx.serialization.KSerializer<UpdateTeamVars> {
    override val descriptor = JsonObject.serializer().descriptor
    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: UpdateTeamVars) {
        val fields = buildMap<String, JsonElement> {
            put("id", JsonPrimitive(value.id))
            put("abbreviation", JsonPrimitive(value.abbreviation))
            put(
                "colors",
                JsonObject(
                    mapOf(
                        "primary" to JsonArray(value.colors.primary.map(::JsonPrimitive)),
                        "homeJersey" to JsonArray(value.colors.homeJersey.map(::JsonPrimitive)),
                        "awayJersey" to JsonArray(value.colors.awayJersey.map(::JsonPrimitive)),
                    ),
                ),
            )
            when (val icon = value.icon) {
                TeamIconChange.Unchanged -> Unit
                TeamIconChange.Remove -> put("icon", JsonNull)
                is TeamIconChange.Set -> put("icon", JsonObject(mapOf("id" to JsonPrimitive(icon.id.raw))))
            }
        }
        encoder.encodeSerializableValue(JsonObject.serializer(), JsonObject(fields))
    }
    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): UpdateTeamVars = error("Input only")
}
@Serializable internal data class TransferCaptaincyVars(val team: EntityRef, val divisions: List<EntityRef>, val participant: EntityRef)

// endregion

// region Mapping

internal fun AvailabilityDto?.toAbsence(): TeamAbsence? {
    if (this == null || status != "out") return null
    return TeamAbsence(
        reason = reason,
        note = note?.takeIf { it.isNotBlank() },
        expectedReturn = LeagueFormat.day(expectedReturn),
        since = since,
    )
}

internal fun LineupDto.toLineup() = FixtureLineup(
    teamId = team.id,
    teamName = team.name,
    viewerIsMember = viewerIsMember,
    viewerCanEdit = viewerCanEdit,
    playingCount = playingCount,
    notPlayingCount = notPlayingCount,
    unsureCount = unsureCount,
    awaitingCount = awaitingCount,
    players = FixtureLineup.order(
        players.map { p ->
            val out = p.availability?.status == "out"
            LineupPlayer(
                bookingId = p.booking.id,
                participantId = p.participant.id,
                name = p.participant.name,
                photoUrl = p.participant.avatar?.url,
                isSubstitute = p.role == "substitute",
                isOut = out,
                absenceReason = if (out) p.availability?.reason else null,
                expectedReturn = if (out) LeagueFormat.day(p.availability?.expectedReturn) else null,
                isViewer = p.isViewer,
                canRespond = p.viewerCanRespond,
                answer = FixtureAnswer.of(p.response?.status),
                relayed = p.response?.recordedBy != null,
            )
        },
    ),
)

internal fun SubstitutePolicyDto.toPolicy() = SubstitutePolicy(allowed, maxPerGame, maxGamesPerPerson, allowOtherRosters)

internal fun TeamInviteData.toInvite(): TeamInvite? {
    val invite = teamInvite ?: return null
    val active = invite.team.members
        .filter { it.status != "alumnus" }
        .sortedBy { if (it.role == "captain") 0 else 1 }
    return TeamInvite(
        teamId = invite.team.id,
        teamName = invite.team.name,
        inviterName = invite.invitedBy?.name?.full?.takeIf { it.isNotBlank() },
        status = invite.status,
        email = invite.email,
        leagues = invite.team.divisions.map { d ->
            d.activity?.let { listOfNotNull(it.name, it.business?.name).joinToString(" · ") } ?: d.name
        },
        roster = active.take(TeamInvite.ROSTER_LIMIT).map {
            TeamInvite.Teammate(
                id = it.id,
                name = it.participant.name,
                isCaptain = it.role == "captain",
                isSubstitute = it.role == "substitute",
                photoUrl = it.participant.avatar?.url,
            )
        },
        rosterOverflow = (active.size - TeamInvite.ROSTER_LIMIT).coerceAtLeast(0),
        viewerIsMember = invite.team.viewerMember != null,
        viewerEmail = me?.user?.email,
    )
}

// endregion

// region Image upload

/**
 * An upload's host-relative URL (`/assets/images/…`, from
 * `GraphQlClient.uploadImage`) made absolute against [origin] — the web's
 * `absoluteAssetUrl`.
 */
fun absoluteAssetUrl(origin: String, url: String): String =
    if (url.startsWith("http://") || url.startsWith("https://")) url else URI(origin).resolve(url).toString()

// endregion
