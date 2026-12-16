package website.sessions.core.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.PendingGetCredentialRequest
import androidx.credentials.pendingGetCredentialRequest
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import website.sessions.core.R

// The one sign-in every Android app draws. Each app keeps its own view model and
// auth client and hands these composables its state, so layout, copy, code entry
// and motion can't drift. The twin of Swift's `SessionsSignIn.swift`. ScoreKeep
// doesn't depend on this module and keeps its own copy in `SignInParts.kt`.

/**
 * What a field or card sits on: a veil of the page's own ink, so it lifts off the
 * page in either scheme and under any brand, and lets the wash show through. A
 * surface token can't: which one is lighter varies.
 */
internal val BrandTheme.signInControlFill: Color get() = surfacePrimaryText.copy(alpha = 0.06f)

/**
 * The Sessions S: the app icon's three staggered lanes, from the same drawing
 * as the web's `SessionsAppMark`. As it
 * appears, the lanes fade and draw on along the curve once, back lane first
 * ([SessionsLaneReveal]); reduce motion, or `animated = false`, draws them in place.
 */
@Composable
fun SessionsLanesMark(
    size: Dp,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    animated: Boolean = true,
    /** An app's own lanes ([SessionsMarkPalette.lanePaths]), drawn once the reveal ends. */
    lanePaths: List<String>? = null,
) {
    // The reveal is a greeting: it plays once per launch, on the first screen
    // that shows the mark; every later one (the business picker after sign-in,
    // a sheet) shows the S already drawn instead of replaying it.
    val context = LocalContext.current
    // Saving power or running hot, the mark appears already drawn: a
    // dropped-frame reveal reads worse than none.
    val prefersStill = remember(context) { SessionsLaneReveal.prefersStill(context) }
    val reduceMotion = remember { SessionsLaneReveal.played } || prefersStill || rememberReduceMotion() || !animated
    val ownLanes = remember(lanePaths) { lanePaths?.map { PathParser().parsePathString(it).toPath() } }
    val spines = remember { SessionsMarkArt.laneSpines.map(SessionsLaneReveal::Spine) }
    val length = SessionsLaneReveal.length(spines.size)
    // Milliseconds into the reveal (`SessionsLaneReveal`): the lanes draw on along
    // the curve once, back lane first. Reduce Motion starts at the end.
    val elapsed = remember { Animatable(if (reduceMotion) length else 0f) }
    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            // Empty until the sheet or screen has arrived (the lanes start
            // undrawn), so the reveal plays on a settled surface.
            delay(SessionsLaneReveal.START_DELAY_MS)
            SessionsLaneReveal.played = true
            elapsed.animateTo(length, tween(length.toInt(), easing = LinearEasing))
        }
    }
    Canvas(modifier.size(size)) {
        val side = this.size.width
        if (elapsed.value >= length && ownLanes != null) {
            scale(side / 100f, pivot = Offset.Zero) {
                ownLanes.forEachIndexed { index, path ->
                    drawPath(path, color.copy(alpha = color.alpha * SessionsMarkArt.laneOpacity[index]))
                }
            }
        } else if (elapsed.value >= length) {
            SessionsMarkArt.lanes.forEachIndexed { index, points ->
                val path = Path().apply {
                    moveTo(points[0] * side, points[1] * side)
                    var i = 2
                    while (i < points.size) {
                        lineTo(points[i] * side, points[i + 1] * side)
                        i += 2
                    }
                    close()
                }
                drawPath(path, color.copy(alpha = color.alpha * SessionsMarkArt.laneOpacity[index]))
            }
        } else {
            spines.forEachIndexed { index, spine ->
                val (reach, weight, opacity) = SessionsLaneReveal.at(index, elapsed.value, spines.size)
                val path = SessionsLaneReveal.path(spine, reach, weight, side) ?: return@forEachIndexed
                drawPath(path, color.copy(alpha = color.alpha * SessionsMarkArt.laneOpacity[index] * opacity))
            }
        }
    }
}

/**
 * Which Sessions app is on screen. Its mark leads its own sign-in, so Polls
 * signs in under the coral S, Cue under the sage one and Business
 * under its dark one; Go's mark is the
 * Sessions mark itself. Provided once at an app's root through
 * [LocalSessionsApp]; ScoreKeep and white label keep the Sessions mark. The
 * twin of Swift's `SessionsAppMarkKind`.
 */
enum class SessionsAppMarkKind {
    Go, Business, Kiosk, Polls, Plans;

    internal val markPalette: SessionsMarkPalette
        get() = when (this) {
            Go -> SessionsMarkArt.go
            Business -> SessionsMarkArt.business
            Kiosk -> SessionsMarkArt.kiosk
            Polls -> SessionsMarkArt.polls
            Plans -> SessionsMarkArt.plans
        }
}

/** The app on screen, whose mark its sign-in draws ([SessionsAppMarkKind]). */
val LocalSessionsApp = staticCompositionLocalOf { SessionsAppMarkKind.Go }

/**
 * A Sessions app's mark: its home-screen icon's art in a circle. With
 * [SessionsAppMarkKind.Go] (the default) it is the Sessions tile, the one people know
 * from their home screen, and it names Sessions rather than the business whose
 * theme is on screen. Fixed under any brand.
 */
@Composable
fun SessionsMarkTile(size: Dp = 72.dp, modifier: Modifier = Modifier, app: SessionsAppMarkKind = SessionsAppMarkKind.Go) {
    // Round wherever an app's mark stands for it, as on iPhone and the web.
    val shape = CircleShape
    val palette = app.markPalette
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(palette.fieldStops))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(
                            palette.glowColor.copy(alpha = palette.glowOpacity),
                            palette.glowColor.copy(alpha = 0f),
                        ),
                        center = Offset(this.size.width * palette.glowX, this.size.height * palette.glowY),
                        radius = this.size.width * palette.glowRadius,
                    ),
                )
            }
            // A near-black field (Business) gets a firmer edge to hold its outline on a dark page.
            .border(0.5.dp, Color.White.copy(alpha = if (palette.edge) 0.22f else 0.14f), shape),
        contentAlignment = Alignment.Center,
    ) {
        SessionsLanesMark(size, color = palette.lane, lanePaths = palette.lanePaths)
    }
}

