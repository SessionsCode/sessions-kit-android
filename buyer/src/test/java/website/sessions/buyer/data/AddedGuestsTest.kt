package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddedGuestsTest {
    /** English, with "a, b and c" standing in for the device's ICU list formatter. */
    private val words = AddedGuestsWords(
        added = { "Added: $it" },
        guests = { if (it == 1) "1 guest" else "$it guests" },
        others = { if (it == 1) "1 other" else "$it others" },
        join = { items -> if (items.size < 2) items.joinToString() else items.dropLast(1).joinToString(", ") + " and " + items.last() },
        guestNumber = { "Guest $it" },
        you = "You",
        codes = { if (it == 1) "1 code" else "$it codes" },
    )

    private fun heading(vararg names: String?) = AddedGuests.heading(names.toList(), words)

    @Test
    fun namesOneTwoOrThreeGuests() {
        assertEquals("Added: Goo Bar", heading("Goo Bar"))
        assertEquals("Added: Goo Bar and Sam Lee", heading("Goo Bar", "Sam Lee"))
        assertEquals("Added: Goo Bar, Sam Lee and Ana", heading("Goo Bar", "Sam Lee", "Ana"))
    }

    @Test
    fun foldsPastThreeIntoOthers() {
        assertEquals("Added: Goo Bar, Sam Lee and 2 others", heading("Goo Bar", "Sam Lee", "Ana", "Bo"))
        assertEquals("Added: Goo Bar, Sam Lee and 3 others", heading("Goo Bar", "Sam Lee", "Ana", null, null))
    }

    @Test
    fun countsUnnamedGuests() {
        assertEquals("Added: 1 guest", heading(null))
        assertEquals("Added: 2 guests", heading(null, " "))
        assertEquals("Added: Goo Bar and 2 guests", heading("Goo Bar", null, null))
        assertEquals("Added: Goo Bar, Sam Lee and 1 guest", heading(null, "Goo Bar", "Sam Lee"))
    }

    @Test
    fun saysNothingWithoutGuests() {
        assertNull(heading())
        assertNull(AddedGuests.codesCaption(emptyList(), words))
    }

    @Test
    fun captionsTheCodes() {
        assertEquals("You and Goo Bar · 2 codes", AddedGuests.codesCaption(listOf("Goo Bar"), words))
        assertEquals("You and 2 guests · 3 codes", AddedGuests.codesCaption(listOf(null, null), words))
    }

    @Test
    fun numbersUnnamedRowsAndShortensSwitcherNames() {
        val names = listOf("Goo Bar", null, "Sam Lee", null)
        assertEquals(listOf("Goo Bar", "Guest 1", "Sam Lee", "Guest 2"), AddedGuests.rowNames(names, words))
        assertEquals(listOf("Goo", "Guest 1", "Sam", "Guest 2"), AddedGuests.firstNames(names, words))
    }

    @Test
    fun captionsAGuestHeldBookingsCodesWithoutYou() {
        assertEquals("Goo Bar and Sam Lee · 2 codes", AddedGuests.codesCaption(listOf("Goo Bar", "Sam Lee"), words, heldByGuest = true))
        assertEquals("Goo Bar and 1 guest · 2 codes", AddedGuests.codesCaption(listOf("Goo Bar", null), words, heldByGuest = true))
        // A guest's lone code needs no caption of whose.
        assertNull(AddedGuests.codesCaption(listOf("Goo Bar"), words, heldByGuest = true))
    }

    @Test
    fun listsWhoseCodesTheSheetSwitchesBetween() {
        assertEquals(
            listOf("You" to "You", "Goo Bar" to "Goo", "Guest 1" to "Guest 1"),
            AddedGuests.codeOwners(listOf("Goo Bar", null), words),
        )
        // Held by a guest: only the guests, numbered together with the holder.
        assertEquals(
            listOf("Guest 1" to "Guest 1", "Sam Lee" to "Sam"),
            AddedGuests.codeOwners(listOf(null, "Sam Lee"), words, heldByGuest = true),
        )
    }
}
