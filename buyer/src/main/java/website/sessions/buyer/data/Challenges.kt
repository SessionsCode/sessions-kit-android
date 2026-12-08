package website.sessions.buyer.data

import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import java.time.Instant

/**
 * Challenge documents, transcribed from the iOS `SessionsVerticals` module's
 * `ChallengeOperations.swift`, which reads them from the web's own:
 * `ChallengeDetailsPage`, `ChallengeDetailsPageViewer`,
 * `AcknowledgeChallengeCelebration` and `CelebrationAchievementShare`.
 */
internal object ChallengeDocuments {
    const val CHALLENGE_DETAIL_NAME = "ChallengeDetail"
    val CHALLENGE_DETAIL = """
        query ChallengeDetail(${'$'}id: ID!) {
          challenge(id: ${'$'}id) {
            id
            name
            description
            startAt
            endAt
            sessionCount
            registrationCount
            public
            leaderboardEnabled
            leaderboardNameDisplay
            accentColor
            secondaryColor
            completedColors { accentColor secondaryColor }
            leaderColors { accentColor secondaryColor }
            winnerColors { accentColor secondaryColor }
            leaderboard {
              rank
              completedSessionCount
              completed
              displayName
              anonymous
            }
          }
        }
    """

    const val VIEWER_REGISTRATIONS_NAME = "ChallengeViewerRegistrations"
    val VIEWER_REGISTRATIONS = """
        query ChallengeViewerRegistrations {
          me {
            challengeRegistrations(first: 50) {
              nodes {
                id
                challenge {
                  id
                  name
                  sessionCount
                  business { handle }
                  accentColor
                  secondaryColor
                  completedColors { accentColor secondaryColor }
                  leaderColors { accentColor secondaryColor }
                  winnerColors { accentColor secondaryColor }
                }
                alias
                progress {
                  completedSessionCount
                  remainingSessionCount
                  percentComplete
                  completed
                }
                completedAt
                celebrationPending
                attendance {
                  start
                  end
                  today
                  sessionCount
                  days { date sessionCount participantCount }
                }
                leaderboardEntry {
                  rank
                  won
                  completedSessionCount
                  completed
                  displayName
                  anonymous
                }
              }
            }
          }
        }
    """

    const val ACKNOWLEDGE_CELEBRATION_NAME = "AcknowledgeChallengeCelebration"
    val ACKNOWLEDGE_CELEBRATION = """
        mutation AcknowledgeChallengeCelebration(${'$'}registration: EntityRef!) {
          acknowledgeChallengeCelebration(registration: ${'$'}registration) {
            registration {
              id
              celebrationPending
            }
            errors {
              message
            }
          }
        }
    """

    const val CREATE_ACHIEVEMENT_SHARE_NAME = "CreateAchievementShare"
    val CREATE_ACHIEVEMENT_SHARE = """
        mutation CreateAchievementShare(${'$'}achievement: ID!) {
          createAchievementShare(achievement: ${'$'}achievement) {
            share {
              token
              url {
                go
              }
            }
            errors {
              field
              message
            }
          }
        }
    """
}

// region Domain

/** A challenge's authored `oklch(…)` colours, converted for drawing in the UI layer. */
data class ChallengeColors(
    val accentColor: String?,
    val secondaryColor: String?,
    val completed: ChallengeColorPair?,
    val leader: ChallengeColorPair?,
    val winner: ChallengeColorPair?,
)

data class ChallengeColorPair(val accentColor: String, val secondaryColor: String?)

/** One row of a challenge's public board. */
data class ChallengeBoardEntry(
    val rank: Int,
    val completedSessionCount: Int,
    val completed: Boolean,
    val displayName: String,
    val anonymous: Boolean,
)

/** The viewer's own board row, from their registration. */
data class ChallengeViewerEntry(
    val rank: Int,
    val won: Boolean,
    val completedSessionCount: Int,
    val displayName: String,
    val anonymous: Boolean,
)

data class ChallengeDetail(
    val id: Id,
    val name: String,
    val description: String?,
    val startAt: Instant?,
    val endAt: Instant?,
    val sessionCount: Int,
    val registrationCount: Int,
    /** A non-public challenge has no board, whatever its own setting says. */
    val showsLeaderboard: Boolean,
    val leaderboard: List<ChallengeBoardEntry>,
    val colors: ChallengeColors,
    /** `FIRST_NAME`, `FULL_NAME` or `ALIAS` — how an entrant is listed. */
    val leaderboardNameDisplay: String = "FIRST_NAME",
) {
    /** An alias board asks for one when joining; every other board only says how you'll appear. */
    val asksForAlias: Boolean get() = showsLeaderboard && leaderboardNameDisplay == "ALIAS"
}