/** Who the person is signing in to, drawn at the top of the first step. */
sealed interface SignInIdentity {
    /** The app's own account sign-in: its mark alone (the Sessions tile in Go, ScoreKeep and white label; [LocalSessionsApp]). */
    data object Sessions : SignInIdentity

    /**
     * A Sessions account used with a business, as in its own app: its mark, large, with the
     * Sessions badge tucked under its bottom-right corner — the web sheet's `AccountConnectionMark`.
     */
    data class Business(val name: String, val iconUrl: String?) : SignInIdentity
}

@Composable
private fun SignInIdentityMark(identity: SignInIdentity) {
    val brand = LocalBrandTheme.current
    Box(Modifier.clearAndSetSemantics {}) {
        when (identity) {
            SignInIdentity.Sessions -> SessionsMarkTile(app = LocalSessionsApp.current)
            // The business leads; the Sessions badge is tucked under its
            // bottom-right corner, in the theme's own ink touched with the
            // business's accent, never Sessions' violet: the web's
            // `AccountConnectionMark`. A soft ring of the accent leaves the
            // badge every few seconds, the way a live link pings.
            is SignInIdentity.Business -> Box(Modifier.padding(bottom = 6.dp)) {
                // The avatar's own corner, so the glow and hairline sit on it.
                val shape = RoundedCornerShape(minOf(72.dp * 0.28f, brand.radii.round))
                Avatar(
                    imageUrl = identity.iconUrl,
                    initials = initials(identity.name),
                    diameter = 72.dp,
                    brandFill = true,
                    rounded = true,
                    modifier = Modifier
                        .shadow(
                            18.dp,
                            shape,
                            ambientColor = brand.accent.copy(alpha = 0.4f),
                            spotColor = brand.accent.copy(alpha = 0.4f),
                        )
                        .border(1.dp, brand.surfacePrimaryText.copy(alpha = 0.16f), shape),
                )
                SignInSessionsBadge(
                    30.dp,
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 8.dp, y = 8.dp),
                )
            }
        }
    }
}

/**
 * The Sessions S on a disc of the theme's own ink touched with the business's
 * accent, cut into the icon's corner by a ring of the surface. The web's `.Badge`
 * in `AccountConnectionMark`.
 */
@Composable
internal fun SignInSessionsBadge(
    size: Dp,
    modifier: Modifier = Modifier,
    /** The ring that leaves it every few seconds; off at a card's size, where it would only fidget. */
    pings: Boolean = true,
    /** The ring of surface that cuts it into the icon's corner. */
    ring: Dp = 3.dp,
) {
    val brand = LocalBrandTheme.current
    val tint = brand.accent
    val reduceMotion = rememberReduceMotion()
    val ping = if (reduceMotion || !pings) {
        null
    } else {
        val transition = rememberInfiniteTransition(label = "sign-in-badge")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
            label = "sign-in-badge-ping",
        )
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        // A ring of the accent that leaves the badge and fades.
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    val progress = ((ping?.value ?: 1f) / 0.55f).coerceAtMost(1f)
                    val eased = 1f - (1f - progress) * (1f - progress) * (1f - progress)
                    scaleX = 1f + 0.9f * eased
                    scaleY = scaleX
                    alpha = 0.9f * (1f - progress)
                }
                .border(2.dp, tint.copy(alpha = 0.55f), CircleShape),
        )
        Box(
            Modifier
                .shadow(if (pings) 5.dp else 2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.2f))
                .background(brand.surfacePrimaryBackground, CircleShape)
                .padding(ring)
                .size(size)
                .clip(CircleShape)
                .background(lerp(brand.surfacePrimaryBackground, tint, 0.14f))
                .border(1.dp, tint.copy(alpha = 0.26f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SessionsLanesMark(size * 0.72f, color = lerp(brand.surfacePrimaryText, tint, 0.4f), animated = false)
        }
    }
}

/**
 * The business's mark at a card's size with the Sessions badge tucked under
 * its bottom-right corner: the folded form of the connection the sign-in
 * sheet's head draws ([SignInIdentity.Business]), led by the business. The
 * media of the account offer on a guest's confirmation ([SessionsInviteCard]),
 * the web's `AccountConnectionMedallion`. Decorative; still, so it doesn't
 * fidget beside the words.
 */
@Composable
fun AccountConnectionMedallion(businessName: String, iconUrl: String?, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    // The avatar's own squircle, so the hairline follows its corner.
    val shape = RoundedCornerShape(minOf(40.dp * 0.28f, brand.radii.round))
    Box(modifier.padding(end = 6.dp, bottom = 6.dp).clearAndSetSemantics {}) {
        Avatar(
            imageUrl = iconUrl,
            initials = initials(businessName),
            diameter = 40.dp,
            brandFill = true,
            rounded = true,
            modifier = Modifier.border(1.dp, brand.surfacePrimaryText.copy(alpha = 0.12f), shape),
        )
        SignInSessionsBadge(
            18.dp,
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 6.dp, y = 6.dp),
            pings = false,
            ring = 2.dp,
        )
    }
}

/**
 * A slow wash of brand colour from the top of the page, the twin of Swift's
 * `SignInBackdrop`. A brand with a gradient paints its own two colours; a neutral
 * theme takes the accent and its gradient fallback. Reduce motion holds it still.
 */
