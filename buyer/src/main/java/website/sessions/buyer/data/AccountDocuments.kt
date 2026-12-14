package website.sessions.buyer.data

/**
 * Documents for the buyer account settings, family, receipts and balances —
 * the same text the Swift apps send (the `*Operations.swift` files in `SessionsVerticals/Account`),
 * so both clients register one persisted document each. Generated from the
 * Swift sources; keep them identical when either changes.
 */
internal object AccountDocuments {
    const val ACCOUNT_PROFILE_NAME = "NativeAccountProfile"
    val ACCOUNT_PROFILE = """
        query NativeAccountProfile {
          me {
            user {
              id
              name { full first last firstOverride lastOverride }
              locale
              pronouns
              gender
              email
              phone
              avatar { id url(width: 288, height: 288) thumbhash }
              metadata { name values }
            }
            passkeys { id name deviceLabel deviceKind createdAt }
            calendar { url googleUrl }
            participatingBusinesses {
              id
              name
              brand { icon { url thumbhash } }
              emailMarketing { collecting descriptor mailingAddress }
              viewerEmailMarketingConsent
              viewerEmailMarketingConsentWithdrawal
            }
          }
        }
    """

    const val UPDATE_ME_NAME = "NativeUpdateMe"
    val UPDATE_ME = """
        mutation NativeUpdateMe(
          ${'$'}name: String
          ${'$'}firstName: String
          ${'$'}lastName: String
          ${'$'}pronouns: String
          ${'$'}gender: String
          ${'$'}avatar: EntityRef
          ${'$'}locale: Locale
          ${'$'}phone: String
          ${'$'}metadata: [MetadataValueInput!]
        ) {
          updateMe(
            name: ${'$'}name
            firstName: ${'$'}firstName
            lastName: ${'$'}lastName
            pronouns: ${'$'}pronouns
            gender: ${'$'}gender
            avatar: ${'$'}avatar
            locale: ${'$'}locale
            phone: ${'$'}phone
            metadata: ${'$'}metadata
          ) {
            user {
              id
              name { full first last firstOverride lastOverride }
              locale
              pronouns
              gender
              phone
              avatar { id url(width: 288, height: 288) thumbhash }
              metadata { name values }
            }
            errors { field message }
          }
        }
    """

    const val REDEEM_GIFT_CARD_NAME = "NativeRedeemGiftCard"
    val REDEEM_GIFT_CARD = """
        mutation NativeRedeemGiftCard(${'$'}code: String!, ${'$'}business: EntityRef!) {
          redeemGiftCard(code: ${'$'}code, business: ${'$'}business) {
            entitlement { id balanceRemaining }
            errors { field message }
          }
        }
    """

    const val REQUEST_EMAIL_CHANGE_NAME = "NativeRequestEmailChange"
    val REQUEST_EMAIL_CHANGE = """
        mutation NativeRequestEmailChange(${'$'}email: String!) {
          requestEmailChange(email: ${'$'}email) {
            errors { field message }
          }
        }
    """

    const val CONFIRM_EMAIL_CHANGE_NAME = "NativeConfirmEmailChange"
    val CONFIRM_EMAIL_CHANGE = """
        mutation NativeConfirmEmailChange(${'$'}email: String!, ${'$'}code: String!) {
          confirmEmailChange(email: ${'$'}email, code: ${'$'}code) {
            user { id email }
            errors { field message }
          }
        }
    """

    const val START_PASSKEY_CREATE_NAME = "NativeStartPasskeyCreate"
    val START_PASSKEY_CREATE = """
        mutation NativeStartPasskeyCreate {
          startPasskeyCreate {
            options
            errors { message }
          }
        }
    """

    const val FINISH_PASSKEY_CREATE_NAME = "NativeFinishPasskeyCreate"
    val FINISH_PASSKEY_CREATE = """
        mutation NativeFinishPasskeyCreate(${'$'}credential: String!, ${'$'}name: String) {
          finishPasskeyCreate(credential: ${'$'}credential, name: ${'$'}name) {
            passkey { id name deviceLabel deviceKind createdAt }
            errors { message }
          }
        }
    """

    const val UPDATE_PASSKEY_NAME = "NativeUpdatePasskey"
    val UPDATE_PASSKEY = """
        mutation NativeUpdatePasskey(${'$'}id: ID!, ${'$'}name: String!) {
          updatePasskey(id: ${'$'}id, name: ${'$'}name) {
            passkey { id name deviceLabel deviceKind createdAt }
            errors { field message }
          }
        }
    """

