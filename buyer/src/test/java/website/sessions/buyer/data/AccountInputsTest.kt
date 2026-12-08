package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.core.model.Id

/** The family inputs the server reads by presence, encoded the way the app's client encodes. */
class AccountInputsTest {
    // The app's own settings: nulls and defaults are dropped unless written by hand.
    private val json = Json { explicitNulls = false; ignoreUnknownKeys = true }

    @Test
    fun healthProfileSendsEveryFieldEvenWhenCleared() {
        val draft = ChildDraft(allergies = "  Peanuts ", notes = "   ")
        val encoded = json.encodeToJsonElement(HealthProfileInput.serializer(), draft.healthProfile()).jsonObject

        assertEquals(
            setOf("allergies", "medicalConditions", "medications", "dietaryRestrictions", "notes"),
            encoded.keys,
        )
        assertEquals("Peanuts", encoded["allergies"]?.let { (it as kotlinx.serialization.json.JsonPrimitive).content })
        assertEquals(JsonNull, encoded["notes"])
    }

    @Test
    fun everyConsentIsSentInTheWebsOrder() {
        val draft = ChildDraft(consents = mapOf("medicalTreatment" to true))

        assertEquals(
            listOf("photoMedia" to false, "pickupAuthorization" to false, "medicalTreatment" to true, "selfSignout" to false),
            draft.consentInputs().map { it.type to it.granted },
        )
    }

    @Test
    fun contactRowsMissingANameOrPhoneAreDropped() {
        val draft = ChildDraft(
            contacts = listOf(
                ChildDraft.ContactDraft(1, savedId = Id("c1"), name = " Ada ", phone = "613-555-0101"),
                ChildDraft.ContactDraft(2, name = "No phone"),
                ChildDraft.ContactDraft(3, phone = "613-555-0102"),
            ),
        )

        assertEquals(listOf(EmergencyContactInputDto("c1", "Ada", "613-555-0101")), draft.contactInputs(keepIds = true))
        // `addChild` refuses a contact that carries an id.
        assertEquals(listOf(EmergencyContactInputDto(null, "Ada", "613-555-0101")), draft.contactInputs(keepIds = false))
    }
}
