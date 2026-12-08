package website.sessions.buyer.ui.challenges

import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.util.rethrowIfCancellation
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.model.Id
import website.sessions.buyer.data.ChallengeViewerRegistration
import website.sessions.buyer.data.ChallengesRepository
import website.sessions.buyer.ui.rememberViewModel
import java.time.Instant
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random
import website.sessions.core.vocabulary.vocabularyText

/**
 * The finish-line moment, on the web's terms: a member whose registration has
 * `celebrationPending` sees it the first time they open the business's app
 * after finishing — the newest finish first, one at a time — and it is
 * stamped seen (`acknowledgeChallengeCelebration`) the moment it opens, so no
 * reopen or other device replays it.
 */
class ChallengeCelebrationViewModel(private val challenges: ChallengesRepository) : ViewModel() {

    private val _current = MutableStateFlow<ChallengeViewerRegistration?>(null)
    val current: StateFlow<ChallengeViewerRegistration?> = _current.asStateFlow()

    private val _sharing = MutableStateFlow(false)
    val sharing: StateFlow<Boolean> = _sharing.asStateFlow()

    private val _shareFailed = MutableStateFlow(false)
    val shareFailed: StateFlow<Boolean> = _shareFailed.asStateFlow()

    private var pending: List<ChallengeViewerRegistration> = emptyList()

    /** Registrations already handled this session — never re-open one. */
    private val handled = mutableSetOf<Id>()

    /** Re-reads the viewer's registrations for [handle] and opens the next owed moment. */
    fun refresh(handle: String) {
        viewModelScope.launch {
            val registrations = runCatching { challenges.viewerRegistrations() }.getOrNull() ?: return@launch
            pending = registrations.filter { it.celebrationPending && (it.businessHandle == null || it.businessHandle == handle) }
            openNext()
        }
    }

    fun dismiss() {
        _current.value = null
        _shareFailed.value = false
        openNext()
    }

    fun share(present: (String) -> Unit) {
        val current = _current.value ?: return
        if (_sharing.value) return
        viewModelScope.launch {
            _sharing.value = true
            _shareFailed.value = false
            try {
                present(challenges.createAchievementShare(current.id))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _shareFailed.value = true
            } finally {
                _sharing.value = false
            }
        }
    }

    private fun openNext() {
        if (_current.value != null) return
        val next = pending
            .filter { it.id !in handled }
            .maxByOrNull { it.completedAt ?: Instant.EPOCH } ?: return
        handled += next.id
        _current.value = next
        // Fire-and-forget: a failed acknowledgement only means the moment may
        // replay on another visit, which beats blocking it on the network.
        viewModelScope.launch { runCatching { challenges.acknowledgeCelebration(next.id) } }
    }
}

/**
 * Mounts the celebration over the app — the web mounts it on every page of a
 * business's frame. Refreshes on sign-in and business change.
 */
@Composable
fun ChallengeCelebrationHost() {
    val container = Deps.current
    val session = container.session
    val phase by session.phase.collectAsState()
    val handle = LocalBusiness.current.requireHandle
    val vm = rememberViewModel { ChallengeCelebrationViewModel(container.challenges) }
    val current by vm.current.collectAsState()
    val sharing by vm.sharing.collectAsState()
    val shareFailed by vm.shareFailed.collectAsState()
    val context = LocalContext.current
    val signedIn = phase is AppPhase.SignedIn

    LaunchedEffect(signedIn, handle) {
        if (signedIn) vm.refresh(handle)
    }

    current?.let { registration ->
        ChallengeCelebrationDialog(
            registration = registration,
            sharing = sharing,
            shareFailed = shareFailed,
            onDone = { vm.dismiss() },
            onShare = { vm.share { url -> shareAchievementLink(context, url) } },
        )
    }
}