    const val DELETE_PASSKEY_NAME = "NativeDeletePasskey"
    val DELETE_PASSKEY = """
        mutation NativeDeletePasskey(${'$'}id: ID!) {
          deletePasskey(id: ${'$'}id) {
            errors { message }
          }
        }
    """

    const val SET_MY_EMAIL_MARKETING_CONSENT_NAME = "NativeSetMyEmailMarketingConsent"
    val SET_MY_EMAIL_MARKETING_CONSENT = """
        mutation NativeSetMyEmailMarketingConsent(
          ${'$'}business: EntityRef!
          ${'$'}action: EmailMarketingConsentAction!
        ) {
          setMyEmailMarketingConsent(business: ${'$'}business, action: ${'$'}action) {
            business { id viewerEmailMarketingConsent }
            errors { field message }
          }
        }
    """

    const val SET_MY_SMS_REMINDER_CONSENT_NAME = "NativeSetMySmsReminderConsent"
    val SET_MY_SMS_REMINDER_CONSENT = """
        mutation NativeSetMySmsReminderConsent(
          ${'$'}business: EntityRef!
          ${'$'}phone: String
          ${'$'}consent: Boolean!
        ) {
          setMySmsReminderConsent(business: ${'$'}business, phone: ${'$'}phone, consent: ${'$'}consent) {
            errors { field message }
          }
        }
    """

    const val RESET_CALENDAR_FEED_NAME = "NativeResetCalendarFeed"
    val RESET_CALENDAR_FEED = """
        mutation NativeResetCalendarFeed {
          resetCalendarFeed {
            calendar { url googleUrl }
            errors { field message }
          }
        }
    """

    /**
     * The viewer's calendar feed, sent to a business's own `/@handle/api/graphql`: the server
     * answers with their bookings at that business alone (a signed `?business=` link). The same text as swift-core's `ScheduleCalendarFeedQuery`.
     */
    const val BUSINESS_CALENDAR_FEED_NAME = "NativeScheduleCalendarFeed"
    val BUSINESS_CALENDAR_FEED = """
        query NativeScheduleCalendarFeed {
          me {
            calendar { url googleUrl }
          }
        }
    """

    const val ACCOUNT_SIGN_INS_NAME = "NativeAccountSignIns"
    val ACCOUNT_SIGN_INS = """
        query NativeAccountSignIns {
          me {
            sessions {
              id deviceLabel ipAddress createdAt lastUsedAt current
              business { name brand { icon { url(width: 48, height: 48) thumbhash } } }
            }
          }
        }
    """

    const val REVOKE_SESSION_NAME = "NativeRevokeSession"
    val REVOKE_SESSION = """
        mutation NativeRevokeSession(${'$'}session: ID!) {
          revokeSession(session: ${'$'}session) {
            errors { field message }
          }
        }
    """

    const val REVOKE_OTHER_SESSIONS_NAME = "NativeRevokeOtherSessions"
    val REVOKE_OTHER_SESSIONS = """
        mutation NativeRevokeOtherSessions {
          revokeOtherSessions {
            revokedCount
            errors { field message }
          }
        }
    """

    const val ACCOUNT_CONNECTED_APPS_NAME = "NativeAccountConnectedApps"
    val ACCOUNT_CONNECTED_APPS = """
        query NativeAccountConnectedApps {
          me {
            oauthGrants {
              id
              app { name logoUrl homepageUrl description }
              scopes
              createdAt
              lastUsedAt
            }
          }
        }
    """

    const val REVOKE_ACCOUNT_O_AUTH_GRANT_NAME = "NativeRevokeAccountOAuthGrant"
    val REVOKE_ACCOUNT_O_AUTH_GRANT = """
        mutation NativeRevokeAccountOAuthGrant(${'$'}id: ID!) {
          revokeOAuthGrant(id: ${'$'}id) {
            revokedGrantId
            errors { field message }
          }
        }
    """

    const val GENERATE_ACCOUNT_EXPORT_NAME = "NativeGenerateAccountExport"
    val GENERATE_ACCOUNT_EXPORT = """
        mutation NativeGenerateAccountExport {
          generateAccountExport {
            export { id type rowCount url }
            errors { field message }
          }
        }
    """

    const val REMOVE_AVATAR_NAME = "NativeRemoveAvatar"
    val REMOVE_AVATAR = """
        mutation NativeRemoveAvatar {
          updateMe(avatar: null) {
            user { id avatar { id } }
            errors { field message }
          }
        }
    """

