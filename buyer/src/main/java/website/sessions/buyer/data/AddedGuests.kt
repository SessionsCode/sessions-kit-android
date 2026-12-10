package website.sessions.buyer.data

/**
 * The words the booked timeline's "Added" step and the check-in stub use for the viewer's guests,
 * from the platform's catalogues: [added] wraps the list ("Added: %1$s"), [guests] and [others] count
 * the ones left unnamed or unsaid ("2 guests", "2 others"), [join] makes a list in the screen's
 * language ("a, b and c" — ICU's `ListFormatter` on a device), [guestNumber] names an unnamed guest
 * ("Guest 1"), [you] is the viewer and [codes] counts check-in codes ("3 codes").
 */
class AddedGuestsWords(
    val added: (String) -> String,
    val guests: (Int) -> String,
    val others: (Int) -> String,
    val join: (List<String>) -> String,
    val guestNumber: (Int) -> String = { "Guest $it" },
    val you: String = "You",
    val codes: (Int) -> String = { "$it codes" },
)

/**
 * The viewer's guests said as a short list: the named ones by name, the unnamed (ticket guests who
 * gave no name) as one "2 guests", and past three items the first two names and "N others" —
 * the web's, iPhone's and Android's "Added: Goo Bar, Sam Lee and 2 others". [names] holds a null
 * for each unnamed guest. iPhone's `AddedGuests`, the web's `addedGuestsList`.
 */
object AddedGuests {
    /** The most items said before the rest fold into "N others". */
    const val MAX_ITEMS = 3

    fun items(names: List<String?>, words: AddedGuestsWords): List<String> {
        val named = names.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
        val unnamed = names.size - named.size
        val count = named.size + if (unnamed > 0) 1 else 0
        return when {
            names.isEmpty() -> emptyList()
            count > MAX_ITEMS -> named.take(MAX_ITEMS - 1) + words.others(names.size - (MAX_ITEMS - 1))
            unnamed > 0 -> named + words.guests(unnamed)
            else -> named
        }
    }

    /** "Added: Goo Bar and 2 guests"; null with no guests. */
    fun heading(names: List<String?>, words: AddedGuestsWords): String? =
        items(names, words).takeIf { it.isNotEmpty() }?.let { words.added(words.join(it)) }

    /**
     * The check-in stub's caption with guests: "You and Goo Bar · 2 codes"; null with none. With
     * [heldByGuest] the codes are all guests' — a place booked only for others, [names] holding the
     * booking's own guest first — and nobody is "You": "Goo Bar and Sam Lee · 2 codes".
     */
    fun codesCaption(names: List<String?>, words: AddedGuestsWords, heldByGuest: Boolean = false): String? {
        if (heldByGuest) {
            if (names.size < 2) return null
            return words.join(items(names, words)) + " · " + words.codes(names.size)
        }
        if (names.isEmpty()) return null
        return words.join(listOf(words.you) + items(names, words)) + " · " + words.codes(names.size + 1)
    }

    /**
     * Whose codes the check-in sheet switches between, in order, each as (who, the switcher's short
     * label): the viewer ("You") and then each guest — or, [heldByGuest], only the guests in [names],
     * the booking's own first, numbered together so "Guest 1" is the same guest as on their row.
     */
    fun codeOwners(names: List<String?>, words: AddedGuestsWords, heldByGuest: Boolean = false): List<Pair<String, String>> {
        val guests = rowNames(names, words).zip(firstNames(names, words))
        return if (heldByGuest) guests else listOf(words.you to words.you) + guests
    }

    /** Each guest's own row name: theirs, or "Guest 1", "Guest 2"… counting the unnamed in order. */
    fun rowNames(names: List<String?>, words: AddedGuestsWords): List<String> {
        var unnamed = 0
        return names.map { name -> name?.trim()?.takeIf(String::isNotEmpty) ?: words.guestNumber(++unnamed) }
    }

    /** A guest's switcher label: their first name, or "Guest 1"… as [rowNames] numbers them. */
    fun firstNames(names: List<String?>, words: AddedGuestsWords): List<String> =
        rowNames(names, words).mapIndexed { index, name ->
            if (names[index]?.isNotBlank() == true) name.substringBefore(' ') else name
        }
}
