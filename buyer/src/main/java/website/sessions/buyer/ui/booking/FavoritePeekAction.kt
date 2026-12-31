package website.sessions.buyer.ui.booking

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HeartBroken
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.PeekAction
import website.sessions.core.design.Toast
import website.sessions.core.model.Id

/** Whose heart a peek's favourite action flips. */
sealed interface FavoriteTarget {
    val id: Id
    data class Business(override val id: Id) : FavoriteTarget
    data class Instructor(override val id: Id) : FavoriteTarget
}

/**
 * A peek's heart ([website.sessions.core.design.Peekable]'s actions): "Add to favorites", or
 * "Remove from favorites" once they are one, making the same change the page's heart makes
 * ([FavoriteBusinessButton], [FavoriteInstructorButton]) — signing the viewer in first, with the
 * same toasts. iPhone's `FavoriteMenuButton`.
 */
@Composable
fun rememberFavoritePeekAction(target: FavoriteTarget, name: String): PeekAction {
    val container = Deps.current
    val repo = container.bookingManagement
    val phase by container.session.phase.collectAsState()
    val signedIn = phase is AppPhase.SignedIn
    val ids by when (target) {
        is FavoriteTarget.Business -> FavoriteBusinesses.ids
        is FavoriteTarget.Instructor -> FavoriteInstructors.ids
    }.collectAsState()
    val on = target.id in ids.orEmpty()
    val toasts = LocalToastCenter.current
    val scope = rememberCoroutineScope()
    val added = stringResource(R.string.favorites_added, name)
    val removed = stringResource(R.string.favorites_removed, name)
    val generic = stringResource(R.string.manage_error_generic)
    LaunchedEffect(signedIn, target) {
        if (!signedIn) return@LaunchedEffect
        when (target) {
            is FavoriteTarget.Business -> FavoriteBusinesses.load(repo)
            is FavoriteTarget.Instructor -> FavoriteInstructors.load(repo)
        }
    }
    suspend fun load() = when (target) {
        is FavoriteTarget.Business -> FavoriteBusinesses.load(repo, force = true)
        is FavoriteTarget.Instructor -> FavoriteInstructors.load(repo, force = true)
    }
    val toggle: () -> Unit = {
        scope.launch {
            val (adding, error) = when (target) {
                is FavoriteTarget.Business -> FavoriteBusinesses.toggle(repo, target.id)
                is FavoriteTarget.Instructor -> FavoriteInstructors.toggle(repo, target.id)
            }
            if (error != null) toasts.show(error.ifBlank { generic }, tone = Toast.Tone.Critical) else toasts.show(if (adding) added else removed)
        }
    }
    val label = stringResource(if (on) R.string.favorites_remove else R.string.favorites_add)
    return PeekAction(label, if (on) Icons.Outlined.HeartBroken else Icons.Outlined.FavoriteBorder) {
        if (signedIn) {
            toggle()
        } else {
            container.session.requestSignIn(SignInIntent.Browse) {
                scope.launch {
                    load()
                    val current = when (target) {
                        is FavoriteTarget.Business -> FavoriteBusinesses.ids.value
                        is FavoriteTarget.Instructor -> FavoriteInstructors.ids.value
                    }
                    // Already a favourite (from another device): leave it on.
                    if (target.id !in current.orEmpty()) toggle()
                }
            }
        }
    }
}
