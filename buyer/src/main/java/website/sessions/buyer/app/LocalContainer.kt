package website.sessions.buyer.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/** Reach the dependency graph from anywhere in the Compose tree. */
val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer not provided")
}

object Deps {
    val current: AppContainer
        @Composable @ReadOnlyComposable get() = LocalAppContainer.current
}