@Composable
fun BoxScope.SignInBackdrop() {
    val brand = LocalBrandTheme.current
    val reduceMotion = rememberReduceMotion()
    val colors = brand.gradientColors
    val first = colors.first().copy(alpha = 1f)
    val second = colors.last().copy(alpha = 1f)
    val strength = if (brand.colorScheme == BrandColorScheme.Dark) 0.34f else 0.22f
    val drift = if (reduceMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "sign-in-wash")
        val value by transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "sign-in-wash-drift",
        )
        value
    }
    Box(
        Modifier
            .matchParentSize()
            .drawBehind {
                val width = size.width
                fun pool(color: Color, alpha: Float, x: Float, y: Float, radius: Float) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to color.copy(alpha = alpha),
                            0.55f to color.copy(alpha = alpha * 0.35f),
                            1f to color.copy(alpha = 0f),
                            center = Offset(x, y),
                            radius = radius,
                        ),
                        radius = radius,
                        center = Offset(x, y),
                    )
                }
                pool(first, strength, width * 0.2f + drift * 18.dp.toPx(), width * 0.02f, width * 0.75f)
                pool(second, strength * 0.85f, width * 0.88f - drift * 14.dp.toPx(), width * 0.06f, width * 0.65f)
            },
    )
}

/**
 * The page every sign-in step sits on: the wash, the mark, then the step, capped
 * to a readable column and scrolling out of the keyboard's way.
 *
 * @param insets Draw inside the system bars and fill the screen: a root screen
 * wants it. A sheet already has the bars handled, and wraps the step's height.
 */
@Composable
fun SignInScaffold(
    modifier: Modifier = Modifier,
    identity: SignInIdentity = SignInIdentity.Sessions,
    insets: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    // The app's accent goes on first, so the page below reads it.
    val themed = LocalBrandTheme.current.signIn(LocalSessionsApp.current)
    CompositionLocalProvider(LocalBrandTheme provides themed) {
        SignInScaffoldPage(modifier, identity, insets, content)
    }
}

/**
 * "Sign in with Sessions" on an app's signed-out welcome: the primary button in
 * the app's sign-in accent (the colour its sign-in sheet opens in, so Polls'
 * is plum), with the Sessions S drawn in the button's own label colour — never
 * the full-colour violet tile, which fights any accent but Go's.
 */
@Composable
fun SignInWithSessionsButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false) {
    val themed = LocalBrandTheme.current.signIn(LocalSessionsApp.current)
    CompositionLocalProvider(LocalBrandTheme provides themed) {
        SessionsButton(
            text,
            onClick,
            modifier = modifier,
            loading = loading,
            leading = { tint -> SessionsLanesMark(20.dp, color = tint, animated = false) },
        )
    }
}

/**
 * The theme a sign-in draws in: the app icon's accent and wash over this theme,
 * so Polls signs in in coral. Go keeps the theme as it is. [SignInScaffold]
 * applies it; a flow with steps outside the scaffold (the kiosk's setup)
 * provides it over the whole flow.
 */
fun BrandTheme.signIn(app: SessionsAppMarkKind): BrandTheme {
    val accent = app.markPalette.signIn ?: return this
    return overriding(
        mapOf(
            "--sessions-color-accent" to accent.accent,
            "--sessions-color-accent-on" to "#FFFFFF",
            "--sessions-color-accent-text" to if (colorScheme == BrandColorScheme.Dark) accent.accentTextDark else accent.accentText,
            "--sessions-brand-gradient-from" to accent.washFrom,
            "--sessions-brand-gradient-to" to accent.washTo,
        ),
    )
}

/**
 * Set by a step that needs the room the identity mark takes: the sign-up code
 * step, whose passkey card would otherwise push the code boxes down to the
 * keyboard's edge. The card carries its own icon, so the mark isn't missed.
 */
private val LocalSignInHidesMark = staticCompositionLocalOf<MutableState<Boolean>?> { null }

@Composable
private fun SignInScaffoldPage(
    modifier: Modifier,
    identity: SignInIdentity,
    insets: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val brand = LocalBrandTheme.current
    val hidesMark = remember { mutableStateOf(false) }
    val reduceMotion = rememberReduceMotion()
    // A root screen fills it; a sheet is as tall as the step it shows (up to
    // the sheet's own limit, then the step scrolls), not the whole screen.
    val fill = if (insets) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
    Box(modifier.then(fill).background(brand.surfacePrimaryBackground)) {
        SignInBackdrop()
        BoxWithConstraints(Modifier.then(fill).then(if (insets) Modifier.safeDrawingPadding() else Modifier.imePadding())) {
        // A root screen's step sits in the middle of the screen rather than
        // pinned under the status bar with the lower half empty; a sheet
        // already wraps its step.
        val centred = insets && constraints.hasBoundedHeight
        val screenHeight = maxHeight
        Column(
            Modifier
                .then(fill)
                .verticalScroll(rememberScrollState())
                .then(if (centred) Modifier.heightIn(min = screenHeight) else Modifier)
                .padding(horizontal = Spacing.xl, vertical = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (centred) Arrangement.Center else Arrangement.Top,
        ) {
            Column(
                Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                AnimatedVisibility(
                    visible = !hidesMark.value,
                    enter = if (reduceMotion) fadeIn(tween(SessionsMotion.REDUCED_MS)) else fadeIn(tween(200)) + expandVertically(tween(260)),
                    exit = if (reduceMotion) fadeOut(tween(SessionsMotion.REDUCED_MS)) else fadeOut(tween(140)) + shrinkVertically(tween(260)),
                ) {
                    SignInIdentityMark(identity)
                }
                CompositionLocalProvider(LocalSignInHidesMark provides hidesMark) {
                    content()
                }
            }
        }
        }
    }
}

/** A step's title and the line under it. */
@Composable
fun SignInHeading(title: String, message: AnnotatedString?, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            title,
            style = SessionsType.signInTitle,
            color = brand.surfacePrimaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        if (message != null) {
            Text(message, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, textAlign = TextAlign.Center)
        }
    }
}

