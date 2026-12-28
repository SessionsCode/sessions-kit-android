package website.sessions.buyer.ui.account

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.CloudOff
import website.sessions.core.design.EmptyState
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.Toast
import website.sessions.core.design.UserFacingException
import website.sessions.core.design.sessionsUserMessage
import website.sessions.buyer.data.OperationException
import website.sessions.buyer.R
import website.sessions.core.R as CoreR
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.util.localizedFormatter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** What a finished action says: the success naming the object, or the server's message. */
data class AccountNotice(val message: String, val critical: Boolean = false, val id: Long = System.nanoTime())

/**
 * Hands [notice] to the app's [ToastCenter] (installed at the root by
 * `ToastHost`), then clears it. Draws nothing itself.
 */
@Composable
fun AccountToast(notice: AccountNotice?, onShown: () -> Unit, modifier: Modifier = Modifier) {
    val toasts = LocalToastCenter.current
    LaunchedEffect(notice?.id) {
        val shown = notice ?: return@LaunchedEffect
        toasts.show(shown.message, tone = if (shown.critical) Toast.Tone.Critical else Toast.Tone.Positive)
        onShown()
    }
}

/**
 * The message to show people for [this] failure: the server's own message
 * (a mutation's `errors`, a GraphQL error), else [fallback]. Never the text of
 * a technical exception.
 */
fun Throwable.accountMessage(fallback: String): String = when (this) {
    is OperationException -> message?.takeIf { it.isNotBlank() } ?: fallback
    else -> sessionsUserMessage() ?: fallback
}

/**
 * Runs a mutation behind a [ConfirmationRequest], turning the repository's
 * [OperationException] into the [UserFacingException] whose message the
 * failure toast shows.
 */
suspend fun <T> userFacing(block: suspend () -> T): T = try {
    block()
} catch (e: OperationException) {
    throw UserFacingException(e.message ?: "")
}

/**
 * A settings section, every one the same shape: heading, its card(s) of rows,
 * then [description] as one short footer caption below — never help text both
 * above and below a control. A null [title] is a card the page's own title
 * already names (Account's Email and Language).
 */
@Composable
fun AccountSection(
    title: String?,
    description: String? = null,
    trailing: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = SessionsType.sectionTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                trailing()
            }
        }
        content()
        description?.let { AccountFooter(it) }
    }
}

/** The one short caption under a section's card. */
@Composable
fun AccountFooter(text: String, critical: Boolean = false) {
    val brand = LocalBrandTheme.current
    Text(
        text,
        style = SessionsType.caption,
        color = if (critical) brand.critical else brand.surfacePrimaryTextSubdued,
        modifier = Modifier.padding(horizontal = Spacing.xs),
    )
}

/** The hairline between two rows in one card. */
@Composable
fun AccountRowDivider() {
    HorizontalDivider(color = LocalBrandTheme.current.surfacePrimaryBorder.copy(alpha = 0.4f))
}

/**
 * A plain tappable row in a card: an add row in the accent ("Add a passkey"),
 * an action row ("Sign out"), or a critical one ("Delete account").
 */
@Composable
fun AccountActionRow(
    title: String,
    icon: ImageVector? = null,
    tone: AccountRowTone = AccountRowTone.Plain,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val color = when (tone) {
        AccountRowTone.Plain -> brand.surfacePrimaryText
        AccountRowTone.Accent -> brand.accentText
        AccountRowTone.Critical -> brand.critical
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(22.dp), color = color, strokeWidth = 2.dp)
            Spacer(Modifier.width(Spacing.md))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(Spacing.md))
        }
        Text(
            title,
            style = SessionsType.rowTitle,
            color = if (enabled) color else color.copy(alpha = 0.5f),
            modifier = Modifier.weight(1f),
        )
    }
}

enum class AccountRowTone { Plain, Accent, Critical }

/**
 * A label on the left and its value on the right, subdued ("Email ·
 * sam@example.com"), opening what changes it. An email truncates in the
 * middle: the name before the `@` gives way, the domain stays.
 */
@Composable
fun AccountValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    chevron: Boolean = true,
    valueColor: Color? = null,
    onClick: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val tint = valueColor ?: brand.surfacePrimaryTextSubdued
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, maxLines = 1)
        Spacer(Modifier.width(Spacing.md))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            val at = value.lastIndexOf('@')
            if (at > 0) {
                Text(
                    value.substring(0, at),
                    style = SessionsType.rowSubtitle, color = tint,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(value.substring(at), style = SessionsType.rowSubtitle, color = tint, maxLines = 1)
            } else {
                Text(value, style = SessionsType.rowSubtitle, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (chevron) {
            Spacer(Modifier.width(Spacing.xs))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
        }
    }
}

/**
 * Rows inside one card, hairlines between them; [last] is the card's closing
 * row (an "Add a passkey" row), drawn even when [items] is empty.
 */
@Composable
fun <T> AccountCardList(
    items: List<T>,
    key: (T) -> Any,
    last: (@Composable () -> Unit)? = null,
    row: @Composable (T) -> Unit,
) {
    SessionsCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
        Column {
            items.forEachIndexed { index, item ->
                androidx.compose.runtime.key(key(item)) {
                    if (index > 0) AccountRowDivider()
                    row(item)
                }
            }
            if (last != null) {
                if (items.isNotEmpty()) AccountRowDivider()
                last()
            }
        }
    }
}

/** A row that opens another page. */
@Composable
fun AccountLinkRow(title: String, icon: ImageVector, subtitle: String? = null, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            subtitle?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
    }
}

/** Skeleton rows in a card, in the loaded rows' title and caption line boxes. */
@Composable
fun AccountSkeletonList(rows: Int = 3) {
    SessionsCard(modifier = Modifier.fillMaxWidth(), padding = Spacing.md) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            repeat(rows) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SkeletonText(18, SessionsType.rowTitle)
                    SkeletonText(26, SessionsType.caption)
                }
            }
        }
    }
}

/** The empty state inside a list: the shared compact [EmptyState]. */
@Composable
fun AccountEmptyCard(icon: ImageVector, heading: String, subheading: String?) {
    EmptyState(title = heading, icon = icon, message = subheading, compact = true)
}

/** A section whose query failed: the shared load-failure copy, compact, with Try again. */
@Composable
fun AccountErrorCard(onRetry: () -> Unit) {
    EmptyState(
        title = stringResource(CoreR.string.design_load_error_title),
        icon = Icons.Outlined.CloudOff,
        message = stringResource(CoreR.string.design_load_error_message),
        compact = true,
    ) {
        SessionsButton(stringResource(CoreR.string.design_load_error_retry), onRetry, variant = ButtonVariant.Secondary, fullWidth = false)
    }
}

object AccountDates {
    fun parse(iso: String?): Instant? = iso?.let { runCatching { Instant.parse(it) }.getOrNull() }

    fun mediumDate(instant: Instant): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()).format(instant)

    /** "Today", "Yesterday", or a medium date. */
    @Composable
    fun relativeDate(instant: Instant): String {
        val day = instant.atZone(ZoneId.systemDefault()).toLocalDate()
        val today = LocalDate.now()
        return when (day) {
            today -> stringResource(R.string.acct_common_dates_today)
            today.minusDays(1) -> stringResource(R.string.acct_common_dates_yesterday)
            else -> mediumDate(instant)
        }
    }

    /** "Today · 3:45 PM", or a medium date and time. */
    @Composable
    fun relativeDateTime(instant: Instant): String {
        val time = localizedFormatter("jmm").withZone(ZoneId.systemDefault()).format(instant)
        return "${relativeDate(instant)} · $time"
    }
}
