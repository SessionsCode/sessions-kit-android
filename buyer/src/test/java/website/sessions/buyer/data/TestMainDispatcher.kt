package website.sessions.buyer.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.setMain
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext

/**
 * The test JVM's one `Dispatchers.Main`: set once, the first time a test asks for it, and never
 * swapped or reset. Each test points it at a dispatcher of its own with [use] and lets go with
 * [release], much as an app's main looper outlives every screen on it.
 *
 * Calling `Dispatchers.setMain` and `resetMain` around each test instead is a race. Work a test
 * started can outlive it: a cancelled `viewModelScope` coroutine still resumes once more to
 * finish, the checkout's re-price waits out its 300ms, and a place hold sent from a scope that
 * deliberately outlives the screen lands after the buyer left. When one of those reaches
 * `Dispatchers.Main` from another thread while `setMain` or `resetMain` is swapping it,
 * kotlinx-coroutines-test throws "Dispatchers.Main is used concurrently with setting it" into
 * whichever side loses, failing a test that did nothing wrong. After a reset, it reaches the
 * missing Android main looper instead. Swapping a field of our own has no such check, and work
 * that arrives between tests runs on an idle thread kept for it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object TestMainDispatcher : CoroutineDispatcher() {
    private val idle = Executors.newSingleThreadExecutor { Thread(it, "test-main-idle").apply { isDaemon = true } }
        .asCoroutineDispatcher()

    @Volatile private var target: CoroutineDispatcher = idle

    init {
        Dispatchers.setMain(this)
    }

    /** Runs main-thread work on [dispatcher] until [release]. */
    fun use(dispatcher: CoroutineDispatcher) {
        target = dispatcher
    }

    /** Sends main-thread work to the idle thread, for whatever lands after the test. */
    fun release() {
        target = idle
    }

    override fun isDispatchNeeded(context: CoroutineContext): Boolean = target.isDispatchNeeded(context)

    override fun dispatch(context: CoroutineContext, block: Runnable) = target.dispatch(context, block)
}
