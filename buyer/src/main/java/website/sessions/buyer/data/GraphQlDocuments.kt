package website.sessions.buyer.data

/**
 * Raw GraphQL documents for the public Sessions Go schema, transcribed from the
 * iOS `*Operations.swift` files. `${'$'}` escapes a GraphQL variable sigil
 * inside a Kotlin string template.
 */
/*
 * Operation names: the `WhiteLabel*` ones are sent by Sessions Go on Android
 * too, since both apps share this module. The names stay, because shipped
 * white-label builds send them; read them as "buyer".
 */
internal object GraphQlDocuments {
    const val ME_SUMMARY_NAME = "MeSummary"
    val ME_SUMMARY = """
        query MeSummary { me { user { id name { full } email avatar { url(width: 168) thumbhash } } } }
    """

    const val PLATFORM_STRIPE_KEY_NAME = "PlatformStripeKey"
    val PLATFORM_STRIPE_KEY = """
        query PlatformStripeKey { services { stripe { publishableKey: platformPublishableKey } } }
    """

    const val CHROME_NAME = "BusinessChrome"
    val CHROME = """
        query BusinessChrome(${'$'}handle: String!) {
          services { stripe { publishableKey: platformPublishableKey } botChallenge { siteKey } }
          inferredLocation { country region }
          business(handle: ${'$'}handle) {
            id handle name guestCheckoutEnabled taxAddedAtCheckout hasGiftCards hasDiscounts structures activityTypes
            localization { timezone currency }
            url { go }
            calendar { url googleUrl }
            brand { colorScheme theming { name value } icon { url } }
            organization {
              name handle
              businesses {
                id name handle
                brand { icon { url } }
                locations(first: 10) { totalCount edges { node { addressCity addressRegion addressRegionName addressCountry } } }
              }
            }
            products(first: 1) { nodes { id } }
            challenges(first: 1) { nodes { id } }
          }
        }
    """

    const val BUSINESS_NAME = "WhiteLabelBusiness"
    val BUSINESS = """
        query WhiteLabelBusiness(${'$'}handle: String!) {
          business(handle: ${'$'}handle) {
            id handle name
            localization { timezone }
            url { go }
            calendar { url googleUrl }
            brand { colorScheme theming { name value } icon { url } }
            # Per-location pages: the location switcher picks the schedule's location.
            channels { public { locationPages } }
            # From now on: without `starting` the list opens on classes that already ended.
            sessions(starting: { upcoming: true }, first: 50) {
              id name startAt endAt cost: price
              activity { id name description structure type isRecurring coverImage { url(width: 320) thumbhash } }
              registration { status restrictions { individuals { allowed } } waitlist { enabled } }
              # How full the room is (never a count): the row's Few left / Full tag.
              availability
              location { id name address }
              staff { staffMember { id name { full } initials profileImage { url(width: 96) thumbhash } } }
              # The viewer's own place, so the session page's preview reserves its card,
              # whether the door has checked them in ("Checked in" on the row), and what it
              # holds: the Booked tag names the spots ("Spots 4, 6, 9") or the party ("You + 2").
              myBooking { id status checkedInAt admissions spot { label } tickets { spot { label } } }
              myWaitlistBooking { id status waitlistPosition offeredAt }
              myGuestBookings { id spot { label } }
            }
            # Every product, intro offers too: one the viewer can no longer buy is still
            # listed, marked for first-time visitors (`viewerEligibleForIntroOffers`).
            viewerEligibleForIntroOffers
            # The price list's section headings sit on these, as the web's board does.
            shopSectionImages { url }
            # …and look like the home products block's headings (TREMBLE's display style).
            shopHeadingStyle
            products(first: 50, availability: all) {
              nodes {
                __typename id name price effectivePrice visibility description
                stripePublishableKey
                featuredImage { url(width: 600) }
                media { url(width: 800) }
                purchasePageBlocks { id kind order required config }
                purchaseRules { gifting introOffer }
                sale { endsAt }
                ... on Pass {
                  sessionCount expiration { after { value unit } at } clockStart
                  coveredActivities { id name } memberPrices { id name amountMode amount }
                  challenges { id name sessionCount endAt url { go } leaderboardEnabled leaderboardNameDisplay }
                }
                ... on Membership {
                  sessionCount billingCycle { interval count } minimumBillingIntervals sessionsAccumulate expiration { at }
                  coveredActivities { id name } memberPrices { id name amountMode amount }
                  challenges { id name sessionCount endAt url { go } leaderboardEnabled leaderboardNameDisplay }
                }
                ... on PhysicalProduct { inventory allowOverselling soldOut fulfillmentInstructions }
              }
            }
            locations(first: 50) {
              nodes {
                id name slug address addressStreet addressLine2 addressCity
                addressRegion addressPostalCode addressCountry
              }
            }
          }
        }
    """