/** The email field: tall, one icon, and the brand's ring while it has focus. */
@Composable
private fun SignInEmailField(
    value: String,
    onValueChange: (String) -> Unit,
    isInvalid: Boolean,
    onSubmit: () -> Unit,
    autoFocus: Boolean = true,
    /** Each change moves focus here (the failure callout's "Use email"). */
    focusRequest: Int = 0,
    /** A passkey request the keyboard and autofill offer while the field has focus. */
    credentialRequest: PendingGetCredentialRequest? = null,
) {
    val brand = LocalBrandTheme.current
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    PasskeyAutofill(credentialRequest, focused)
    val shape = RoundedCornerShape(brand.radii.field)
    val border by animateColorAsState(
        when {
            isInvalid -> brand.critical
            focused -> brand.accentText
            else -> brand.surfacePrimaryBorder.copy(alpha = 0.8f)
        },
        tween(SessionsMotion.SWAP_MS),
        label = "sign-in-email-border",
    )
    val label = stringResource(R.string.design_signIn_email_label)
    LaunchedEffect(Unit) {
        if (!autoFocus) return@LaunchedEffect
        delay(280)
        runCatching { focus.requestFocus() }
    }
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) runCatching { focus.requestFocus() }
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = SessionsType.rowTitle.copy(color = brand.surfacePrimaryText),
        cursorBrush = SolidColor(brand.accentText),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Send,
        ),
        keyboardActions = KeyboardActions(onSend = { onSubmit() }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(shape)
                    .background(brand.signInControlFill)
                    .border(if (focused || isInvalid) 1.5.dp else 1.dp, border, shape)
                    .padding(horizontal = Spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Icon(
                    Icons.Outlined.Email,
                    contentDescription = null,
                    tint = if (focused) brand.accentText else brand.surfacePrimaryTextSubdued,
                    modifier = Modifier.size(22.dp),
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            stringResource(R.string.design_signIn_email_placeholder),
                            style = SessionsType.rowTitle,
                            color = brand.surfacePrimaryTextSubdued.copy(alpha = 0.7f),
                        )
                    }
                    inner()
                }
            }
        },
    )
}

/**
 * Hands [request] to Credential Manager while the field has focus, so the
 * keyboard's suggestions and the autofill menu offer this device's passkeys
 * with the email ones. Compose draws every field in one host view, so the
 * request sits on that view for exactly as long as this field holds focus.
 */
@Composable
private fun PasskeyAutofill(request: PendingGetCredentialRequest?, focused: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, request, focused) {
        val armed = request?.takeIf { focused }
        if (armed != null) runCatching { view.pendingGetCredentialRequest = armed }
        onDispose {
            if (armed != null && view.pendingGetCredentialRequest === armed) {
                runCatching { view.pendingGetCredentialRequest = null }
            }
        }
    }
}

/** A quiet link-weight action under a step ("Create an account", "Sign in instead"). */
@Composable
private fun ColumnScope.SignInFooterAction(text: String, enabled: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 44.dp)) {
        Text(text, style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold), color = brand.accentText)
    }
}

/**
 * The first step: who you are. Its title and line are the app's own; the rest is
 * the same everywhere. A passkey is offered only by an app that can run the
 * ceremony (ScoreKeep and the kiosk don't); where it is, it leads and carries the
 * fill, and the emailed code follows as the outlined second way in — the order
 * the web's sign-in page and sheet draw too. Spacing alone sets the two apart.
 * With no passkey the code is the only way in, so it takes the fill.
 */
@Composable
fun SignInEmailStep(
    message: String?,
    email: String,
    onEmailChange: (String) -> Unit,
    error: String?,
    isBusy: Boolean,
    onSend: () -> Unit,
    title: String? = null,
    onPasskey: (() -> Unit)? = null,
    /** The passkey ceremony is what's running: its button spins, Send code only waits. */
    isPasskeyBusy: Boolean = false,
    /** Why the passkey didn't sign in: a titled callout under its button with the next steps. */
    passkeyProblem: SignInProblem? = null,
    /** The callout's dismiss. */
    onDismissProblem: () -> Unit = {},
    /**
     * Offers "Create an account" under the step. A new address gets no code
     * from Send code (the server won't say which addresses have accounts), so
     * creating one is its own, named way in.
     */
    onCreateAccount: (() -> Unit)? = null,
    /** A passkey sign-in the email field's autofill offers (see [PasskeyAutofill]). */
    credentialRequest: PendingGetCredentialRequest? = null,
) {
    // Bumped to move focus to the email field from the callout.
    var emailFocusRequest by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xl), modifier = Modifier.fillMaxWidth()) {
        SignInHeading(
            title ?: stringResource(R.string.design_signIn_title),
            message?.let(::AnnotatedString),
        )
        if (onPasskey != null) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                SessionsButton(
                    stringResource(R.string.design_signIn_usePasskey),
                    onPasskey,
                    loading = isPasskeyBusy,
                    enabled = !isBusy,
                    icon = Icons.Filled.Fingerprint,
                    // One damped shake and a reject haptic per new failure.
                    modifier = Modifier.shakeOnProblem(passkeyProblem),
                )
                // Under the button that raised it, titled, with the next step
                // one tap away — not by an email field that wasn't used.
                val tryAgain = stringResource(R.string.design_signIn_problem_tryAgain)
                val useEmail = stringResource(R.string.design_signIn_problem_useEmail)
                val sendCode = stringResource(R.string.design_signIn_problem_sendCode)
                SignInProblemCallout(
                    problem = passkeyProblem,
                    actions = { problem ->
                        val typed = email.trim()
                        val looksLikeEmail = typed.contains('@') && typed.substringAfter('@').contains('.')
                        listOfNotNull(
                            // No passkey on this device: trying again can't help.
                            SignInProblemAction(tryAgain, onPasskey).takeIf { problem.kind != SignInProblem.Kind.PasskeyNone },
                            if (looksLikeEmail) {
                                SignInProblemAction(sendCode, onSend)
                            } else {
                                SignInProblemAction(useEmail) {
                                    onDismissProblem()
                                    emailFocusRequest++
                                }
                            },
                        )
                    },
                    onDismiss = onDismissProblem,
                )
            }
        }
        // "Create an account" sits close under the form, as "Sign in instead"
        // does under Create account: its 44dp target already gives it room.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                // With a passkey leading, the keyboard stays down until the field
                // is tapped, so it doesn't cover the button we'd rather people use.
                SignInEmailField(
                    email,
                    onEmailChange,
                    isInvalid = error != null,
                    onSubmit = onSend,
                    autoFocus = onPasskey == null,
                    focusRequest = emailFocusRequest,
                    credentialRequest = credentialRequest,
                )
                InlineError(error)
                // Stays live with an empty field: a greyed button reads as broken,
                // and the view model says what's wrong with the address.
                SessionsButton(
                    stringResource(R.string.design_signIn_sendCode),
                    onSend,
                    variant = if (onPasskey == null) ButtonVariant.Primary else ButtonVariant.Secondary,
                    loading = isBusy && !isPasskeyBusy,
                    enabled = !isBusy,
                )
            }
            if (onCreateAccount != null) {
                SignInFooterAction(stringResource(R.string.design_signIn_createAccount_link), enabled = !isBusy, onClick = onCreateAccount)
            }
        }
    }
}

