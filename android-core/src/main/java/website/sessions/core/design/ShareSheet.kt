package website.sessions.core.design

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import website.sessions.core.R

/** What a share sheet's glyph is: a Material icon in the sheet's ink, or a brand's own mark on white. */
sealed interface ShareGlyph {
    data class Symbol(val icon: ImageVector) : ShareGlyph
    data class Brand(@DrawableRes val drawable: Int) : ShareGlyph
}

/** One way out of a share sheet: what's handed over, and how. */
data class ShareWay(
    val id: String,
    val label: String,
    val glyph: ShareGlyph,
    /** Badges the copy icon on the thing it copies. */
    val copies: Boolean = false,
    /** Badges the share icon on the thing it hands to another app (Share PDF). */
    val shares: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * A share sheet in the shape the menu audit settled on: the share as it will
 * arrive — a sent message's link preview — on top, then one row of ways out,
 * the system share sheet last. The web's `ShareSheet`
 * (the web's share sheet) and the iPhone's `SessionsShareSheet`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionsShareSheet(
    ways: List<ShareWay>,
    onDismiss: () -> Unit,
    preview: @Composable () -> Unit,
    footer: @Composable () -> Unit = {},
) {
    val brand = LocalBrandTheme.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier.padding(horizontal = Spacing.lg).navigationBarsPadding().padding(bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            Text(
                stringResource(R.string.share_heading),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
            preview()
            val scroll = rememberScrollState()
            Row(
                Modifier
                    .fillMaxWidth()
                    .fadeTrailingEdge(visible = scroll.canScrollForward)
                    .horizontalScroll(scroll),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                ways.forEach { ShareWayButton(it) }
            }
            footer()
        }
    }
}

/**
 * The share as it will arrive: a sent message's link preview — the card on
 * top, the title and the host under it — in a bubble on a quiet chat stage.
 * [imageUrl] is the link's own preview (its page's `og:image`); [media]
 * stands in for it (a live drawing of the same card).
 */
@Composable
fun LinkPreviewBubble(imageUrl: String?, title: String, url: String?, media: (@Composable () -> Unit)? = null) {
    val brand = LocalBrandTheme.current
    val dark = brand.colorScheme == BrandColorScheme.Dark
    val bubble = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 6.dp, bottomStart = 18.dp)
    var failed by remember(imageUrl) { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(brand.surfacePrimaryText.copy(alpha = 0.04f))
            .padding(Spacing.lg),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            Modifier
                .widthIn(max = 360.dp)
                .padding(start = Spacing.xxl)
                .shadow(if (dark) 0.dp else 8.dp, bubble)
                .clip(bubble)
                .background(brand.surfaceSecondaryBackground),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(1200f / 630f).background(brand.surfacePrimaryText.copy(alpha = 0.06f))) {
                if (imageUrl != null && !failed) {
                    AsyncImage(
                        model = imageUrl,
                        imageLoader = sessionsImageLoader(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onError = { failed = true },
                        modifier = Modifier.fillMaxWidth().aspectRatio(1200f / 630f),
                    )
                } else {
                    media?.invoke()
                }
            }
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                    color = brand.surfacePrimaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                url?.let { Uri.parse(it).host?.removePrefix("www.") }?.let {
                    Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                }
            }
        }
    }
}

/**
 * The ways out for a link, in order: Copy link, Messages, WhatsApp, Facebook,
 * X, Email, and the system share sheet last — as many as fit go in the row
 * itself, so More is for the rest. Each app opens through its own link, so
 * it opens the app where it's installed and the site where it isn't. [extra]
 * goes right after Messages (a plan's PDF and text, say).
 */
