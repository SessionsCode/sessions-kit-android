package website.sessions.buyer.ui.home.blocks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import website.sessions.buyer.R
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandGradientBrush
import website.sessions.buyer.data.CallToActionBlockConfig
import website.sessions.buyer.data.FaqBlockConfig
import website.sessions.buyer.data.HeroCta
import website.sessions.buyer.data.RichTextBlockConfig
import website.sessions.buyer.data.RichTextImageSide
import website.sessions.buyer.data.GoalBlockConfig
import website.sessions.buyer.data.StatsBlockConfig
import website.sessions.buyer.data.countdownParts
import java.text.NumberFormat
import java.time.Instant

// The text-shaped blocks: rich text, the call-to-action banner (with its live
// countdown), FAQ and the stats strip. Each renders nothing without content.

/** Markdown copy with an optional image (stacked above or below it on a phone) and CTA. */
@Composable
internal fun RichTextBlock(config: RichTextBlockConfig, context: HomeBlockContext, onCta: (HeroCta) -> Unit) {
    val body = config.body?.takeIf { it.isNotEmpty() } ?: return
    val brand = LocalBrandTheme.current
    val image = context.asset(config.image?.url)
    val imageView: @Composable () -> Unit = {
        if (image != null) {
            BlockImage(
                image,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio((config.image?.aspectRatio ?: 1.5).toFloat().coerceIn(0.5f, 3f))
                    .clip(RoundedCornerShape(brand.radii.md)),
            )
        }
    }
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        config.title?.takeIf { it.isNotBlank() }?.let { BlockTitle(it) }
        // Side by side has no room on a phone; "start" leads with the image.
        if (config.imageSide == RichTextImageSide.Start) imageView()
        MarkdownText(body)
        config.cta?.let { BlockCtaButton(it, onCta) }
        if (config.imageSide != RichTextImageSide.Start) imageView()
    }
}

/** A brand-gradient banner: heading, body, a live countdown, and a CTA. */
@Composable
internal fun CallToActionBlock(config: CallToActionBlockConfig, onCta: (HeroCta) -> Unit) {
    val heading = config.heading?.takeIf { it.isNotEmpty() } ?: return
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .padding(horizontal = Spacing.lg)
            .fillMaxWidth()
            .clip(brand.radii.cardShape)
            .background(brandGradientBrush())
            .padding(Spacing.xl),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(heading, style = SessionsType.sectionTitle, color = brand.accentOn)
            config.body?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.accentOn.copy(alpha = 0.88f))
            }
            config.countdownTo?.let { CountdownTimer(it, onBrand = true) }
            config.cta?.let { cta -> BannerCtaButton(cta, onCta) }
        }
    }
}

/** On the gradient the banner's button inverts: an on-accent chip with accent text. */
@Composable
private fun BannerCtaButton(cta: HeroCta, onCta: (HeroCta) -> Unit) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .clip(brand.radii.buttonShape)
            .background(brand.accentOn)
            .clickable(role = Role.Button) { onCta(cta) }
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
    ) {
        Text(cta.label, style = SessionsType.rowTitleStrong, color = brand.accentText)
    }
}

/**
 * Days / hours / min / sec to [target], ticking once a second, and gone once
 * the target has passed (the banner around it stays).
 */
@Composable
internal fun CountdownTimer(target: Instant, onBrand: Boolean = false) {
    var now by androidx.compose.runtime.remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(target) {
        while (true) {
            now = Instant.now()
            if (!now.isBefore(target)) break
            delay(1_000)
        }
    }
    val parts = countdownParts(target, now)
    AnimatedVisibility(visible = parts != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        val brand = LocalBrandTheme.current
        val value = if (onBrand) brand.accentOn else brand.surfacePrimaryText
        val label = if (onBrand) brand.accentOn.copy(alpha = 0.8f) else brand.surfacePrimaryTextSubdued
        val cells = parts?.let {
            listOf(
                it.days to stringResource(R.string.homeblocks_countdown_days),
                it.hours to stringResource(R.string.homeblocks_countdown_hours),
                it.minutes to stringResource(R.string.homeblocks_countdown_minutes),
                it.seconds to stringResource(R.string.homeblocks_countdown_seconds),
            )
        }.orEmpty()
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            cells.forEach { (amount, unit) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 44.dp)) {
                    Text(amount.toString().padStart(2, '0'), style = SessionsType.numberMedium, color = value)
                    Text(unit, style = SessionsType.caption, color = label)
                }
            }
        }
    }
}

