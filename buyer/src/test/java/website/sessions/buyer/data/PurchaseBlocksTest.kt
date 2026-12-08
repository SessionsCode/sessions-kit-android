package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import java.time.Instant

/** The purchase-page block answers, against the web's `PurchaseBlocksModel`. */
class PurchaseBlocksTest {
    private val now = Instant.parse("2026-10-19T14:03:07Z")
    private val contractKey = "pages.businessPublic.products.modal.blocks.membershipContractDefault"
    private val consentKey = "pages.businessPublic.products.modal.blocks.membershipBillingConsentDefault"

    private fun dto(id: String, kind: String, order: Int, required: Boolean, config: String) =
        PurchaseBlockDto(Id(id), kind, order, required, JsonPrimitive(config))

    /** What a new membership gets by default: contract, signature, billing consent. */
    private val membershipDefaults = listOf(
        dto("b3", "acknowledgement", 2, true, """{"labelKey":"$consentKey"}"""),
        dto("b1", "contract", 0, true, """{"markdownKey":"$contractKey"}"""),
        dto("b2", "signature", 1, true, """{"label":"Sign the waiver"}"""),
        dto("b4", "recurringSummary", 3, false, "{}"),
    ).map { it.toConfig() }

    private val translate: (String) -> String? = {
        when (it) {
            contractKey -> "You agree to the **terms**."
            consentKey -> "I authorize recurring charges."
            else -> null
        }
    }

    private fun defaults() = PurchaseBlockAnswers.of(membershipDefaults, translate)

    @Test fun ordersBlocksAndResolvesTranslationKeys() {
        val answers = defaults()
        assertEquals(listOf("b1", "b2", "b3", "b4"), answers.blocks.map { it.id.raw })
        assertEquals("You agree to the **terms**.", answers.blocks[0].body)
        assertEquals("Sign the waiver", answers.blocks[1].label)
        assertEquals("I authorize recurring charges.", answers.blocks[2].label)
        // The recurring summary moved into the pay button's disclosure.
        assertEquals(listOf("b1", "b2", "b3"), answers.rendered.map { it.id.raw })
    }

    @Test fun anEmailOptInRendersAndSendsItsFlagOnlyWhenTicked() {
        val answers = PurchaseBlockAnswers.of(
            listOf(dto("m1", "emailMarketing", 0, false, """{"descriptor":" Monthly class news "}""").toConfig()),
            translate,
        )
        val optIn = answers.blocks.single()
        assertEquals(listOf("m1"), answers.rendered.map { it.id.raw })
        assertEquals("Monthly class news", optIn.descriptor)
        assertNull(answers.formData(now))
        assertEquals(
            listOf("website.sessions.emailMarketingConsent" to "true"),
            answers.withChecked(optIn, true).formData(now),
        )
    }

    @Test fun parsesOptionsAndSkipsHalfChoices() {
        val config = dto(
            "f1", "formField", 0, false,
            """{"label":"Size","options":[{"value":"s","label":"Small"},{"value":"m"},{"label":"Large"},{"value":"l","label":"Large"}]}""",
        ).toConfig()
        assertEquals(listOf(PurchaseBlockOption("s", "Small"), PurchaseBlockOption("l", "Large")), config.options)
        assertEquals(PurchaseBlockKind.FormField, config.kind)
    }

    @Test fun unparseableConfigReadsAsEmpty() {
        val block = dto("x", "contract", 0, true, "not json").toConfig().resolve { null }
        assertEquals("", block.body)
        assertEquals("", block.label)
    }

    @Test fun gatesOnEveryRequiredBlock() {
        var answers = defaults()
        val (contract, signature, ack) = answers.blocks
        assertFalse(answers.allRequiredSatisfied)
        answers = answers.withChecked(contract, true)
        assertFalse(answers.allRequiredSatisfied)
        answers = answers.withSignature(signature, "data:image/png;base64,AAAA")
        assertFalse(answers.allRequiredSatisfied)
        answers = answers.withChecked(ack, true)
        assertTrue(answers.allRequiredSatisfied)
        // Clearing the pad takes the signature back.
        assertFalse(answers.withSignature(signature, null).allRequiredSatisfied)
    }