    const val ACCOUNT_FAMILIES_NAME = "NativeAccountFamilies"
    val ACCOUNT_FAMILIES = """
        query NativeAccountFamilies {
          me {
            features
            user { id name { full } }
            families {
              id
              name
              members {
                id
                role
                dateOfBirth
                age
                canGraduate
                dataConsent { status confirmedAt }
                user {
                  id
                  name { full }
                  email
                  avatar { id url thumbhash }
                }
                healthProfile { id allergies medicalConditions medications dietaryRestrictions notes }
                consents { id type granted }
                emergencyContacts { id name phone relationship isPrimary }
              }
              pendingInvites { id email role status }
            }
          }
        }
    """

    const val CREATE_FAMILY_NAME = "NativeCreateFamily"
    val CREATE_FAMILY = """
        mutation NativeCreateFamily(${'$'}name: String) {
          createFamily(name: ${'$'}name) {
            family { id }
            errors { field message }
          }
        }
    """

    const val ADD_CHILD_NAME = "NativeAddChild"
    val ADD_CHILD = """
        mutation NativeAddChild(
          ${'$'}family: EntityRef!
          ${'$'}name: String!
          ${'$'}dateOfBirth: String!
          ${'$'}consent: ChildDataConsentInput!
          ${'$'}healthProfile: HealthProfileInput
          ${'$'}consents: [ConsentInput!]
          ${'$'}emergencyContacts: [EmergencyContactInput!]
        ) {
          addChild(
            family: ${'$'}family
            name: ${'$'}name
            dateOfBirth: ${'$'}dateOfBirth
            consent: ${'$'}consent
            healthProfile: ${'$'}healthProfile
            consents: ${'$'}consents
            emergencyContacts: ${'$'}emergencyContacts
          ) {
            member { id }
            errors { field message }
          }
        }
    """

    const val UPDATE_FAMILY_MEMBER_NAME = "NativeUpdateFamilyMember"
    val UPDATE_FAMILY_MEMBER = """
        mutation NativeUpdateFamilyMember(
          ${'$'}member: EntityRef!
          ${'$'}name: String
          ${'$'}dateOfBirth: String
          ${'$'}healthProfile: HealthProfileInput
          ${'$'}consents: [ConsentInput!]
          ${'$'}emergencyContacts: [EmergencyContactInput!]
        ) {
          updateFamilyMember(
            member: ${'$'}member
            name: ${'$'}name
            dateOfBirth: ${'$'}dateOfBirth
            healthProfile: ${'$'}healthProfile
            consents: ${'$'}consents
            emergencyContacts: ${'$'}emergencyContacts
          ) {
            member { id }
            errors { field message }
          }
        }
    """

    const val REMOVE_FAMILY_MEMBER_NAME = "NativeRemoveFamilyMember"
    val REMOVE_FAMILY_MEMBER = """
        mutation NativeRemoveFamilyMember(${'$'}member: EntityRef!) {
          removeFamilyMember(member: ${'$'}member) {
            errors { field message }
          }
        }
    """

    const val INVITE_GUARDIAN_NAME = "NativeInviteGuardian"
    val INVITE_GUARDIAN = """
        mutation NativeInviteGuardian(${'$'}family: EntityRef!, ${'$'}email: String!, ${'$'}role: FamilyRole!) {
          inviteGuardian(family: ${'$'}family, email: ${'$'}email, role: ${'$'}role) {
            invite { id email role status }
            errors { field message }
          }
        }
    """

    const val REVOKE_FAMILY_INVITE_NAME = "NativeRevokeFamilyInvite"
    val REVOKE_FAMILY_INVITE = """
        mutation NativeRevokeFamilyInvite(${'$'}invite: EntityRef!) {
          revokeFamilyInvite(invite: ${'$'}invite) {
            errors { field message }
          }
        }
    """

    const val GIVE_CHILD_DATA_CONSENT_NAME = "NativeGiveChildDataConsent"
    val GIVE_CHILD_DATA_CONSENT = """
        mutation NativeGiveChildDataConsent(${'$'}member: EntityRef!, ${'$'}consent: ChildDataConsentInput!) {
          giveChildDataConsent(member: ${'$'}member, consent: ${'$'}consent) {
            member { id }
            errors { field message }
          }
        }
    """

