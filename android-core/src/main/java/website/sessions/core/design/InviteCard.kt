package website.sessions.core.design

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.core.R

/**
 * An invitation that rides along with a step that owns the primary action:
 * the account offer on a guest's confirmation, the passkey offer on a
 * sign-up's code step ([SignInSignUpPasskeyCard]). The web's `InviteCard`
 * (and `PasskeyCard` with `emphasis="subdued"`, which draws the same card).
 *
 * The whole card is the call to action: its action is a wide tinted strip
 * along its foot, not a second filled button, and a tap anywhere on the card
 * presses it. It sits on the surface under it (a sheet's own), under a
 * hairline touched with the brand's accent, with a soft pool of the accent
 * rising from behind the media, and its words in the body type of the rows
 * around it rather than a brand's display face. Always the brand's accent
 * ([LocalBrandTheme]), never Sessions' violet.
 *
 * @param media The round thing that leads: a medallion, an avatar. Decorative.
 * @param actionIcon Drawn before the label on the strip.
 * @param loading While what the action started is on its way: the strip's
 * arrow turns to a spinner and the card stops taking taps.
 */
@Composable
fun SessionsInviteCard(
    heading: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    actionIcon: ImageVector? = null,
    loading: Boolean = false,
    media: @Composable () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val reduceMotion = rememberReduceMotion()
    val tone = brand.accent
    val radius = brand.radii.lg
    val shape = RoundedCornerShape(radius)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && !reduceMotion) 0.99f else 1f,
        tween(if (pressed) 110 else 220),
        label = "invite-card-press",
    )
    val border by animateColorAsState(
        if (pressed) tone.copy(alpha = 0.4f) else lerp(brand.surfacePrimaryText.copy(alpha = 0.1f), tone, 0.16f),
        tween(160),
        label = "invite-card-border",
    )
    val strip by animateColorAsState(
        tone.copy(alpha = if (pressed) 0.17f else 0.11f),
        tween(160),
        label = "invite-card-strip",
    )
    // Half the theme's text: the tone is a business's accent, and a light one
    // mixed any lighter misses 4.5:1 on the strip.
    val ink = lerp(brand.surfacePrimaryText, tone, 0.5f)
    val loadingLabel = stringResource(R.string.design_loading)

    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(brand.surfacePrimaryBackground)
            .drawBehind {
                // The pool of the accent behind the media.
                val center = Offset(MediaCenter.toPx(), MediaCenter.toPx())
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(tone.copy(alpha = 0.1f), Color.Transparent),
                        center = center,
                        radius = GlowRadius.toPx(),
                    ),
                )
            }
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = !loading,
                role = Role.Button,
                onClick = onAction,
            )
            // TalkBack hears the card is busy, not just "disabled", while
            // what it started is on its way (iOS reads "Loading" here too).
            .semantics { if (loading) stateDescription = loadingLabel }
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.clearAndSetSemantics {}) { media() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    heading,
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.semantics { heading() },
                )
                description?.let {
                    Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(strip, RoundedCornerShape((radius - 6.dp).coerceAtLeast(0.dp)))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            actionIcon?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp)) }
            Text(
                actionLabel,
                style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                color = ink,
                modifier = Modifier.weight(1f),
            )
            Crossfade(targetState = loading, animationSpec = tween(160), label = "invite-card-end") { busy ->
                Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                    if (busy) {
                        CircularProgressIndicator(
                            Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = tone,
                            trackColor = tone.copy(alpha = 0.3f),
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

/** Where the media's middle sits from the card's corner: the padding plus half a 40dp medallion. */
private val MediaCenter: Dp = 38.dp

/** How far the accent's pool reaches from behind the media. */
private val GlowRadius: Dp = 200.dp
