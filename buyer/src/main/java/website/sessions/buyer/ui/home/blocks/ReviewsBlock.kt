package website.sessions.buyer.ui.home.blocks

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.Avatar
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.data.HomeReview
import website.sessions.buyer.data.ReviewsBlockConfig
import java.util.Locale

/**
 * The reviews block: a heading, the business's average + count, and up to
 * `maxCount` (default 6) review cards. With no reviews it renders nothing,
 * like the web page — unless the viewer may write the first, when it shows the
 * web's empty state with that action. [onWriteReview] adds the "Write a
 * review" / "Update your review" ([writeReviewLabel]) action; with null there
 * is no button.
 */
@Composable
fun ReviewsBlock(
    config: ReviewsBlockConfig,
    context: HomeBlockContext,
    modifier: Modifier = Modifier,
    onWriteReview: (() -> Unit)? = null,
    @StringRes writeReviewLabel: Int? = null,
) {
    val page = context.page
    val reviews = page.reviews.take((config.maxCount ?: 6).coerceAtLeast(0))
    val actionLabel = stringResource(writeReviewLabel ?: R.string.homeblocks_reviews_write)
    if (reviews.isEmpty()) {
        if (onWriteReview == null) return
        Column(modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_reviews_title)))
            ReviewsEmptyState(actionLabel, onWriteReview)
        }
        return
    }
    val brand = LocalBrandTheme.current
    Column(modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_reviews_title)))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            page.reviewAverage?.let { average ->
                Text(
                    String.format(Locale.getDefault(), "%.1f", average),
                    style = SessionsType.numberMedium,
                    color = brand.surfacePrimaryText,
                )
                StarRating(Math.round(average).toInt())
            }
            Text(
                pluralStringResource(R.plurals.homeblocks_reviews_count, page.reviewCount, page.reviewCount),
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
            )
        }
        reviews.forEach { ReviewCard(it, context) }
        onWriteReview?.let {
            SessionsButton(actionLabel, onClick = it, variant = ButtonVariant.Secondary, fullWidth = false)
        }
    }
}

/** The web's no-reviews state: a star tile, "No reviews", why to write one, and the action. */
@Composable
private fun ReviewsEmptyState(actionLabel: String, onWriteReview: () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(brand.accent.copy(alpha = 0.14f), RoundedCornerShape(brand.radii.nested.sm)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = brand.accentText)
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.reviews_block_empty),
                    style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                    color = brand.surfacePrimaryText,
                )
                Text(
                    stringResource(R.string.reviews_block_empty_subheading),
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
            SessionsButton(actionLabel, onClick = onWriteReview, variant = ButtonVariant.Secondary, fullWidth = false)
        }
    }
}

@Composable
private fun ReviewCard(review: HomeReview, context: HomeBlockContext) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Avatar(
                    imageUrl = context.asset(review.authorAvatarUrl),
                    initials = review.authorName.trim().split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) },
                    diameter = 32.dp,
                )
                Column(Modifier.weight(1f)) {
                    Text(review.authorName, style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold), color = brand.surfacePrimaryText)
                    StarRating(review.rating)
                }
            }
            review.body?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText) }
            review.response?.let { response ->
                Column(
                    Modifier.padding(start = Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Text(
                        stringResource(R.string.homeblocks_reviews_response),
                        style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = brand.surfacePrimaryTextSubdued,
                    )
                    Text(response, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                }
            }
        }
    }
}

@Composable
private fun StarRating(rating: Int) {
    val label = stringResource(R.string.homeblocks_reviews_stars, rating)
    Row(Modifier.clearAndSetSemantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(5) { index ->
            Icon(
                if (index < rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = LocalBrandTheme.current.warning,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