    const val RESEND_CHILD_DATA_CONSENT_NAME = "NativeResendChildDataConsent"
    val RESEND_CHILD_DATA_CONSENT = """
        mutation NativeResendChildDataConsent(${'$'}member: EntityRef!) {
          resendChildDataConsent(member: ${'$'}member) {
            member { id }
            errors { field message }
          }
        }
    """

    const val GRADUATE_TEEN_NAME = "NativeGraduateTeen"
    val GRADUATE_TEEN = """
        mutation NativeGraduateTeen(${'$'}member: EntityRef!, ${'$'}email: String!) {
          graduateTeen(member: ${'$'}member, email: ${'$'}email) {
            member { id }
            errors { field message }
          }
        }
    """

    const val FAMILY_INVITE_PREVIEW_NAME = "NativeFamilyInvitePreview"
    val FAMILY_INVITE_PREVIEW = """
        query NativeFamilyInvitePreview(${'$'}token: String!) {
          familyInvite(token: ${'$'}token) {
            id
            email
            role
            status
            familyName
            invitedBy {
              id
              name { full }
              avatar { id url thumbhash }
            }
            expiresAt
          }
        }
    """

    const val ACCEPT_FAMILY_INVITE_NAME = "NativeAcceptFamilyInvite"
    val ACCEPT_FAMILY_INVITE = """
        mutation NativeAcceptFamilyInvite(${'$'}token: String!) {
          acceptFamilyInvite(token: ${'$'}token) {
            family { id }
            errors { field message }
          }
        }
    """

    const val ENTITLEMENT_RECEIPT_NAME = "NativeEntitlementReceipt"
    val ENTITLEMENT_RECEIPT = """
        query NativeEntitlementReceipt {
          me {
            entitlements(includeInactive: true) {
              id
              product {
                __typename
                ... on Pass { stripePublishableKey }
                ... on Membership { stripePublishableKey }
                ... on GiftCard { stripePublishableKey }
                ... on PhysicalProduct { stripePublishableKey }
              }
              purchaseItem {
                id
                purchase { ...ReceiptOrder }
              }
            }
          }
        }

        fragment ReceiptOrder on Purchase {
          id
          confirmationCode
          currency
          subtotal
          discountTotal
          taxTotal
          tipTotal
          donationTotal
          total
          balanceDue
          placedAt
          items { id name quantity price { quantityStep } discountAmount taxAmount totalAmount }
          fundings {
            id
            source
            amount
            createdAt
            payment { id card { brand last4 } }
            giftCard { id giftCardCode }
          }
        }
    """

    const val ENTITLEMENT_BOOKINGS_NAME = "NativeEntitlementBookings"
    /**
     * One pass's or membership's bookings, newest first, a page at a time, for its purchase sheet (the
     * web's purchase page's list): read for that entitlement alone, not every pass in the wallet.
     */
    val ENTITLEMENT_BOOKINGS = """
        query NativeEntitlementBookings(${'$'}entitlements: [EntityRef!], ${'$'}after: String) {
          me {
            bookings(entitlements: ${'$'}entitlements, first: 25, after: ${'$'}after, sort: startDesc) {
              nodes {
                id
                status
                isGuestBooking
                participant { id name }
                session {
                  id
                  name
                  startAt
                  activity { id name }
                }
              }
              pageInfo { hasNextPage endCursor }
            }
          }
        }
    """

    const val OUTSTANDING_ORDERS_NAME = "NativeOutstandingOrders"
    val OUTSTANDING_ORDERS = """
        query NativeOutstandingOrders(${'$'}business: EntityRef) {
          me {
            orders(first: 50, business: ${'$'}business) {
              nodes {
                id
                status
                total
                balanceDue
                currency
                placedAt
                receipt { url }
                buyer { participant { business { id name brand { icon { url thumbhash } } } } }
                # How it was paid, for the row's "Paid with Visa 4242" line.
                fundings {
                  id
                  source
                  amount
                  createdAt
                  payment { id card { brand last4 } }
                  giftCard { id giftCardCode }
                }
                items {
                  id
                  name
                  quantity
                  # The row's art: the show's poster, its cover or its mark.
                  activity {
                    id
                    # The row's title: the show or class the order booked.
                    name
                    posterImage { url thumbhash }
                    coverImage { url thumbhash }
                    iconImage { url thumbhash }
                    # Whose order it was when the buyer has no participant there
                    # (a box-office sale): the business behind what it bought.
                    business { id name brand { icon { url thumbhash } } }
                  }
                  product { id featuredImage { url thumbhash } business { id name brand { icon { url thumbhash } } } }
                  fundedBy { id product { id name } }
                }
              }
            }
          }
        }
    """