/** A day of attendance, `YYYY-MM-DD` in the business's time zone. */
data class ChallengeAttendanceDay(val date: String, val sessionCount: Int)

/** `ChallengeRegistration.attendance`: the window, today, and the days something happened on. */
data class ChallengeAttendance(val start: String, val end: String, val today: String, val days: List<ChallengeAttendanceDay>)

/** The signed-in viewer's registration on one challenge. */
data class ChallengeViewerRegistration(
    val id: Id,
    val challengeId: Id,
    /** The board name they chose. None for a sign-up made by buying a pass. */
    val alias: String?,
    val challengeName: String,
    val goal: Int,
    val businessHandle: String?,
    val completedSessionCount: Int,
    val fraction: Float,
    val completed: Boolean,
    val completedAt: Instant?,
    val celebrationPending: Boolean,
    val entry: ChallengeViewerEntry?,
    val colors: ChallengeColors,
    /** The days they turned up, for the calendar. */
    val attendance: ChallengeAttendance? = null,
)

/**
 * The board minus the viewer's own row (`withoutViewerEntry`): the FIRST row
 * matching their rank, count and display name.
 */
fun List<ChallengeBoardEntry>.withoutViewer(viewer: ChallengeViewerEntry?): List<ChallengeBoardEntry> {
    if (viewer == null) return this
    val index = indexOfFirst {
        it.rank == viewer.rank &&
            it.completedSessionCount == viewer.completedSessionCount &&
            it.displayName == viewer.displayName
    }
    if (index == -1) return this
    return toMutableList().also { it.removeAt(index) }
}

// endregion

class ChallengesRepository(private val client: GraphQlClient) {

    /** One challenge with its public board; null when it doesn't exist. */
    suspend fun challenge(id: Id): ChallengeDetail? {
        val data: ChallengeDetailData = client.execute(
            ChallengeDocuments.CHALLENGE_DETAIL_NAME, ChallengeDocuments.CHALLENGE_DETAIL, ChallengeIdVars(id),
        )
        val c = data.challenge ?: return null
        return ChallengeDetail(
            id = c.id,
            name = c.name,
            description = c.description?.takeIf { it.isNotBlank() },
            startAt = c.startAt,
            endAt = c.endAt,
            sessionCount = c.sessionCount,
            registrationCount = c.registrationCount,
            showsLeaderboard = c.isPublic && c.leaderboardEnabled,
            leaderboardNameDisplay = c.leaderboardNameDisplay ?: "FIRST_NAME",
            leaderboard = c.leaderboard.map {
                ChallengeBoardEntry(it.rank, it.completedSessionCount, it.completed, it.displayName, it.anonymous)
            },
            colors = ChallengeColors(
                c.accentColor, c.secondaryColor,
                c.completedColors?.toPair(), c.leaderColors?.toPair(), c.winnerColors?.toPair(),
            ),
        )
    }

    /** The viewer's challenge registrations; empty when signed out. */
    suspend fun viewerRegistrations(): List<ChallengeViewerRegistration> {
        val data: ViewerRegistrationsData = client.execute(
            ChallengeDocuments.VIEWER_REGISTRATIONS_NAME, ChallengeDocuments.VIEWER_REGISTRATIONS, EmptyVariables,
        )
        return data.me?.challengeRegistrations?.nodes.orEmpty().map { node ->
            val c = node.challenge
            ChallengeViewerRegistration(
                id = node.id,
                challengeId = c.id,
                alias = node.alias?.takeIf { it.isNotBlank() },
                challengeName = c.name,
                goal = c.sessionCount,
                businessHandle = c.business?.handle,
                completedSessionCount = node.progress.completedSessionCount,
                fraction = node.progress.percentComplete.toFloat().coerceIn(0f, 1f),
                completed = node.progress.completed,
                completedAt = node.completedAt,
                celebrationPending = node.celebrationPending,
                entry = node.leaderboardEntry?.let {
                    ChallengeViewerEntry(it.rank, it.won, it.completedSessionCount, it.displayName, it.anonymous)
                },
                colors = ChallengeColors(
                    c.accentColor, c.secondaryColor,
                    c.completedColors?.toPair(), c.leaderColors?.toPair(), c.winnerColors?.toPair(),
                ),
                attendance = node.attendance?.let { a ->
                    ChallengeAttendance(a.start, a.end, a.today, a.days.map { ChallengeAttendanceDay(it.date, it.sessionCount) })
                },
            )
        }
    }

    /** Stamps a finish's celebration seen, so no other visit or device replays it. */
    suspend fun acknowledgeCelebration(registration: Id) {
        val data: AcknowledgeData = client.execute(
            ChallengeDocuments.ACKNOWLEDGE_CELEBRATION_NAME,
            ChallengeDocuments.ACKNOWLEDGE_CELEBRATION,
            RegistrationRefVars(EntityRef(registration)),
        )
        if (data.acknowledgeChallengeCelebration.errors.isNotEmpty()) {
            throw OperationException(data.acknowledgeChallengeCelebration.errors)
        }
    }