    const val SESSION_PLAYLIST_NAME_NAME = "SessionPlaylistName"
    /**
     * A session playlist's name, looked up on its streaming service: read on its own, after the
     * page, so a slow or failed lookup never holds the session.
     */
    val SESSION_PLAYLIST_NAME = """
        query SessionPlaylistName(${'$'}id: ID!) {
          session(id: ${'$'}id) {
            id
            playlist { name }
          }
        }
    """

    const val SESSION_NAME = "PublicSessionDetails"
    val SESSION = """
        query PublicSessionDetails(${'$'}id: ID!) {
          # The platform Mapbox token, for the booked card's check-in map.
          services { mapBox { token } }
          session(id: ${'$'}id) {
            id name status startAt endAt cost: price
            prices { selection onSale effectiveAmount quantityStep }
            url { go }
            registrationCount waitlistCount
            availability
            # When cancelling stops being free: the booked card's "Free cancellation closes" step.
            freeCancellationUntil
            # The trailer link rides in here, merged with the activity's.
            metadata { name values }
            # The Music app's playlist, a row in See more. Its name is looked up on the service, so
            # the row reads it on its own (`SessionPlaylistName`).
            playlist { service url }
            # Who performs on this date: its own lineup, else the activity's.
            lineup { presentation sets { id headliner artists { id name image { url thumbhash } metadata { name values } } } }
            calendar { url googleUrl }
            # A league fixture leads its page with the match (`SessionFixtureCover`).
            match { homeCompetitor { id } awayCompetitor { id } }
            registration {
              waitlist { enabled }
              # The door age rule: a minimum age checked at the door.
              restrictions { age { minimumAge checkedAtDoor } }
            }
            activity {
              id name description price type isRecurring showtimeCount
              # With the type, what one admission is called: the price row's "Per person".
              structure
              # The class photo the page leads with, as the web's session sheet does; the Share
              # sheet's card draws this same file, so warming it costs no second download. A
              # show's portrait key art stands whole in front of it in the band (`url`); the
              # card's copy is sized for the card.
              coverImage { url(width: 1200) thumbhash width height }
              posterImage { url(width: 640) thumbhash width height cardUrl: url(width: 400) }
              url { go }
              individualRegistrationPriceTiers { priceCents }
              # The Share sheet's card is the business's: on its clock and in its brand,
              # whichever business's page the session was opened from (its `defaultLocale` is
              # staff-only, so the card is set in the reader's language, as the web's is). The
              # icon is the same file the page's chrome draws.
              business {
                name handle taxAddedAtCheckout
                localization { currency timezone }
                brand { colorScheme theming { name value } icon { url } }
                # Test mode that clears its bookings a week on: the booked card's "Test booking" step.
                stripe { testRecordClearing }
              }
            }
            location { id name address addressCity addressRegion latitude longitude }
            staff {
              id role
              staffMember {
                id name { full } initials pronouns bio
                profileImage { url(width: 240) thumbhash }
                metadata { name values }
                sessions(starting: { upcoming: true }, first: 5) {
                  nodes { id name startAt endAt activity { id name } }
                }
              }
            }
            myBooking {
              id admissions status waitlistPosition offeredAt confirmationCode
              # When it was booked, for "So far".
              createdAt
              # The held spot, for the booked card's "2 people · Spot 3".
              spot { id label }
              cancellationPreview {
                refundAmount penaltyAmount billedFeeAmount forfeitedCredits withinWindow restoredCredits
                refundBreakdown { amount source card { brand last4 } giftCardCode }
              }
              # What paid for the place, for the money row in place of the list price: the pass
              # or membership a line was settled with, and every order's money, what it still
              # owes and what came back — this booking's own share of it on a basket of classes.
              paidAmount refundedAmount
              items { id fundedBy { id kind product { id name featuredImage { id url } } } }
              # The receipt the booked page opens beside what was paid, and the bill its Payment
              # details sheet draws (the web's `AccountBookingBill`): each line before its fee, the
              # fees, what came off, each tax by name, the tip and donation, to the total. An order
              # for several dates bills them all, so its lines name their session.
              purchase { id status total balanceDue fundings { id source amount } cards { id brand last4 wallet amount } refunds { id amount } receipt { url } discountTotal taxTotal tipTotal donationTotal taxBreakdown { jurisdiction amount ratePartsPerMillion } items { id name quantity unitAmount feeAmount feeName entitlementCreditAmount price { id quantityStep } session { id } } }
              laterPurchases { id status total balanceDue fundings { id source amount } cards { id brand last4 wallet amount } refunds { id amount } receipt { url } discountTotal taxTotal tipTotal donationTotal taxBreakdown { jurisdiction amount ratePartsPerMillion } items { id name quantity unitAmount feeAmount feeName entitlementCreditAmount price { id quantityStep } session { id } } }
            }
            # The places the viewer booked for somebody else, each its own booking and order: the
            # booked card's guest steps, their spots on the map and their receipts.
            myGuestBookings {
              id status createdAt confirmationCode
              participant { id name avatar { url thumbhash } }
              spot { id label }
              paidAmount refundedAmount
              items { id fundedBy { id kind product { id name featuredImage { id url } } } }
              purchase { id status total balanceDue fundings { id source amount } cards { id brand last4 wallet amount } refunds { id amount } receipt { url } }
            }
            myWaitlistBooking {
              id admissions status waitlistPosition offeredAt confirmationCode
              cancellationPreview {
                refundAmount penaltyAmount billedFeeAmount forfeitedCredits withinWindow restoredCredits
                refundBreakdown { amount source card { brand last4 } giftCardCode }
              }
              items { id fundedBy { id kind } }
              purchase { id total }
            }
            paymentResolution {
              covered cost: price
              # The price row's "Passes available", when no option of the viewer's can say it.
              passesForSale
              options {
                __typename
                ... on MembershipPaymentOption {
                  purchase: entitlement { id sessionsRemaining: creditsRemaining }
                  membership { id name sessionCount }
                }
                ... on MembershipGuestPassPaymentOption {
                  purchase: entitlement { id guestSessionsRemaining: guestCreditsRemaining }
                  membership { id name }
                }
                ... on PassPaymentOption {
                  purchase: entitlement { id sessionsRemaining: creditsRemaining }
                  pass { id name sessionCount }
                }
                ... on CardPaymentOption { stripePublishableKey }
              }
            }
          }
        }
    """

