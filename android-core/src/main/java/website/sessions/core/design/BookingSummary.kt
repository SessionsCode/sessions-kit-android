package website.sessions.core.design

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import website.sessions.core.R

/** A face on a booking's summary: a staff member's photo, or their initials. URLs are absolute. */
data class BookingSummaryPerson(val name: String, val imageUrl: String? = null, val thumbHash: String? = null)

/**
 * What a booking is for, as one row: who runs it (their photos, the business's mark on the
 * corner; the mark alone when nobody is named) or a production's poster — never a class's photo — the class's name, when it runs start to end, and where and with
 * whom. The web's `BookingSummaryCard`, from plain values so any app's booking surface can draw
 * it — the buyer's booking step and the staff Booking screen alike. Every URL is absolute; the
 * caller resolves a host-relative upload against its origin.
 *
 * [trailing] sits at the row's end (a chevron where the row opens the session).
 */
@Composable
fun BookingSummaryRow(
    title: String,
    whenLine: String?,
    detail: String?,
    businessName: String,
    modifier: Modifier = Modifier,
    staff: List<BookingSummaryPerson> = emptyList(),
    posterUrl: String? = null,
    /** [posterUrl]'s ThumbHash, whose colour holds the poster's place while it loads. */
    posterThumbHash: String? = null,
    businessIconUrl: String? = null,
    /** A cancelled booking draws its title quiet. */
    quiet: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.clearAndSetSemantics {}) {
            if (posterUrl != null) {
                SummaryPoster(posterUrl, posterThumbHash, title)
                Box(Modifier.align(Alignment.BottomEnd).offset(6.dp, 6.dp)) { BusinessMark(businessName, businessIconUrl, 20.dp) }
            } else {
                BookingPeopleLead(staff, businessName, businessIconUrl)
            }
        }
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = SessionsType.rowTitleStrong,
                color = if (quiet) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            whenLine?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            // "TREMBLE Ottawa · avec Matthew Br…": one line, cut at its end, on every client — a
            // long name never makes the card a line taller.
            detail?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.let {
            Spacer(Modifier.width(Spacing.sm))
            it()
        }
    }
}

/** [BookingSummaryRow] in its own card, as the buyer's booking step leads with it. */
@Composable
fun BookingSummaryCard(
    title: String,
    whenLine: String?,
    detail: String?,
    businessName: String,
    modifier: Modifier = Modifier,
    staff: List<BookingSummaryPerson> = emptyList(),
    posterUrl: String? = null,
    posterThumbHash: String? = null,
    businessIconUrl: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    SessionsCard(modifier.fillMaxWidth(), padding = Spacing.md) {
        BookingSummaryRow(
            title = title,
            whenLine = whenLine,
            detail = detail,
            businessName = businessName,
            staff = staff,
            posterUrl = posterUrl,
            posterThumbHash = posterThumbHash,
            businessIconUrl = businessIconUrl,
            trailing = trailing,
        )
    }
}

/** "with Maya and Sam": the staff half of the summary's detail line. */
@Composable
fun bookingSummaryWith(names: String): String = stringResource(R.string.booking_summary_with, names)

/**
 * Who a booking is with, as the summary card and the bookings list lead with it — the web's
 * `BookingSummaryCard` lead: the staff's photos (three at most, overlapping), or their initials
 * while a photo loads or when there is none, with the business's mark on the corner; the
 * business's mark alone when nobody is named. Never the class's photo. Decorative: the row
 * beside it names the class and who runs it.
 */
