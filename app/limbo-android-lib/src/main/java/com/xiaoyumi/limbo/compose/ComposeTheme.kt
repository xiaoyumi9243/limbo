@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.xiaoyumi.limbo.compose

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.xiaoyumi.limbo.main.LimboSettingsManager

/**
 * The one place that resolves the app palette, shared by every Compose surface:
 * the root NavHost, the dialogs that live in their own window, the file picker,
 * the SDL toolbar and its popups. The View based screens follow the same
 * preferences through AppCompat's night mode and Material's dynamic colors.
 *
 * Every input of the palette is a Compose state (theme mode, dynamic colour and
 * the system night flag), so changing any of them recomposes every Compose
 * surface immediately instead of waiting for the activity to be recreated.
 */
object LimboThemeState {
    /** Mirrors the stored preference and drives recomposition when it is toggled. */
    var dynamicColor by mutableStateOf(true)
        private set

    /** "system" / "light" / "dark" mirrored as state. */
    var themeMode by mutableStateOf("system")
        private set

    /** Latest value of the system night mode, kept fresh from onConfigurationChanged. */
    var systemDark by mutableStateOf(false)
        private set

    fun sync(context: Context) {
        dynamicColor = LimboSettingsManager.isDynamicColorEnabled(context)
        themeMode = LimboSettingsManager.getThemeMode(context)
        systemDark = readSystemDark(context)
    }

    fun apply(context: Context, enabled: Boolean) {
        LimboSettingsManager.setDynamicColorEnabled(context, enabled)
        dynamicColor = enabled
    }

    /** Called before AppCompat is notified; the state flip applies the theme at once. */
    fun applyThemeMode(context: Context, mode: String) {
        LimboSettingsManager.setThemeMode(context, mode)
        themeMode = mode
    }

    fun onConfigurationChanged(context: Context) {
        systemDark = readSystemDark(context)
    }

    private fun readSystemDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
}

/** Light/dark resolved from state so reading it inside composition subscribes to changes. */
fun limboDark(context: Context): Boolean = when (LimboThemeState.themeMode) {
    "light" -> false
    "dark" -> true
    else -> LimboThemeState.systemDark
}

/**
 * Dynamic colour requires Android 12; below that, or when the user turns it off,
 * the built-in Limbo palette is used instead.
 */
fun limboColorScheme(context: Context, dark: Boolean = limboDark(context)): ColorScheme {
    val dynamic = LimboThemeState.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    if (dynamic)
        return if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    return if (dark) darkColorScheme() else lightColorScheme()
}

/** Wraps Compose content in the shared Material theme, motion scheme included. */
@Composable
fun LimboTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    // Reading the mode here keeps a toggled theme/dynamic preference recomposing
    // without re-attaching any ComposeView.
    val dark = limboDark(context)
    MaterialTheme(
        colorScheme = limboColorScheme(context, dark),
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}