    /**
     * The home page's "You at <business>" card: who the viewer is, their next
     * places at one business (with the seats or tickets they hold), what they
     * hold there to spend, the challenges they are in, and what the business
     * is (its activity types and what it sells) to choose the card's bands.
     * The web's `BusinessHomeAccountQuery.graphql`, sent to the root client, so
     * it names the business by id. `recent` (the places behind them) always
     * comes: it counts a goal's period and carries a lapsed regular's lifetime
     * count, where the web asks for it only with a saved goal.
     */
    const val HOME_ACCOUNT_NAME = "BusinessHomeAccount"
    val HOME_ACCOUNT = """
        query BusinessHomeAccount(${'$'}business: ID!) {
          business(id: ${'$'}business) {
            id activityTypes structures hasPasses hasMemberships hasGiftCards hasPhysicalProducts
          }
          me {
            user { id name { full } email avatar { url(width: 96, height: 96) thumbhash } }
            upcoming: bookings(first: 8, time: upcoming, businesses: [{id: ${'$'}business}], sort: startAsc) {
              nodes {
                id status admissions
                participant { id attendedSessionCount }
                spot { label }
                tickets { id spot { label } }
                activity { id name coverImage { url(width: 224) thumbhash } }
                session {
                  id name startAt endAt
                  location { name }
                  staff { role staffMember { name { full } profileImage { url(width: 48, height: 48) thumbhash } } }
                }
              }
            }
            recent: bookings(first: 31, time: past, businesses: [{id: ${'$'}business}], sort: startDesc) {
              nodes { id status participant { id attendedSessionCount } session { id startAt } }
            }
            entitlements(business: {id: ${'$'}business}) {
              id kind status creditsRemaining balanceRemaining expiresAt currentPeriodEnd
              owner { id attendedSessionCount }
              hold { from until }
              subscription { cancelsAt billingIssue }
              product {
                __typename
                featuredImage { url thumbhash }
                ... on Pass { name sessionCount }
                ... on Membership { name sessionCount }
                ... on GiftCard { name }
              }
            }
            challengeRegistrations(first: 20) {
              nodes {
                id completedAt
                participant { id attendedSessionCount business { id } }
                challenge { id name startAt endAt sessionCount accentColor }
                progress { completedSessionCount completed }
              }
            }
          }
        }
    """

