package website.sessions.core.design

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import website.sessions.core.BuildConfig
import website.sessions.core.R

// The chrome every Sessions app's settings shares, so opening settings,
// closing a sheet and naming the app read the same in Go, Business, Blueprint,
// Kiosk, Polls, Cue and ScoreKeep. The iPhone twins are in
// `SessionsSettingsChrome.swift` (swift-core's SessionsDesignSystem).
//
// - `SessionsSettingsButton`: the gear that opens settings, in the top app
//   bar's actions. A tab that holds settings uses `SessionsIcons.Settings`.
// - `SessionsCloseButton`: a sheet's or full-screen dialog's X, in the
//   navigation slot at the start of its top bar (or the start of a sheet's
//   header row), for Close, Cancel and Dismiss. Never "Cancel" in words. A
//   pushed screen keeps its back arrow.
// - `SessionsConfirmButton`: a sheet's or page's checkmark, in the top bar's
//   actions (the end of a sheet's header row), for Done, Save, Apply and the
//   like. Never "Done" or "Save" in words: the verb is its TalkBack label
//   ([SessionsConfirmLabel.Done] when it only closes, [SessionsConfirmLabel.Save]
//   when it writes). A sheet's full-width primary button at its foot is not
//   this; it keeps its words.
// - `SessionsAppAbout`: one row at the foot of its settings: the app's icon,
//   name, "Version 1.0" with its build code ("rally-5930") and "by Sessions".

/** The glyphs the shared chrome draws, for a tab or row that needs the same one. */
object SessionsIcons {
    /** Settings: a gear, never a person (that reads as the account). */
    val Settings: ImageVector get() = Icons.Outlined.Settings

    /** A sheet's close. */
    val Close: ImageVector get() = Icons.Filled.Close

    /** A sheet's or page's confirm (Done, Save). */
    val Confirm: ImageVector get() = Icons.Filled.Check
}

/** Opens the app's settings: a gear, "Settings" to TalkBack. */
@Composable
fun SessionsSettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color? = null) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            SessionsIcons.Settings,
            contentDescription = stringResource(R.string.design_chrome_settings),
            tint = tint ?: LocalBrandTheme.current.surfacePrimaryText,
        )
    }
}

/** A sheet's close X, "Close" to TalkBack. It stands for Cancel too: an X, never the word. */
@Composable
fun SessionsCloseButton(onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color? = null, enabled: Boolean = true) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        Icon(
            SessionsIcons.Close,
            contentDescription = stringResource(R.string.design_chrome_close),
            tint = (tint ?: LocalBrandTheme.current.surfacePrimaryText).let { if (enabled) it else it.copy(alpha = 0.38f) },
        )
    }
}

/** What a checkmark means, for TalkBack: the verb a text button would have said. */
sealed interface SessionsConfirmLabel {
    /** Only closes, or hands a pick back. */
    data object Done : SessionsConfirmLabel

    /** Writes something. */
    data object Save : SessionsConfirmLabel

    /** Another plain finishing verb ("Apply", "Add"), already localized. */
    data class Custom(val text: String) : SessionsConfirmLabel
}

@Composable
private fun SessionsConfirmLabel.text(): String = when (this) {
    SessionsConfirmLabel.Done -> stringResource(R.string.design_chrome_done)
    SessionsConfirmLabel.Save -> stringResource(R.string.design_chrome_save)
    is SessionsConfirmLabel.Custom -> text
}

/**
 * A sheet's or page's checkmark, in the accent; its verb ("Done", "Save") to TalkBack. [loading] swaps
 * the glyph for a spinner while a save runs and disables the button, as does [enabled] false.
 */
@Composable
fun SessionsConfirmButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: SessionsConfirmLabel = SessionsConfirmLabel.Done,
    enabled: Boolean = true,
    loading: Boolean = false,
    tint: Color? = null,
) {
    val brand = LocalBrandTheme.current
    val description = label.text()
    IconButton(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = description },
        enabled = enabled && !loading,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = brand.surfacePrimaryTextSubdued)
        } else {
            Icon(
                SessionsIcons.Confirm,
                contentDescription = null,
                tint = (tint ?: brand.accentText).let { if (enabled) it else it.copy(alpha = 0.38f) },
            )
        }
    }
}

