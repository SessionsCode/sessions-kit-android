package website.sessions.buyer.ui.leagues

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.Toast
import website.sessions.core.util.UiText
import website.sessions.buyer.data.FixtureAnswer

/*
 * Feedback for the league screens: what an action did, reported through the
 * app's shared toast.
 */

/**
 * What an action did, as a string resource and its arguments — the view
 * model has no `Context` — or the server's own [message] when it failed.
 */
data class LeaguesFeedback(
    @StringRes val res: Int = 0,
    val args: List<String> = emptyList(),
    /** Appended as the last argument, as its own localized label. */
    val answerArg: FixtureAnswer? = null,
    /** The server's message (or a localized fallback) when the action failed. */
    val message: UiText? = null,
    val isError: Boolean = false,
    val id: Long = System.nanoTime(),
) {
    companion object {
        fun error(message: UiText) = LeaguesFeedback(message = message, isError = true)
    }
}

@StringRes
internal fun FixtureAnswer.labelRes(): Int = when (this) {
    FixtureAnswer.Playing -> website.sessions.buyer.R.string.leagues_answer_playing
    FixtureAnswer.NotPlaying -> website.sessions.buyer.R.string.leagues_answer_not_playing
    FixtureAnswer.Unsure -> website.sessions.buyer.R.string.leagues_answer_unsure
}

/**
 * Reports [feedback] through the app's shared toast ([LocalToastCenter]) —
 * critical for a failure — then clears it from the view model.
 */
@Composable
fun LeaguesToastHost(feedback: LeaguesFeedback?, onDismiss: () -> Unit, @Suppress("UNUSED_PARAMETER") modifier: Modifier = Modifier) {
    val toasts = LocalToastCenter.current
    val context = LocalContext.current
    val text = feedback?.let { f ->
        f.message?.resolve() ?: run {
            val args = f.args + listOfNotNull(f.answerArg?.let { context.getString(it.labelRes()) })
            context.getString(f.res, *args.toTypedArray())
        }
    }
    LaunchedEffect(feedback?.id) {
        if (feedback != null && text != null) {
            toasts.show(text, tone = if (feedback.isError) Toast.Tone.Critical else Toast.Tone.Positive)
            onDismiss()
        }
    }
}
