package website.sessions.core.design

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import website.sessions.core.BuildConfig
import website.sessions.core.env.DebugPreviewLabel
import website.sessions.core.env.DebugSettings
import website.sessions.core.env.DebugSettingsField
import website.sessions.core.env.DebugSetup
import java.text.DateFormat
import java.util.Date

/**
 * Settings → Developer, at the foot of every app's settings in a debug build
 * only (nothing draws in a release build): which server the app talks to,
 * the business it opens and a test sign-in waiting for the next launch, all
 * kept by [DebugSettings]. Paste takes what the update-devices install page
 * copies (or a preview link, a bare preview token, a sign-in link), keeping
 * only the [fields] this app reads. A value that came from a launch extra is
 * shown as such; Use production forgets the saved values, and Restart to apply
 * relaunches the app so the change takes. The twin of iOS `DebugSettingsSection`.
 *
 * Its copy is hardcoded English on purpose: a debug-only developer tool, never
 * seen by a customer, so none of it goes in the string tables or translations.
 */
@Composable
fun DebugSettingsSection(
    modifier: Modifier = Modifier,
    fields: Set<DebugSettingsField> = DebugSettingsField.all,
) {
    if (!BuildConfig.DEBUG) return
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    // The launch's own extras, so the rows show what this launch really uses.
    val intent = remember(context) { context.findActivity()?.intent }
    // Bumped on each change so the rows re-read the saved values.
    var revision by remember { mutableIntStateOf(0) }
    var changed by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val preview = remember(revision) {
        DebugSettings.launchValue(context, intent, "sessionsDebugPreview", DebugSettings.PREVIEW)
    }
    val business = remember(revision) {
        DebugSettings.launchValue(context, intent, "sessionsDebugBusiness", DebugSettings.BUSINESS)
            .takeIf { DebugSettingsField.Business in fields }
    }
    val serverText = remember(revision) { launchMarked(context, intent, serverLabel(preview), DebugSettings.PREVIEW) }
    val businessText = remember(revision) { business?.let { launchMarked(context, intent, it, DebugSettings.BUSINESS) } }
    val signIn = remember(revision) {
        DebugSettings.saved(context, DebugSettings.SIGN_IN).takeIf { DebugSettingsField.SignIn in fields }
    }
    val hasSaved = remember(revision) { DebugSettings.hasSaved(context, fields) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader("Developer")
        SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Column {
                DebugValueRow("Server", serverText)
                businessText?.let {
                    HorizontalDivider(color = brand.surfacePrimaryBorder)
                    DebugValueRow("Business", it)
                }
                signIn?.let {
                    HorizontalDivider(color = brand.surfacePrimaryBorder)
                    DebugValueRow("Test sign-in", "On next launch")
                }
                HorizontalDivider(color = brand.surfacePrimaryBorder)
                DebugActionRow("Paste", brand.accentText) {
                    val setup = DebugSetup.parse(clipboardText(context).orEmpty())
                    if (DebugSettings.apply(context, setup, fields)) {
                        message = null
                        changed = true
                        revision++
                    } else {
                        message = "The clipboard didn't hold a preview from the install page, a preview link or a sign-in link."
                    }
                }
                if (hasSaved) {
                    HorizontalDivider(color = brand.surfacePrimaryBorder)
                    // Not critical: pasting again brings the preview back.
                    DebugActionRow("Use production", brand.accentText) {
                        DebugSettings.clear(context, fields)
                        message = null
                        changed = true
                        revision++
                    }
                }
                if (changed) {
                    HorizontalDivider(color = brand.surfacePrimaryBorder)
                    DebugActionRow("Restart to apply", brand.accentText) { restart(context) }
                }
            }
        }
        message?.let {
            Text(
                it,
                style = SessionsType.caption,
                color = brand.critical,
                modifier = Modifier
                    .padding(horizontal = Spacing.xs)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        // One caption at a time, as on iPhone: the refusal replaces the hint.
        if (message == null) {
            Text(
                if (changed) {
                    "Applies the next time the app opens."
                } else {
                    "Paste a preview from the install page, a preview link or a sign-in link."
                },
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.padding(horizontal = Spacing.xs),
            )
        }
    }
}

@Composable
private fun DebugValueRow(title: String, value: String) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(Spacing.md)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
        Spacer(Modifier.width(Spacing.md))
        Text(
            value,
            style = SessionsType.rowSubtitle,
            color = brand.surfacePrimaryTextSubdued,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DebugActionRow(title: String, color: Color, onClick: () -> Unit) {
    Text(
        title,
        style = SessionsType.rowTitle,
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Spacing.md),
    )
}

/** [text], marked when this launch's extra set [key] rather than Settings. */
private fun launchMarked(context: Context, intent: Intent?, text: String, key: String): String =
    if (DebugSettings.isFromLaunch(context, intent, key)) "$text · launch extra" else text

/** "Production", or the preview's branch and when its token stops working. */
private fun serverLabel(preview: String?): String {
    if (preview == null) return "Production"
    val label = DebugPreviewLabel.of(preview) ?: return "Unreadable preview token"
    val expires = label.expiresAt ?: return label.branch
    val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(expires * 1000))
    return if (expires * 1000 < System.currentTimeMillis()) "${label.branch} · expired $date" else "${label.branch} · until $date"
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun clipboardText(context: Context): String? {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

/** Relaunches the app in a fresh process, so the saved values are read at launch. */
private fun restart(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    val component = launch.component ?: return
    context.startActivity(Intent.makeRestartActivityTask(component))
    Runtime.getRuntime().exit(0)
}
