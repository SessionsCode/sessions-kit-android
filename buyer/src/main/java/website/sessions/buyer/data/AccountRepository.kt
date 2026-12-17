package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import website.sessions.core.orders.PurchaseOrderConnection
import website.sessions.buyer.data.AccountDocuments as Doc

/**
 * The buyer account settings, family, receipts and balances — the Kotlin
 * counterpart to `SessionsVerticals/Account` on iOS. Every mutation throws
 * [OperationException] with the server's message when it returns `errors`.
 */
class AccountRepository(
    private val client: GraphQlClient,
    /** A client for one business's own endpoint (`/@handle/api/graphql`), whose answers are scoped to it. */
    private val businessClient: ((handle: String) -> GraphQlClient)? = null,
) {

    /**
     * The viewer's calendar feed of their bookings at [handle] alone — Account › Schedule's Add
     * to calendar. Asked of the business's own endpoint, so the server signs the link to that
     * business; the root endpoint would hand back the account-wide feed. Null when there is no
     * such client or the server offers no link.
     */
    suspend fun businessCalendarFeed(handle: String): CalendarFeed? {
        val scoped = businessClient?.invoke(handle) ?: return null
        val data: BusinessCalendarData = scoped.execute(Doc.BUSINESS_CALENDAR_FEED_NAME, Doc.BUSINESS_CALENDAR_FEED, NoVars())
        val calendar = data.me?.calendar ?: return null
        return CalendarFeed(calendar.url, calendar.googleUrl).takeIf { it.url.isNotBlank() }
    }

    // region Profile
    suspend fun profile(): AccountProfile {
        val data: ProfileData = client.execute(Doc.ACCOUNT_PROFILE_NAME, Doc.ACCOUNT_PROFILE, NoVars())
        val me = data.me ?: error("Not signed in")
        return AccountProfile(
            userId = me.user.id,
            name = me.user.name?.full.orEmpty(),
            firstOverride = me.user.name?.firstOverride.orEmpty(),
            lastOverride = me.user.name?.lastOverride.orEmpty(),
            email = me.user.email.orEmpty(),
            pronouns = me.user.pronouns.orEmpty(),
            gender = me.user.gender.orEmpty(),
            metadata = me.user.metadata,
            phone = me.user.phone.orEmpty(),
            locale = me.user.locale ?: "en",
            avatarUrl = me.user.avatar?.url,
            passkeys = me.passkeys.map { AccountPasskey(it.id, it.name, it.deviceLabel, it.createdAt) },
            calendarUrl = me.calendar.url.takeIf { it.isNotBlank() },
            googleCalendarUrl = me.calendar.googleUrl.takeIf { it.isNotBlank() },
            marketing = me.participatingBusinesses
                .filter { it.emailMarketing?.collecting == true }
                .map {
                    MarketingBusiness(
                        id = it.id,
                        name = it.name,
                        iconUrl = it.brand?.icon?.url,
                        descriptor = it.emailMarketing?.descriptor?.trim()?.takeIf { d -> d.isNotEmpty() },
                        subscribed = it.viewerEmailMarketingConsent == "granted",
                        unsubscribedFromEmail = it.viewerEmailMarketingConsentWithdrawal == "emailUnsubscribe",
                    )
                },
        )
    }

    /**
     * Sends only the fields given; an empty `phone` removes the number, and an
     * empty `firstName` / `lastName` clears that override.
     */
    suspend fun updateMe(
        name: String? = null,
        pronouns: String? = null,
        locale: String? = null,
        phone: String? = null,
        avatarId: String? = null,
    ) = updateMe(ProfileChanges(name = name, pronouns = pronouns, phone = phone), locale, avatarId)

    suspend fun updateMe(changes: ProfileChanges, locale: String? = null, avatarId: String? = null) {
        val data: UpdateMeData = client.execute(Doc.UPDATE_ME_NAME, Doc.UPDATE_ME, updateMeVariables(changes, locale, avatarId))
        data.updateMe.errors.throwIfPresent()
    }

    /** Writes only the listed metadata keys; an entry with no values deletes its key. */
    suspend fun updateMetadata(writes: List<MetadataValueInput>) = updateMe(ProfileChanges(metadata = writes))

    suspend fun removeAvatar() {
        val data: UpdateMeData = client.execute(Doc.REMOVE_AVATAR_NAME, Doc.REMOVE_AVATAR, NoVars())
        data.updateMe.errors.throwIfPresent()
    }

    suspend fun requestEmailChange(email: String) {
        val data: RequestEmailData = client.execute(Doc.REQUEST_EMAIL_CHANGE_NAME, Doc.REQUEST_EMAIL_CHANGE, EmailVars(email))
        data.requestEmailChange.errors.throwIfPresent()
    }

    suspend fun confirmEmailChange(email: String, code: String): String? {
        val data: ConfirmEmailData = client.execute(
            Doc.CONFIRM_EMAIL_CHANGE_NAME, Doc.CONFIRM_EMAIL_CHANGE, EmailCodeVars(email, code),
        )
        data.confirmEmailChange.errors.throwIfPresent()
        return data.confirmEmailChange.user?.email
    }
    // endregion

    // region Passkeys
    suspend fun renamePasskey(id: Id, name: String) {
        val data: UpdatePasskeyData = client.execute(Doc.UPDATE_PASSKEY_NAME, Doc.UPDATE_PASSKEY, PasskeyNameVars(id.raw, name))
        data.updatePasskey.errors.throwIfPresent()
    }

    suspend fun deletePasskey(id: Id) {
        val data: DeletePasskeyData = client.execute(Doc.DELETE_PASSKEY_NAME, Doc.DELETE_PASSKEY, IdOnlyVars(id.raw))
        data.deletePasskey.errors.firstOrNull()?.let { throw OperationException(listOf(OperationError(message = it.message))) }
    }
    // endregion

    // region Gift cards
    /**
     * Adds a gift card's balance to the viewer's account at [businessId] —
     * `redeemGiftCard`, as iPhone's `RedeemGiftCardModel`. Returns the
     * balance left on it (subunits), or null when the server didn't say.
     */
    suspend fun redeemGiftCard(code: String, businessId: Id): Int? {
        val data: RedeemGiftCardData = client.execute(
            Doc.REDEEM_GIFT_CARD_NAME,
            Doc.REDEEM_GIFT_CARD,
            RedeemGiftCardVars(code.trim(), EntityRef(businessId)),
        )
        data.redeemGiftCard.errors.throwIfPresent()
        return data.redeemGiftCard.entitlement?.balanceRemaining
    }
    // endregion

    // region Preferences
    suspend fun setMarketingConsent(businessId: Id, subscribed: Boolean) {
        val data: AccountMarketingConsentData = client.execute(
            Doc.SET_MY_EMAIL_MARKETING_CONSENT_NAME,
            Doc.SET_MY_EMAIL_MARKETING_CONSENT,
            MarketingVars(EntityRef(businessId), if (subscribed) "grant" else "withdraw"),
        )
        data.setMyEmailMarketingConsent.errors.throwIfPresent()
    }

    suspend fun resetCalendarFeed(): Pair<String, String> {
        val data: ResetCalendarData = client.execute(Doc.RESET_CALENDAR_FEED_NAME, Doc.RESET_CALENDAR_FEED, NoVars())
        data.resetCalendarFeed.errors.throwIfPresent()
        val calendar = data.resetCalendarFeed.calendar ?: error("No calendar")
        return calendar.url to calendar.googleUrl
    }
    // endregion

    // region Housekeeping
    suspend fun signIns(): List<UserSessionDto> {
        val data: SignInsData = client.execute(Doc.ACCOUNT_SIGN_INS_NAME, Doc.ACCOUNT_SIGN_INS, NoVars())
        return data.me?.sessions.orEmpty()
    }

    suspend fun revokeSession(id: Id) {
        val data: RevokeSessionData = client.execute(Doc.REVOKE_SESSION_NAME, Doc.REVOKE_SESSION, SessionVars(id.raw))
        data.revokeSession.errors.throwIfPresent()
    }

    suspend fun revokeOtherSessions(): Int {
        val data: RevokeOthersData = client.execute(Doc.REVOKE_OTHER_SESSIONS_NAME, Doc.REVOKE_OTHER_SESSIONS, NoVars())
        data.revokeOtherSessions.errors.throwIfPresent()
        return data.revokeOtherSessions.revokedCount
    }

    suspend fun connectedApps(): List<OAuthGrantDto> {
        val data: ConnectedAppsData = client.execute(Doc.ACCOUNT_CONNECTED_APPS_NAME, Doc.ACCOUNT_CONNECTED_APPS, NoVars())
        return data.me?.oauthGrants.orEmpty()
    }

    suspend fun revokeApp(id: Id) {
        val data: RevokeAppData = client.execute(
            Doc.REVOKE_ACCOUNT_O_AUTH_GRANT_NAME, Doc.REVOKE_ACCOUNT_O_AUTH_GRANT, IdOnlyVars(id.raw),
        )
        data.revokeOAuthGrant.errors.throwIfPresent()
    }

    /** The export's URL (possibly host-relative) and its row count. */
    suspend fun generateExport(): Pair<String, Int> {
        val data: ExportData = client.execute(Doc.GENERATE_ACCOUNT_EXPORT_NAME, Doc.GENERATE_ACCOUNT_EXPORT, NoVars())
        data.generateAccountExport.errors.throwIfPresent()
        val export = data.generateAccountExport.export ?: error("No export")
        return export.url to export.rowCount
    }
    // endregion

    // region Family
    suspend fun families(): FamilySummary {
        val data: FamiliesData = client.execute(Doc.ACCOUNT_FAMILIES_NAME, Doc.ACCOUNT_FAMILIES, NoVars())
        val me = data.me ?: error("Not signed in")
        val seen = mutableSetOf<String>()
        val children = mutableListOf<FamilyMemberInfo>()
        val adults = mutableListOf<FamilyMemberInfo>()
        for (family in me.families) {
            for (member in family.members) {
                if (!seen.add(member.user.id.raw)) continue
                val info = FamilyMemberInfo(
                    id = member.id,
                    familyId = family.id,
                    role = member.role,
                    name = member.user.name?.full ?: member.user.email.orEmpty(),
                    avatarUrl = member.user.avatar?.url,
                    age = member.age,
                    dateOfBirth = member.dateOfBirth,
                    consentStatus = member.dataConsent?.status,
                    canGraduate = member.canGraduate,
                    health = member.healthProfile,
                    consents = member.consents.associate { it.type to it.granted },
                    contacts = member.emergencyContacts,
                )
                when {
                    member.role == "child" -> children += info
                    member.user.id != me.user.id -> adults += info
                }
            }
        }
        return FamilySummary(
            canGrow = "familyAccounts" in me.features,
            viewerName = me.user.name?.full,
            familyId = me.families.firstOrNull()?.id,
            children = children,
            adults = adults,
            invites = me.families.flatMap { it.pendingInvites },
        )
    }

    suspend fun createFamily(): Id {
        val data: CreateFamilyData = client.execute(Doc.CREATE_FAMILY_NAME, Doc.CREATE_FAMILY, buildJsonObject { put("name", JsonNull) })
        data.createFamily.errors.throwIfPresent()
        return data.createFamily.family?.id ?: error("No family")
    }

    suspend fun addChild(familyId: Id, draft: ChildDraft) {
        val data: MemberPayloadData = client.execute(
            Doc.ADD_CHILD_NAME, Doc.ADD_CHILD,
            AddChildVars(
                family = EntityRef(familyId),
                name = draft.name.trim(),
                dateOfBirth = draft.dateOfBirth.orEmpty(),
                consent = ChildConsentInput(attestation = true, noticeVersion = CHILD_CONSENT_NOTICE_VERSION),
                healthProfile = draft.healthProfile(),
                consents = draft.consentInputs(),
                emergencyContacts = draft.contactInputs(keepIds = false),
            ),
        )
        data.addChild?.errors?.throwIfPresent()
    }

    suspend fun updateChild(memberId: Id, draft: ChildDraft) {
        val data: MemberPayloadData = client.execute(
            Doc.UPDATE_FAMILY_MEMBER_NAME, Doc.UPDATE_FAMILY_MEMBER,
            UpdateMemberVars(
                member = EntityRef(memberId),
                name = draft.name.trim(),
                dateOfBirth = draft.dateOfBirth,
                healthProfile = draft.healthProfile(),
                consents = draft.consentInputs(),
                emergencyContacts = draft.contactInputs(keepIds = true),
            ),
        )
        data.updateFamilyMember?.errors?.throwIfPresent()
    }

    suspend fun removeMember(memberId: Id) = memberMutation(Doc.REMOVE_FAMILY_MEMBER_NAME, Doc.REMOVE_FAMILY_MEMBER, memberId)
    suspend fun resendConsent(memberId: Id) = memberMutation(Doc.RESEND_CHILD_DATA_CONSENT_NAME, Doc.RESEND_CHILD_DATA_CONSENT, memberId)

    suspend fun giveConsent(memberId: Id) {
        val data: MemberPayloadData = client.execute(
            Doc.GIVE_CHILD_DATA_CONSENT_NAME, Doc.GIVE_CHILD_DATA_CONSENT,
            GiveConsentVars(EntityRef(memberId), ChildConsentInput(true, CHILD_CONSENT_NOTICE_VERSION)),
        )
        data.giveChildDataConsent?.errors?.throwIfPresent()
    }

    suspend fun graduate(memberId: Id, email: String) {
        val data: MemberPayloadData = client.execute(
            Doc.GRADUATE_TEEN_NAME, Doc.GRADUATE_TEEN, GraduateVars(EntityRef(memberId), email.trim()),
        )
        data.graduateTeen?.errors?.throwIfPresent()
    }

    /** Always a guardian: the web offers no role choice. */
    suspend fun inviteGuardian(familyId: Id, email: String) {
        val data: MemberPayloadData = client.execute(
            Doc.INVITE_GUARDIAN_NAME, Doc.INVITE_GUARDIAN, InviteVars(EntityRef(familyId), email.trim(), "guardian"),
        )
        data.inviteGuardian?.errors?.throwIfPresent()
    }

    suspend fun revokeInvite(inviteId: Id) {
        val data: MemberPayloadData = client.execute(
            Doc.REVOKE_FAMILY_INVITE_NAME, Doc.REVOKE_FAMILY_INVITE, InviteRefVars(EntityRef(inviteId)),
        )
        data.revokeFamilyInvite?.errors?.throwIfPresent()
    }

    suspend fun invitePreview(token: String): FamilyInvitePreviewDto? {
        val data: InvitePreviewData = client.execute(Doc.FAMILY_INVITE_PREVIEW_NAME, Doc.FAMILY_INVITE_PREVIEW, TokenVars(token))
        return data.familyInvite
    }

    suspend fun acceptInvite(token: String) {
        val data: MemberPayloadData = client.execute(Doc.ACCEPT_FAMILY_INVITE_NAME, Doc.ACCEPT_FAMILY_INVITE, TokenVars(token))
        data.acceptFamilyInvite?.errors?.throwIfPresent()
    }

    private suspend fun memberMutation(name: String, document: String, memberId: Id) {
        val data: MemberPayloadData = client.execute(name, document, MemberVars(EntityRef(memberId)))
        (data.removeFamilyMember ?: data.resendChildDataConsent)?.errors?.throwIfPresent()
    }
    // endregion

    // region Receipts and balances
    /** The order behind entitlement [id], with the key its business charges with. */
    suspend fun receipt(id: Id): Receipt? {
        val data: ReceiptData = client.execute(Doc.ENTITLEMENT_RECEIPT_NAME, Doc.ENTITLEMENT_RECEIPT, NoVars())
        val entitlement = data.me?.entitlements?.firstOrNull { it.id == id } ?: return null
        val order = entitlement.purchaseItem?.purchase ?: return null
        return Receipt(order, entitlement.product?.stripePublishableKey)
    }

    /**
     * One page of what entitlement [id] paid for, newest first, starting [after] the cursor a previous
     * page ended on: read for that entitlement alone on the server, so a years-long membership's sheet
     * reads 25 rows rather than every booking of every pass in the wallet.
     */
    suspend fun entitlementBookings(id: Id, after: String? = null): EntitlementBookingsPage {
        val data: EntitlementBookingsData = client.execute(
            Doc.ENTITLEMENT_BOOKINGS_NAME,
            Doc.ENTITLEMENT_BOOKINGS,
            buildJsonObject {
                put("entitlements", JsonArray(listOf(buildJsonObject { put("id", id.raw) })))
                put("after", after?.let { JsonPrimitive(it) } ?: JsonNull)
            },
        )
        val connection = data.me?.bookings
        val bookings = connection?.nodes.orEmpty().map { booking ->
            EntitlementBooking(
                id = booking.id,
                status = booking.status,
                title = booking.session?.name?.takeIf { it.isNotBlank() } ?: booking.session?.activity?.name.orEmpty(),
                startAt = booking.session?.startAt?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() },
                guestName = if (booking.isGuestBooking == true) booking.participant?.name.orEmpty() else null,
                sessionId = booking.session?.id,
            )
        }
        val next = connection?.pageInfo?.takeIf { it.hasNextPage }?.endCursor
        return EntitlementBookingsPage(bookings, next)
    }

    /** The viewer's orders, newest first; only [businessId]'s when set (white label). */
    suspend fun orders(businessId: Id?): List<OutstandingOrderDto> {
        val data: OutstandingData = client.execute(
            Doc.OUTSTANDING_ORDERS_NAME, Doc.OUTSTANDING_ORDERS,
            buildJsonObject { put("business", businessId?.let { buildJsonObject { put("id", it.raw) } } ?: JsonNull) },
        )
        return data.me?.orders?.nodes.orEmpty()
    }

    /**
     * One page of the viewer's orders, newest first: [businessId]'s only when set, [kinds]'s only
     * when set (the Orders screen's Type filter), lines named like [search] when it isn't blank.
     */
    suspend fun orderPage(
        businessId: Id?,
        kinds: List<String>?,
        search: String,
        after: String?,
        first: Int = 20,
    ): PurchaseOrderConnection {
        val data: PurchaseOrdersData = client.execute(
            Doc.PURCHASE_ORDERS_NAME, Doc.PURCHASE_ORDERS,
            buildJsonObject {
                put("first", first)
                put("after", after?.let(::JsonPrimitive) ?: JsonNull)
                put("business", businessId?.let { buildJsonObject { put("id", it.raw) } } ?: JsonNull)
                put("kinds", kinds?.let { list -> JsonArray(list.map(::JsonPrimitive)) } ?: JsonNull)
                put("search", search.trim().takeIf { it.isNotEmpty() }?.let(::JsonPrimitive) ?: JsonNull)
            },
        )
        return data.me?.orders ?: PurchaseOrderConnection()
    }

    /** Every business the viewer is a participant at, for Sessions Go's Orders filter. */
    suspend fun purchaseBusinesses(): List<OrderBusinessDto> {
        val data: PurchaseBusinessesData = client.execute(Doc.PURCHASE_BUSINESSES_NAME, Doc.PURCHASE_BUSINESSES, NoVars())
        return data.me?.participatingBusinesses.orEmpty()
    }

    suspend fun outstandingOrders(businessId: Id?): List<OutstandingOrderDto> =
        orders(businessId).filter { it.balanceDue > 0 }

    /**
     * Downloads an order's receipt PDF (host-relative, as `Purchase.receipt.url` names it) with the
     * viewer's session, which a browser tab wouldn't have.
     */
    suspend fun receiptPdf(link: String): GraphQlClient.Download = client.download(link)

    suspend fun balanceCollection(purchaseId: Id): BalanceCollectionDto? {
        val data: CollectionData = client.execute(
            Doc.PURCHASE_BALANCE_COLLECTION_NAME, Doc.PURCHASE_BALANCE_COLLECTION, PurchaseIdOnlyVars(purchaseId.raw),
        )
        return data.purchaseBalanceCollection
    }

    /**
     * The gift cards the signed-in viewer holds that can pay: at [business], or at any business when
     * it isn't known (the server then refuses another business's card on the balance).
     */
    suspend fun heldGiftCards(business: Id?): List<HeldGiftCard> = client.heldGiftCards(business)

    /** What a gift card would take off [purchaseId]'s balance; a bad code comes back in `errors`. */
    suspend fun balanceSettlementPreview(purchaseId: Id, giftCardCode: String?): SettlementPreviewDto? {
        val data: SettlementPreviewData = client.execute(
            Doc.PURCHASE_BALANCE_SETTLEMENT_PREVIEW_NAME, Doc.PURCHASE_BALANCE_SETTLEMENT_PREVIEW,
            buildJsonObject {
                put("purchase", purchaseId.raw)
                put("giftCardCode", giftCardCode?.let(::JsonPrimitive) ?: JsonNull)
            },
        )
        return data.purchaseBalanceSettlementPreview
    }

    /**
     * Mints the intent for what [purchaseId] owes, less [giftCardCode]'s share.
     * A card that covers it all settles the order and returns no checkout.
     */
    suspend fun collectBalance(purchaseId: Id, giftCardCode: String? = null): CollectPayloadDto {
        val data: CollectData = client.execute(
            Doc.COLLECT_PURCHASE_BALANCE_NAME, Doc.COLLECT_PURCHASE_BALANCE,
            buildJsonObject {
                put("purchase", purchaseId.raw)
                put("giftCardCode", giftCardCode?.let(::JsonPrimitive) ?: JsonNull)
            },
        )
        data.collectPurchaseBalance.errors.throwIfPresent()
        return data.collectPurchaseBalance
    }

    /**
     * Records a payment Stripe confirmed. Doesn't throw on `errors`: the
     * caller reads `refusal` to tell a definite answer from "may have paid".
     */
    suspend fun completeBalance(purchaseId: Id): CompletePayloadDto {
        val data: AccountCompleteData = client.execute(
            Doc.COMPLETE_PURCHASE_BALANCE_NAME, Doc.COMPLETE_PURCHASE_BALANCE, PurchaseIdOnlyVars(purchaseId.raw),
        )
        return data.completePurchase
    }
    // endregion

    private fun List<OperationError>.throwIfPresent() {
        if (isNotEmpty()) throw OperationException(this)
    }

    companion object {
        /** The web's `COPPA_NOTICE_VERSION`; a mismatch is refused. */
        const val CHILD_CONSENT_NOTICE_VERSION = "2026-06-29"
    }
}

