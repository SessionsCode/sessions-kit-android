package website.sessions.buyer.data

/**
 * League documents, transcribed from the iOS `SessionsVerticals` module's
 * `LeagueOperations.swift` so both platforms read and write the same fields.
 * The checkout pair keeps the web's `LeagueEntryCheckout` /
 * `CompleteLeagueEntryPurchase` names, which are in `CHECKOUT_OPERATION_NAMES`.
 */
internal object LeagueDocuments {
    const val BUSINESS_LEAGUES_NAME = "BusinessLeagues"
    val BUSINESS_LEAGUES = """
        query BusinessLeagues(${'$'}handle: String!) {
          business(handle: ${'$'}handle) {
            id
            leagues: activities(first: 50, filter: { structures: [league] }) {
              nodes {
                id name type description startDate endDate
                coverImage { url(width: 800) thumbhash }
                registration {
                  status
                  price { team individual }
                  # When sign-ups open: "Opens <date>" rather than Open until then.
                  opensAt { fixed beforeStart { minutes hours days } }
                }
                divisions {
                  id isFull isFullIndividuals
                  registration { status restrictions { teams { allowed } individuals { allowed } } }
                }
                availableLocations { id name }
              }
            }
          }
        }
    """

    const val LEAGUE_DETAILS_NAME = "LeagueDetails"
    val LEAGUE_DETAILS = """
        query LeagueDetails(${'$'}id: ID!) {
          me {
            user { id }
            teams { id name playerCount divisions { id } }
          }
          activity(id: ${'$'}id) {
            id name type description startDate endDate price stripePublishableKey
            coverImage { url(width: 1200) thumbhash }
            business { id handle name }
            registration {
              status
              scope
              opensAt { fixed beforeStart { minutes hours days } }
              closesAt { fixed beforeStart { minutes hours days } }
              price { team individual }
              restrictions { teams { allowed } individuals { allowed } }
            }
            teamRegistrationPriceTiers { priceCents until label }
            individualRegistrationPriceTiers { priceCents until label }
            availableLocations { id name address latitude longitude }
            registrationBlocks {
              __typename
              ... on TextRegistrationBlock { key label placeholder helperText inputType required filters { kind values } }
              ... on ContractRegistrationBlock { title content helperText signatureRequired filters { kind values } }
              ... on SelectRegistrationBlock { key label helperText required options { value label } filters { kind values } }
              ... on AcknowledgementRegistrationBlock { key prompt label helperText required filters { kind values } }
              ... on EmailMarketingRegistrationBlock { descriptor filters { kind values } }
              ... on SectionHeaderRegistrationBlock { sectionTitle: title subtitle filters { kind values } }
            }
            divisions {
              id name isFull isFullIndividuals
              registration { status restrictions { teams { allowed } individuals { allowed } } }
              teams { id name }
              standings {
                team {
                  id name
                  icon { id url(width: 96, height: 96) thumbhash }
                  abbreviation { display }
                  colors { primary { values textColors on } }
                }
                rank wins losses draws played forfeitWins forfeitLosses points
                setsWon setsLost scoreFor scoreAgainst
                form {
                  result sessionId opponent { id name }
                  setsFor setsAgainst scoreFor scoreAgainst forfeit playedAt
                  sets { for against }
                }
              }
            }
            standingsTable {
              rules { points { win draw loss forfeitWin forfeitLoss } tiebreakers custom }
              columns scoreUnit
            }
          }
        }
    """