    /**
     * Mints (or reuses) the private share link for a completed challenge and
     * returns its public `go` URL.
     */
    suspend fun createAchievementShare(registration: Id): String {
        val data: CreateShareData = client.execute(
            ChallengeDocuments.CREATE_ACHIEVEMENT_SHARE_NAME,
            ChallengeDocuments.CREATE_ACHIEVEMENT_SHARE,
            AchievementVars(achievementId(registration)),
        )
        val payload = data.createAchievementShare
        if (payload.errors.isNotEmpty()) throw OperationException(payload.errors)
        return payload.share?.url?.go ?: error("No share link")
    }

    companion object {
        /** `createAchievementShare`'s descriptor for a completed challenge: `c_` + the registration's row id. */
        fun achievementId(registration: Id): String {
            val raw = registration.raw
            val row = if (raw.startsWith("gid://")) raw.substringAfterLast('/') else raw
            return "c_$row"
        }
    }
}

// region DTOs
@Serializable private data class ChallengeIdVars(val id: Id)
@Serializable private data class RegistrationRefVars(val registration: EntityRef)
@Serializable private data class AchievementVars(val achievement: String)

@Serializable private data class ColorPairDto(val accentColor: String, val secondaryColor: String? = null) {
    fun toPair() = ChallengeColorPair(accentColor, secondaryColor)
}

@Serializable private data class ChallengeDetailData(val challenge: ChallengeDetailDto? = null)
@Serializable private data class ChallengeDetailDto(
    val id: Id,
    val name: String = "",
    val description: String? = null,
    @Contextual val startAt: Instant? = null,
    @Contextual val endAt: Instant? = null,
    val sessionCount: Int = 0,
    val registrationCount: Int = 0,
    @SerialName("public") val isPublic: Boolean = false,
    val leaderboardEnabled: Boolean = false,
    val leaderboardNameDisplay: String? = null,
    val accentColor: String? = null,
    val secondaryColor: String? = null,
    val completedColors: ColorPairDto? = null,
    val leaderColors: ColorPairDto? = null,
    val winnerColors: ColorPairDto? = null,
    val leaderboard: List<BoardEntryDto> = emptyList(),
)
@Serializable private data class BoardEntryDto(
    val rank: Int,
    val completedSessionCount: Int = 0,
    val completed: Boolean = false,
    val displayName: String = "",
    val anonymous: Boolean = false,
)

@Serializable private data class ViewerRegistrationsData(val me: ViewerMeDto? = null)
@Serializable private data class ViewerMeDto(val challengeRegistrations: ViewerRegConn = ViewerRegConn())
@Serializable private data class AttendanceDto(
    val start: String,
    val end: String,
    val today: String,
    val days: List<AttendanceDayDto> = emptyList(),
)
@Serializable private data class AttendanceDayDto(val date: String, val sessionCount: Int = 0)
@Serializable private data class ViewerRegConn(val nodes: List<ViewerRegDto> = emptyList())
@Serializable private data class ViewerRegDto(
    val id: Id,
    val challenge: ViewerChallengeDto,
    val alias: String? = null,
    val progress: ProgressDto = ProgressDto(),
    @Contextual val completedAt: Instant? = null,
    val celebrationPending: Boolean = false,
    val attendance: AttendanceDto? = null,
    val leaderboardEntry: ViewerEntryDto? = null,
)
@Serializable private data class ViewerChallengeDto(
    val id: Id,
    val name: String = "",
    val sessionCount: Int = 0,
    val business: BusinessHandleDto? = null,
    val accentColor: String? = null,
    val secondaryColor: String? = null,
    val completedColors: ColorPairDto? = null,
    val leaderColors: ColorPairDto? = null,
    val winnerColors: ColorPairDto? = null,
)
@Serializable private data class ViewerEntryDto(
    val rank: Int,
    val won: Boolean = false,
    val completedSessionCount: Int = 0,
    val completed: Boolean = false,
    val displayName: String = "",
    val anonymous: Boolean = false,
)

@Serializable private data class AcknowledgeData(val acknowledgeChallengeCelebration: AcknowledgePayload)
@Serializable private data class AcknowledgePayload(val errors: List<OperationError> = emptyList())

@Serializable private data class CreateShareData(val createAchievementShare: CreateSharePayload)
@Serializable private data class CreateSharePayload(
    val share: ShareDto? = null,
    val errors: List<OperationError> = emptyList(),
)
@Serializable private data class ShareDto(val token: String, val url: ShareUrlDto)
@Serializable private data class ShareUrlDto(val go: String)
// endregion
