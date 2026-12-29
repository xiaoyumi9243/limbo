@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.xiaoyumi.limbo.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limbo.emu.lib.R
import com.xiaoyumi.limbo.files.FileUtils
import com.xiaoyumi.limbo.main.LimboFileManager
import com.xiaoyumi.limbo.main.LimboSettingsManager
import com.xiaoyumi.limbo.toast.ToastUtils
import android.os.Environment
import java.io.File
import java.util.Locale
import androidx.compose.material3.AlertDialog

/**
 * Storage permission and list refresh signals, set from the hosting Activity.
 * The legacy Activity asked for the permission itself and rebuilt its ListView;
 * the Compose page keeps the same flow but flips these states instead.
 */
object FilePickerBridge {
    val granted = mutableStateOf(false)
    val reload = mutableStateOf(0)
    val failed = mutableStateOf(false)

    fun onPermissionResult(ok: Boolean) {
        granted.value = ok
        failed.value = !ok
        if (ok) reload.value++
    }
}

private class PickerRow(
    val file: File,
    val label: String,
    val isParent: Boolean,
    val isDirectory: Boolean,
    val icon: Int
)

/** Comparator of the legacy file manager: parent first, then folders, then names. */
private val pickerOrder = Comparator<File> { a, b ->
    when {
        a.name.startsWith("..") -> -1
        b.name.startsWith("..") -> 1
        a.isDirectory && !b.isDirectory -> -1
        !a.isDirectory && b.isDirectory -> 1
        else -> a.toString().compareTo(b.toString(), ignoreCase = true)
    }
}

private fun readRows(dir: File, filterExt: Map<String, String>, showParent: Boolean): List<PickerRow> {
    val rows = ArrayList<PickerRow>()
    if (showParent)
        rows.add(PickerRow(File(".. (Parent Directory)"), ".. (Parent Directory)", true, true, R.drawable.ic_folder))
    val children = dir.listFiles() ?: return rows
    val visible = ArrayList<File>()
    for (child in children) {
        if (child.isDirectory) {
            visible.add(child)
        } else if (filterExt.isEmpty() ||
            filterExt.containsKey(FileUtils.getExtensionFromFilename(child.name).lowercase(Locale.US))
        ) {
            visible.add(child)
        }
    }
    visible.sortWith(pickerOrder)
    for (child in visible) {
        val icon = if (child.isDirectory) R.drawable.ic_folder
        else FileUtils.getIconForFile(child.name)
        rows.add(PickerRow(child, child.name, false, child.isDirectory, icon))
    }
    return rows
}

fun attachFilePicker(
    view: ComposeView,
    activity: LimboFileManager,
    initialDir: String,
    directoryMode: Boolean,
    filterExt: Map<String, String>
) {
    view.setContent {
        LimboTheme {
            FilePickerScreen(activity, initialDir, directoryMode, filterExt)
        }
    }
}

@Composable
private fun FilePickerScreen(
    activity: LimboFileManager,
    initialDir: String,
    directoryMode: Boolean,
    filterExt: Map<String, String>
) {
    var currentDir by remember { mutableStateOf(initialDir) }
    // The shared storage root is the ceiling of the browser: above it are
    // /storage/emulated and / which cannot be read on scoped-storage devices,
    // so walking up from there used to leave an empty page forever.
    val storageRoot = remember {
        val dir = Environment.getExternalStorageDirectory()
        try { dir.canonicalPath } catch (e: Exception) { dir.absolutePath }
    }
    fun canonical(path: String): String {
        return try { File(path).canonicalPath } catch (e: Exception) { path }
    }
    fun atRoot(path: String) = canonical(path) == storageRoot
    var askCreateDir by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val granted by FilePickerBridge.granted
    val reload by FilePickerBridge.reload
    val failed by FilePickerBridge.failed

    LaunchedEffect(Unit) {
        if (!granted) activity.requestStoragePermission()
    }
    LaunchedEffect(failed) {
        if (failed) {
            ToastUtils.toastShort(activity, activity.getString(R.string.FeaturDisabled))
            activity.finish()
        }
    }

    val rows = remember(currentDir, reload) {
        readRows(File(currentDir), filterExt, !atRoot(currentDir))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (directoryMode) R.string.SelectADirectory else R.string.SelectAFile),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { activity.finish() }) {
                        Icon(painterResource(R.drawable.ic_arrow_back), null)
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Text("⋮", style = MaterialTheme.typography.titleLarge)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (directoryMode) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.SelectADirectory)) },
                                    onClick = {
                                        menuOpen = false
                                        activity.selectCurrentDir(currentDir)
                                    })
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.NewDirectory)) },
                                onClick = {
                                    menuOpen = false
                                    askCreateDir = true
                                })
                            DropdownMenuItem(
                                text = { Text(stringResource(android.R.string.cancel)) },
                                onClick = {
                                    menuOpen = false
                                    activity.cancelPicker()
                                })
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Text(
                currentDir,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
            )
            if (granted) {
                LazyColumn(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(rows, key = { it.label + it.file.absolutePath }) { row ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when {
                                        row.isParent -> {
                                            val parent = File(currentDir).parentFile
                                            val parentPath = parent?.absolutePath
                                            currentDir = when {
                                                parentPath == null -> currentDir
                                                atRoot(parentPath) -> parentPath
                                                // never climb above the storage root
                                                canonical(parentPath).startsWith(storageRoot) ->
                                                    parentPath
                                                else -> storageRoot
                                            }
                                        }
                                        row.isDirectory -> currentDir = row.file.absolutePath
                                        directoryMode -> ToastUtils.toastShort(
                                            activity, activity.getString(R.string.NotADirectory))
                                        else -> activity.selectFile(row.file.absolutePath)
                                    }
                                }
                                .padding(start = 10.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painterResource(row.icon),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                row.label,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (directoryMode) {
                Button(
                    onClick = { activity.selectCurrentDir(currentDir) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(stringResource(R.string.ui_select))
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!canonical(currentDir).startsWith(storageRoot))
            currentDir = storageRoot
    }

    LaunchedEffect(currentDir) {
        // Only remember sane locations: the root itself and anything below it.
        if (canonical(currentDir).startsWith(storageRoot))
            LimboSettingsManager.setLastDir(activity, currentDir)
    }

    if (askCreateDir) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askCreateDir = false },
            title = { Text(stringResource(R.string.NewDirectory)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        ToastUtils.toastShort(activity, activity.getString(R.string.DirNameCannotBeEmpty))
                    } else {
                        val dir = File(currentDir, trimmed)
                        if (!dir.exists()) {
                            dir.mkdirs()
                            FilePickerBridge.reload.value++
                        } else {
                            ToastUtils.toastShort(activity, activity.getString(R.string.DirectoryAlreadyExists))
                        }
                        askCreateDir = false
                    }
                }) { Text(stringResource(R.string.Create)) }
            },
            dismissButton = {
                TextButton(onClick = { askCreateDir = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}
