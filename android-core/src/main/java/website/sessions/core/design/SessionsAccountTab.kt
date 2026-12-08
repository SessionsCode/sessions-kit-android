package website.sessions.core.design

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

// Every Sessions app ends its navigation bar on Account — the person's own
// space, with Settings inside it — and once someone is signed in the tab
// wears their photo, as on iPhone. The twin is `SessionsAccountTab.swift`
// (swift-core's SessionsDesignSystem).

/**
 * The Account tab's icon: the signed-in person's [photoUrl], round, with a
 * hairline so a pale photo still reads as a disc on the bar; the person
 * symbol when signed out, while it loads, or when they have none. The tab's
 * label names it, so the icon stays decorative.
 */
@Composable
fun SessionsAccountTabIcon(photoUrl: String?, selected: Boolean, modifier: Modifier = Modifier) {
    if (photoUrl.isNullOrBlank()) {
        Icon(
            if (selected) Icons.Filled.AccountCircle else Icons.Outlined.AccountCircle,
            contentDescription = null,
            modifier = modifier,
        )
    } else {
        Avatar(
            imageUrl = photoUrl,
            initials = "",
            diameter = 26.dp,
            modifier = modifier
                .border(0.5.dp, LocalBrandTheme.current.surfacePrimaryText.copy(alpha = 0.16f), CircleShape)
                .clearAndSetSemantics {},
        )
    }
}