/**
 * The second step: the six boxes. The code submits itself when the last digit
 * lands, so the button is the TalkBack path and the retry — except while
 * [holdsCompleteCode] (a new account's passkey card is on offer): then a whole
 * code waits for the button, and the field lets go of focus so the keyboard
 * drops and the card and the button are in reach.
 *
 * A refused code shakes the row and empties it, keeping the message on screen
 * until the next digit: `onCodeChange("")` clears a view model's error, so the
 * step holds on to the last one itself.
 */
@Composable
fun SignInCodeStep(
    email: String,
    code: String,
    onCodeChange: (String) -> Unit,
    error: String?,
    isBusy: Boolean,
    onVerify: () -> Unit,
    onResend: () -> Unit,
    onChangeEmail: () -> Unit,
    /**
     * Drawn between the boxes and the button: a new account's passkey card
     * ([SignInSignUpPasskeyCard]), part of what the button finishes, never a
     * second primary beside it. The web's `afterInput`.
     */
    beforeAction: (@Composable () -> Unit)? = null,
    /** A whole code waits for the button instead of submitting itself ([SignInFlow.State.holdsCompleteCode]). */
    holdsCompleteCode: Boolean = false,
    /** The code creates an account: the button says "Create" rather than "Sign in". */
    createsAccount: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    var shownError by remember { mutableStateOf<String?>(null) }
    var refusals by remember { mutableIntStateOf(0) }
    LaunchedEffect(error) {
        if (error != null) {
            shownError = error
            // Only a complete code can be refused; a failed resend also reports
            // here, and must leave half-typed digits alone.
            if (code.length == SIGN_IN_CODE_LENGTH) {
                refusals++
                onCodeChange("")
            }
        }
    }
    val change: (String) -> Unit = { next ->
        if (next.isNotEmpty()) shownError = null
        onCodeChange(next)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg), modifier = Modifier.fillMaxWidth()) {
        val template = stringResource(R.string.design_signIn_code_sentTo, "\u0000")
        SignInHeading(
            stringResource(R.string.design_signIn_code_title),
            buildAnnotatedString {
                append(template.substringBefore('\u0000'))
                // The address on its own weight, since a typo is what they're checking.
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = brand.surfacePrimaryText)) { append(email) }
                append(template.substringAfter('\u0000'))
            },
            Modifier.padding(bottom = Spacing.sm),
        )
        SessionsCodeField(
            value = code,
            onValueChange = change,
            onComplete = onVerify,
            isError = shownError != null && code.isEmpty(),
            refusals = refusals,
            enabled = !isBusy,
            submitsWhenComplete = !holdsCompleteCode,
        )
        InlineError(shownError)
        beforeAction?.invoke()
        // Nothing to check until the code is whole; it then submits itself (or waits here).
        SessionsButton(
            stringResource(if (createsAccount) R.string.design_signIn_verifyCreate else R.string.design_signIn_verify),
            onVerify,
            loading = isBusy,
            enabled = !isBusy && code.length == SIGN_IN_CODE_LENGTH,
        )
        PasteAndResend(
            showPaste = code.isEmpty(),
            enabled = !isBusy,
            onPaste = { pasted ->
                val digits = codeDigits(pasted, SIGN_IN_CODE_LENGTH)
                if (digits.isNotEmpty()) {
                    change(digits)
                    if (digits.length == SIGN_IN_CODE_LENGTH && !holdsCompleteCode) onVerify()
                }
            },
            onResend = onResend,
        )
        TextButton(onClick = onChangeEmail, enabled = !isBusy, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.design_signIn_changeEmail), style = SessionsType.rowSubtitle, color = brand.accentText)
        }
    }
}

const val SIGN_IN_CODE_LENGTH = 6

/**
 * "Create an account": name and email, then a code to confirm the address.
 * The other half of the email step, for an address with no account.
 */
@Composable
fun SignInCreateAccountStep(
    name: String,
    onNameChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    error: String?,
    nameError: String?,
    isBusy: Boolean,
    onCreate: () -> Unit,
    onSignIn: () -> Unit,
    /** The app's own line under the title (what the account is for); the default says a code confirms it. */
    message: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xl), modifier = Modifier.fillMaxWidth()) {
        SignInHeading(
            stringResource(R.string.design_signIn_createAccount_title),
            AnnotatedString(message ?: stringResource(R.string.design_signIn_createAccount_message)),
        )
        // One form: the two fields close together, the button a step below
        // them, and "Sign in instead" just under it (its 44dp target already
        // gives it room) — not three blocks spread down the sheet.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                SignInNameField(name, onNameChange, isInvalid = nameError != null)
                InlineError(nameError)
                SignInEmailField(email, onEmailChange, isInvalid = error != null, onSubmit = onCreate, autoFocus = false)
                InlineError(error)
            }
            SessionsButton(
                stringResource(R.string.design_signIn_createAccount_button),
                onCreate,
                loading = isBusy,
                enabled = !isBusy,
            )
            SignInFooterAction(stringResource(R.string.design_signIn_createAccount_signInLink), enabled = !isBusy, onClick = onSignIn)
        }
    }
}

