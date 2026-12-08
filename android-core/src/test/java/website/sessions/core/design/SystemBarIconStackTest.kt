package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** [SystemBarIconStack]: the newest screen's request wins, and the last to leave restores the app's. */
class SystemBarIconStackTest {
    @Test
    fun lastRequestLeavingRestoresTheBase() {
        val stack = SystemBarIconStack()
        val page = Any()
        assertEquals(false, stack.push(page, lightIcons = false, current = true))
        assertEquals(true, stack.remove(page))
    }

    @Test
    fun aPushedScreenKeepsItsIconsWhenTheOneBeneathLeavesAfterIt() {
        val stack = SystemBarIconStack()
        val dark = Any()
        val light = Any()
        stack.push(dark, lightIcons = false, current = true)
        // The pushed screen composes first, then the one beneath it is disposed.
        assertEquals(true, stack.push(light, lightIcons = true, current = false))
        assertNull(stack.remove(dark))
        // Going back: the screen beneath returns, then the pushed one leaves.
        stack.push(dark, lightIcons = false, current = true)
        assertNull(stack.remove(light))
        assertEquals(true, stack.remove(dark))
    }

    @Test
    fun leavingTheTopHandsBackToTheScreenBeneath() {
        val stack = SystemBarIconStack()
        val beneath = Any()
        val top = Any()
        stack.push(beneath, lightIcons = true, current = false)
        stack.push(top, lightIcons = false, current = true)
        assertEquals(true, stack.remove(top))
        assertEquals(false, stack.remove(beneath))
    }

    @Test
    fun anUnknownTokenChangesNothing() {
        assertNull(SystemBarIconStack().remove(Any()))
    }
}
