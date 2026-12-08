package website.sessions.core.design

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import website.sessions.core.R

/**
 * Whether an app paints light, dark, or follows the device — the Android twin
 * of iOS `AppAppearance` and the web admin's appearance setting
 * (the web app's admin appearance).
 *
 * A per-device choice in its own `SharedPreferences` file, so it survives
 * sign-out. Brand-themed screens still wear their brand's own scheme; the
 * preference decides the app's own chrome.
 */
enum class AppAppearance(val storageValue: String, @StringRes val label: Int) {
    /** Follows the device. The default, so nothing changes until someone chooses. */
    Automatic("automatic", R.string.appearance_automatic),
    Light("light", R.string.appearance_light),
    Dark("dark", R.string.appearance_dark),
    ;

    /** Whether this choice paints dark, given the device's own scheme. */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        Automatic -> systemDark
        Light -> false
        Dark -> true
    }

    companion object {
        fun fromStorage(value: String?, default: AppAppearance = Automatic): AppAppearance =
            entries.firstOrNull { it.storageValue == value } ?: default
    }
}

/**
 * The process-wide appearance: read once from disk, then held as a flow so
 * the settings screen and every activity's theme see the same answer and a
 * change repaints at once.
 */
object AppAppearanceStore {
    private const val PREFERENCES = "sessions_appearance"
    private const val KEY = "appearance"

    private val state = MutableStateFlow<AppAppearance?>(null)

    /**
     * What the app paints in until the person chooses: the staff apps set
     * [AppAppearance.Dark] like the web admin, before their first composition;
     * every other app keeps [AppAppearance.Automatic].
     */
    var defaultAppearance: AppAppearance = AppAppearance.Automatic

    /** The stored appearance; [load] it before the first read. */
    val appearance: StateFlow<AppAppearance?> = state.asStateFlow()

    fun load(context: Context): AppAppearance {
        state.value?.let { return it }
        val stored = AppAppearance.fromStorage(
            context.applicationContext
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(KEY, null),
            defaultAppearance,
        )
        state.value = stored
        applyToSystem(context, stored)
        return stored
    }

    fun set(context: Context, appearance: AppAppearance) {
        context.applicationContext
            .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, appearance.storageValue)
            .apply()
        state.value = appearance
        applyToSystem(context, appearance)
    }

    /**
     * Android 12+: hands the choice to the system as well, so the starting
     * window and window background match it on the next launch instead of
     * flashing the device's scheme first. Older versions only get the
     * `LocalConfiguration` override, which starts with the first frame.
     */
    private fun applyToSystem(context: Context, appearance: AppAppearance) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        context.applicationContext.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(
            when (appearance) {
                AppAppearance.Automatic -> UiModeManager.MODE_NIGHT_AUTO
                AppAppearance.Light -> UiModeManager.MODE_NIGHT_NO
                AppAppearance.Dark -> UiModeManager.MODE_NIGHT_YES
            },
        )
    }
}

/**
 * Paints [content] in the person's [AppAppearance] and keeps the status and
 * navigation bar icons legible on it. Put it once at the root of each
 * activity, outside its theme.
 *
 * It re-provides `LocalConfiguration` with the chosen night mode, so every
 * `isSystemInDarkTheme()` below — the theme, a chart, a badge, a dialog —
 * answers with the in-app choice and nothing else needs to know the setting
 * exists.
 */
@Composable
fun ProvideAppAppearance(content: @Composable () -> Unit) {
    val context = LocalContext.current
    AppAppearanceStore.load(context)
    val appearance by AppAppearanceStore.appearance.collectAsState()
    val system = LocalConfiguration.current
    val dark = (appearance ?: AppAppearanceStore.defaultAppearance).isDark(isSystemInDarkTheme())
    val configuration = remember(system, dark) { system.withNightMode(dark) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        // Not a SideEffect: those run after every DisposableEffect in the pass, so
        // on a recreated activity it would overwrite a dark screen's own bar icons.
        DisposableEffect(view, dark) {
            context.findActivity()?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            onDispose {}
        }
    }

    CompositionLocalProvider(LocalConfiguration provides configuration, content = content)
}

/** A copy of this configuration with its night mode forced to [dark]. */
fun Configuration.withNightMode(dark: Boolean): Configuration {
    val night = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    if (uiMode and Configuration.UI_MODE_NIGHT_MASK == night) return this
    return Configuration(this).also {
        it.uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * The segmented Automatic / Light / Dark control on its own, for a screen that
 * lays it out itself, like the kiosk's staff menu. A settings list wants
 * [AppAppearanceSetting] instead. The whole app repaints when it changes.
 */
@Composable
fun AppAppearancePicker(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AppAppearanceStore.load(context)
    val appearance by AppAppearanceStore.appearance.collectAsState()
    val selected = appearance ?: AppAppearanceStore.defaultAppearance
    val options = AppAppearance.entries

    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { AppAppearanceStore.set(context, option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) {
                Text(stringResource(option.label))
            }
        }
    }
}

/**
 * The design-system settings row that chooses an [AppAppearance]: "Appearance"
 * in a [SessionsCard] with the current value and a dropdown mark at its end,
 * opening Automatic / Light / Dark as a menu, and a note under it. A row like
 * any other settings row, so it fits a narrow screen and a long translation —
 * the twin of iOS `AppAppearanceSection`.
 */
@Composable
fun AppAppearanceSetting(modifier: Modifier = Modifier, note: String = stringResource(R.string.appearance_footer)) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    AppAppearanceStore.load(context)
    val appearance by AppAppearanceStore.appearance.collectAsState()
    val selected = appearance ?: AppAppearanceStore.defaultAppearance
    var open by remember { mutableStateOf(false) }
    val heading = stringResource(R.string.appearance_heading)
    val value = stringResource(selected.label)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.DropdownList) { open = true }
                    .padding(Spacing.md)
                    .semantics(mergeDescendants = true) { stateDescription = value },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Contrast, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(Spacing.md))
                Text(heading, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(Spacing.sm))
                Box {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(value, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1)
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = brand.surfacePrimaryBackground) {
                        AppAppearance.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(stringResource(option.label)) },
                                leadingIcon = {
                                    if (option == selected) {
                                        Icon(Icons.Filled.Check, contentDescription = null)
                                    } else {
                                        Spacer(Modifier.size(24.dp))
                                    }
                                },
                                onClick = {
                                    open = false
                                    AppAppearanceStore.set(context, option)
                                },
                                modifier = Modifier.semantics { this.selected = option == selected },
                            )
                        }
                    }
                }
            }
        }
        Text(
            note,
            style = SessionsType.caption,
            color = brand.surfacePrimaryTextSubdued,
            modifier = Modifier.padding(horizontal = Spacing.xs),
        )
    }
}
