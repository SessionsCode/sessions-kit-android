package website.sessions.buyer.ui.account

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import website.sessions.core.design.SessionsType
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.data.AccountProfile
import website.sessions.buyer.data.MetadataEdits
import website.sessions.core.design.InlineError
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.social.SocialLinks

/** The person links' labels, by slug (web `shared.metadata.fields.social.*.label`). */
@StringRes
private fun personLabel(slug: String): Int? = when (slug) {
    "instagram" -> R.string.commerce_metadata_field_instagram
    "tiktok" -> R.string.commerce_metadata_field_tiktok
    "x" -> R.string.commerce_metadata_field_x
    "facebook" -> R.string.commerce_metadata_field_facebook
    "youtube" -> R.string.commerce_metadata_field_youtube
    "mastodon" -> R.string.commerce_metadata_field_mastodon
    "bluesky" -> R.string.commerce_metadata_field_bluesky
    "threads" -> R.string.commerce_metadata_field_threads
    "website" -> R.string.commerce_metadata_field_website
    "strava" -> R.string.commerce_metadata_field_strava
    "komoot" -> R.string.commerce_metadata_field_komoot
    "alltrails" -> R.string.commerce_metadata_field_alltrails
    "garmin" -> R.string.commerce_metadata_field_garmin
    else -> null
}

/** A platform's localized name, else its humanized slug — never a raw key. */
@Composable
private fun platformName(slug: String): String =
    personLabel(slug)?.let { stringResource(it) } ?: SocialLinks.defaultLabel(MetadataEdits.SOCIAL_PREFIX + slug)

/**
 * Links: the person's profiles elsewhere, one row per platform with its brand
 * glyph, name and value, and "Add link" offering the platforms left. Only a
 * person's platforms show (no music links, no custom fields); every other
 * stored key is kept as it is when this saves — the web's account-page links
 * editor.
 */
@Composable
internal fun MetadataSection(profile: AccountProfile, vm: AccountProfileViewModel) {
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    val (shownRows, hiddenRows) = remember(profile.metadata) { MetadataEdits.personRows(profile.metadata) }
    var rows by remember(profile.metadata) { mutableStateOf(shownRows) }
    var nextId by remember(profile.metadata) { mutableLongStateOf(profile.metadata.size.toLong()) }
    // The row "Add link" just appended takes focus at once.
    var justAddedId by remember { mutableStateOf<Long?>(null) }
    var addMenu by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // Hidden rows ride along unchanged, so a save never deletes them.
    val changed = MetadataEdits.accountWrites(profile.metadata, rows).isNotEmpty()
    val used = rows.mapNotNull { MetadataEdits.personSlug(it.key) }.toSet()
    val remaining = MetadataEdits.PERSON_SLUGS.filterNot { it in used }

    AccountSection(
        stringResource(R.string.commerce_metadata_heading),
        stringResource(R.string.commerce_metadata_description),
        // Save trails the heading while there's something to save, so the
        // caption stays right under the card.
        trailing = {
            if (saving) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = brand.accentText)
            } else if (changed) {
                TextButton(onClick = {
                    scope.launch {
                        saving = true
                        error = vm.saveMetadata(MetadataEdits.accountRows(profile.metadata, rows))
                        saving = false
                    }
                }) {
                    Text(stringResource(R.string.commerce_metadata_save), style = SessionsType.rowSubtitle, color = brand.accentText)
                }
            }
        },
    ) {
        SessionsCard(modifier = Modifier.fillMaxWidth().animateContentSize(), padding = 0.dp) {
            Column {
                rows.forEachIndexed { index, row ->
                    key(row.id) {
                        if (index > 0) AccountRowDivider()
                        LinkRowEditor(
                            row = row,
                            enabled = !saving,
                            focus = row.id == justAddedId,
                            onFocused = { if (justAddedId == row.id) justAddedId = null },
                            onChange = { value ->
                                rows = rows.map { if (it.id == row.id) it.copy(value = value) else it }
                                error = null
                            },
                            onRemove = {
                                rows = rows.filterNot { it.id == row.id }
                                error = null
                            },
                        )
                    }
                }
                if (remaining.isNotEmpty()) {
                    if (rows.isNotEmpty()) AccountRowDivider()
                    Box {
                        AccountActionRow(
                            stringResource(R.string.commerce_metadata_addLink),
                            icon = Icons.Default.Add,
                            tone = AccountRowTone.Accent,
                            enabled = !saving,
                        ) { addMenu = true }
                        DropdownMenu(
                            expanded = addMenu,
                            onDismissRequest = { addMenu = false },
                            // The brand's surface, not Material's lavender.
                            containerColor = brand.surfacePrimaryBackground,
                        ) {
                            remaining.forEach { slug ->
                                DropdownMenuItem(
                                    text = { Text(platformName(slug), color = brand.surfacePrimaryText) },
                                    leadingIcon = { SocialGlyph(slug, 20.dp) },
                                    onClick = {
                                        addMenu = false
                                        rows = rows + MetadataEdits.Row(nextId, MetadataEdits.SOCIAL_PREFIX + slug, "")
                                        justAddedId = nextId
                                        nextId += 1
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        InlineError(error)
    }
}

@Composable
private fun LinkRowEditor(
    row: MetadataEdits.Row,
    enabled: Boolean,
    focus: Boolean,
    onFocused: () -> Unit,
    onChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val slug = MetadataEdits.personSlug(row.key) ?: return
    val name = platformName(slug)
    val focusRequester = remember { FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(focus) {
        if (focus) {
            runCatching { focusRequester.requestFocus() }
            onFocused()
        }
    }
    OutlinedTextField(
        value = row.value,
        onValueChange = onChange,
        shape = brandFieldShape(),
        label = { Text(name) },
        placeholder = { MetadataEdits.valuePlaceholder(row.key)?.let { Text(it) } },
        leadingIcon = { SocialGlyph(slug, 22.dp) },
        trailingIcon = {
            IconButton(onClick = onRemove, enabled = enabled) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = stringResource(R.string.commerce_metadata_removeNamed, name),
                    tint = brand.surfacePrimaryTextSubdued,
                )
            }
        },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, capitalization = KeyboardCapitalization.None),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md, vertical = Spacing.sm)
            .focusRequester(focusRequester),
    )
}

/**
 * A platform's brand glyph, as the About page's social links draw it: the
 * bundled vector for the music marks, the web's raster glyph for the social
 * ones, else a generic globe (website) or link glyph.
 */
@Composable
internal fun SocialGlyph(slug: String, size: Dp) {
    val brand = LocalBrandTheme.current
    val platform = slug.substringBefore('.')
    // The iPhone's symbols for platforms with no served mark.
    val fallback = when (platform) {
        "website" -> Icons.Default.Public
        "strava" -> Icons.AutoMirrored.Filled.DirectionsRun
        "komoot" -> Icons.Outlined.Map
        "alltrails" -> Icons.Outlined.Terrain
        "garmin" -> Icons.Outlined.MonitorHeart
        else -> Icons.Default.Link
    }
    SocialLinks.bundledIcon(platform)?.let {
        Image(painterResource(it), contentDescription = null, modifier = Modifier.size(size))
        return
    }
    val icon = SocialLinks.iconUrl(platform, Deps.current.origin)
    var failed by remember(icon) { mutableStateOf(icon == null) }
    if (failed) {
        Icon(fallback, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(size))
    } else {
        AsyncImage(
            model = icon,
            contentDescription = null,
            modifier = Modifier.size(size),
            onError = { failed = true },
        )
    }
}