/** Questions that open and close independently — visitors compare answers. */
@Composable
internal fun FaqBlock(config: FaqBlockConfig) {
    if (config.items.isEmpty()) return
    val brand = LocalBrandTheme.current
    var open by rememberSaveable { mutableStateOf(setOf<Int>()) }
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_faq_title)))
        SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Column {
                config.items.forEachIndexed { index, item ->
                    val expanded = index in open
                    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "faq-chevron")
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { open = if (expanded) open - index else open + index }
                            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item.question, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                        Icon(
                            Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = brand.surfacePrimaryTextSubdued,
                            modifier = Modifier.rotate(rotation),
                        )
                    }
                    AnimatedVisibility(visible = expanded, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        MarkdownText(item.answer, Modifier.padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.md))
                    }
                    if (index < config.items.lastIndex) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Spacing.lg)
                                .height(0.5.dp)
                                .background(brand.surfacePrimaryBorder.copy(alpha = 0.6f)),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Live progress toward a headcount target — "42 of 60 riders" over a bar (web
 * `GoalBlock`). The visible summary is hidden from TalkBack; the bar reports a
 * progress range whose spoken state is the count (and "Goal reached" once
 * met), so the count is read once, not as a bare percentage.
 * It fills in once (not when animations are off) and stops at full when the
 * count passes the target.
 */
@Composable
internal fun GoalBlock(config: GoalBlockConfig) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
    val target = config.target.coerceAtLeast(1)
    val current = config.current.coerceAtLeast(0)
    val fraction = (current.toFloat() / target).coerceAtMost(1f)
    val reached = current >= target
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val progress = stringResource(
        R.string.homeblocks_goal_progress,
        numbers.format(current),
        numbers.format(target),
        config.unitLabel?.takeIf { it.isNotBlank() }?.trim() ?: stringResource(R.string.homeblocks_goal_default_unit),
    )
    val reachedLabel = stringResource(R.string.homeblocks_goal_reached)
    val spoken = if (reached) "$progress. $reachedLabel" else progress
    val label = config.heading?.takeIf { it.isNotBlank() } ?: stringResource(R.string.homeblocks_goal_progress_label)
    val reduceMotion = reducedMotion()
    var shown by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { shown = true }
    val fill by animateFloatAsState(
        targetValue = if (shown) fraction else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 900, easing = FastOutSlowInEasing),
        label = "goal-fill",
    )
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        config.heading?.takeIf { it.isNotBlank() }?.let { BlockTitle(it) }
        config.subheading?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
        }
        SessionsCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Text(
                        progress,
                        style = SessionsType.numberMedium.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f).alignByBaseline(),
                    )
                    if (reached) {
                        Text(reachedLabel, style = SessionsType.rowTitleStrong, color = brand.accentText, modifier = Modifier.alignByBaseline())
                    } else if (config.showPercent) {
                        val percent = remember(locale) { NumberFormat.getPercentInstance(locale) }
                        Text(
                            // Whole percent, floored in integers: Float 42/60 × 100 floors to 69.
                            percent.format((current * 100 / target) / 100.0),
                            style = SessionsType.rowTitleStrong.copy(fontFeatureSettings = "tnum"),
                            color = brand.surfacePrimaryTextSubdued,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(brand.surfacePrimaryText.copy(alpha = 0.08f))
                        .semantics {
                            contentDescription = label
                            stateDescription = spoken
                            progressBarRangeInfo = ProgressBarRangeInfo(current.coerceAtMost(target).toFloat(), 0f..target.toFloat())
                        },
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fill)
                            .height(14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(brand.accent),
                    )
                }
            }
        }
    }
}

/** A strip of big figures with their labels. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatsBlock(config: StatsBlockConfig) {
    if (config.items.isEmpty()) return
    val brand = LocalBrandTheme.current
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        config.title?.takeIf { it.isNotBlank() }?.let { BlockTitle(it) }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            maxItemsInEachRow = if (config.items.size == 4) 2 else 3,
        ) {
            config.items.forEach { item ->
                SessionsCard(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(item.value, style = SessionsType.numberLarge, color = brand.accentText, textAlign = TextAlign.Center)
                        Text(item.label, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
