@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.xiaoyumi.limbo.compose

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.limbo.emu.lib.R
import com.xiaoyumi.limbo.main.Config
import com.xiaoyumi.limbo.main.LimboActivity
import com.xiaoyumi.limbo.main.LimboSettingsManager
import com.xiaoyumi.limbo.toast.ToastUtils
import androidx.compose.material3.AlertDialog

/**
 * Settings is an index of three sections, each opened as its own destination in
 * the root NavHost, so the system back key walks back one level at a time:
 * index -> section -> home.
 */
@Composable
internal fun SettingsScreen(activity: LimboActivity) {
    SettingsPage(
        title = stringResource(R.string.settings_title),
        onBack = { activity.composeCloseSettings() }
    ) {
        item {
            SettingsCategoryRow(
                R.drawable.ic_ui,
                stringResource(R.string.settings_category_appearance),
                stringResource(R.string.settings_appearance_summary)
            ) { activity.composeOpenSettingsPage(LimboActivity.ROUTE_SETTINGS_APPEARANCE) }
        }
        item {
            SettingsCategoryRow(
                R.drawable.ic_screen,
                stringResource(R.string.settings_category_screen),
                stringResource(R.string.settings_screen_summary)
            ) { activity.composeOpenSettingsPage(LimboActivity.ROUTE_SETTINGS_SCREEN) }
        }
        item {
            SettingsCategoryRow(
                R.drawable.ic_qemu,
                stringResource(R.string.settings_category_qemu),
                stringResource(R.string.settings_qemu_summary)
            ) { activity.composeOpenSettingsPage(LimboActivity.ROUTE_SETTINGS_QEMU) }
        }
        item {
            SettingsCategoryRow(
                R.drawable.ic_limbo,
                stringResource(R.string.settings_category_about),
                stringResource(R.string.settings_about_summary)
            ) { activity.composeOpenSettingsPage(LimboActivity.ROUTE_SETTINGS_ABOUT) }
        }
    }
}

private const val ABOUT_PROJECT_URL = "https://github.com/xiaoyumi9243/limbo"
private const val ABOUT_UPSTREAM_URL = "https://github.com/limboemu/limbo"

/** About page: app icon, short introduction and the two source code links. */
@Composable
internal fun AboutScreen(activity: LimboActivity) {
    val versionName = remember {
        try {
            activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: ""
        } catch (t: Throwable) {
            ""
        }
    }
    SettingsPage(
        title = stringResource(R.string.about_title),
        onBack = { activity.composePopSettings() }
    ) {
        item {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.drawable.limbo),
                    contentDescription = stringResource(R.string.about_app_name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(96.dp).clip(RoundedCornerShape(24.dp))
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.about_app_name),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (versionName.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.about_version, versionName),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.about_description),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { CategoryTitle(stringResource(R.string.about_links_title)) }
        item {
            AboutLinkRow(
                title = stringResource(R.string.about_project_title),
                summary = stringResource(R.string.about_project_summary),
                url = ABOUT_PROJECT_URL
            ) { openAboutLink(activity, ABOUT_PROJECT_URL) }
        }
        item {
            AboutLinkRow(
                title = stringResource(R.string.about_upstream_title),
                summary = stringResource(R.string.about_upstream_summary),
                url = ABOUT_UPSTREAM_URL
            ) { openAboutLink(activity, ABOUT_UPSTREAM_URL) }
        }
    }
}

