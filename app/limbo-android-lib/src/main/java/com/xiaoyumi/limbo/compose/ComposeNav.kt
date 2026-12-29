package com.xiaoyumi.limbo.compose

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.ComposeView
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.composable
import com.xiaoyumi.limbo.main.LimboActivity

/**
 * The root navigation graph. Home and Settings are real destinations of one
 * NavHost, so the system back key pops Settings -> Home instead of tearing the
 * task down. The editor (a separate legacy screen) is not part of the graph yet;
 * it will be migrated to its own destination later.
 */
@Composable
private fun LimboRootNavHost(activity: LimboActivity, navController: NavHostController) {
    // Pages slide sideways: the first part of the travel is quick, the rest
    // decelerates into place, which reads as "thrown in, then settles".
    val slide = tween<IntOffset>(durationMillis = 360, easing = FastOutSlowInEasing)

    // Forward: the new page comes from the right, the old one slides left.
    val enterForward: EnterTransition = slideInHorizontally(slide) { it }
    val exitForward: ExitTransition = slideOutHorizontally(slide) { -it / 3 }
    // Back: mirrored, so popping a page feels like returning.
    val enterBack: EnterTransition = slideInHorizontally(slide) { -it / 3 }
    val exitBack: ExitTransition = slideOutHorizontally(slide) { it }

    NavHost(
        navController = navController,
        startDestination = LimboActivity.ROUTE_HOME,
        enterTransition = { enterForward },
        exitTransition = { exitForward },
        popEnterTransition = { enterBack },
        popExitTransition = { exitBack }
    ) {
        composable(LimboActivity.ROUTE_HOME) {
            LimboHomeScreen(activity)
        }
        composable(LimboActivity.ROUTE_SETTINGS) {
            SettingsScreen(activity)
        }
        composable(LimboActivity.ROUTE_SETTINGS_APPEARANCE) {
            AppearanceSettingsScreen(activity)
        }
        composable(LimboActivity.ROUTE_SETTINGS_SCREEN) {
            ScreenSettingsScreen(activity)
        }
        composable(LimboActivity.ROUTE_SETTINGS_QEMU) {
            QemuSettingsScreen(activity)
        }
        composable(LimboActivity.ROUTE_SETTINGS_ABOUT) {
            AboutScreen(activity)
        }
        composable(LimboActivity.ROUTE_EDITOR) {
            EditorScreen(activity)
        }
    }
}

fun attachLimboRoot(view: ComposeView, activity: LimboActivity) {
    view.setContent {
        val navController = rememberNavController()
        SideEffect { activity.bindRootNavController(navController) }
        // Keep the Activity flags in sync with the graph: whoever pops the stack
        // (back key, top bar arrow, code) the settings flag cannot get stale.
        val entry by navController.currentBackStackEntryAsState()
        LaunchedEffect(entry) {
            activity.onRootRouteChanged(entry?.destination?.route)
        }
        DisposableEffect(navController) {
            onDispose { activity.unbindRootNavController(navController) }
        }
        LimboTheme {
            LimboRootNavHost(activity, navController)
        }
    }
}
