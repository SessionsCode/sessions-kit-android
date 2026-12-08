package website.sessions.buyer.app

import org.junit.Assert.assertEquals
import org.junit.Test

/** The same cases as the iOS `SignInResumptionTests.swift`. */
class SignInResumptionTest {
    @Test fun resumesOnceSignedInAndTheSheetIsGone() {
        val resumption = SignInResumption()
        var opened = 0
        resumption.begin { opened++ }

        // `SignInSheet` dismisses straight after the sign-in, while the user
        // is still loading.
        resumption.signInStarted()
        resumption.sheetDismissed()
        assertEquals(0, opened)

        resumption.signInResolved(signedIn = true)
        assertEquals(1, opened)
    }

    @Test fun waitsForTheSheetWhenTheUserLoadsFirst() {
        val resumption = SignInResumption()
        var opened = 0
        resumption.begin { opened++ }

        resumption.signInStarted()
        resumption.signInResolved(signedIn = true)
        assertEquals(0, opened)

        resumption.sheetDismissed()
        assertEquals(1, opened)
    }

    @Test fun dropsTheActionWhenTheSheetIsDismissedWithoutSigningIn() {
        val resumption = SignInResumption()
        var opened = 0
        resumption.begin { opened++ }

        resumption.sheetDismissed()
        // A later sign-in doesn't pop a checkout the viewer walked away from.
        resumption.signInStarted()
        resumption.signInResolved(signedIn = true)
        resumption.sheetDismissed()

        assertEquals(0, opened)
    }

    @Test fun doesNotResumeWhenLoadingTheUserFailed() {
        val resumption = SignInResumption()
        var opened = 0
        resumption.begin { opened++ }

        resumption.signInStarted()
        resumption.sheetDismissed()
        resumption.signInResolved(signedIn = false)

        assertEquals(0, opened)
    }
}
