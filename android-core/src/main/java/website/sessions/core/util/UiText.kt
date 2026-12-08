package website.sessions.core.util

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import website.sessions.core.design.sessionsUserMessage

/**
 * Copy a ViewModel hands to the UI without holding a `Context`: either text
 * that is already user-facing (the server's own message) or a string
 * resource the UI resolves in the person's language.
 */
sealed interface UiText {
    data class Raw(val value: String) : UiText

    class Res(@StringRes val id: Int, vararg val args: Any) : UiText

    @Composable
    fun resolve(): String = when (this) {
        is Raw -> value
        is Res -> stringResource(id, *args)
    }
}

/**
 * The server's user-facing message for this error (GraphQL `errors[0]`), or
 * [fallback] — never the exception's own technical text.
 */
fun Throwable.toUiText(@StringRes fallback: Int): UiText =
    sessionsUserMessage()?.let { UiText.Raw(it) } ?: UiText.Res(fallback)

/** A server message when there is one, else [fallback]. */
fun String?.orUiText(@StringRes fallback: Int): UiText =
    this?.takeIf { it.isNotBlank() }?.let { UiText.Raw(it) } ?: UiText.Res(fallback)