// region Domain
data class AccountProfile(
    val userId: Id,
    val name: String,
    /** The raw first-name override; empty when the first name is derived from [name]. */
    val firstOverride: String = "",
    val lastOverride: String = "",
    val email: String,
    val pronouns: String,
    /** Free text, stored as the localized label of the choice, as on web. */
    val gender: String = "",
    val metadata: List<MetadataEntry> = emptyList(),
    val phone: String,
    val locale: String,
    val avatarUrl: String?,
    val passkeys: List<AccountPasskey>,
    val calendarUrl: String?,
    val googleCalendarUrl: String?,
    val marketing: List<MarketingBusiness>,
)

data class AccountPasskey(val id: Id, val name: String?, val deviceLabel: String?, val createdAt: String)

data class MarketingBusiness(
    val id: Id,
    val name: String,
    val iconUrl: String?,
    val descriptor: String?,
    val subscribed: Boolean,
    /** Off because of the viewer's own unsubscribe from one of the business's emails, which turning it on lifts. */
    val unsubscribedFromEmail: Boolean = false,
)

data class FamilySummary(
    val canGrow: Boolean,
    val viewerName: String?,
    val familyId: Id?,
    val children: List<FamilyMemberInfo>,
    val adults: List<FamilyMemberInfo>,
    val invites: List<FamilyInviteDto>,
) {
    val isEnabled get() = canGrow || familyId != null
    val isEmpty get() = children.isEmpty() && adults.isEmpty() && invites.isEmpty()
}