    const val ACCOUNT_NAME = "WhiteLabelAccount"
    val ACCOUNT = """
        query WhiteLabelAccount {
          me {
            user { id name { full } email }
            purchases: entitlements(includeInactive: true) {
              id kind status sessionsRemaining: creditsRemaining balanceRemaining
              expiresAt currentPeriodEnd giftCardCode createdAt
              redeemedBy { id }
              hold { from until }
              subscriptionCancellation: subscription { at: cancelsAt }
              billingIssue: subscription { reason: billingIssue }
              subscriptionCard: subscription { card { brand last4 } }
              product {
                __typename name price featuredImage { url(width: 600) }
                ... on Pass { sessionCount }
                ... on Membership { sessionCount billingCycle { interval count } }
              }
              participant: owner { business { handle name brand { icon { url } colors { accent { value } } } } }
              purchaseItem {
                id
                gift {
                  id recipientName recipientEmail message scheduledSendAt sentAt claimedAt keptByBuyer awaitingClaim
                }
                purchase { balanceDue }
              }
            }
            upcomingBookings: bookings(first: 50, time: upcoming) { nodes { ...AccountBooking } }
            previousBookings: bookings(first: 50, time: past) { nodes { ...AccountBooking } }
            challengeRegistrations(first: 50) {
              nodes {
                id
                challenge {
                  id name description startAt endAt sessionCount active registrationCount
                  business { handle }
                }
                progress { completedSessionCount remainingSessionCount percentComplete completed }
              }
            }
          }
        }
        fragment AccountBooking on Booking {
          # checkedInAt: a past booking the door checked in reads "Checked in", as the schedule's row does.
          id status waitlistPosition checkedInAt
          session {
            id name startAt endAt
            activity { id name description isRecurring coverImage { url(width: 320) thumbhash } business { id handle name brand { icon { url thumbhash } } } }
            location { id name address }
            staff { staffMember { id name { full } initials profileImage { url(width: 96) thumbhash } } }
            match {
              id
              homeCompetitor { id name abbreviation colors { values textColors on } }
              awayCompetitor { id name abbreviation colors { values textColors on } }
            }
          }
        }
    """

