package website.sessions.buyer.ui.leagues

import website.sessions.core.design.AvatarPalette

/**
 * The colour a team that picked none is drawn in: the web `Avatar`'s hashed
 * backdrop, so a team reads the
 * same on every client. The rule itself is [AvatarPalette], shared with the
 * initials avatar of a person with no photo.
 */
object TeamMarkColor {
    /** The web's `hashCode`. */
    fun hash(seed: String): Long = AvatarPalette.hash(seed)

    /** The palette slot a name lands on — what decides its colour. */
    fun slot(seed: String): Int = AvatarPalette.slot(seed)

    /** The backdrop for [seed] around [accentArgb], as opaque ARGB. */
    fun fill(seed: String, accentArgb: Int): Int = AvatarPalette.fill(seed, accentArgb)

    /** The abbreviation's colour on that backdrop: white, or black under a light accent. */
    fun ink(accentArgb: Int): Int = AvatarPalette.ink(accentArgb)
}