data class FamilyMemberInfo(
    val id: Id,
    val familyId: Id,
    val role: String,
    val name: String,
    val avatarUrl: String?,
    val age: Int?,
    val dateOfBirth: String?,
    val consentStatus: String?,
    val canGraduate: Boolean,
    val health: HealthProfileDto?,
    val consents: Map<String, Boolean>,
    val contacts: List<EmergencyContactDto>,
) {
    val isChild get() = role == "child"
    val consentPending get() = isChild && consentStatus == "pending"
    val consentMissing get() = isChild && consentStatus == null
    val hasAllergies get() = !health?.allergies.isNullOrBlank()
}

/** What the add/update child sheet edits. */
data class ChildDraft(
    val name: String = "",
    val dateOfBirth: String? = null,
    val allergies: String = "",
    val conditions: String = "",
    val medications: String = "",
    val dietary: String = "",
    val notes: String = "",
    val consents: Map<String, Boolean> = emptyMap(),
    val contacts: List<ContactDraft> = emptyList(),
    val acknowledged: Boolean = false,
) {
    data class ContactDraft(val key: Long, val savedId: Id? = null, val name: String = "", val phone: String = "")

    fun healthProfile() = HealthProfileInput(
        allergies.trim().ifEmpty { null },
        conditions.trim().ifEmpty { null },
        medications.trim().ifEmpty { null },
        dietary.trim().ifEmpty { null },
        notes.trim().ifEmpty { null },
    )

    fun consentInputs() = CONSENT_TYPES.map { ConsentInputDto(it, consents[it] ?: false) }

    /** A row missing its name or phone is dropped, as on web. */
    fun contactInputs(keepIds: Boolean) = contacts.mapNotNull {
        val name = it.name.trim().ifEmpty { return@mapNotNull null }
        val phone = it.phone.trim().ifEmpty { return@mapNotNull null }
        EmergencyContactInputDto(if (keepIds) it.savedId?.raw else null, name, phone)
    }

    companion object {
        val CONSENT_TYPES = listOf("photoMedia", "pickupAuthorization", "medicalTreatment", "selfSignout")

        fun from(member: FamilyMemberInfo) = ChildDraft(
            name = member.name,
            dateOfBirth = member.dateOfBirth,
            allergies = member.health?.allergies.orEmpty(),
            conditions = member.health?.medicalConditions.orEmpty(),
            medications = member.health?.medications.orEmpty(),
            dietary = member.health?.dietaryRestrictions.orEmpty(),
            notes = member.health?.notes.orEmpty(),
            consents = member.consents,
            contacts = member.contacts.mapIndexed { index, contact ->
                ContactDraft(index.toLong(), contact.id, contact.name, contact.phone)
            },
        )
    }
}