    const val SETTINGS_NAME = "AccountSettings"
    val SETTINGS = """
        query AccountSettings {
          me {
            user { id name { full } email }
            paymentMethods { id brand last4 expiryMonth expiryYear isDefault }
          }
        }
    """

    const val CHALLENGES_NAME = "BusinessChallenges"
    val CHALLENGES = """
        query BusinessChallenges(${'$'}handle: String!) {
          business(handle: ${'$'}handle) {
            id
            challenges(first: 50) {
              nodes { id name description startAt endAt sessionCount active registrationCount }
            }
          }
          me {
            challengeRegistrations(first: 100) {
              nodes {
                id challenge { id }
                progress { completedSessionCount remainingSessionCount percentComplete completed }
              }
            }
          }
        }
    """

    /**
     * Accepts an offered place. Re-enters checkout for whatever is owed, so the
     * result is a `CheckoutResult` exactly as `checkout`'s is.
     */
    const val ACCEPT_OFFER_NAME = "AcceptWaitlistOffer"
    val ACCEPT_OFFER = """
        mutation AcceptWaitlistOffer(${'$'}booking: ID!, ${'$'}ageRuleAccepted: Boolean) {
          acceptBookingOffer(booking: ${'$'}booking, ageRuleAccepted: ${'$'}ageRuleAccepted) {
            purchase {
              id status confirmationCode
              bookings { id status waitlistPosition }
            }
            checkoutSession { clientSecret stripeAccountId }
            errors { field message }
          }
        }
    """

    const val CANCEL_NAME = "CancelBooking"
    val CANCEL = """
        mutation CancelBooking(${'$'}booking: ID!) {
          cancelBooking(booking: ${'$'}booking) {
            booking { id status }
            errors { field message }
          }
        }
    """

    const val JOIN_CHALLENGE_NAME = "RegisterForChallenge"
    val JOIN_CHALLENGE = """
        mutation RegisterForChallenge(${'$'}challenge: EntityRef!, ${'$'}alias: String) {
          registerForChallenge(challenge: ${'$'}challenge, alias: ${'$'}alias) {
            registration {
              id
              progress { completedSessionCount remainingSessionCount percentComplete completed }
            }
            errors { field message }
          }
        }
    """

    /** Buys a catalog product through `checkout`. */
    const val PURCHASE_NAME = "PurchaseProduct"
    val PURCHASE = """
        mutation PurchaseProduct(
          ${'$'}items: [CheckoutItemInput!]!
          ${'$'}buyer: BuyerInput
          ${'$'}discountCode: String
          ${'$'}giftCardCode: String
          ${'$'}formData: [RegistrationDataInput!]
          ${'$'}recurringConsentAccepted: Boolean
          ${'$'}taxCalculationId: ID
          ${'$'}attribution: AttributionInput
        ) {
          checkout(
            items: ${'$'}items
            buyer: ${'$'}buyer
            discountCode: ${'$'}discountCode
            giftCardCode: ${'$'}giftCardCode
            formData: ${'$'}formData
            recurringConsentAccepted: ${'$'}recurringConsentAccepted
            taxCalculationId: ${'$'}taxCalculationId
            attribution: ${'$'}attribution
          ) {
            purchase {
              id status confirmationCode
              bookings { id status waitlistPosition }
            }
            checkoutSession { clientSecret stripeAccountId }
            errors { field message }
          }
        }
    """

    /**
     * Fulfils an order once Stripe has confirmed its payment. Keyed on the
     * purchase `checkout` minted, not on the payment.
     */
    const val COMPLETE_NAME = "CompleteCheckout"
    val COMPLETE = """
        mutation CompleteCheckout(${'$'}purchase: ID!) {
          completePurchase(purchase: ${'$'}purchase) {
            purchase {
              id status confirmationCode
              bookings { id status waitlistPosition }
            }
            errors { field message }
          }
        }
    """

