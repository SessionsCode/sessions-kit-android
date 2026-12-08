package website.sessions.buyer.ui.account

import website.sessions.core.design.EmptyState
import website.sessions.core.design.ErrorState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import website.sessions.core.design.SessionsCard
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing

// Loading, error and not-found states for the policy screen. Kept
// together in one file so they can be swapped for shared design primitives
// once those land.

/** A policy document's shape while it loads: the title, then sections of prose. */
@Composable
internal fun PolicySkeleton(contentPadding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().padding(contentPadding).clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        SkeletonText(characters = 24, style = SessionsType.sectionTitle)
        repeat(3) {
            SkeletonText(characters = 22, style = SessionsType.rowTitle, modifier = Modifier.padding(top = Spacing.md))
            SkeletonText(characters = 44, style = SessionsType.rowSubtitle, lines = 4)
        }
    }
}

/** A load that failed: a friendly message and a retry, never the raw error. */
@Composable
internal fun AboutErrorState(onRetry: () -> Unit) {
    ErrorState(onRetry = onRetry, modifier = Modifier.fillMaxSize())
}

/** No hosted policy at this slug — the web serves the business's "Page not found" here. */
@Composable
internal fun PolicyNotFoundState(businessName: String?) {
    EmptyState(
        title = stringResource(R.string.about_policy_not_found_heading),
        icon = Icons.Outlined.Description,
        modifier = Modifier.fillMaxSize(),
        message = if (businessName != null) {
            stringResource(R.string.about_policy_not_found_body_with_business, businessName)
        } else {
            stringResource(R.string.about_policy_not_found_body)
        },
    )
}