data class Receipt(val order: ReceiptOrderDto, val publishableKey: String?)
// endregion

// region Wire DTOs
@Serializable internal class NoVars
@Serializable private data class EmailVars(val email: String)
@Serializable private data class EmailCodeVars(val email: String, val code: String)
@Serializable private data class PasskeyNameVars(val id: String, val name: String)
@Serializable private data class IdOnlyVars(val id: String)
@Serializable private data class SessionVars(val session: String)
@Serializable private data class TokenVars(val token: String)
@Serializable private data class MemberVars(val member: EntityRef)
@Serializable private data class InviteRefVars(val invite: EntityRef)
@Serializable private data class PurchaseIdOnlyVars(val purchase: String)
@Serializable private data class MarketingVars(val business: EntityRef, val action: String)
@Serializable private data class RedeemGiftCardVars(val code: String, val business: EntityRef)
@Serializable private data class RedeemedEntitlement(val id: String, val balanceRemaining: Int? = null)
@Serializable private data class RedeemGiftCardPayload(
    val entitlement: RedeemedEntitlement? = null,
    val errors: List<OperationError> = emptyList(),
)
@Serializable private data class RedeemGiftCardData(val redeemGiftCard: RedeemGiftCardPayload)
@Serializable private data class GraduateVars(val member: EntityRef, val email: String)
@Serializable private data class InviteVars(val family: EntityRef, val email: String, val role: String)
@Serializable data class ChildConsentInput(val attestation: Boolean, val noticeVersion: String)
@Serializable private data class GiveConsentVars(val member: EntityRef, val consent: ChildConsentInput)