    const val CANCEL_SUB_NAME = "CancelMembershipSubscription"
    val CANCEL_SUB = """
        mutation CancelMembershipSubscription(${'$'}purchase: EntityRef!, ${'$'}reason: String) {
          cancelMembershipSubscription(purchase: ${'$'}purchase, reason: ${'$'}reason) {
            purchase: entitlement { id status }
            errors { field message }
          }
        }
    """

    const val RESUME_SUB_NAME = "ResumeMembershipSubscription"
    val RESUME_SUB = """
        mutation ResumeMembershipSubscription(${'$'}purchase: EntityRef!) {
          resumeMembershipSubscription(purchase: ${'$'}purchase) {
            purchase: entitlement { id status }
            errors { field message }
          }
        }
    """

    /**
     * Mails a gift's recipient its claim link again, optionally to a corrected
     * address. Only the order's buyer may.
     */
    const val RESEND_GIFT_NAME = "WhiteLabelResendGiftEmail"
    val RESEND_GIFT = """
        mutation WhiteLabelResendGiftEmail(${'$'}gift: ID!, ${'$'}recipientEmail: String) {
          resendGiftEmail(gift: ${'$'}gift, recipientEmail: ${'$'}recipientEmail) {
            gift { id recipientEmail sentAt awaitingClaim }
            errors { field message }
          }
        }
    """

    /** Keeps a gift nobody has claimed: it becomes the buyer's own, from today. */
    const val KEEP_GIFT_NAME = "WhiteLabelKeepGift"
    val KEEP_GIFT = """
        mutation WhiteLabelKeepGift(${'$'}gift: ID!) {
          keepGift(gift: ${'$'}gift) {
            gift { id claimedAt keptByBuyer awaitingClaim }
            entitlement { id status }
            errors { field message }
          }
        }
    """

    const val PREPARE_CARD_NAME = "PrepareSubscriptionCardUpdate"
    val PREPARE_CARD = """
        mutation PrepareSubscriptionCardUpdate(${'$'}purchase: EntityRef!) {
          prepareSubscriptionCardUpdate(purchase: ${'$'}purchase) {
            cardUpdate { id clientSecret stripeAccountId publishableKey }
            errors { field message }
          }
        }
    """

    const val COMPLETE_CARD_NAME = "CompleteSubscriptionCardUpdate"
    val COMPLETE_CARD = """
        mutation CompleteSubscriptionCardUpdate(${'$'}purchase: EntityRef!, ${'$'}setupIntent: ID!) {
          completeSubscriptionCardUpdate(purchase: ${'$'}purchase, setupIntent: ${'$'}setupIntent) {
            entitlement { id status }
            errors { field message }
          }
        }
    """

    const val SETUP_INTENT_NAME = "CreatePaymentMethodSetupIntent"
    val SETUP_INTENT = """
        mutation CreatePaymentMethodSetupIntent {
          createPaymentMethodSetupIntent {
            setupIntent { clientSecret }
            errors { field message }
          }
        }
    """

    const val RECORD_PM_NAME = "RecordPaymentMethodAttached"
    val RECORD_PM = """
        mutation RecordPaymentMethodAttached(${'$'}paymentMethod: ID!) {
          recordPaymentMethodAttached(paymentMethod: ${'$'}paymentMethod) { errors { field message } }
        }
    """

    const val SET_DEFAULT_PM_NAME = "SetDefaultPaymentMethod"
    val SET_DEFAULT_PM = """
        mutation SetDefaultPaymentMethod(${'$'}paymentMethod: ID!) {
          setDefaultPaymentMethod(paymentMethod: ${'$'}paymentMethod) { errors { field message } }
        }
    """

    const val REMOVE_PM_NAME = "RemovePaymentMethod"
    val REMOVE_PM = """
        mutation RemovePaymentMethod(${'$'}paymentMethod: ID!) {
          removePaymentMethod(paymentMethod: ${'$'}paymentMethod) { errors { field message } }
        }
    """

    const val DELETE_NAME = "DeleteAccount"
    val DELETE = """
        mutation DeleteAccount { deleteAccount { ok errors { field message } } }
    """
}