/** The running app as its settings name it: the launcher name, the version name and the build code. */
@Immutable
data class SessionsAppInfo(val name: String, val version: String, val buildCode: String?, val icon: ImageBitmap?) {
    companion object {
        /** Read from the installed package, and the build stamped into android-core's BuildConfig. */
        fun of(context: Context): SessionsAppInfo {
            val pm = context.packageManager
            val app = context.applicationInfo
            val pkg = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(context.packageName, 0)
                }
            }.getOrNull()
            val icon = runCatching {
                pm.getApplicationIcon(app).toBitmap(width = 192, height = 192).asImageBitmap()
            }.getOrNull()
            return SessionsAppInfo(
                name = pm.getApplicationLabel(app).toString(),
                version = pkg?.versionName ?: "1.0",
                buildCode = buildCode(BuildConfig.SESSIONS_BUILD_NUMBER, BuildConfig.SESSIONS_BUILD_COMMIT, BuildConfig.SESSIONS_BUILD_MODIFIED),
                icon = icon,
            )
        }

        /**
         * "rally-5930": a word picked by the commit the build came from (same commit, same word) and the
         * commit count, which goes up with every commit and so orders builds. A trailing "+" means the tree
         * had uncommitted changes. Not localized: it's a name. The same code as the iPhone's
         * `SessionsAppInfo.buildCode` for the same commit.
         */
        fun buildCode(number: Int, commit: String, modified: Boolean): String? {
            if (number <= 0) return null
            val digits = "%04d".format(number)
            val marker = if (modified) "+" else ""
            val seed = commit.take(8).toLongOrNull(16) ?: return digits + marker
            return "${BUILD_CODE_WORDS[(seed % BUILD_CODE_WORDS.size).toInt()]}-$digits$marker"
        }

        /** Keep in step with the iPhone's `SessionsAppInfo.buildCodeWords`. */
        internal val BUILD_CODE_WORDS = listOf(
            "rally", "serve", "volley", "tempo", "stride", "sprint", "relay", "huddle",
            "kickoff", "drill", "circuit", "plank", "lunge", "squat", "pivot", "spin",
            "swim", "climb", "dribble", "assist", "sweep", "pace", "lap", "flow",
            "warmup", "cooldown", "stretch", "timeout", "overtime", "rebound", "smash", "dash",
        )
    }
}

/**
 * The foot of every app's settings, in one row: the app's launcher icon, then its name, "Version 1.0" with
 * the build code in a small monospaced pill (it reads as an identifier, not more of the sentence), and
 * "by Sessions" beside the Sessions lanes in the same quiet ink. In its own card unless [card] is false
 * (inside a dialog that is already one). [icon] replaces the package's icon: an app with alternate
 * launcher icons passes the one chosen, already in the device's icon shape, at about 192 px (it draws at
 * 52 dp, so a smaller bitmap upscales soft).
 */
@Composable
fun SessionsAppAbout(modifier: Modifier = Modifier, card: Boolean = true, icon: ImageBitmap? = null) {
    val context = LocalContext.current
    val info = remember(context) { SessionsAppInfo.of(context) }
    val brand = LocalBrandTheme.current
    val version = stringResource(R.string.design_chrome_about_version, info.version)
    val by = stringResource(R.string.design_chrome_about_by)
    val quiet = brand.surfacePrimaryTextSubdued
    val content: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = listOfNotNull(info.name, version, info.buildCode, "$by Sessions").joinToString(", ") },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            // The launcher's own icon, already in the device's icon shape (as the
            // system's app screens draw it): no clip or frame of ours on top.
            (icon ?: info.icon)?.let { Image(it, contentDescription = null, modifier = Modifier.size(52.dp)) }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(info.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(version, style = SessionsType.caption, color = quiet, maxLines = 1)
                    info.buildCode?.let { code ->
                        Text(
                            code,
                            style = SessionsType.caption.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium),
                            color = quiet,
                            maxLines = 1,
                            modifier = Modifier
                                .background(brand.surfacePrimaryText.copy(alpha = 0.07f), RoundedCornerShape(percent = 50))
                                .padding(horizontal = 7.dp, vertical = 1.dp),
                        )
                    }
                }
                // "by", then the mark and "Sessions" as one lockup. The lanes draw
                // narrower than their square, so the box is cropped to the drawing.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(by, style = SessionsType.caption, color = quiet, maxLines = 1)
                    Box(Modifier.padding(start = 4.dp, end = 2.dp).size(width = 10.dp, height = 14.dp), contentAlignment = Alignment.Center) {
                        SessionsLanesMark(size = 14.dp, modifier = Modifier.requiredSize(14.dp), color = quiet, animated = false)
                    }
                    Text("Sessions", style = SessionsType.caption, color = quiet, maxLines = 1)
                }
            }
        }
    }
    if (card) SessionsCard(modifier.fillMaxWidth(), padding = Spacing.md) { content() } else Box(modifier) { content() }
}

/**
 * True for the first screen of a sheet that stacks screens (Sessions Kit's
 * session sheet): its "back" closes the sheet, so its top bar shows the close
 * X ([SessionsBackIcon]) rather than a back arrow. Screens pushed above it
 * keep their arrow.
 */
val LocalBackClosesSheet = androidx.compose.runtime.compositionLocalOf { false }

/** A top bar's back arrow, or the close X where [LocalBackClosesSheet] says back closes the sheet. */
@Composable
fun SessionsBackIcon(backLabel: String? = null) {
    if (LocalBackClosesSheet.current) {
        Icon(SessionsIcons.Close, contentDescription = stringResource(R.string.design_chrome_close))
    } else {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = backLabel ?: stringResource(R.string.design_chrome_back),
        )
    }
}