/**
 * Every field is sent, `null` included — the input replaces the whole profile.
 * The client's `explicitNulls = false` would drop them, so it is encoded by hand.
 */
@Serializable(with = HealthProfileInputSerializer::class)
data class HealthProfileInput(
    val allergies: String?,
    val medicalConditions: String?,
    val medications: String?,
    val dietaryRestrictions: String?,
    val notes: String?,
)

internal object HealthProfileInputSerializer : kotlinx.serialization.KSerializer<HealthProfileInput> {
    override val descriptor = JsonObject.serializer().descriptor
    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: HealthProfileInput) {
        fun json(v: String?) = v?.let { JsonPrimitive(it) } ?: JsonNull
        val obj = JsonObject(
            mapOf(
                "allergies" to json(value.allergies),
                "medicalConditions" to json(value.medicalConditions),
                "medications" to json(value.medications),
                "dietaryRestrictions" to json(value.dietaryRestrictions),
                "notes" to json(value.notes),
            ),
        )
        encoder.encodeSerializableValue(JsonObject.serializer(), obj)
    }
    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): HealthProfileInput =
        error("Input only")
}

@Serializable data class ConsentInputDto(val type: String, val granted: Boolean)
@Serializable data class EmergencyContactInputDto(val id: String? = null, val name: String, val phone: String)