    const val PURCHASE_ORDERS_NAME = "NativePurchaseOrders"

    /**
     * One page of the viewer's orders for the Orders screen: every order, or its Type filter's
     * (`kinds: [session, service]` for bookings, `[product]` for products), one business's on
     * Sessions Go when filtered, searched on the server. Every field `core.orders.PurchaseOrder`
     * reads — the Business app's `BusinessCustomerOrders` twin.
     */
    val PURCHASE_ORDERS = """
        query NativePurchaseOrders(${'$'}first: Int, ${'$'}after: String, ${'$'}business: EntityRef, ${'$'}kinds: [PurchaseItemKind!], ${'$'}search: String) {
          me {
            orders(first: ${'$'}first, after: ${'$'}after, business: ${'$'}business, kinds: ${'$'}kinds, search: ${'$'}search) {
              pageInfo { endCursor hasNextPage }
              nodes {
                id
                status
                total
                balanceDue
                currency
                placedAt
                receipt { url }
                buyer { participant { business { id name brand { icon { url thumbhash } colors { accent { value } } } } } }
                fundings {
                  id
                  source
                  amount
                  payment { id card { brand last4 } }
                  giftCard { id giftCardCode }
                }
                items {
                  id
                  kind
                  name
                  quantity
                  price { id quantityStep }
                  fulfillment { fulfilled }
                  activity { id name business { id name brand { icon { url thumbhash } colors { accent { value } } } } }
                  product {
                    __typename
                    id
                    name
                    featuredImage { url thumbhash }
                    business { id name brand { icon { url thumbhash } colors { accent { value } } } }
                  }
                  fundedBy { id product { __typename id name } }
                  session {
                    id
                    name
                    startAt
                    location { id name }
                    activity { id name }
                    staff { id staffMember { id name { full } profileImage { url(width: 96) thumbhash } } }
                  }
                }
              }
            }
          }
        }
    """

    const val PURCHASE_BUSINESSES_NAME = "NativePurchaseBusinesses"

    /** The businesses Sessions Go's Orders filter offers: everywhere the viewer is a participant. */
    val PURCHASE_BUSINESSES = """
        query NativePurchaseBusinesses {
          me {
            participatingBusinesses { id name brand { icon { url thumbhash } } }
          }
        }
    """

    const val PURCHASE_BALANCE_COLLECTION_NAME = "NativePurchaseBalanceCollection"
    val PURCHASE_BALANCE_COLLECTION = """
        query NativePurchaseBalanceCollection(${'$'}purchase: ID!) {
          purchaseBalanceCollection(purchase: ${'$'}purchase) {
            id
            kind
            businessName
            activityName
            amountCents
            currency
            status
            stripePublishableKey
            sessionStartAt
            businessSellsGiftCards
          }
        }
    """

    const val PURCHASE_BALANCE_SETTLEMENT_PREVIEW_NAME = "NativePurchaseBalanceSettlementPreview"

    /** Prices settling a balance against a gift card; read-only, nothing is debited. */
    val PURCHASE_BALANCE_SETTLEMENT_PREVIEW = """
        query NativePurchaseBalanceSettlementPreview(${'$'}purchase: ID!, ${'$'}giftCardCode: String) {
          purchaseBalanceSettlementPreview(purchase: ${'$'}purchase, giftCardCode: ${'$'}giftCardCode) {
            balanceCents
            currency
            giftCardCode
            giftCardCreditCents
            amountDueCents
            coversFullBalance
            errors { field message }
          }
        }
    """

    const val COLLECT_PURCHASE_BALANCE_NAME = "NativeCollectPurchaseBalance"
    val COLLECT_PURCHASE_BALANCE = """
        mutation NativeCollectPurchaseBalance(${'$'}purchase: ID!, ${'$'}giftCardCode: String) {
          collectPurchaseBalance(purchase: ${'$'}purchase, giftCardCode: ${'$'}giftCardCode) {
            checkoutSession { clientSecret stripeAccountId paymentId amount }
            purchase { id balanceDue }
            errors { field message }
          }
        }
    """

    const val COMPLETE_PURCHASE_BALANCE_NAME = "NativeCompletePurchaseBalance"
    val COMPLETE_PURCHASE_BALANCE = """
        mutation NativeCompletePurchaseBalance(${'$'}purchase: ID!) {
          completePurchase(purchase: ${'$'}purchase) {
            purchase { id balanceDue }
            refusal
            errors { field message }
          }
        }
    """
}
