package website.sessions.buyer.ui.account

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.data.GiftCardScan
import website.sessions.buyer.ui.booking.FullBrightness
import website.sessions.buyer.ui.booking.qrBitmap
import website.sessions.buyer.ui.checkout.GiftCardCodeFace
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCloseButton
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.initials

/**
 * A gift card's own QR code, for another phone to scan: the business's gift card face (#6975's),
 * the QR of its link (`/@handle/redeem/gift-card/<CODE>` on [host]) in ink on white whatever the
 * theme so it always scans, with a white quiet zone and the business's mark at its centre (the web's
 * and the check-in code's; the highest error correction leaves room for it), and what scanning it
 * does. Headed "Gift card QR code" with the X at its start. The screen goes to full brightness while
 * it shows. iPhone's twin draws the same with CoreImage.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GiftCardQrSheet(
    host: String,
    businessHandle: String,
    code: String,
    businessName: String,
    businessIconUrl: String?,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val link = remember(host, businessHandle, code) { GiftCardScan.link(host, businessHandle, code) }
    val bitmap = remember(link) { runCatching { qrBitmap(link) }.getOrNull() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val title = stringResource(R.string.account_gift_card_qr_title)
    FullBrightness()
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        // The header: X at the start, the heading (Material's sheet shape, as the code sheets have it).
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.xs).semantics { paneTitle = title },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SessionsCloseButton(onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } })
            Text(
                title,
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = Spacing.xs).semantics { heading() },
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg)
                .padding(top = Spacing.sm, bottom = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            GiftCardCodeFace(code = code, businessName = businessName, businessIconUrl = businessIconUrl)
            val spoken = stringResource(R.string.account_gift_card_qr_spoken, code.takeLast(4))
            Box(
                Modifier
                    .size(240.dp)
                    .clip(brand.radii.cardShape)
                    .background(Color.White)
                    .padding(Spacing.md)
                    .semantics { contentDescription = spoken },
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null) {
                    Image(bitmap, contentDescription = null, filterQuality = FilterQuality.None, modifier = Modifier.fillMaxWidth())
                    Box(Modifier.clip(brand.radii.nested.smShape).background(Color.White).padding(4.dp)) {
                        Avatar(
                            imageUrl = businessIconUrl,
                            initials = initials(businessName),
                            diameter = 48.dp,
                            brandFill = true,
                            rounded = true,
                        )
                    }
                }
            }
            Text(
                stringResource(R.string.account_gift_card_qr_caption, businessName),
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
                textAlign = TextAlign.Center,
            )
        }
    }
}
