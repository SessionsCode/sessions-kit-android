package website.sessions.buyer.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.Avatar
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.initials
import website.sessions.core.vocabulary.vocabularyText

/**
 * The signed-out face of a business's Account, word for word the web's: one card on the page
 * with the brand's colour washed in from the top, the business's mark, "Sign in to see your
 * account", what signing in brings here, three perks each behind its glyph in an accent-tinted
 * circle, then Sign in (which opens the app's sign-in sheet) and See the schedule. A designed
 * state, never a redirect.
 *
 * The My bookings page (Sessions Go's account schedule) draws the same card with its own shorter
 * copy: [title] alone, no perks, and no [onSeeSchedule] (it is the schedule).
 */
@Composable
fun BusinessSignInPrompt(
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.account_signed_out_title),
    message: String? = stringResource(R.string.account_signed_out_message),
    showsPerks: Boolean = true,
    onSeeSchedule: (() -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val chrome = LocalBusiness.current.chrome
    val name = chrome?.name.orEmpty()
    val shape = brand.radii.cardShape
    Column(
        modifier
            .padding(Spacing.lg)
            .widthIn(max = CARD_MAX_WIDTH)
            .fillMaxWidth()
            .clip(shape)
            .background(brand.surfacePrimaryBackground)
            // The brand's colour, washed in from the top and gone by the middle.
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        0f to brand.accent.copy(alpha = 0.14f),
                        0.5f to brand.accent.copy(alpha = 0f),
                    ),
                )
            }
            .border(0.5.dp, brand.surfacePrimaryBorder.copy(alpha = 0.6f), shape)
            .padding(horizontal = Spacing.xl, vertical = Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Avatar(
            imageUrl = chrome?.iconUrl,
            initials = initials(name),
            diameter = MARK,
            brandFill = true,
            rounded = true,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                title,
                style = SessionsType.heroTitle,
                color = brand.surfacePrimaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            message?.let {
                Text(
                    it,
                    style = SessionsType.rowTitle.copy(fontWeight = FontWeight.Normal),
                    color = brand.surfacePrimaryTextSubdued,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (showsPerks) {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Perk(Icons.Outlined.CalendarMonth, stringResource(R.string.account_signed_out_perk_calendar))
                Perk(Icons.Outlined.ConfirmationNumber, stringResource(R.string.account_signed_out_perk_passes))
                Perk(Icons.Outlined.EmojiEvents, stringResource(R.string.account_signed_out_perk_progress))
            }
        }
        Column(
            Modifier.padding(top = Spacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            SessionsButton(
                stringResource(R.string.account_sign_in),
                onClick = onSignIn,
                variant = ButtonVariant.Primary,
                fullWidth = false,
            )
            onSeeSchedule?.let {
                SessionsButton(
                    // The business's own words for browsing it ("Browse classes",
                    // "Get tickets"), as the web's and iPhone's button.
                    vocabularyText().accountEmptyAction,
                    onClick = it,
                    variant = ButtonVariant.Secondary,
                    fullWidth = false,
                )
            }
        }
    }
}

/** One thing signing in brings: its glyph in an accent-tinted circle, then its words. */
@Composable
private fun Perk(icon: ImageVector, label: String) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(
            Modifier
                .size(PERK_CIRCLE)
                .clip(CircleShape)
                .background(brand.accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(20.dp))
        }
        Text(
            label,
            style = SessionsType.rowTitle.copy(fontWeight = FontWeight.Normal),
            color = brand.surfacePrimaryText,
            modifier = Modifier.weight(1f),
        )
    }
}

private val MARK = 72.dp
private val PERK_CIRCLE = 36.dp
private val CARD_MAX_WIDTH = 520.dp
