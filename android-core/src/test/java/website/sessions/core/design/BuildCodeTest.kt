package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The same codes the iPhone's `BuildCodeTests` pins: a commit names a build the same way on both platforms. */
class BuildCodeTest {
    @Test fun wordFromTheCommitAndTheCount() {
        assertEquals("dribble-5930", SessionsAppInfo.buildCode(5930, "4b84efb2", false))
        assertEquals("rally-0012", SessionsAppInfo.buildCode(12, "00000000", false))
    }

    @Test fun uncommittedChangesAddAPlus() {
        assertEquals("dribble-5930+", SessionsAppInfo.buildCode(5930, "4b84efb2", true))
    }

    @Test fun unstampedBuildsHaveNone() {
        assertNull(SessionsAppInfo.buildCode(0, "", false))
        assertEquals("0007", SessionsAppInfo.buildCode(7, "", false))
    }

    @Test fun thirtyTwoWords() {
        assertEquals(32, SessionsAppInfo.BUILD_CODE_WORDS.toSet().size)
    }
}
