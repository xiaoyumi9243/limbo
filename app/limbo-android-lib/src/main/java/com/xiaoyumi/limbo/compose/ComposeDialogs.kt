@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package com.xiaoyumi.limbo.compose

import android.content.Context
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import com.limbo.emu.lib.R

/** All dialogs the Compose screens use, built on Material3 and Expressive motion. */
object LimboComposeDialog {
    private fun attachView(activity: AppCompatActivity, content: @Composable () -> Unit) {
        val rootId = View.generateViewId()
        val holder = FrameLayout(activity).apply { id = rootId }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        (activity.window.decorView as ViewGroup).addView(
            holder,
            ViewGroup.LayoutParams(0, 0)
        )
        composeView.setContent {
            val colors = limboColorScheme(activity)
            MaterialTheme(
                colorScheme = colors,
                motionScheme = androidx.compose.material3.MotionScheme.expressive()
            ) { content() }
        }
    }

    fun remove(activity: AppCompatActivity, holderId: Int) {
        val v = activity.findViewById<View>(holderId)
        if (v != null) (v.parent as? ViewGroup)?.removeView(v)
    }
}

/** Java bridge used by composeDismissDialog: dropping the holder removes the dialog. */
fun dismissDialogHolder(activity: AppCompatActivity, holderId: Int) {
    val v = activity.findViewById<View>(holderId) ?: return
    removeHolder(v)
}

private fun removeHolder(holder: View) {
    (holder.parent as? ViewGroup)?.removeView(holder)
}

/**
 * Host for dialogs created from Java (composeShowDialog): resolves the palette
 * inside composition so theme changes repaint open dialogs too.
 */
@Composable
fun LimboDialogHost(holderId: Int, content: LimboDialogContent) {
    MaterialTheme(
        colorScheme = limboColorScheme(LocalContext.current),
        motionScheme = androidx.compose.material3.MotionScheme.expressive()
    ) {
        content.Render()
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(cancelText) } }
    )
}

@Composable
fun ChoiceDialog(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    LimboTheme {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                items.forEachIndexed { index, label ->
                    val selected = selectedIndex == index
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.secondaryContainer
                                else Color.Transparent
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple()
                            ) { onSelect(index) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = { onSelect(index) })
                        Spacer(Modifier.width(8.dp))
                        Text(
                            label,
                            modifier = Modifier.padding(vertical = 12.dp).weight(1f),
                            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        },
        confirmButton = {}
    )
    }
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    hint: String,
    confirmText: String,
    cancelText: String,
    password: Boolean,
    message: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    LimboTheme {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (message.isNotEmpty()) {
                    Text(message, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    placeholder = { Text(hint) },
                    visualTransformation = if (password) PasswordVisualTransformation()
                    else androidx.compose.ui.text.input.VisualTransformation.None,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelText) }
        }
    )
    }
}

@Composable
fun CreateDiskDialog(
    context: Context,
    onConfirm: (name: String, format: String, size: String, unit: String) -> Unit,
    onChangeDir: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var format by remember { mutableStateOf("qcow2") }
    var size by remember { mutableStateOf("20") }
    var unit by remember { mutableStateOf("GB") }
    val formats = listOf("qcow2", "qcow", "raw", "vmdk", "vdi", "vhd")
    val units = listOf("MB", "GB")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ImageName)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text(stringResource(R.string.disk_file_name)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                FieldWithMenu(stringResource(R.string.disk_format), format, formats) { format = it }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = size, onValueChange = { size = it }, singleLine = true,
                        label = { Text(stringResource(R.string.disk_size)) },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    FieldWithMenu(stringResource(R.string.disk_unit), unit, units,
                        Modifier.width(110.dp)) { unit = it }
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.disk_qemuimg_hint),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name, format, size, unit) }) {
                Text(stringResource(R.string.Create))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onChangeDir) { Text(stringResource(R.string.ChangeDirectory)) }
                TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        }
    )
}