@Composable
private fun AboutLinkRow(title: String, summary: String, url: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple()
            ) { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface)
            Text(summary, fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(url, fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun openAboutLink(activity: LimboActivity, url: String) {
    try {
        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (t: Throwable) {
        try {
            ToastUtils.toastShort(activity, activity.getString(R.string.about_open_failed))
        } catch (_: Throwable) {
        }
    }
}

@Composable
internal fun AppearanceSettingsScreen(activity: LimboActivity) {
    val prefs = rememberPrefs(activity)
    SettingsPage(
        title = stringResource(R.string.settings_category_appearance),
        onBack = { activity.composePopSettings() }
    ) {
        item {
            val languageLabels = listOf(
                stringResource(R.string.settings_language_system),
                stringResource(R.string.settings_language_zh),
                stringResource(R.string.settings_language_en)
            )
            val languageValues = listOf("system", "zh", "en")
            ValueRow(
                stringResource(R.string.settings_language),
                stringResource(R.string.settings_language_summary),
                languageLabels.getOrElse(
                    languageValues.indexOf(prefs.str("appLanguage", "system"))
                ) { languageLabels.first() },
                languageLabels
            ) { label ->
                val index = languageLabels.indexOf(label)
                if (index >= 0) activity.composeSetLanguage(languageValues[index])
            }
            val themeLabels = listOf(
                stringResource(R.string.settings_theme_system),
                stringResource(R.string.settings_theme_light),
                stringResource(R.string.settings_theme_dark)
            )
            val themeValues = listOf("system", "light", "dark")
            ValueRow(
                stringResource(R.string.settings_theme),
                stringResource(R.string.settings_theme_summary),
                themeLabels.getOrElse(
                    themeValues.indexOf(prefs.str("appThemeMode", "system"))
                ) { themeLabels.first() },
                themeLabels
            ) { label ->
                val index = themeLabels.indexOf(label)
                if (index >= 0) {
                    // Update the reactive prefs map too, otherwise the row keeps
                    // showing the old label until the page is rebuilt.
                    prefs.put("appThemeMode", themeValues[index])
                    activity.composeSetThemeMode(themeValues[index])
                }
            }
            if (LimboSettingsManager.isDynamicColorAvailable()) {
                SwitchRow(
                    stringResource(R.string.settings_dynamic_color),
                    stringResource(R.string.settings_dynamic_color_summary),
                    prefs.bool("dynamicColor", true)
                ) { enabled ->
                    prefs.put("dynamicColor", enabled)
                    activity.composeSetDynamicColor(enabled)
                }
            }
        }
    }
}

@Composable
internal fun ScreenSettingsScreen(activity: LimboActivity) {
    val prefs = rememberPrefs(activity)
    SettingsPage(
        title = stringResource(R.string.settings_category_screen),
        onBack = { activity.composePopSettings() }
    ) {
        item {
            ValueRow(
                stringResource(R.string.orientation),
                stringResource(R.string.orientation),
                labelOf(activity, R.array.orientationLabels, R.array.orientationValues,
                    prefs.str("orientationPref", "0")),
                stringArrayResource(R.array.orientationLabels).toList()
            ) { label ->
                val values = activity.resources.getStringArray(R.array.orientationValues)
                val index = activity.resources.getStringArray(R.array.orientationLabels).indexOf(label)
                prefs.put("orientationPref", values.getOrElse(index) { values[0] })
            }
            SwitchRow(
                stringResource(R.string.AlwaysToolbar),
                stringResource(R.string.AlwaysShowToolbar),
                prefs.bool("AlwaysShowMenuToolbar", false)
            ) { prefs.put("AlwaysShowMenuToolbar", it) }
            SwitchRow(
                stringResource(R.string.fullscreen),
                stringResource(R.string.show_fullscreen_summary),
                prefs.bool("ShowFullscreen", true)
            ) { prefs.put("ShowFullscreen", it) }
            ValueRow(
                stringResource(R.string.KeyMapperLayout),
                stringResource(R.string.KeyMapperButtonLayout),
                labelOf(activity, R.array.keyMapperLabels, R.array.keyMapperValues,
                    prefs.str("keyMapperSize", "3")),
                stringArrayResource(R.array.keyMapperLabels).toList()
            ) { label ->
                val values = activity.resources.getStringArray(R.array.keyMapperValues)
                val index = activity.resources.getStringArray(R.array.keyMapperLabels).indexOf(label)
                prefs.put("keyMapperSize", values.getOrElse(index) { values[0] })
            }
            SwitchRow(
                stringResource(R.string.PreventMouseOutOfBounds),
                stringResource(R.string.PreventMouseDescr),
                prefs.bool("preventMouseOutOfBounds", false)
            ) { prefs.put("preventMouseOutOfBounds", it) }
            ValueRow(
                stringResource(R.string.keyPressDelay),
                stringResource(R.string.keyPressDelaySummary),
                labelOf(activity, R.array.keyPressDelayLabels, R.array.keyPressDelayValues,
                    prefs.str("keyPressDelay", "100")),
                stringArrayResource(R.array.keyPressDelayLabels).toList()
            ) { label ->
                val values = activity.resources.getStringArray(R.array.keyPressDelayValues)
                val labels = activity.resources.getStringArray(R.array.keyPressDelayLabels)
                prefs.put("keyPressDelay", values.getOrElse(labels.indexOf(label)) { values[0] })
            }
            ValueRow(
                stringResource(R.string.mouseButtonDelay),
                stringResource(R.string.mouseButtonDelaySummary),
                labelOf(activity, R.array.mouseButtonDelayLabels,
                    R.array.mouseButtonDelayValues, prefs.str("mousePressDelay", "100")),
                stringArrayResource(R.array.mouseButtonDelayLabels).toList()
            ) { label ->
                val values = activity.resources.getStringArray(R.array.mouseButtonDelayValues)
                val labels = activity.resources.getStringArray(R.array.mouseButtonDelayLabels)
                prefs.put("mousePressDelay", values.getOrElse(labels.indexOf(label)) { values[0] })
            }
            if (Config.enableImmersiveMode) {
                SwitchRow(
                    stringResource(R.string.ImmersiveMode),
                    stringResource(R.string.EnableImmersiveMode),
                    prefs.bool("immersiveMode", false)
                ) { prefs.put("immersiveMode", it) }
            }
        }
    }
}

@Composable
internal fun QemuSettingsScreen(activity: LimboActivity) {
    val prefs = rememberPrefs(activity)
    var showPassDialog by remember { mutableStateOf(false) }
    SettingsPage(
        title = stringResource(R.string.settings_category_qemu),
        onBack = { activity.composePopSettings() }
    ) {
        item {
            CategoryTitle(stringResource(R.string.settings_category_advanced))
            SwitchRow(
                stringResource(R.string.HighPriority),
                stringResource(R.string.RunVMThreadHighPriority),
                prefs.bool("HighPrio", false)
            ) { prefs.put("HighPrio", it) }
        }
        item {
            CategoryTitle(stringResource(R.string.settings_category_qmp))
            SwitchRow(
                stringResource(R.string.EnableQMPServer),
                stringResource(R.string.EnableQMPServerSummary),
                prefs.bool("enableQMP", true)
            ) { prefs.put("enableQMP", it) }
            SwitchRow(
                stringResource(R.string.AllowExternalQMPConnections),
                stringResource(R.string.AllowExternalQMPConnectionsSummary),
                prefs.bool("enableExternalQMP", false),
                enabled = prefs.bool("enableQMP", true)
            ) { prefs.put("enableExternalQMP", it) }
        }
        item {
            CategoryTitle(stringResource(R.string.settings_category_vnc))
            SwitchRow(
                stringResource(R.string.EnableVNCPassword),
                stringResource(R.string.EnableVNCPassword),
                prefs.bool("enableVNCPassword", false),
                enabled = prefs.bool("enableQMP", true)
            ) { on ->
                prefs.put("enableVNCPassword", on)
                if (on) showPassDialog = true
            }
            ActionRow(
                stringResource(R.string.SetVNCPassword),
                stringResource(R.string.SetVNCPassword),
                enabled = prefs.bool("enableVNCPassword", false)
            ) { showPassDialog = true }
            SwitchRow(
                stringResource(R.string.AllowExternalVNCConnections),
                stringResource(R.string.AllowExternalVNCSummary),
                prefs.bool("enableExternalVNC", false),
                enabled = prefs.bool("enableQMP", true)
            ) { prefs.put("enableExternalVNC", it) }
        }
        item {
            CategoryTitle(stringResource(R.string.settings_category_disk))
            ValueRow(
                stringResource(R.string.diskCache),
                stringResource(R.string.diskCacheSummary),
                labelOf(activity, R.array.diskCacheLabels, R.array.diskCacheValues,
                    prefs.str("diskCachePref", "default")),
                stringArrayResource(R.array.diskCacheLabels).toList()
            ) { label ->
                val values = activity.resources.getStringArray(R.array.diskCacheValues)
                val labels = activity.resources.getStringArray(R.array.diskCacheLabels)
                prefs.put("diskCachePref", values.getOrElse(labels.indexOf(label)) { values[0] })
            }
        }
        item {
            CategoryTitle(stringResource(R.string.settings_category_fixes))
            SwitchRow(
                stringResource(R.string.IgnoreBreakpointInvalidation),
                stringResource(R.string.IgnoreBreakpointInvalidationSummary),
                prefs.bool("ignoreBreakpointInvalidation", false)
            ) { prefs.put("ignoreBreakpointInvalidation", it) }
        }
        if (Build.VERSION.SDK_INT >= 26) {
            item {
                CategoryTitle("Audio")
                SwitchRow(
                    stringResource(R.string.EnableAaudio),
                    stringResource(R.string.EnableAaudioSummary),
                    prefs.bool("enableAaudio", false)
                ) { prefs.put("enableAaudio", it) }
            }
        }
    }

    if (showPassDialog) {
        VncPassDialog(
            activity = activity,
            onDismiss = { showPassDialog = false },
            onConfirm = { pass ->
                LimboSettingsManager.setVNCPass(activity, pass)
                showPassDialog = false
            },
            onCancel = {
                LimboSettingsManager.setVNCPass(activity, null)
                showPassDialog = false
            }
        )
    }
}

/** Shared page shell: same top bar and list the single settings page used before. */
@Composable
private fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), null,
                            tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    Text(title,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f))
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) { content() }
    }
}