/** The name field, drawn like the email field beside it. */
@Composable
private fun SignInNameField(value: String, onValueChange: (String) -> Unit, isInvalid: Boolean) {
    val brand = LocalBrandTheme.current
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(brand.radii.field)
    val border by animateColorAsState(
        when {
            isInvalid -> brand.critical
            focused -> brand.accentText
            else -> brand.surfacePrimaryBorder.copy(alpha = 0.8f)
        },
        tween(SessionsMotion.SWAP_MS),
        label = "sign-in-name-border",
    )
    val label = stringResource(R.string.design_signIn_createAccount_nameLabel)
    LaunchedEffect(Unit) {
        delay(280)
        runCatching { focus.requestFocus() }
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = SessionsType.rowTitle.copy(color = brand.surfacePrimaryText),
        cursorBrush = SolidColor(brand.accentText),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(shape)
                    .background(brand.signInControlFill)
                    .border(if (focused || isInvalid) 1.5.dp else 1.dp, border, shape)
                    .padding(horizontal = Spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Icon(
                    Icons.Outlined.Person,
                    contentDescription = null,
                    tint = if (focused) brand.accentText else brand.surfacePrimaryTextSubdued,
                    modifier = Modifier.size(22.dp),
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            stringResource(R.string.design_signIn_createAccount_namePlaceholder),
                            style = SessionsType.rowTitle,
                            color = brand.surfacePrimaryTextSubdued.copy(alpha = 0.7f),
                        )
                    }
                    inner()
                }
            }
        },
    )
}

/**
 * A new account's passkey, offered on the code step between the boxes and
 * "Create" while the code travels: a [SessionsInviteCard], the same card as
 * the account offer on a guest's confirmation. The code is what creates the
 * account either way, so this is an extra the person can take or leave — no
 * skip, they just type the code (which then waits for "Create",
 * [website.sessions.core.auth.SignInFlow.State.holdsCompleteCode]).
 * Once the passkey is saved the card folds to one checked line; the code
 * boxes below stay live throughout. A failure takes the card's place as the
 * titled problem callout (Try again, and a dismiss that brings the offer
 * back): one card either way, so the boxes never drop under the keyboard.
 */