@Composable
fun rememberLinkShareWays(url: String, title: String, extra: List<ShareWay> = emptyList()): List<ShareWay> {
    val context = LocalContext.current
    val toasts = LocalToastCenter.current
    val copied = stringResource(R.string.share_link_copied)
    val labels = mapOf(
        "copy" to stringResource(R.string.share_copy_link),
        "message" to stringResource(R.string.share_message),
        "email" to stringResource(R.string.share_email),
        "more" to stringResource(R.string.share_more),
    )
    val text = "$title $url"
    return listOf(
        ShareWay("copy", labels.getValue("copy"), ShareGlyph.Symbol(Icons.Outlined.Link), copies = true) {
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(title, url))
            // Android 13 and later confirm a copy themselves; a toast too would say it twice.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) toasts.show(copied)
        },
        ShareWay("message", labels.getValue("message"), ShareGlyph.Symbol(Icons.AutoMirrored.Outlined.Message)) {
            open(context, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).putExtra("sms_body", text), text)
        },
    ) + extra + listOf(
        ShareWay("whatsapp", "WhatsApp", ShareGlyph.Brand(R.drawable.social_whatsapp)) {
            open(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=${Uri.encode(text)}")), text)
        },
        ShareWay("facebook", "Facebook", ShareGlyph.Brand(R.drawable.social_facebook)) {
            open(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.facebook.com/sharer/sharer.php?u=${Uri.encode(url)}")), text)
        },
        ShareWay("x", "X", ShareGlyph.Brand(R.drawable.social_x)) {
            open(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://x.com/intent/post?text=${Uri.encode(title)}&url=${Uri.encode(url)}")), text)
        },
        ShareWay("email", labels.getValue("email"), ShareGlyph.Symbol(Icons.Outlined.Email)) {
            open(
                context,
                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                    .putExtra(Intent.EXTRA_SUBJECT, title)
                    .putExtra(Intent.EXTRA_TEXT, "$title\n$url"),
                text,
            )
        },
        // The system sheet last.
        ShareWay("more", labels.getValue("more"), ShareGlyph.Symbol(Icons.Outlined.MoreHoriz)) {
            shareText(context, title, url)
        },
    )
}

/** The system share sheet with [text]. */
fun shareText(context: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, subject))
}

/** Opens an app's own intent; with nothing to answer it, the system sheet instead. */
private fun open(context: Context, intent: Intent, fallbackText: String) {
    runCatching { context.startActivity(intent) }.onFailure { shareText(context, "", fallbackText) }
}

/** One way out: the glyph in a circle (the copy icon as a badge on a copy), the label under it. */
@Composable
private fun ShareWayButton(way: ShareWay) {
    val brand = LocalBrandTheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduceMotion = rememberReduceMotion()
    val scale by animateFloatAsState(if (pressed && !reduceMotion) 0.94f else 1f, label = "press")
    Column(
        Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(brand.radii.md))
            .clickable(interactionSource = interaction, indication = null, enabled = way.enabled, role = Role.Button, onClick = way.onClick)
            .alpha(if (way.enabled) 1f else 0.4f)
            .padding(vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Box(Modifier.scale(scale)) {
            val glyph = way.glyph
            Box(
                Modifier
                    .size(54.dp)
                    .background(
                        if (glyph is ShareGlyph.Brand) Color.White else brand.surfacePrimaryText.copy(alpha = 0.06f),
                        CircleShape,
                    )
                    .border(1.dp, brand.surfacePrimaryText.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                when (glyph) {
                    is ShareGlyph.Symbol -> Icon(glyph.icon, contentDescription = null, tint = brand.surfacePrimaryText)
                    is ShareGlyph.Brand -> Image(painterResource(glyph.drawable), contentDescription = null, modifier = Modifier.size(28.dp))
                }
            }
            if (way.copies || way.shares) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 2.dp)
                        .size(22.dp)
                        .background(brand.surfacePrimaryBackground, CircleShape)
                        .padding(2.dp)
                        .background(brand.accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (way.copies) Icons.Outlined.ContentCopy else Icons.Outlined.Share,
                        contentDescription = null,
                        tint = brand.accentOn,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
        Text(way.label, style = SessionsType.caption, color = brand.surfacePrimaryText.copy(alpha = 0.85f), textAlign = TextAlign.Center, maxLines = 2)
    }
}

/**
 * Fades the row out at its trailing edge while there's more to scroll to, so
 * the next way peeks in, as the web row's mask does.
 */
private fun Modifier.fadeTrailingEdge(visible: Boolean, width: Dp = 24.dp): Modifier =
    if (!visible) {
        this
    } else {
        graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val fade = width.toPx()
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Black, Color.Transparent),
                        startX = size.width - fade,
                        endX = size.width,
                    ),
                    topLeft = Offset(size.width - fade, 0f),
                    size = Size(fade, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
    }

/** "Share": the one menu or toolbar item that opens a share sheet. */
@Composable
fun shareActionLabel(): String = stringResource(R.string.share_action)