@Serializable private data class AddChildVars(
    val family: EntityRef,
    val name: String,
    val dateOfBirth: String,
    val consent: ChildConsentInput,
    val healthProfile: HealthProfileInput,
    val consents: List<ConsentInputDto>,
    val emergencyContacts: List<EmergencyContactInputDto>,
)

@Serializable private data class UpdateMemberVars(
    val member: EntityRef,
    val name: String,
    val dateOfBirth: String?,
    val healthProfile: HealthProfileInput,
    val consents: List<ConsentInputDto>,
    val emergencyContacts: List<EmergencyContactInputDto>,
)

@Serializable data class AccountPersonNameDto(
    val full: String? = null,
    val firstOverride: String? = null,
    val lastOverride: String? = null,
)
@Serializable data class ImageDto(val id: Id? = null, val url: String? = null, val thumbhash: String? = null)
@Serializable data class AccountErrorsOnly(val errors: List<OperationError> = emptyList())
@Serializable data class MessageError(val message: String)

@Serializable private data class ProfileData(val me: Me? = null) {
    @Serializable data class Me(
        val user: User,
        val passkeys: List<Passkey> = emptyList(),
        val calendar: Calendar,
        val participatingBusinesses: List<Business> = emptyList(),
    )
    @Serializable data class User(
        val id: Id,
        val name: AccountPersonNameDto? = null,
        val locale: String? = null,
        val pronouns: String? = null,
        val gender: String? = null,
        val email: String? = null,
        val phone: String? = null,
        val avatar: ImageDto? = null,
        val metadata: List<MetadataEntry> = emptyList(),
    )
    @Serializable data class Passkey(val id: Id, val name: String? = null, val deviceLabel: String? = null, val createdAt: String)
    @Serializable data class Calendar(val url: String = "", val googleUrl: String = "")
    @Serializable data class Business(
        val id: Id,
        val name: String,
        val brand: Brand? = null,
        val emailMarketing: EmailMarketing? = null,
        /** `granted` or `withdrawn`, or null when never asked. */
        val viewerEmailMarketingConsent: String? = null,
        /** `emailUnsubscribe` when the toggle is off because of an email's unsubscribe link. */
        val viewerEmailMarketingConsentWithdrawal: String? = null,
    )
    @Serializable data class Brand(val icon: ImageDto? = null)
    @Serializable data class EmailMarketing(val collecting: Boolean = false, val descriptor: String? = null)
}

@Serializable private data class UpdateMeData(val updateMe: AccountErrorsOnly)
@Serializable private data class RequestEmailData(val requestEmailChange: AccountErrorsOnly)
@Serializable private data class ConfirmEmailData(val confirmEmailChange: Payload) {
    @Serializable data class Payload(val user: User? = null, val errors: List<OperationError> = emptyList())
    @Serializable data class User(val email: String? = null)
}
@Serializable private data class UpdatePasskeyData(val updatePasskey: AccountErrorsOnly)
@Serializable private data class DeletePasskeyData(val deletePasskey: Payload) {
    @Serializable data class Payload(val errors: List<MessageError> = emptyList())
}
@Serializable private data class AccountMarketingConsentData(val setMyEmailMarketingConsent: AccountErrorsOnly)
/** A calendar feed: the `.ics` subscription link and Google Calendar's add-by-URL link. */
data class CalendarFeed(val url: String, val googleUrl: String)

@Serializable private data class BusinessCalendarData(val me: Me? = null) {
    @Serializable data class Me(val calendar: Calendar? = null)
    @Serializable data class Calendar(val url: String = "", val googleUrl: String = "")
}

@Serializable private data class ResetCalendarData(val resetCalendarFeed: Payload) {
    @Serializable data class Payload(val calendar: Calendar? = null, val errors: List<OperationError> = emptyList())
    @Serializable data class Calendar(val url: String, val googleUrl: String)
}

@Serializable data class UserSessionDto(
    val id: Id,
    val deviceLabel: String? = null,
    val ipAddress: String? = null,
    /** The business whose website an embed sign-in is on, if it is one. */
    val business: SignInBusiness? = null,
    val createdAt: String,
    val lastUsedAt: String,
    val current: Boolean = false,
)
@Serializable data class SignInBusiness(val name: String, val brand: Brand? = null) {
    @Serializable data class Brand(val icon: Icon? = null)
    @Serializable data class Icon(val url: String, val thumbhash: String? = null)
}
@Serializable private data class SignInsData(val me: Me? = null) {
    @Serializable data class Me(val sessions: List<UserSessionDto> = emptyList())
}
@Serializable private data class RevokeSessionData(val revokeSession: AccountErrorsOnly)
@Serializable private data class RevokeOthersData(val revokeOtherSessions: Payload) {
    @Serializable data class Payload(val revokedCount: Int = 0, val errors: List<OperationError> = emptyList())
}