@Composable
private fun FieldWithMenu(label: String, value: String, options: List<String>,
                          modifier: Modifier = Modifier,
                          onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box(modifier) {
        OutlinedTextField(
            value = value, onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text(label) },
            trailingIcon = {
                Icon(painterResource(R.drawable.ic_arrow_drop_down), null, Modifier.size(24.dp))
            },
            modifier = Modifier.fillMaxWidth()
        )
        // TextField consumes taps internally, so a transparent overlay handles opening the menu.
        androidx.compose.foundation.layout.Box(
            Modifier.matchParentSize().clickable { expanded = true }
        )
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

/** Java-facing dialog callbacks. */
interface LimboDialogContent {
    @Composable
    fun Render()
}

@Composable
fun DialogTheme(colors: androidx.compose.material3.ColorScheme, content: LimboDialogContent) {
    // Ignore the passed snapshot: read the live palette here so a theme change
    // repaints dialogs that are already on screen.
    val live = limboColorScheme(LocalContext.current)
    MaterialTheme(
        colorScheme = live,
        motionScheme = androidx.compose.material3.MotionScheme.expressive()
    ) {
        content.Render()
    }
}

/** Dynamic light/dark scheme for the overlay dialogs, read inside composition. */
@Composable
internal fun dialogColorScheme(context: Context): androidx.compose.material3.ColorScheme =
    limboColorScheme(context)

/** A blocking, non dismissable progress card used while a slow VM operation runs. */
@Composable
fun BusyDialog(message: String) {
    // Drawn inline instead of a separate Dialog window: the overlay then lives in
    // the holder view itself, so removing the holder always removes it at once,
    // even while the activity is paused behind the display window.
    androidx.compose.foundation.layout.Box(
        Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.32f)),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp
        ) {
            androidx.compose.foundation.layout.Row(
                Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp
                )
                Spacer(Modifier.width(16.dp))
                Text(message, fontSize = 14.sp)
            }
        }
    }
}

/**
 * "Change or eject other unlisted devices": a device id plus the three actions the
 * old Material dialog offered. Empty ids are rejected inline instead of by a toast.
 */
@Composable
fun DeviceIdDialog(
    title: String,
    hint: String,
    changeText: String,
    ejectText: String,
    cancelText: String,
    requiredText: String,
    onChange: (String) -> Unit,
    onEject: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf("") }
    var missing by remember { mutableStateOf(false) }
    fun submit(action: (String) -> Unit) {
        val id = value.trim()
        if (id.isEmpty()) missing = true else action(id)
    }
    LimboTheme {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it; missing = false },
                singleLine = true,
                isError = missing,
                label = { Text(hint) },
                supportingText = if (missing) { { Text(requiredText) } } else null,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { submit(onChange) }) { Text(changeText) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { submit(onEject) }) { Text(ejectText) }
                TextButton(onClick = onDismiss) { Text(cancelText) }
            }
        }
    )
    }
}

/**
 * Text dialog with one extra action (Help: "go to wiki" plus a plain close).
 * Same shape as the old Material dialog, both buttons in the button row.
 */
@Composable
fun InfoActionDialog(
    title: String,
    body: String,
    actionText: String,
    onAction: () -> Unit,
    closeText: String,
    onDismiss: () -> Unit
) {
    LimboTheme {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
            ) {
                Text(body, fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = onAction) { Text(actionText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(closeText) } }
    )
    }
}

/** Generic alert with up to three actions (ok / cancel / extra help). */
@Composable
fun MultiActionDialog(
    title: String,
    body: String,
    okText: String,
    cancelText: String,
    extraText: String,
    onOk: () -> Unit,
    onCancel: () -> Unit,
    onExtra: () -> Unit,
    onDismiss: () -> Unit
) {
    LimboTheme {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
            ) { Text(body, fontSize = 13.sp) }
        },
        confirmButton = {
            Row {
                if (extraText.isNotEmpty())
                    TextButton(onClick = onExtra) { Text(extraText) }
                TextButton(onClick = onOk) { Text(okText) }
                TextButton(onClick = onCancel) { Text(cancelText) }
            }
        }
    )
    }
}

/** Touchscreen / external mouse explanation shown from the SDL menu. */
@Composable
fun PointerModeDialog(
    title: String,
    body: String,
    okText: String,
    cancelText: String,
    onOk: () -> Unit,
    onDismiss: () -> Unit
) {
    LimboTheme {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body, fontSize = 14.sp) },
        confirmButton = { TextButton(onClick = onOk) { Text(okText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(cancelText) } }
    )
    }
}

/**
 * New machine name prompt. The card sits in the middle and the Material
 * snackbar sits at the bottom of the same window, so the prompt can never
 * hide the message the way a toast behind a dialog window would.
 */
@Composable
fun MachineNameDialog(
    title: String,
    createText: String,
    cancelText: String,
    emptyText: String,
    duplicateText: String,
    nameExists: (String) -> Boolean,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    BackHandler { onDismiss() }
    LimboTheme {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
        ) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(24.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(24.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(cancelText) }
                    TextButton(onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isEmpty()) {
                            scope.launch { snackbarHostState.showSnackbar(emptyText) }
                        } else if (nameExists(trimmed)) {
                            scope.launch { snackbarHostState.showSnackbar(duplicateText) }
                        } else {
                            onCreate(trimmed)
                        }
                    }) { Text(createText) }
                }
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 40.dp)
            )
        }
    }
}

