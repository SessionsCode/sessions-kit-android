package website.sessions.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The door age rule reader, the same cases the web and Swift readers hold. */
class AdmissionAgeTest {
    @Test fun checkedAtDoorWithAMinimumIsTheRule() {
        assertEquals(AdmissionAge.Minimum(18), AdmissionAge.of(18, checkedAtDoor = true))
        assertEquals(AdmissionAge.Minimum(19), AdmissionAge.of(19, checkedAtDoor = true))
        // Any whole age, not only 18/19/21.
        assertEquals(AdmissionAge.Minimum(16), AdmissionAge.of(16, checkedAtDoor = true))
    }

    @Test fun notCheckedAtDoorIsNone() {
        assertEquals(AdmissionAge.None, AdmissionAge.of(19, checkedAtDoor = false))
    }

    @Test fun noMinimumIsNone() {
        assertEquals(AdmissionAge.None, AdmissionAge.of(null, checkedAtDoor = true))
        assertEquals(AdmissionAge.None, AdmissionAge.of(null, checkedAtDoor = false))
    }

    @Test fun onlyAMinimumAsksAtCheckout() {
        assertTrue(AdmissionAge.Minimum(18).requiresConfirmation)
        assertFalse(AdmissionAge.None.requiresConfirmation)
    }
}