    const val LEAGUE_SCHEDULE_NAME = "LeagueSchedule"
    val LEAGUE_SCHEDULE = """
        query LeagueSchedule(${'$'}id: ID!, ${'$'}after: String, ${'$'}filter: SessionFilter) {
          activity(id: ${'$'}id) {
            id
            sessions(first: 25, after: ${'$'}after, sort: startAsc, filter: ${'$'}filter) {
              nodes {
                id name startAt endAt status
                location { id name }
                myBooking { id }
                rules { scoringFamily winAt setCap fixedSetCount periodRules { count kind } }
                match {
                  id winner drawn forfeitedBy postponedAt reviewStatus
                  sets { id winner games { id scoreUs scoreThem } }
                  homeCompetitor { id name abbreviation colors { values textColors on } }
                  awayCompetitor { id name abbreviation colors { values textColors on } }
                  # The viewer's "are you playing?" for an upcoming row; the
                  # ids are what the fixture page's lineup types require.
                  lineups {
                    team { id name }
                    players {
                      booking { id }
                      participant { id }
                      isViewer viewerCanRespond
                      response { id status recordedBy { id } }
                    }
                  }
                }
              }
              pageInfo { endCursor hasNextPage }
            }
          }
        }
    """

    const val LEAGUE_FIXTURE_NAME = "LeagueFixture"
    val LEAGUE_FIXTURE = """
        query LeagueFixture(${'$'}id: ID!) {
          session(id: ${'$'}id) {
            id name startAt endAt status
            location { id name address latitude longitude }
            rules {
              scoringFamily winAt setCap fixedSetCount
              periodRules { count kind }
            }
            activity {
              id name business { id handle }
              substitutePolicy { allowed maxPerGame maxGamesPerPerson allowOtherRosters }
            }
            match {
              id winner drawn forfeitedBy postponedAt reviewStatus viewerCanReport
              dispute { resolved reason }
              sets { id winner games { id scoreUs scoreThem } }
              homeCompetitor { id name abbreviation colors { values textColors on } }
              awayCompetitor { id name abbreviation colors { values textColors on } }
              lineups {
                team { id name }
                viewerIsMember viewerCanEdit
                playingCount notPlayingCount unsureCount awaitingCount
                players {
                  booking { id }
                  participant { id name avatar { id url thumbhash } }
                  role
                  availability { status reason expectedReturn }
                  isViewer viewerCanRespond
                  response { id status note recordedBy { id } }
                }
              }
            }
          }
        }
    """

    const val MY_TEAMS_NAME = "MyTeams"
    val MY_TEAMS = """
        query MyTeams {
          me {
            teams {
              id name playerCount
              icon { url(width: 96, height: 96) thumbhash }
              viewerMember { id role }
              divisions { id name activity { id name startDate endDate business { id handle name } } }
            }
          }
        }
    """

    const val TEAM_DETAILS_NAME = "TeamDetails"
    val TEAM_DETAILS = """
        query TeamDetails(${'$'}id: ID!) {
          team(id: ${'$'}id) {
            id name playerCount
            icon { id url(width: 96, height: 96) thumbhash }
            abbreviation { display authored }
            colors { primary { values } homeJersey { values } awayJersey { values } }
            viewerMember { id role participant { id } }
            viewerCaptainOf { id name activity { id name } }
            # The team's own page on the web, where a captain updates the roster.
            url { go }
            members {
              id role status
              participant { id name avatar { id url(width: 96) thumbhash } }
              availability { status reason note expectedReturn since }
            }
            divisions {
              id name
              standings {
                team {
                  id name
                  icon { id url(width: 96, height: 96) thumbhash }
                  abbreviation { display }
                  colors { primary { values textColors on } }
                }
                rank wins losses draws played forfeitWins forfeitLosses points
                setsWon setsLost scoreFor scoreAgainst
                form {
                  result sessionId opponent { id name }
                  setsFor setsAgainst scoreFor scoreAgainst forfeit playedAt
                  sets { for against }
                }
              }
              activity {
                id name startDate endDate business { id handle }
                standingsTable {
                  rules { points { win draw loss forfeitWin forfeitLoss } tiebreakers custom }
                  columns scoreUnit
                }
              }
            }
          }
        }
    """