@Serializable data class OAuthGrantDto(
    val id: Id,
    val app: App,
    val scopes: List<String> = emptyList(),
    val createdAt: String,
    val lastUsedAt: String? = null,
) {
    @Serializable data class App(val name: String, val logoUrl: String? = null, val description: String? = null)
}
@Serializable private data class ConnectedAppsData(val me: Me? = null) {
    @Serializable data class Me(val oauthGrants: List<OAuthGrantDto> = emptyList())
}
@Serializable private data class RevokeAppData(val revokeOAuthGrant: AccountErrorsOnly)
@Serializable private data class ExportData(val generateAccountExport: Payload) {
    @Serializable data class Payload(val export: Export? = null, val errors: List<OperationError> = emptyList())
    @Serializable data class Export(val url: String, val rowCount: Int = 0)
}

@Serializable data class HealthProfileDto(
    val allergies: String? = null,
    val medicalConditions: String? = null,
    val medications: String? = null,
    val dietaryRestrictions: String? = null,
    val notes: String? = null,
)
@Serializable data class EmergencyContactDto(val id: Id, val name: String, val phone: String)
@Serializable data class FamilyInviteDto(val id: Id, val email: String, val role: String = "guardian")

@Serializable private data class FamiliesData(val me: Me? = null) {
    @Serializable data class Me(
        val features: List<String> = emptyList(),
        val user: User,
        val families: List<Family> = emptyList(),
    )
    @Serializable data class User(val id: Id, val name: AccountPersonNameDto? = null)
    @Serializable data class Family(
        val id: Id,
        val members: List<Member> = emptyList(),
        val pendingInvites: List<FamilyInviteDto> = emptyList(),
    )
    @Serializable data class Member(
        val id: Id,
        val role: String,
        val dateOfBirth: String? = null,
        val age: Int? = null,
        val canGraduate: Boolean = false,
        val dataConsent: DataConsent? = null,
        val user: MemberUser,
        val healthProfile: HealthProfileDto? = null,
        val consents: List<Consent> = emptyList(),
        val emergencyContacts: List<EmergencyContactDto> = emptyList(),
    )
    @Serializable data class DataConsent(val status: String)
    @Serializable data class MemberUser(val id: Id, val name: AccountPersonNameDto? = null, val email: String? = null, val avatar: ImageDto? = null)
    @Serializable data class Consent(val type: String, val granted: Boolean)
}

@Serializable private data class CreateFamilyData(val createFamily: Payload) {
    @Serializable data class Payload(val family: Family? = null, val errors: List<OperationError> = emptyList())
    @Serializable data class Family(val id: Id)
}

/** One shape for every member/invite mutation: each fills only its own field. */
@Serializable private data class MemberPayloadData(
    val addChild: AccountErrorsOnly? = null,
    val updateFamilyMember: AccountErrorsOnly? = null,
    val removeFamilyMember: AccountErrorsOnly? = null,
    val resendChildDataConsent: AccountErrorsOnly? = null,
    val giveChildDataConsent: AccountErrorsOnly? = null,
    val graduateTeen: AccountErrorsOnly? = null,
    val inviteGuardian: AccountErrorsOnly? = null,
    val revokeFamilyInvite: AccountErrorsOnly? = null,
    val acceptFamilyInvite: AccountErrorsOnly? = null,
)

@Serializable data class FamilyInvitePreviewDto(
    val id: Id,
    val familyName: String? = null,
    val invitedBy: Inviter? = null,
) {
    @Serializable data class Inviter(val name: AccountPersonNameDto? = null, val avatar: ImageDto? = null)
}
@Serializable private data class InvitePreviewData(val familyInvite: FamilyInvitePreviewDto? = null)

@Serializable data class ReceiptOrderDto(
    val id: Id,
    val confirmationCode: String,
    val currency: String = "CAD",
    val subtotal: Int = 0,
    val discountTotal: Int = 0,
    val taxTotal: Int = 0,
    val tipTotal: Int = 0,
    val donationTotal: Int = 0,
    val total: Int = 0,
    val balanceDue: Int = 0,
    val placedAt: String,
    val items: List<Item> = emptyList(),
    val fundings: List<Funding> = emptyList(),
) {
    @Serializable data class Item(val id: Id, val name: String, val quantity: Int = 1, val price: Price? = null, val totalAmount: Int = 0) {
        /** The price it sold at, whose step says when it sold in sets. */
        @Serializable data class Price(val quantityStep: Int = 1)
    }
    @Serializable data class Funding(
        val id: Id,
        val source: String,
        val amount: Int = 0,
        val payment: Payment? = null,
        val giftCard: GiftCard? = null,
    )
    @Serializable data class Payment(val card: Card? = null)
    @Serializable data class Card(val brand: String? = null, val last4: String? = null)
    @Serializable data class GiftCard(val giftCardCode: String? = null)
}
@Serializable private data class EntitlementBookingsData(val me: Me? = null) {
    @Serializable data class Me(val bookings: Connection? = null)
    @Serializable data class Connection(val nodes: List<Booking> = emptyList(), val pageInfo: PageInfo? = null)
    @Serializable data class PageInfo(val hasNextPage: Boolean = false, val endCursor: String? = null)
    @Serializable data class Booking(
        val id: Id,
        val status: String,
        val isGuestBooking: Boolean? = null,
        val participant: Participant? = null,
        val session: Session? = null,
    )
    @Serializable data class Participant(val name: String? = null)
    @Serializable data class Session(val id: Id, val name: String? = null, val startAt: String? = null, val activity: Activity? = null)
    @Serializable data class Activity(val name: String? = null)
}

/** The bookings an entitlement paid for read so far, and the cursor the next page starts after (null at the end). */
data class EntitlementBookingsPage(
    val bookings: List<EntitlementBooking> = emptyList(),
    val nextCursor: String? = null,
) {
    val hasMore: Boolean get() = nextCursor != null

    /** These rows, then [next]'s, without repeating one both carry. */
    fun appending(next: EntitlementBookingsPage): EntitlementBookingsPage {
        val seen = bookings.mapTo(HashSet()) { it.id }
        return EntitlementBookingsPage(bookings + next.bookings.filter { it.id !in seen }, next.nextCursor)
    }
}

