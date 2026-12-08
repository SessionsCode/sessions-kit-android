package website.sessions.core.design

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** The theme's family reaches every role but the ones that pick a face of their own. */
class SessionsTypeFamilyTest {
    @Test fun aRoleWithNoFaceTakesTheFamily() = with(SessionsType) {
        assertEquals(FontFamily.Serif, TextStyle().inFamily(FontFamily.Serif).fontFamily)
    }

    @Test fun aRoleWithItsOwnFaceKeepsIt() = with(SessionsType) {
        val code = TextStyle(fontFamily = FontFamily.Monospace)
        assertEquals(FontFamily.Monospace, code.inFamily(FontFamily.Serif).fontFamily)
    }

    @Test fun noFamilyChangesNothing() = with(SessionsType) {
        val style = TextStyle()
        assertSame(style, style.inFamily(null))
    }
}
