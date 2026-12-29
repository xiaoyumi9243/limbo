@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.xiaoyumi.limbo.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.limbo.emu.lib.R
import androidx.compose.material3.AlertDialog

/** SDL top bar: keeps the original menu items, built with Compose + Expressive. */
@Composable
fun SdlTopBar(
    toolbarVisible: androidx.compose.runtime.State<Boolean>,
    menuItems: List<SdlMenuEntry>,
    onMenuAction: (Int) -> Unit,
    onBack: () -> Unit,
    colors: androidx.compose.material3.ColorScheme,
    onDisplaySource: (Int) -> Unit
) {
    if (!toolbarVisible.value) return
    var showDisplaySource by remember { mutableStateOf(false) }
    var currentDisplaySource by remember { mutableIntStateOf(0) }
    MaterialTheme(colors, motionScheme = androidx.compose.material3.MotionScheme.expressive()) {
        TopAppBar(
            title = { Text(stringResource(R.string.app_name), color = Color.White) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_limbo), null, tint = Color.White)
                }
            },
            actions = {
                var expanded by remember { mutableStateOf(false) }
                menuItems.take(2).forEach { item ->
                    IconButton(onClick = { onMenuAction(item.id) }) {
                        Icon(painterResource(item.icon), null, tint = Color.White)
                    }
                }
                Box {
                    IconButton(onClick = { expanded = true }) {
                        Icon(painterResource(R.drawable.ic_more_vert), null, tint = Color.White)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        menuItems.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.title) },
                                leadingIcon = { Icon(painterResource(item.icon), null) },
                                onClick = {
                                    expanded = false
                                    if (item.id == R.id.itemDisplaySource) {
                                        showDisplaySource = true
                                    } else {
                                        onMenuAction(item.id)
                                    }
                                })
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )
    }
    if (showDisplaySource) {
        DisplaySourceDialog(
            current = currentDisplaySource,
            onSelect = { source ->
                currentDisplaySource = source
                showDisplaySource = false
                onDisplaySource(source)
            },
            onDismiss = { showDisplaySource = false }
        )
    }
}

@Composable
fun DisplaySourceDialog(
    current: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    LimboTheme {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.display_source)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    listOf(
                        0 to R.string.display_source_graphic,
                        1 to R.string.display_source_monitor,
                        2 to R.string.display_source_serial,
                        3 to R.string.display_source_parallel
                    ).forEach { (source, labelRes) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(source) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = current == source, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(labelRes))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.Cancel))
                }
            }
        )
    }
}

data class SdlMenuEntry(val id: Int, val icon: Int, val title: String)

@Composable
fun VolumeDialog(
    maxVolume: Int,
    currentVolume: Int,
    onVolumeChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var volume by remember { mutableIntStateOf(currentVolume) }
    LimboTheme {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.volume)) },
        text = {
            Column {
                Text("${volume * 100 / maxVolume}%")
                Spacer(Modifier.height(8.dp))
                Slider(
                    value = volume.toFloat(),
                    onValueChange = {
                        volume = it.toInt()
                        onVolumeChange(volume)
                    },
                    valueRange = 0f..maxVolume.toFloat(),
                    steps = maxVolume - 1
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.Ok))
            }
        }
    )
    }
}

@Composable
fun DisplayDialog(
    defaultRate: Int,
    idleRate: Int,
    maxRate: Int,
    onDefaultRate: (Int) -> Unit,
    onIdleRate: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val maxHz = maxRate.coerceAtLeast(1)
    var def by remember { mutableIntStateOf(defaultRate.coerceIn(1, maxHz)) }
    var cur by remember { mutableIntStateOf(idleRate.coerceIn(1, maxHz)) }
    LimboTheme {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.display)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.DefaultRefreshRate) + ": $def Hz")
                Slider(
                    value = def.toFloat(),
                    onValueChange = {
                        val hz = it.roundToInt().coerceIn(1, maxHz)
                        if (hz != def) {
                            def = hz
                            onDefaultRate(hz)
                        }
                    },
                    valueRange = 1f..maxHz.toFloat()
                )
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.IdleRefreshRate) + ": $cur Hz")
                Slider(
                    value = cur.toFloat(),
                    onValueChange = {
                        val hz = it.roundToInt().coerceIn(1, maxHz)
                        if (hz != cur) {
                            cur = hz
                            onIdleRate(hz)
                        }
                    },
                    valueRange = 1f..maxHz.toFloat()
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.Ok))
            }
        }
    )
    }
}
