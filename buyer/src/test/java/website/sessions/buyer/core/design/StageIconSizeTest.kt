package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

/** The same cases as the web's `stageIcons.test.tsx`: a stage's mark is never bigger than a spot. */
class StageIconSizeTest {
    @Test fun aShallowStripHoldsItsMarkWithAMargin() {
        assertEquals(0.36f, stageIconSize(width = 6f, depth = 0.5f), 1e-4f)
    }

    @Test fun aDeepStageNeverDrawsItsMarkBiggerThanASpot() {
        // A studio's instructor platform, 4 × 2 units: scaled to the stage it would be 1.44.
        assertEquals(STAGE_ICON_MAX_SIZE, stageIconSize(width = 4f, depth = 2f), 0f)
        assertEquals(0.8f, STAGE_ICON_MAX_SIZE, 0f)
    }

    @Test fun anEmptyStageDrawsNothing() {
        assertEquals(0f, stageIconSize(width = 0f, depth = 3f), 0f)
        assertEquals(0f, stageIconSize(width = -1f, depth = 3f), 0f)
    }
}