/**
 * Dedicated architecture picker shown after the machine name is confirmed.
 * Two large cards let the user choose between x86_64 and AArch64.
 */
@Composable
fun ArchPickerDialog(
    title: String,
    x86Title: String,
    x86Desc: String,
    armTitle: String,
    armDesc: String,
    cancelText: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    LimboTheme {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
        ) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(20.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(24.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(18.dp))
                ArchChoiceCard("x86_64", x86Title, x86Desc) { onPick("x86_64") }
                Spacer(Modifier.height(12.dp))
                ArchChoiceCard("aarch64", armTitle, armDesc) { onPick("aarch64") }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(cancelText) }
                }
            }
        }
    }
}

@Composable
private fun ArchChoiceCard(
    value: String,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Plain Material snackbar at the bottom of the screen, replacing Android
 * toasts. The overlay is transparent and does not block the UI.
 */
@Composable
private fun SnackbarOverlay(message: String, onDone: () -> Unit) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        snackbarHostState.showSnackbar(message)
        onDone()
    }
    LimboTheme {
        Box(Modifier.fillMaxSize()) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 40.dp)
            )
        }
    }
}

/** Static entry usable from any Activity: shows a Compose dialog over the activity window. */
object ComposeDialogHost {
    /** Hosts a Compose dialog with the standard confirmation flow. */
    fun showTextDialog(
        activity: AppCompatActivity,
        title: String,
        body: String,
        confirmText: String,
        onConfirm: () -> Unit,
        onDismiss: () -> Unit
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            val colors = limboColorScheme(activity)
            MaterialTheme(colors, motionScheme = androidx.compose.material3.MotionScheme.expressive()) {
                TextBodyDialog(title, body, confirmText,
                    onConfirm = { close(); onConfirm() },
                    onDismiss = { close(); onDismiss() })
            }
        }
    }

    fun showExportDialog(
        activity: AppCompatActivity,
        title: String,
        initial: String,
        confirmText: String,
        secondaryText: String,
        onConfirm: (String) -> Unit,
        onSecondary: () -> Unit
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            val colors = limboColorScheme(activity)
            MaterialTheme(colors, motionScheme = androidx.compose.material3.MotionScheme.expressive()) {
                ExportDialog(title, initial, confirmText, secondaryText,
                    onConfirm = { name -> close(); onConfirm(name) },
                    onSecondary = { close(); onSecondary() },
                    onDismiss = { close() })
            }
        }
    }

    /** Export step one: choose which machines to write out. */
    fun showExportSelect(
        activity: AppCompatActivity,
        title: String,
        hint: String,
        countFormat: String,
        nextText: String,
        cancelText: String,
        machines: List<String>,
        onNext: (List<String>) -> Unit,
        onCancel: () -> Unit
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            val colors = limboColorScheme(activity)
            MaterialTheme(colors, motionScheme = androidx.compose.material3.MotionScheme.expressive()) {
                ExportSelectDialog(title, hint, countFormat, nextText, cancelText, machines,
                    onNext = { names -> close(); onNext(names) },
                    onDismiss = { close(); onCancel() })
            }
        }
    }

    /** Device id dialog used by "Change or eject other unlisted devices". */
    fun showDeviceIdDialog(
        activity: AppCompatActivity,
        title: String,
        hint: String,
        changeText: String,
        ejectText: String,
        cancelText: String,
        requiredText: String,
        onChange: (String) -> Unit,
        onEject: (String) -> Unit,
        onDismiss: () -> Unit
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            DeviceIdDialog(title, hint, changeText, ejectText, cancelText, requiredText,
                onChange = { id -> close(); onChange(id) },
                onEject = { id -> close(); onEject(id) },
                onDismiss = { close(); onDismiss() })
        }
    }

    private val busyHolders = java.util.WeakHashMap<AppCompatActivity, Int>()

    /**
     * Every busy overlay carries this tag, so a dismissal always finds the
     * view even if the activity/id bookkeeping went stale (for instance when a
     * delayed timeout fires after a newer overlay replaced the old one).
     */
    private const val BUSY_TAG = "limbo_busy_overlay"

    private fun removeTaggedOverlays(group: ViewGroup, keepId: Int = -1) {
        for (i in group.childCount - 1 downTo 0) {
            val child = group.getChildAt(i)
            if (child.tag == BUSY_TAG) {
                if (child.id != keepId) group.removeViewAt(i)
            } else if (child is ViewGroup) {
                removeTaggedOverlays(child, keepId)
            }
        }
    }

    /** True when a busy overlay is currently attached to this activity. */
    fun isBusyShowing(activity: AppCompatActivity): Boolean {
        val decor = activity.window?.decorView as? ViewGroup ?: return false
        return findTagged(decor)
    }

    private fun findTagged(group: ViewGroup): Boolean {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i) ?: continue
            if (child.tag == BUSY_TAG) return true
            if (child is ViewGroup && findTagged(child)) return true
        }
        return false
    }

    /**
     * Shows a blocking progress overlay. Pausing a VM that runs a modern OS can take
     * a long time, so the user must not be able to tap the pause item again.
     * Returns the holder id, dismiss with [dismissBusy].
     */
    fun showBusy(activity: AppCompatActivity, message: String): Int {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            activity.runOnUiThread { showBusy(activity, message) }
            return -1
        }
        dismissBusy(activity)
        val holder = FrameLayout(activity).apply {
            id = View.generateViewId()
            isClickable = true
            tag = BUSY_TAG
            setOnTouchListener { _, _ -> true }
        }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        composeView.setContent {
            val colors = limboColorScheme(activity)
            MaterialTheme(colors, motionScheme = androidx.compose.material3.MotionScheme.expressive()) {
                BusyDialog(message)
            }
        }
        busyHolders[activity] = holder.id
        // Safety net: the save itself gives up after 180s, never leave the user
        // locked behind an overlay if the status callback goes missing.
        holder.postDelayed({ dismissBusy(activity) }, 240_000L)
        return holder.id
    }

    /** Same overlay with a visible lifetime, used by the start / stop feedback. */
    fun showBusy(activity: AppCompatActivity, message: String, timeoutMs: Long): Int {
        val id = showBusy(activity, message)
        if (timeoutMs > 0) {
            val view = activity.findViewById<View>(id)
            view?.postDelayed({ dismissBusy(activity) }, timeoutMs)
        }
        return id
    }

    fun dismissBusy(activity: AppCompatActivity) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            activity.runOnUiThread { dismissBusy(activity) }
            return
        }
        val id = busyHolders.remove(activity)
        val target = if (id != null) activity.findViewById<View>(id) else null
        // Sweep anything that was left behind: the map only remembers one id, so
        // an overlay from an earlier call could otherwise stay on screen forever.
        val decor = activity.window?.decorView as? ViewGroup
        if (decor != null) removeTaggedOverlays(decor, target?.id ?: -1)
        // The overlay we were asked to dismiss plays its exit motion first.
        if (target != null) removeHolder(target)
    }

    fun showConfirm(
        activity: AppCompatActivity,
        title: String,
        message: String,
        confirmText: String,
        cancelText: String,
        onConfirm: () -> Unit,
        onCancel: () -> Unit
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            val colors = limboColorScheme(activity)
            MaterialTheme(colors, motionScheme = androidx.compose.material3.MotionScheme.expressive()) {
                ConfirmDialog(title, message, confirmText, cancelText,
                    onConfirm = { close(); onConfirm() },
                    onDismiss = { close(); onCancel() })
            }
        }
    }

    /** One button message dialog (the old DialogUtils.UIAlert). */
    fun showMessage(
        activity: AppCompatActivity,
        title: String,
        body: String,
        buttonText: String,
        onClose: () -> Unit
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            val colors = limboColorScheme(activity)
            MaterialTheme(colors, motionScheme = androidx.compose.material3.MotionScheme.expressive()) {
                TextBodyDialog(title, body, buttonText,
                    onConfirm = { close(); onClose() },
                    onDismiss = { close(); onClose() })
            }
        }
    }

    /** Help: descriptive body, one action button and a close button. */
    fun showInfoAction(
        activity: AppCompatActivity,
        title: String,
        body: String,
        actionText: String,
        onAction: () -> Unit,
        closeText: String
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            val colors = limboColorScheme(activity)
            MaterialTheme(colors, motionScheme = androidx.compose.material3.MotionScheme.expressive()) {
                InfoActionDialog(title, body, actionText,
                    onAction = { close(); onAction() },
                    closeText = closeText,
                    onDismiss = { close() })
            }
        }
    }

    /** Touchscreen / external mouse explanation, hosted over the SDL window. */
    fun showPointerMode(
        activity: AppCompatActivity,
        title: String,
        body: String,
        okText: String,
        cancelText: String,
        onOk: () -> Unit
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            PointerModeDialog(title, body, okText, cancelText,
                onOk = { close(); onOk() },
                onDismiss = { close() })
        }
    }

    /** Generic alert with ok / cancel / optional extra action. */
    fun showMultiAction(
        activity: AppCompatActivity,
        title: String,
        body: String,
        okText: String,
        onOk: () -> Unit,
        cancelText: String,
        onCancel: () -> Unit,
        extraText: String,
        onExtra: () -> Unit
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            val colors = limboColorScheme(activity)
            MaterialTheme(colors, motionScheme = androidx.compose.material3.MotionScheme.expressive()) {
                MultiActionDialog(title, body, okText, cancelText, extraText,
                    onOk = { close(); onOk() },
                    onCancel = { close(); onCancel() },
                    onExtra = { close(); onExtra() },
                    onDismiss = { close() })
            }
        }
    }

    /** New machine name prompt, with its snackbar inside the same window. */
    fun showMachineName(
        activity: AppCompatActivity,
        title: String,
        createText: String,
        cancelText: String,
        emptyText: String,
        duplicateText: String,
        nameExists: (String) -> Boolean,
        onCreate: (String) -> Unit,
        onCancel: () -> Unit
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            MachineNameDialog(title, createText, cancelText, emptyText, duplicateText,
                nameExists = nameExists,
                onCreate = { name -> close(); onCreate(name) },
                onDismiss = { close(); onCancel() })
        }
    }

    /** Architecture chooser shown after entering a new machine name. */
    fun showArchPicker(
        activity: AppCompatActivity,
        title: String,
        x86Title: String,
        x86Desc: String,
        armTitle: String,
        armDesc: String,
        cancelText: String,
        onPick: (String) -> Unit,
        onCancel: () -> Unit
    ) {
        val holder = FrameLayout(activity).apply { id = View.generateViewId(); isClickable = true }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            ArchPickerDialog(title, x86Title, x86Desc, armTitle, armDesc, cancelText,
                onPick = { arch -> close(); onPick(arch) },
                onDismiss = { close(); onCancel() })
        }
    }

    /** Bottom snackbar: the replacement for the system toast. */
    fun showSnackbar(activity: AppCompatActivity, message: String) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            activity.runOnUiThread { showSnackbar(activity, message) }
            return
        }
        val holder = FrameLayout(activity).apply { id = View.generateViewId() }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        holder.addView(composeView)
        activity.window.addContentView(holder, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        fun close() {
            removeHolder(holder)
        }
        composeView.setContent {
            SnackbarOverlay(message) { close() }
        }
    }
}