@Composable
private fun ChallengeCelebrationDialog(
    registration: ChallengeViewerRegistration,
    sharing: Boolean,
    shareFailed: Boolean,
    onDone: () -> Unit,
    onShare: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val appearance = ChallengeAppearance.of(registration.colors)
    val won = registration.entry?.won == true
    val rank = registration.entry?.rank
    val material = appearance.finish(won)
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val detail = buildString {
        append(
            vocabularyText().challengeCelebrationDetail(registration.challengeName, registration.goal),
        )
        if (rank != null && rank != 1) {
            append(' ')
            append(stringResource(R.string.challenges_celebration_rank_sentence, rank))
        }
    }

    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (!reduceMotion) {
                ConfettiBurst(listOf(material.base, material.secondary, Color.White, material.base.copy(alpha = 0.7f)))
            }
            Column(
                modifier = Modifier
                    .padding(Spacing.xl)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .clip(brand.radii.cardShape)
                    .background(brand.surfacePrimaryBackground)
                    .border(BorderStroke(1.dp, material.base.copy(alpha = 0.5f)), brand.radii.cardShape)
                    .padding(Spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                ChallengeMedallion(material, rank, size = 96.dp)
                Text(
                    stringResource(
                        if (won) R.string.challenges_celebration_heading_first else R.string.challenges_celebration_heading,
                    ),
                    style = SessionsType.pageTitle,
                    color = brand.surfacePrimaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    detail,
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryTextSubdued,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    SessionsButton(
                        text = stringResource(R.string.challenges_celebration_done),
                        onClick = onDone,
                        variant = ButtonVariant.Secondary,
                        modifier = Modifier.weight(1f),
                    )
                    SessionsButton(
                        text = stringResource(R.string.challenges_share),
                        onClick = onShare,
                        loading = sharing,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (shareFailed) {
                    Text(
                        stringResource(R.string.challenges_share_error),
                        style = SessionsType.caption,
                        color = brand.critical,
                    )
                }
            }
        }
    }
}

private class ConfettiPiece(
    val fromLeft: Boolean,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    val rotation: Float,
    val spin: Float,
)

private const val CONFETTI_DURATION_MS = 2800L

/**
 * A brief confetti burst from the bottom corners — the web's hand-rolled
 * canvas burst: ~140 pieces, gravity and drag, gone in under three seconds.
 */
@Composable
private fun ConfettiBurst(colors: List<Color>) {
    val pieces = remember {
        List(140) { index ->
            ConfettiPiece(
                fromLeft = index % 2 == 0,
                vx = 2 + Random.nextFloat() * 5,
                vy = -(9 + Random.nextFloat() * 7),
                size = 4 + Random.nextFloat() * 5,
                color = colors[index % colors.size],
                rotation = Random.nextFloat() * PI.toFloat(),
                spin = (Random.nextFloat() - 0.5f) * 0.3f,
            )
        }
    }
    val elapsed = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (elapsed.longValue <= CONFETTI_DURATION_MS) {
            elapsed.longValue = withFrameMillis { it } - start
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val ms = elapsed.longValue
        if (ms > CONFETTI_DURATION_MS) return@Canvas
        // The web steps its physics once per 60 Hz frame, in CSS pixels.
        val frames = ms / 1000f * 60f
        val drag = 0.99f.pow(frames)
        val fade = min(1f, 2f * (1f - ms.toFloat() / CONFETTI_DURATION_MS))
        val scale = density
        for (piece in pieces) {
            val direction = if (piece.fromLeft) 1f else -1f
            val x = (if (piece.fromLeft) 0.12f else 0.88f) * size.width +
                direction * piece.vx * (1 - drag) / 0.01f * scale
            val y = 0.85f * size.height + (piece.vy * frames + 0.125f * frames * (frames + 1)) * scale
            val w = piece.size * scale
            rotate(
                degrees = Math.toDegrees((piece.rotation + piece.spin * frames).toDouble()).toFloat(),
                pivot = Offset(x, y),
            ) {
                drawRect(
                    color = piece.color,
                    topLeft = Offset(x - w / 2, y - w * 0.3f),
                    size = Size(w, w * 0.6f),
                    alpha = fade,
                )
            }
        }
    }
}