    const val CREATE_TEAM_NAME = "CreateTeam"
    val CREATE_TEAM = """
        mutation CreateTeam(${'$'}name: String!, ${'$'}icon: EntityRef) {
          createTeam(name: ${'$'}name, icon: ${'$'}icon) {
            team { id name playerCount }
            errors { field message }
          }
        }
    """

    const val ENTRY_CHECKOUT_NAME = "LeagueEntryCheckout"
    val ENTRY_CHECKOUT = """
        mutation LeagueEntryCheckout(
          ${'$'}items: [CheckoutItemInput!]!
          ${'$'}formData: [RegistrationDataInput!]
          ${'$'}giftCardCode: String
          ${'$'}attribution: AttributionInput
        ) {
          checkout(items: ${'$'}items, formData: ${'$'}formData, giftCardCode: ${'$'}giftCardCode, attribution: ${'$'}attribution) {
            purchase { id status bookings { id status division { id name } } }
            checkoutSession { clientSecret paymentId stripeAccountId }
            errors { field message formattedMessage }
          }
        }
    """

    const val COMPLETE_ENTRY_NAME = "CompleteLeagueEntryPurchase"
    val COMPLETE_ENTRY = """
        mutation CompleteLeagueEntryPurchase(${'$'}purchase: ID!) {
          completePurchase(purchase: ${'$'}purchase) {
            purchase { id status bookings { id status division { id name } } }
            errors { field message }
          }
        }
    """

    const val CREATE_INVITE_NAME = "CreateTeamInvite"
    val CREATE_INVITE = """
        mutation CreateTeamInvite(${'$'}team: EntityRef!) {
          createTeamInvite(team: ${'$'}team) {
            teamInvite { id token }
            errors { field message }
          }
        }
    """

    const val MARKETING_CONSENT_NAME = "SetMyEmailMarketingConsent"
    val MARKETING_CONSENT = """
        mutation SetMyEmailMarketingConsent(${'$'}business: EntityRef!) {
          setMyEmailMarketingConsent(business: ${'$'}business, action: grant) {
            errors { field message }
          }
        }
    """

    const val REPORT_SCORE_NAME = "ReportMatchScore"
    val REPORT_SCORE = """
        mutation ReportMatchScore(${'$'}session: EntityRef!, ${'$'}winner: MatchTeam, ${'$'}drawn: Boolean, ${'$'}sets: [MatchSetInput!]!) {
          reportMatchScore(session: ${'$'}session, winner: ${'$'}winner, drawn: ${'$'}drawn, sets: ${'$'}sets) {
            session { id match { id winner reviewStatus } }
            errors { field message }
          }
        }
    """

    const val REPORT_FORFEIT_NAME = "ReportMatchForfeit"
    val REPORT_FORFEIT = """
        mutation ReportMatchForfeit(${'$'}session: EntityRef!, ${'$'}forfeitedBy: MatchForfeitSide!) {
          reportMatchForfeit(session: ${'$'}session, forfeitedBy: ${'$'}forfeitedBy) {
            session { id match { id winner forfeitedBy reviewStatus } }
            errors { field message }
          }
        }
    """

    // region Team community: invites, answers, substitutes, disputes, the roster

    const val TEAM_INVITE_NAME = "TeamInvite"
    val TEAM_INVITE = """
        query TeamInvite(${'$'}token: String!) {
          me { user { id email } }
          teamInvite(token: ${'$'}token) {
            id status email
            invitedBy { id name { full } }
            team {
              id name playerCount
              viewerMember { id }
              members {
                id role status
                participant { id name avatar { id url thumbhash } }
              }
              divisions { id name activity { id name business { id name } } }
            }
          }
        }
    """

    const val ACCEPT_INVITE_NAME = "AcceptTeamInvite"
    val ACCEPT_INVITE = """
        mutation AcceptTeamInvite(${'$'}token: String!) {
          acceptTeamInvite(token: ${'$'}token) {
            team { id name }
            errors { field message }
          }
        }
    """