@Composable
fun BookingPeopleLead(
    staff: List<BookingSummaryPerson>,
    businessName: String,
    businessIconUrl: String?,
    modifier: Modifier = Modifier,
    // The compact lead an order summary's line leads with (the web's `size="compact"`).
    compact: Boolean = false,
    // A list row's lead: several staff fit the one face's 52dp square, so every row's text
    // starts at the same x however many people run the session (the web row's fixed media box).
    square: Boolean = false,
    // With [compact], smaller still: a line that steps back behind the one under it (the payment
    // sheet's class line, which its subheading already names).
    quiet: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    val small = compact && quiet
    Box(modifier.clearAndSetSemantics {}) {
        if (staff.isEmpty()) {
            BusinessMark(businessName, businessIconUrl, if (small) 28.dp else if (compact) 36.dp else 52.dp)
        } else if (square && !compact && staff.size > 1) {
            // Two faces on the square's diagonal: the lead in front at the bottom start, the next
            // behind at the top end, leaving the bottom end clear for the business's mark. The
            // row's text says "+N" for anyone past them.
            Box(Modifier.size(52.dp)) {
                staff.take(2).forEachIndexed { index, person ->
                    Avatar(
                        imageUrl = person.imageUrl,
                        initials = initials(person.name),
                        thumbHash = person.thumbHash,
                        colorSeed = person.name,
                        diameter = 36.dp,
                        modifier = Modifier
                            .align(if (index == 0) Alignment.BottomStart else Alignment.TopEnd)
                            .zIndex((2 - index).toFloat())
                            .border(2.dp, brand.surfacePrimaryBackground, CircleShape),
                    )
                }
            }
            Box(Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp)) {
                BusinessMark(businessName, businessIconUrl, 22.dp)
            }
        } else {
            val pictured = staff.take(3)
            val size = when {
                small -> if (pictured.size > 1) 22.dp else 28.dp
                compact -> if (pictured.size > 1) 28.dp else 36.dp
                pictured.size > 1 -> 40.dp
                else -> 52.dp
            }
            Row(horizontalArrangement = Arrangement.spacedBy(-size * 0.35f)) {
                pictured.forEachIndexed { index, person ->
                    Avatar(
                        imageUrl = person.imageUrl,
                        initials = initials(person.name),
                        thumbHash = person.thumbHash,
                        colorSeed = person.name,
                        diameter = size,
                        modifier = Modifier
                            .zIndex((pictured.size - index).toFloat())
                            .border(2.dp, brand.surfacePrimaryBackground, CircleShape),
                    )
                }
            }
            val offset = if (small) 2.dp else if (compact) 3.dp else 4.dp
            Box(Modifier.align(Alignment.BottomEnd).offset(offset, offset)) {
                BusinessMark(businessName, businessIconUrl, if (small) 13.dp else if (compact) 16.dp else 22.dp)
            }
        }
    }
}

/** The business's own mark: its logo, or its monogram on the brand's fill, ringed in the surface. */
@Composable
private fun BusinessMark(name: String, iconUrl: String?, size: Dp) {
    val brand = LocalBrandTheme.current
    Avatar(
        imageUrl = iconUrl,
        initials = initials(name),
        diameter = size,
        brandFill = true,
        rounded = true,
        modifier = Modifier.border(2.dp, brand.surfacePrimaryBackground, RoundedCornerShape(size * 0.3f)),
    )
}

/**
 * The class's poster. While the photo loads its ThumbHash colour holds the place, as iPhone's
 * does; the title's initial stands in only once the photo has failed, so a slow photo never
 * reads as a class without one.
 */
@Composable
private fun SummaryPoster(url: String, thumbHash: String?, title: String) {
    val brand = LocalBrandTheme.current
    var failed by remember(url) { mutableStateOf(false) }
    val placeholder = remember(thumbHash) { ThumbHash.averageColor(thumbHash) }
    Box(
        Modifier
            .width(48.dp)
            .height(72.dp)
            .clip(brand.radii.nested.xsShape)
            .background(placeholder?.takeIf { !failed } ?: brand.accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        if (failed) {
            Text(title.take(1).uppercase(), style = SessionsType.sectionTitle, color = brand.accentText)
        } else {
            AsyncImage(
                model = url,
                imageLoader = sessionsImageLoader(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                modifier = Modifier.width(48.dp).height(72.dp),
            )
        }
    }
}

/** A code read out a character at a time ("A B 1 2 C D"), as it is read to the desk — never as a word. */
fun spelledOutCode(code: String): String = code.filterNot { it.isWhitespace() }.toList().joinToString(" ")

/**
 * A booking's confirmation code as one quiet line at the foot of a booked view — "Confirmation
 * 75CR-YCXB" in subdued text, no chip — with a small copy button that turns to a check once
 * copied. The web's `ConfirmationCodeLine`, for the buyer's booked views and the staff Booking
 * screen alike.
 */
@Composable
fun ConfirmationCodeLine(code: String, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val label = stringResource(R.string.confirmation_code_label)
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(2000)
            copied = false
        }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val spelled = remember(code) { spelledOutCode(code) }
        Row(
            Modifier.weight(1f, fill = false).semantics(mergeDescendants = true) { contentDescription = "$label, $spelled" },
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(label, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            Text(code, style = SessionsType.rowSubtitle.copy(fontFamily = FontFamily.Monospace), color = brand.surfacePrimaryTextSubdued)
        }
        IconButton(onClick = {
            context.getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newPlainText(label, code))
            // The icon turning to a check is the confirmation; no toast on top of it.
            copied = true
        }) {
            Icon(
                if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                contentDescription = stringResource(R.string.confirmation_code_copy),
                tint = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