/** Index entry: tonal icon, title and a one line summary; tapping opens the section. */
@Composable
private fun SettingsCategoryRow(
    iconRes: Int,
    title: String,
    summary: String,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple()
            ) { onClick() }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(46.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(iconRes), null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface)
            Text(summary, fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Snapshot mirror of the preferences shared by every settings page. */
private class PrefsState(
    private val prefs: SharedPreferences,
    private val map: androidx.compose.runtime.snapshots.SnapshotStateMap<String, Any?>
) {
    fun bool(key: String, def: Boolean) = map[key] as? Boolean ?: def

    fun str(key: String, def: String) = map[key] as? String ?: def

    fun put(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
        map[key] = value
    }

    fun put(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
        map[key] = value
    }
}

@Composable
private fun rememberPrefs(activity: LimboActivity): PrefsState {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    val map = remember {
        androidx.compose.runtime.mutableStateMapOf<String, Any?>().apply { putAll(prefs.all) }
    }
    return remember(prefs, map) { PrefsState(prefs, map) }
}

private fun labelOf(activity: LimboActivity, labelsRes: Int, valuesRes: Int, value: String): String {
    val labels = activity.resources.getStringArray(labelsRes)
    val values = activity.resources.getStringArray(valuesRes)
    val index = values.indexOf(value)
    return labels.getOrElse(index) { labels.firstOrNull() ?: "" }
}

@Composable
private fun CategoryTitle(title: String) {
    Text(title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp))
}

