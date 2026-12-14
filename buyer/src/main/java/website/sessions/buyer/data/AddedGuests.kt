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
     * The check-in stub's spots, in number order whoever holds them: "4", "6", "9", then labelled ones
     * the way people count them — "A2" before "A10", as iPhone's `localizedStandardCompare` and the
     * web's numeric `localeCompare` order them; nulls left out.
     */
    fun sortedSpots(labels: List<String?>): List<String> =
        labels.filterNotNull().sortedWith(compareBy<String> { it.toIntOrNull() ?: Int.MAX_VALUE }.then(NaturalOrder))

    /** Text compared run by run, each run of digits by its value: "A2" < "A10" < "B1". */
    private val NaturalOrder = Comparator<String> { a, b ->
        val runs = Regex("\\d+|\\D+")
        val x = runs.findAll(a).map { it.value }.toList()
        val y = runs.findAll(b).map { it.value }.toList()
        for (i in 0 until minOf(x.size, y.size)) {
            val p = x[i]
            val q = y[i]
            val order = if (p[0].isDigit() && q[0].isDigit()) {
                p.trimStart('0').length.compareTo(q.trimStart('0').length).takeIf { it != 0 } ?: p.trimStart('0').compareTo(q.trimStart('0'))
            } else {
                p.compareTo(q, ignoreCase = true)
            }
            if (order != 0) return@Comparator order
        }
        x.size.compareTo(y.size)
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
