package com.pradeep.auralis.ui.component

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import com.pradeep.auralis.ui.screens.NavTransitions
import com.pradeep.auralis.utils.UiQuiet
import kotlinx.coroutines.flow.collectLatest

/**
 * The main tabs stay composed once they have been shown, so switching between them only moves and
 * fades screens that are already laid out. Building a whole screen inside one frame is what made
 * tab changes stutter.
 *
 * Navigation still works through the nav graph: each tab's destination is an empty [MainTabSlot]
 * that reports where the transition has got to, and [MainTabsHost] places the real screen there.
 */
@Stable
class MainTab(val route: String?) {
    internal val slots = mutableStateListOf<TabSlot>()

    /** False while the tab is kept ready but isn't on screen. */
    val isVisible: Boolean
        get() = route == null || slots.isNotEmpty()
}

@Stable
internal class TabSlot(val alpha: State<Float>) {
    var x by mutableFloatStateOf(0f)
}

@Stable
class MainTabsState(routes: List<String>) {
    val tabs = routes.map { MainTab(it) }
    internal var hostCoordinates: LayoutCoordinates? = null

    fun tab(route: String) = tabs.first { it.route == route }
}

@Composable
fun rememberMainTabsState(routes: List<String>) = remember { MainTabsState(routes) }

/** The tab a composable belongs to. Screens outside the tabs always count as visible. */
val LocalMainTab = staticCompositionLocalOf { MainTab(route = null) }

/** Stands in for [tab] in the nav graph. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AnimatedContentScope.MainTabSlot(
    state: MainTabsState,
    tab: MainTab,
) {
    val alpha =
        transition.animateFloat(
            transitionSpec = {
                if (targetState == EnterExitState.Visible) NavTransitions.fadeInSpec else NavTransitions.fadeOutSpec
            },
            label = "tabAlpha",
        ) { if (it == EnterExitState.Visible) 1f else 0f }
    val slot = remember { TabSlot(alpha) }

    DisposableEffect(slot) {
        tab.slots += slot
        onDispose { tab.slots -= slot }
    }

    Spacer(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val host = state.hostCoordinates?.takeIf { it.isAttached } ?: return@onGloballyPositioned
                slot.x = host.localPositionOf(coordinates).x
            }
    )
}

@Composable
fun MainTabsHost(
    state: MainTabsState,
    modifier: Modifier = Modifier,
    content: @Composable (route: String) -> Unit,
) {
    val prepared = remember { mutableStateListOf<MainTab>() }

    // Get the other tabs ready one by one, while nobody is touching the screen.
    LaunchedEffect(state) {
        UiQuiet.awaitQuiet(WARM_UP_QUIET_MS)
        state.tabs.forEach { tab ->
            if (tab !in prepared) {
                UiQuiet.awaitQuiet()
                prepared += tab
            }
        }
    }

    Box(modifier.onPlaced { state.hostCoordinates = it }) {
        state.tabs.forEach { tab ->
            key(tab) {
                TabHolder(tab, isPrepared = { tab in prepared }, onShown = { if (tab !in prepared) prepared += tab }) {
                    content(tab.route!!)
                }
            }
        }
    }
}

@Composable
private fun TabHolder(
    tab: MainTab,
    isPrepared: () -> Boolean,
    onShown: () -> Unit,
    content: @Composable () -> Unit,
) {
    // Only this flag is read here, so showing or hiding a tab doesn't recompose it.
    val composed by remember { androidx.compose.runtime.derivedStateOf { tab.isVisible || isPrepared() } }
    if (!composed) return

    val focusManager = LocalFocusManager.current
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(tab) {
        snapshotFlow { tab.isVisible }.collect { visible ->
            if (visible) onShown() else if (hasFocus) focusManager.clearFocus()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onFocusChanged { hasFocus = it.hasFocus }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    // A hidden tab stays measured but isn't placed: it isn't drawn and takes no touches.
                    if (tab.isVisible) {
                        placeable.placeWithLayer(0, 0) {
                            val slot = tab.slots.lastOrNull()
                            alpha = slot?.alpha?.value ?: 0f
                            translationX = slot?.x ?: 0f
                        }
                    }
                }
            }
    ) {
        CompositionLocalProvider(LocalMainTab provides tab, content = content)
    }
}

/** Runs [block] each time the current tab comes on screen, or once for a screen outside the tabs. */
@Composable
fun OnTabShownEffect(block: suspend () -> Unit) {
    val tab = LocalMainTab.current
    val currentBlock by rememberUpdatedState(block)
    LaunchedEffect(tab) {
        snapshotFlow { tab.isVisible }.collectLatest { if (it) currentBlock() }
    }
}

/** Like [androidx.activity.compose.BackHandler], but leaves the back button alone while the tab is hidden. */
@Composable
fun TabBackHandler(onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(enabled = LocalMainTab.current.isVisible, onBack = onBack)
}

/** Runs [scrollToTop] when the current screen's tab is tapped again. */
@Composable
fun ScrollToTopEffect(
    navController: NavController,
    scrollToTop: suspend () -> Unit,
) {
    val tab = LocalMainTab.current
    val currentScrollToTop by rememberUpdatedState(scrollToTop)
    LaunchedEffect(navController, tab) {
        navController.currentBackStackEntryFlow.collectLatest { entry ->
            if (tab.route != null && entry.destination.route != tab.route) return@collectLatest
            if (!entry.lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) return@collectLatest
            val handle = entry.savedStateHandle
            handle.getStateFlow(SCROLL_TO_TOP, false).collect { requested ->
                if (requested) {
                    currentScrollToTop()
                    handle[SCROLL_TO_TOP] = false
                }
            }
        }
    }
}

private const val SCROLL_TO_TOP = "scrollToTop"
private const val WARM_UP_QUIET_MS = 1_800L