@Composable
fun SignInSignUpPasskeyCard(
    saved: Boolean,
    isBusy: Boolean,
    problem: SignInProblem?,
    onCreate: () -> Unit,
    onDismissProblem: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val reduceMotion = rememberReduceMotion()
    // The card needs the mark's room while it's offered, so the code boxes
    // clear the keyboard; once it folds to "Passkey saved", the mark returns.
    val hidesMark = LocalSignInHidesMark.current
    DisposableEffect(hidesMark, saved) {
        hidesMark?.value = !saved
        onDispose { hidesMark?.value = false }
    }
    val enter = if (reduceMotion) {
        fadeIn(tween(SessionsMotion.REDUCED_MS))
    } else {
        fadeIn(tween(200, delayMillis = 120)) + expandVertically(tween(260), expandFrom = Alignment.Top)
    }
    val exit = if (reduceMotion) {
        fadeOut(tween(SessionsMotion.REDUCED_MS))
    } else {
        fadeOut(tween(160)) + shrinkVertically(tween(260), shrinkTowards = Alignment.Top)
    }
    Column(Modifier.fillMaxWidth()) {
        AnimatedVisibility(visible = !saved, enter = enter, exit = exit) {
            val tryAgain = stringResource(R.string.design_signIn_problem_tryAgain)
            // The offer and its failure swap in place, crossfading at one size.
            AnimatedContent(
                targetState = problem,
                transitionSpec = {
                    fadeIn(tween(if (reduceMotion) SessionsMotion.REDUCED_MS else 200)) togetherWith
                        fadeOut(tween(if (reduceMotion) SessionsMotion.REDUCED_MS else 120))
                },
                contentKey = { it?.id },
                label = "signUpPasskeyCard",
            ) { shown ->
                if (shown != null) {
                    SignInProblemCallout(
                        problem = shown,
                        actions = { listOf(SignInProblemAction(tryAgain, onCreate)) },
                        onDismiss = onDismissProblem,
                    )
                } else {
                    // One card style with the account offer: the whole card is the press,
                    // its action the strip along its foot (the web's subdued `PasskeyCard`).
                    SessionsInviteCard(
                        heading = stringResource(R.string.design_signIn_signUpPasskey_title),
                        description = stringResource(R.string.design_signIn_signUpPasskey_message),
                        actionLabel = stringResource(R.string.design_signIn_signUpPasskey_button),
                        actionIcon = Icons.Filled.Fingerprint,
                        onAction = onCreate,
                        loading = isBusy,
                    ) {
                        Box(
                            Modifier.size(40.dp).background(brand.accent.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }
        AnimatedVisibility(visible = saved, enter = enter, exit = exit) {
            Row(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(20.dp))
                Text(
                    stringResource(R.string.design_signIn_createPasskey_saved),
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryTextSubdued,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Signed in with a code to an account with no passkey: one offer to add one,
 * holding the hand-off. "Continue" is the expected answer, so it is the
 * quieter twin rather than a link; the model remembers a "no" for a while.
 */
@Composable
fun SignInOfferPasskeyStep(
    error: String?,
    isBusy: Boolean,
    onAdd: () -> Unit,
    onContinue: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xl), modifier = Modifier.fillMaxWidth()) {
        SignInHeading(
            stringResource(R.string.design_signIn_offerPasskey_title),
            AnnotatedString(stringResource(R.string.design_signIn_offerPasskey_message)),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
            InlineError(error)
            SessionsButton(
                stringResource(R.string.design_signIn_offerPasskey_button),
                onAdd,
                loading = isBusy,
                enabled = !isBusy,
                icon = Icons.Filled.Fingerprint,
            )
            SessionsButton(
                stringResource(R.string.design_signIn_offerPasskey_continue),
                onContinue,
                variant = ButtonVariant.Secondary,
                enabled = !isBusy,
            )
        }
    }
}

/** The same wait as the web's `SIGN_IN_RESEND_COOLDOWN_SECONDS`. */
private const val RESEND_COOLDOWN_SECONDS = 30

/** The digits in a typed or pasted string, up to [limit]: a code arrives as "123 456". */
fun codeDigits(raw: String, limit: Int): String =
    raw.filter { it in '0'..'9' }.take(limit)

@Composable
private fun ColumnScope.PasteAndResend(
    showPaste: Boolean,
    enabled: Boolean,
    onPaste: (String) -> Unit,
    onResend: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val clipboard = LocalClipboardManager.current
    var remaining by remember { mutableIntStateOf(RESEND_COOLDOWN_SECONDS) }
    LaunchedEffect(remaining) {
        if (remaining > 0) {
            delay(1_000)
            remaining--
        }
    }
    Row(
        Modifier.align(Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (showPaste) {
            TextButton(
                onClick = { clipboard.getText()?.text?.let(onPaste) },
                enabled = enabled,
            ) {
                Icon(
                    Icons.Filled.ContentPaste,
                    contentDescription = null,
                    tint = brand.accentText,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(Spacing.xs))
                Text(stringResource(R.string.design_signIn_paste), style = SessionsType.rowSubtitle, color = brand.accentText)
            }
        }
        TextButton(
            onClick = {
                remaining = RESEND_COOLDOWN_SECONDS
                onResend()
            },
            enabled = enabled && remaining == 0,
        ) {
            Text(
                if (remaining > 0) {
                    stringResource(R.string.design_signIn_resendIn, remaining)
                } else {
                    stringResource(R.string.design_signIn_resend)
                },
                style = SessionsType.rowSubtitle,
                color = if (remaining > 0) brand.surfacePrimaryTextSubdued else brand.accentText,
            )
        }
    }
}

/**
 * The six-box code entry, the twin of Swift's `SessionsCodeField` and the web's
 * `ConfirmationCodeField` (over `AuthCodeInput`).
 *
 * One real text field sits over the boxes, invisible, rather than one per box.
 * That keeps long-press Paste landing a whole code at once, delete walking back
 * naturally, and TalkBack hearing one field with its value.
 *
 * @param refusals Counts refused codes; each increase shakes the row and buzzes.
 * @param submitsWhenComplete What a whole code does: true runs [onComplete];
 * false holds it for the step's button and lets go of focus instead, so the
 * keyboard drops and what sits under the boxes is in reach (the web's
 * `completion="wait"`).
 */
@Composable
fun SessionsCodeField(
    value: String,
    onValueChange: (String) -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    length: Int = SIGN_IN_CODE_LENGTH,
    isError: Boolean = false,
    refusals: Int = 0,
    enabled: Boolean = true,
    submitsWhenComplete: Boolean = true,
) {
    val reduceMotion = rememberReduceMotion()
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val complete: () -> Unit = {
        if (submitsWhenComplete) {
            onComplete()
        } else {
            keyboard?.hide()
            focusManager.clearFocus()
        }
    }
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val shake = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        delay(280)
        runCatching { focus.requestFocus() }
    }
    LaunchedEffect(refusals) {
        if (refusals == 0) return@LaunchedEffect
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        runCatching { focus.requestFocus() }
        if (!reduceMotion) {
            scope.launch {
                shake.snapTo(0f)
                shake.animateTo(1f, tween(420, easing = LinearEasing))
            }
        }
    }

    val label = stringResource(R.string.design_signIn_code_label)
    BasicTextField(
        value = value,
        onValueChange = { raw ->
            val next = codeDigits(raw, length)
            if (next != value) {
                val completed = next.length == length && value.length < length
                onValueChange(next)
                if (completed) complete()
            }
        },
        // Read-only, not disabled: that would drop focus and take the keyboard
        // down between the last digit and a refusal.
        readOnly = !enabled,
        singleLine = true,
        // Invisible, because the boxes draw the digits; still there to take
        // focus, the keyboard and a long-press Paste.
        textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (value.length == length) complete() else keyboard?.hide() }),
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                // A short damped wobble: "no", without words.
                val travel = shake.value
                translationX = (sin(travel * PI * 6) * 8.dp.toPx() * exp(-travel * 2.0) * (1 - travel)).toFloat()
                alpha = if (enabled) 1f else 0.6f
            }
            .semantics {
                contentDescription = label
                stateDescription = value
            },
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    repeat(length) { index ->
                        CodeBox(
                            digit = value.getOrNull(index),
                            isActive = focused && enabled && index == minOf(value.length, length - 1),
                            isError = isError,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Box(Modifier.matchParentSize().alpha(0f)) { inner() }
            }
        },
    )
}

/** One box: empty, waiting with a caret, filled, or refused. */
@Composable
private fun CodeBox(digit: Char?, isActive: Boolean, isError: Boolean, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val reduceMotion = rememberReduceMotion()
    val shape = RoundedCornerShape(minOf(brand.radii.field, 14.dp))
    val border by animateColorAsState(
        when {
            isError -> brand.critical
            isActive -> brand.accentText
            digit != null -> brand.accentText.copy(alpha = 0.45f)
            else -> brand.surfacePrimaryBorder.copy(alpha = 0.8f)
        },
        tween(SessionsMotion.SWAP_MS),
        label = "code-box-border",
    )
    val lift by animateFloatAsState(
        if (isActive && !reduceMotion) 1.03f else 1f,
        spring(stiffness = Spring.StiffnessMedium),
        label = "code-box-lift",
    )
    Box(
        modifier
            .heightIn(min = 60.dp)
            .scale(lift)
            .clip(shape)
            .background(brand.signInControlFill)
            .border(if (isActive || isError) 1.5.dp else 1.dp, border, shape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = digit,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(tween(SessionsMotion.REDUCED_MS)) togetherWith fadeOut(tween(SessionsMotion.REDUCED_MS))
                } else {
                    (fadeIn(tween(120)) + scaleIn(tween(160), initialScale = 0.7f)) togetherWith fadeOut(tween(80))
                }
            },
            label = "code-box-digit",
        ) { shown ->
            when {
                shown != null -> Text(shown.toString(), style = SessionsType.codeDigit, color = brand.surfacePrimaryText)
                isActive -> Caret()
                else -> Spacer(Modifier.size(2.dp, 26.dp))
            }
        }
    }
}

@Composable
private fun Caret() {
    val brand = LocalBrandTheme.current
    val reduceMotion = rememberReduceMotion()
    val blink = if (reduceMotion) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "code-caret")
        val value by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.15f,
            animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
            label = "code-caret-blink",
        )
        value
    }
    Box(
        Modifier
            .size(2.dp, 26.dp)
            .alpha(blink)
            .clip(RoundedCornerShape(1.dp))
            .background(brand.accentText),
    )
}