@Composable
private fun SwitchRow(title: String, summary: String, checked: Boolean,
                      enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            if (summary.isNotEmpty())
                Text(summary, fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = if (enabled) onChange else null,
            enabled = enabled)
    }
}

@Composable
private fun ValueRow(title: String, summary: String, valueLabel: String,
                     options: List<String>, enabled: Boolean = true,
                     onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled) { expanded = true }
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                if (summary.isNotEmpty())
                    Text(summary, fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(valueLabel, fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(painterResource(R.drawable.ic_arrow_drop_down), null,
                Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = {
                    expanded = false
                    onSelect(option)
                })
            }
        }
    }
}

@Composable
private fun ActionRow(title: String, summary: String, enabled: Boolean,
                      onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Text(title, fontSize = 16.sp,
            color = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
        if (summary.isNotEmpty())
            Text(summary, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun VncPassDialog(activity: LimboActivity, onDismiss: () -> Unit,
                          onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    var pass by remember { mutableStateOf(LimboSettingsManager.getVNCPass(activity)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.VNCPassword)) },
        text = {
            Column {
                Text(activity.getString(R.string.vncServer) + ": " +
                        activity.composeVncAddress() + ":" + Config.defaultVNCPort)
                Text(activity.getString(R.string.externalVNCWarning),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = pass, onValueChange = { pass = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.Password)) },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { if (pass.trim().isNotEmpty()) onConfirm(pass) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.Cancel)) }
        }
    )
}