    const val RECORD_RESPONSE_NAME = "RecordFixtureResponse"
    val RECORD_RESPONSE = """
        mutation RecordFixtureResponse(${'$'}session: EntityRef!, ${'$'}status: FixtureResponseStatus!, ${'$'}participant: EntityRef) {
          recordFixtureResponse(session: ${'$'}session, status: ${'$'}status, participant: ${'$'}participant) {
            session { id }
            errors { field message }
          }
        }
    """

    const val ADD_SUBSTITUTE_NAME = "AddMatchSubstitute"
    val ADD_SUBSTITUTE = """
        mutation AddMatchSubstitute(${'$'}session: EntityRef!, ${'$'}team: EntityRef!, ${'$'}player: MatchSubstituteInput!) {
          addMatchSubstitute(session: ${'$'}session, team: ${'$'}team, player: ${'$'}player) {
            session { id }
            errors { field message }
          }
        }
    """

    const val REMOVE_SUBSTITUTE_NAME = "RemoveMatchSubstitute"
    val REMOVE_SUBSTITUTE = """
        mutation RemoveMatchSubstitute(${'$'}booking: EntityRef!) {
          removeMatchSubstitute(booking: ${'$'}booking) {
            session { id }
            errors { field message }
          }
        }
    """

    const val DISPUTE_MATCH_NAME = "DisputeMatch"
    val DISPUTE_MATCH = """
        mutation DisputeMatch(${'$'}session: EntityRef!, ${'$'}reason: String!, ${'$'}sets: [MatchSetInput!]) {
          disputeMatch(session: ${'$'}session, reason: ${'$'}reason, sets: ${'$'}sets) {
            session { id match { id reviewStatus dispute { resolved reason } } }
            errors { field message }
          }
        }
    """

    const val SET_AVAILABILITY_NAME = "SetTeamMemberAvailability"
    val SET_AVAILABILITY = """
        mutation SetTeamMemberAvailability(
          ${'$'}team: EntityRef!
          ${'$'}participant: EntityRef!
          ${'$'}status: TeamMemberAvailabilityStatus!
          ${'$'}reason: TeamMemberAbsenceReason
          ${'$'}note: String
          ${'$'}expectedReturn: String
        ) {
          setTeamMemberAvailability(
            team: ${'$'}team
            participant: ${'$'}participant
            status: ${'$'}status
            reason: ${'$'}reason
            note: ${'$'}note
            expectedReturn: ${'$'}expectedReturn
          ) {
            errors { field message }
          }
        }
    """

    const val UPDATE_TEAM_NAME = "UpdateTeamProfile"
    val UPDATE_TEAM = """
        mutation UpdateTeamProfile(${'$'}id: ID!, ${'$'}abbreviation: String, ${'$'}colors: TeamColorsInput, ${'$'}icon: EntityRef) {
          updateTeam(id: ${'$'}id, abbreviation: ${'$'}abbreviation, colors: ${'$'}colors, icon: ${'$'}icon) {
            team { id name icon { id } abbreviation { display authored } }
            errors { field message }
          }
        }
    """

    const val TRANSFER_CAPTAINCY_NAME = "TransferTeamCaptaincy"
    val TRANSFER_CAPTAINCY = """
        mutation TransferTeamCaptaincy(${'$'}team: EntityRef!, ${'$'}divisions: [EntityRef!]!, ${'$'}participant: EntityRef!) {
          transferTeamCaptaincy(team: ${'$'}team, divisions: ${'$'}divisions, participant: ${'$'}participant) {
            errors { field message }
          }
        }
    """

    // endregion

    const val REPORT_POSTPONED_NAME = "ReportMatchPostponed"
    val REPORT_POSTPONED = """
        mutation ReportMatchPostponed(${'$'}session: EntityRef!, ${'$'}postponed: Boolean!) {
          reportMatchPostponed(session: ${'$'}session, postponed: ${'$'}postponed) {
            session { id match { id postponedAt } }
            errors { field message }
          }
        }
    """
}