/**
 * One step handing over to the next: the new one comes up from the trailing side
 * as the old one leaves, a few points at most. Reduce motion keeps the fade.
 */
@Composable
fun <S> SignInStepTransition(step: S, modifier: Modifier = Modifier, content: @Composable (S) -> Unit) {
    val reduceMotion = rememberReduceMotion()
    AnimatedContent(
        targetState = step,
        modifier = modifier,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(SessionsMotion.REDUCED_MS)) togetherWith fadeOut(tween(SessionsMotion.REDUCED_MS))
            } else {
                (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { 60 }) togetherWith
                    (fadeOut(tween(160)) + slideOutHorizontally(tween(200)) { -60 })
            }
        },
        label = "sign-in-step",
    ) { current -> content(current) }
}

/**
 * A business on the picker. [theme] is the business's own brand, so its default
 * mark is painted in its colours rather than the current theme's: the web's
 * `BusinessAvatar`. Null falls back to the ambient theme.
 */
data class SignInBusinessChoice(
    val id: String,
    val name: String,
    val handle: String?,
    val iconUrl: String? = null,
    val theme: BrandTheme? = null,
    /** A short tag between the name and the handle, e.g. "Sample" for a sample business (the web picker's `Tag`). */
    val tag: String? = null,
)

/** More than a phone screen of rows is where a search earns its place above them. */
private const val PICKER_SEARCH_THRESHOLD = 7

/**
 * "Which business?", shown after signing in with more than one. Sits on the same
 * page as the sign-in it follows: the wash, the mark, a heading, then a card of
 * rows that settle in one after another. A long list gets a search field.
 *
 * @param busyId The row that was chosen and is now opening.
 */
@Composable
fun SessionsBusinessPicker(
    message: String?,
    businesses: List<SignInBusinessChoice>,
    onSelect: (SignInBusinessChoice) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    busyId: String? = null,
    insets: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    var query by remember { mutableStateOf("") }
    val needle = query.trim()
    val filtered = if (needle.isEmpty()) {
        businesses
    } else {
        businesses.filter {
            it.name.contains(needle, ignoreCase = true) || it.handle?.contains(needle, ignoreCase = true) == true
        }
    }
    SignInScaffold(modifier, insets = insets) {
        SignInHeading(title ?: stringResource(R.string.design_picker_title), message?.let(::AnnotatedString))
        if (businesses.size >= PICKER_SEARCH_THRESHOLD) {
            PickerSearchField(query) { query = it }
        }
        if (filtered.isEmpty()) {
            Text(
                stringResource(R.string.design_picker_noMatches),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.padding(vertical = Spacing.xl),
            )
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(brand.radii.cardShape)
                    .background(brand.signInControlFill)
                    .border(0.5.dp, brand.surfacePrimaryBorder.copy(alpha = 0.6f), brand.radii.cardShape),
            ) {
                filtered.forEachIndexed { index, business ->
                    PickerRow(business, index, busyId, onSelect)
                    if (index < filtered.lastIndex) {
                        HorizontalDivider(
                            Modifier.padding(start = Spacing.lg + 52.dp + Spacing.md),
                            color = brand.surfacePrimaryBorder.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
        footer?.invoke()
    }
}

@Composable
private fun PickerRow(
    business: SignInBusinessChoice,
    index: Int,
    busyId: String?,
    onSelect: (SignInBusinessChoice) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val haptics = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val settle = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            delay(minOf(index, 8) * 45L)
            settle.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = settle.value
                translationY = (1 - settle.value) * 10.dp.toPx()
            }
            .clickable(enabled = busyId == null) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(business)
            }
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        // The business's own theme, for its own mark: read inside the avatar
        // only, so the row's text keeps the page's contrast.
        CompositionLocalProvider(LocalBrandTheme provides (business.theme ?: brand)) {
            Avatar(imageUrl = business.iconUrl, initials = initials(business.name), diameter = 52.dp, brandFill = true, rounded = true)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(business.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, maxLines = 2)
            // Between the name and the handle, as on iPhone.
            business.tag?.let { StatusBadge(it, StatusTone.Accent) }
            business.handle?.let {
                Text("@$it", style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1)
            }
        }
        if (busyId == business.id) {
            CircularProgressIndicator(Modifier.size(20.dp), color = brand.surfacePrimaryTextSubdued, strokeWidth = 2.dp)
        } else {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
        }
    }
}

@Composable
private fun PickerSearchField(query: String, onChange: (String) -> Unit) {
    val brand = LocalBrandTheme.current
    val shape = RoundedCornerShape(brand.radii.field)
    val placeholder = stringResource(R.string.design_picker_search)
    BasicTextField(
        value = query,
        onValueChange = onChange,
        singleLine = true,
        textStyle = SessionsType.rowTitle.copy(color = brand.surfacePrimaryText),
        cursorBrush = SolidColor(brand.accentText),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .background(brand.signInControlFill)
                    .border(1.dp, brand.surfacePrimaryBorder.copy(alpha = 0.8f), shape)
                    .padding(horizontal = Spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(placeholder, style = SessionsType.rowTitle, color = brand.surfacePrimaryTextSubdued.copy(alpha = 0.7f))
                    }
                    inner()
                }
            }
        },
    )
}