/** Scrollable plain text dialog, used by the changelog and the licence. */
@Composable
fun TextBodyDialog(
    title: String,
    body: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
            ) {
                Text(body, fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmText) } }
    )
}

/** File name input used by "export machine". */
/**
 * Step one of the export: pick which machines go into the file. Nothing is
 * selected when the sheet opens, and the step cannot be left empty.
 */
@Composable
fun ExportSelectDialog(
    title: String,
    hint: String,
    countFormat: String,
    nextText: String,
    cancelText: String,
    machines: List<String>,
    onNext: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val selected = remember { mutableStateListOf<String>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(hint, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(androidx.compose.foundation.rememberScrollState())
                ) {
                    for (name in machines) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple()) {
                                    if (selected.contains(name)) selected.remove(name)
                                    else selected.add(name)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected.contains(name),
                                onCheckedChange = { on ->
                                    if (on) {
                                        if (!selected.contains(name)) selected.add(name)
                                    } else {
                                        selected.remove(name)
                                    }
                                }
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(name, fontSize = 15.sp, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    String.format(countFormat, selected.size),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onNext(selected.toList()) },
                enabled = selected.isNotEmpty()
            ) { Text(nextText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelText) }
        }
    )
}

@Composable
fun ExportDialog(
    title: String,
    initial: String,
    confirmText: String,
    secondaryText: String,
    onConfirm: (String) -> Unit,
    onSecondary: () -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(value) }) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onSecondary) { Text(secondaryText) } }
    )
}

@Composable
fun CrashLogDialog(
    title: String,
    message: String,
    log: String,
    copyText: String,
    saveText: String,
    closeText: String,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(message, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScroll(androidx.compose.foundation.rememberScrollState())
                ) {
                    Text(
                        log,
                        fontSize = 11.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.foundation.layout.Row {
                TextButton(onClick = onCopy) { Text(copyText) }
                TextButton(onClick = onSave) { Text(saveText) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(closeText) }
        }
    )
}