    @Test fun aBlankFormFieldDoesNotAnswerARequiredOne() {
        val field = dto("f1", "formField", 0, true, """{"label":"Emergency contact"}""").toConfig()
        var answers = PurchaseBlockAnswers.of(listOf(field)) { null }
        val block = answers.blocks.single()
        answers = answers.withText(block, "   ")
        assertFalse(answers.allRequiredSatisfied)
        assertNull(answers.formData(now))
        answers = answers.withText(block, "Sam 555-0100")
        assertTrue(answers.allRequiredSatisfied)
    }

    @Test fun optionalBlocksNeverBlock() {
        val answers = PurchaseBlockAnswers.of(
            listOf(
                dto("a", "acknowledgement", 0, false, "{}").toConfig(),
                dto("r", "richText", 1, true, """{"markdown":"Hello"}""").toConfig(),
            ),
        ) { null }
        assertTrue(answers.allRequiredSatisfied)
        assertFalse(answers.carriesRecurringConsent)
        assertNull(answers.formData(now))
    }

    @Test fun buildsFormDataExactlyAsTheWeb() {
        var answers = defaults()
        val (contract, signature, ack) = answers.blocks
        answers = answers
            .withChecked(contract, true)
            .withSignature(signature, "data:image/png;base64,AAAA")
            .withChecked(ack, true)

        val entries = answers.formData(now)!!
        assertEquals(
            listOf(
                "website.sessions.purchaseBlock.contract.b1",
                "website.sessions.purchaseBlock.signature.b2",
                "website.sessions.purchaseBlock.acknowledgement.b3",
            ),
            entries.map { it.first },
        )
        // JSON.stringify output, key order included, with `toISOString()` times.
        assertEquals(
            """{"acceptedText":"You agree to the **terms**.","acceptedAt":"2026-10-19T14:03:07.000Z"}""",
            entries[0].second,
        )
        assertEquals(
            """{"signatureDataUrl":"data:image/png;base64,AAAA","signedAt":"2026-10-19T14:03:07.000Z"}""",
            entries[1].second,
        )
        assertEquals(
            """{"acknowledged":true,"acknowledgedAt":"2026-10-19T14:03:07.000Z","label":"I authorize recurring charges."}""",
            entries[2].second,
        )
    }

    @Test fun formFieldSendsItsValueAndAcknowledgementWithoutLabelOmitsIt() {
        var answers = PurchaseBlockAnswers.of(
            listOf(
                dto("f1", "formField", 0, false, """{"label":"Size","options":[{"value":"m","label":"Medium"}]}""").toConfig(),
                dto("a1", "acknowledgement", 1, false, "{}").toConfig(),
            ),
        ) { null }
        val (field, ack) = answers.blocks
        answers = answers.withText(field, "m").withChecked(ack, true)
        val entries = answers.formData(now)!!.toMap()
        assertEquals("""{"value":"m"}""", entries["website.sessions.purchaseBlock.formField.f1"])
        val payload = Json.parseToJsonElement(entries["website.sessions.purchaseBlock.acknowledgement.a1"]!!).jsonObject
        assertEquals(setOf("acknowledged", "acknowledgedAt"), payload.keys)
        assertEquals("2026-10-19T14:03:07.000Z", payload["acknowledgedAt"]!!.jsonPrimitive.content)
    }

    @Test fun uncheckedBlocksSendNothing() {
        val answers = defaults()
        assertNull(answers.formData(now))
        val (contract) = answers.blocks
        // Unticking takes the answer back out.
        assertNull(answers.withChecked(contract, true).withChecked(contract, false).formData(now))
    }