/**
 * One booking a pass or membership paid for: its session's name and start, [guestName] when it was a
 * guest's place ("" when the guest has no name), and its status (`confirmed`, `cancelled`…).
 */
data class EntitlementBooking(
    val id: Id,
    val status: String,
    val title: String,
    val startAt: java.time.Instant?,
    val guestName: String?,
    val sessionId: Id?,
)

@Serializable private data class ReceiptData(val me: Me? = null) {
    @Serializable data class Me(val entitlements: List<Entitlement> = emptyList())
    @Serializable data class Entitlement(val id: Id, val product: Product? = null, val purchaseItem: PurchaseItem? = null)
    @Serializable data class Product(val stripePublishableKey: String? = null)
    @Serializable data class PurchaseItem(val purchase: ReceiptOrderDto)
}

/**
 * One of the viewer's orders: tickets and bookings as much as passes, for the Purchases screen's
 * Orders section (with its receipt) and, filtered to what still owes, the balance-due list.
 */
@Serializable data class OutstandingOrderDto(
    val id: Id,
    val status: String? = null,
    val total: Int = 0,
    val balanceDue: Int = 0,
    val currency: String = "CAD",
    val placedAt: String,
    val receipt: ReceiptLink? = null,
    val buyer: Buyer? = null,
    val fundings: List<ReceiptOrderDto.Funding> = emptyList(),
    val items: List<Item> = emptyList(),
) {
    /** The business the order is owed to: the buyer's participant there, else the business behind what it bought. */
    val owedBusinessId: Id?
        get() = buyer?.participant?.business?.id
            ?: items.firstNotNullOfOrNull { it.activity?.business?.id ?: it.product?.business?.id }

    @Serializable data class ReceiptLink(val url: String)
    @Serializable data class Image(val url: String? = null, val thumbhash: String? = null)
    @Serializable data class Buyer(val participant: Participant? = null)
    @Serializable data class Participant(val business: Business? = null)
    @Serializable data class Business(val id: Id, val name: String, val brand: Brand? = null)
    @Serializable data class Brand(val icon: Image? = null)
    @Serializable data class Item(
        val name: String,
        val quantity: Int = 1,
        val activity: Activity? = null,
        val product: Product? = null,
        val fundedBy: FundedBy? = null,
    )
    @Serializable data class Activity(
        val name: String? = null,
        val posterImage: Image? = null,
        val coverImage: Image? = null,
        val iconImage: Image? = null,
        val business: Business? = null,
    )
    @Serializable data class Product(val featuredImage: Image? = null, val business: Business? = null)
    @Serializable data class FundedBy(val product: FundedProduct? = null)
    @Serializable data class FundedProduct(val id: Id, val name: String? = null)
}
@Serializable private data class PurchaseOrdersData(val me: Me? = null) {
    @Serializable data class Me(val orders: PurchaseOrderConnection? = null)
}

/** A business the Orders filter offers. */
@Serializable data class OrderBusinessDto(val id: Id, val name: String, val brand: Brand? = null) {
    @Serializable data class Brand(val icon: OutstandingOrderDto.Image? = null)
}
@Serializable private data class PurchaseBusinessesData(val me: Me? = null) {
    @Serializable data class Me(val participatingBusinesses: List<OrderBusinessDto> = emptyList())
}
@Serializable private data class OutstandingData(val me: Me? = null) {
    @Serializable data class Me(val orders: Orders? = null)
    @Serializable data class Orders(val nodes: List<OutstandingOrderDto> = emptyList())
}

@Serializable data class BalanceCollectionDto(
    val businessName: String = "",
    val status: String = "due",
    val stripePublishableKey: String? = null,
    /** What is still owed, tax-inclusive. */
    val amountCents: Int = 0,
    val currency: String = "cad",
    /** Whether paying offers a gift-card code at all. */
    val businessSellsGiftCards: Boolean = false,
)
@Serializable private data class CollectionData(val purchaseBalanceCollection: BalanceCollectionDto? = null)

@Serializable data class CollectPayloadDto(
    val checkoutSession: Session? = null,
    val purchase: Purchase? = null,
    val errors: List<OperationError> = emptyList(),
) {
    /** [amount] is what the intent charges, in cents. */
    @Serializable data class Session(val clientSecret: String, val stripeAccountId: String? = null, val amount: Int? = null)
    @Serializable data class Purchase(val balanceDue: Int = 0)
}
@Serializable private data class CollectData(val collectPurchaseBalance: CollectPayloadDto)
/** `PurchaseBalanceSettlementPreview`: what a gift card takes off, and what a card still owes. */
@Serializable data class SettlementPreviewDto(
    val balanceCents: Int = 0,
    val currency: String = "cad",
    val giftCardCode: String? = null,
    val giftCardCreditCents: Int = 0,
    val amountDueCents: Int = 0,
    val coversFullBalance: Boolean = false,
    val errors: List<OperationError> = emptyList(),
)
@Serializable private data class SettlementPreviewData(val purchaseBalanceSettlementPreview: SettlementPreviewDto? = null)

/**
 * `refusal` is `paymentNotSucceeded`, `fulfillmentRefused`, or null. Null with
 * errors and no [purchase] is "may have paid"; null with errors and a
 * [purchase] is final (the card was charged, the gift card's share was not).
 */
@Serializable data class CompletePayloadDto(
    val refusal: String? = null,
    val errors: List<OperationError> = emptyList(),
    val purchase: CollectPayloadDto.Purchase? = null,
)
@Serializable private data class AccountCompleteData(val completePurchase: CompletePayloadDto)
// endregion