    @Test fun aRequiredAcknowledgementStandsInForTheRecurringSwitch() {
        var answers = defaults()
        assertTrue(answers.carriesRecurringConsent)
        // The sheet's own switch is hidden, so it never gates.
        assertFalse(answers.readyToBuy(needsConsent = true, nativeConsent = false))
        assertEquals(false, answers.recurringConsentAccepted(isMembership = true, needsConsent = true, nativeConsent = false))
        val (contract, signature, ack) = answers.blocks
        answers = answers.withChecked(contract, true).withSignature(signature, "data:x").withChecked(ack, true)
        assertTrue(answers.readyToBuy(needsConsent = true, nativeConsent = false))
        assertEquals(true, answers.recurringConsentAccepted(isMembership = true, needsConsent = true, nativeConsent = false))
    }

    @Test fun withoutAnAcknowledgementTheSwitchStillGates() {
        val answers = PurchaseBlockAnswers.of(emptyList()) { null }
        assertFalse(answers.carriesRecurringConsent)
        assertFalse(answers.readyToBuy(needsConsent = true, nativeConsent = false))
        assertTrue(answers.readyToBuy(needsConsent = true, nativeConsent = true))
        assertTrue(answers.readyToBuy(needsConsent = false, nativeConsent = false))
        assertEquals(true, answers.recurringConsentAccepted(isMembership = true, needsConsent = true, nativeConsent = true))
        assertNull(answers.recurringConsentAccepted(isMembership = false, needsConsent = false, nativeConsent = false))
    }

    @Test fun aPassWithAnAcknowledgementSendsNoRecurringConsent() {
        val answers = PurchaseBlockAnswers.of(listOf(dto("a", "acknowledgement", 0, true, "{}").toConfig())) { null }
        assertNull(answers.recurringConsentAccepted(isMembership = false, needsConsent = false, nativeConsent = false))
        assertFalse(answers.readyToBuy(needsConsent = false, nativeConsent = false))
    }

    @Test fun aBusinessAuthoredRequiredAcknowledgementIsNotRenewalConsent() {
        // "I have read the studio rules" is required, but it is not a yes to renewals.
        var answers = PurchaseBlockAnswers.of(
            listOf(dto("rules", "acknowledgement", 0, true, """{"label":"I have read the studio rules"}""").toConfig()),
        ) { null }
        assertFalse(answers.carriesRecurringConsent)
        answers = answers.withChecked(answers.blocks.single(), true)
        // The sheet's own switch stays, gates the button, and is what's sent.
        assertFalse(answers.readyToBuy(needsConsent = true, nativeConsent = false))
        assertTrue(answers.readyToBuy(needsConsent = true, nativeConsent = true))
        assertEquals(false, answers.recurringConsentAccepted(isMembership = true, needsConsent = true, nativeConsent = false))
        assertEquals(true, answers.recurringConsentAccepted(isMembership = true, needsConsent = true, nativeConsent = true))
    }

    @Test fun theDefaultBillingConsentStandsInEvenBesideACustomAcknowledgement() {
        val answers = PurchaseBlockAnswers.of(
            membershipDefaults + dto("rules", "acknowledgement", 4, true, """{"label":"Studio rules"}""").toConfig(),
            translate,
        )
        assertTrue(answers.carriesRecurringConsent)
        assertTrue(answers.blocks.single { it.id.raw == "b3" }.isDefaultBillingConsent)
        assertFalse(answers.blocks.single { it.id.raw == "rules" }.isDefaultBillingConsent)
    }

    @Test fun anOptionalDefaultBillingConsentDoesNotStandIn() {
        val answers = PurchaseBlockAnswers.of(
            listOf(dto("b3", "acknowledgement", 0, false, """{"labelKey":"$consentKey"}""").toConfig()),
            translate,
        )
        assertFalse(answers.carriesRecurringConsent)
        assertFalse(answers.readyToBuy(needsConsent = true, nativeConsent = false))
    }
}
