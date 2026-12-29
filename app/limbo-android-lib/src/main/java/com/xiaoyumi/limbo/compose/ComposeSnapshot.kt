@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)

package com.xiaoyumi.limbo.compose

import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.limbo.emu.lib.R
import com.xiaoyumi.limbo.machine.Machine
import com.xiaoyumi.limbo.machine.MachineController
import com.xiaoyumi.limbo.qmp.QmpClient
import com.xiaoyumi.limbo.snapshot.SnapshotInfo
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.AlertDialog

/**
 * Snapshot manager for the running VM, rebuilt on Compose. The QMP/HMP work is
 * unchanged: "query-block" lists the internal snapshots of the qcow2 images and
 * "savevm"/"loadvm"/"delvm" go through "human-monitor-command".
 */
object ComposeSnapshotHost {
    private const val TAG = "ComposeSnapshot"

    private class Session(val activity: AppCompatActivity) {
        private val handler = Handler(Looper.getMainLooper())
        val diskPaths = ArrayList<String>()
        var selectedDisk: String? = null
        val snapshots = mutableStateOf<List<SnapshotInfo>>(emptyList())
        var status = mutableStateOf("")
        var loading = mutableStateOf(false)
        var busy = mutableStateOf(false)
        var closed = false
            private set

        fun toast(text: String) {
            Toast.makeText(activity, text, Toast.LENGTH_SHORT).show()
        }

        fun post(block: () -> Unit) {
            handler.post { if (!closed) block() }
        }

        private fun runHmp(commandLine: String): String {
            val arguments = JSONObject()
            arguments.put("command-line", commandLine)
            val reply = QmpClient.execute("human-monitor-command", arguments)
            return reply.optString("return", "")
        }

        private fun looksLikeError(output: String?): Boolean {
            if (TextUtils.isEmpty(output)) return false
            val lower = output!!.lowercase(Locale.US)
            return lower.contains("error") || lower.contains("could not") || lower.contains("invalid")
        }

        private fun quoteArgument(name: String?): String {
            val value = (name ?: "").replace("\"", "").replace("\\", "")
            return if (value.contains(' ') || value.contains('\t')) "\"$value\"" else value
        }

        fun refresh() {
            if (loading.value) return
            loading.value = true
            busy.value = true
            snapshots.value = emptyList()
            status.value = activity.getString(R.string.snapshot_loading)
            Thread({
                val found = ArrayList<SnapshotInfo>()
                var error: String? = null
                try {
                    val reply = QmpClient.execute("query-block")
                    val blocks: JSONArray? = reply.optJSONArray("return")
                    if (blocks != null) {
                        for (i in 0 until blocks.length()) {
                            val block = blocks.optJSONObject(i) ?: continue
                            val inserted = block.optJSONObject("inserted") ?: continue
                            val image = inserted.optJSONObject("image") ?: continue
                            val snaps = image.optJSONArray("snapshots") ?: continue
                            val device = block.optString("device", "?")
                            val file = image.optString("filename", "")
                            for (j in 0 until snaps.length()) {
                                val snap = snaps.optJSONObject(j) ?: continue
                                val info = SnapshotInfo(
                                    snap.optString("name", ""), device, file,
                                    snap.optLong("vm-state-size", 0),
                                    snap.optLong("date-sec", 0)
                                )
                                var duplicate = false
                                for (other in found) {
                                    if (other.name == info.name && other.device == info.device) {
                                        duplicate = true; break
                                    }
                                }
                                if (!duplicate) found.add(info)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "query-block failed: $e")
                    error = e.message
                }
                val visible = ArrayList<SnapshotInfo>()
                for (info in found) {
                    if (selectedDisk == null || sameDisk(info.imageFile, selectedDisk)) visible.add(info)
                }
                post {
                    loading.value = false
                    busy.value = false
                    snapshots.value = visible
                    status.value = when {
                        error != null -> activity.getString(R.string.snapshot_query_failed)
                        visible.isEmpty() -> activity.getString(R.string.snapshot_empty)
                        else -> activity.getString(R.string.snapshot_count_hint, visible.size)
                    }
                }
            }, "SnapshotQuery").start()
        }

        fun loadSnapshot(info: SnapshotInfo) {
            status.value = activity.getString(R.string.snapshot_loading_one, info.name)
            busy.value = true
            Thread({
                var error: String? = null
                try {
                    val output = runHmp("loadvm " + quoteArgument(info.name))
                    if (looksLikeError(output)) error = output.trim()
                } catch (e: Exception) {
                    Log.w(TAG, "loadvm failed: $e")
                    error = e.message
                }
                val failure = error
                post {
                    busy.value = false
                    if (failure == null) {
                        toast(activity.getString(R.string.snapshot_loaded, info.name))
                        status.value = activity.getString(R.string.snapshot_count_hint, snapshots.value.size)
                    } else {
                        status.value = activity.getString(R.string.snapshot_load_failed, failure)
                        toast(activity.getString(R.string.snapshot_load_failed, failure))
                    }
                }
            }, "SnapshotLoad").start()
        }

        fun saveSnapshot(name: String) {
            status.value = activity.getString(R.string.snapshot_new_saving, name)
            busy.value = true
            Thread({
                var error: String? = null
                try {
                    val output = runHmp("savevm " + quoteArgument(name))
                    if (looksLikeError(output)) error = output.trim()
                } catch (e: Exception) {
                    Log.w(TAG, "savevm failed: $e")
                    error = e.message
                }
                val failure = error
                post {
                    busy.value = false
                    if (failure == null) {
                        toast(activity.getString(R.string.snapshot_new_saved, name))
                        refresh()
                    } else {
                        status.value = activity.getString(R.string.snapshot_new_failed, failure)
                        toast(activity.getString(R.string.snapshot_new_failed, failure))
                    }
                }
            }, "SnapshotSave").start()
        }

        fun deleteSnapshot(info: SnapshotInfo) {
            busy.value = true
            Thread({
                var error: String? = null
                try {
                    val output = runHmp("delvm " + quoteArgument(info.name))
                    if (looksLikeError(output)) error = output.trim()
                } catch (e: Exception) {
                    Log.w(TAG, "delvm failed: $e")
                    error = e.message
                }
                val failure = error
                post {
                    busy.value = false
                    if (failure == null)
                        toast(activity.getString(R.string.snapshot_deleted, info.name))
                    else
                        toast(activity.getString(R.string.snapshot_delete_failed, failure))
                    refresh()
                }
            }, "SnapshotDelete").start()
        }

        fun close() {
            closed = true
        }
    }

    private var holder: FrameLayout? = null
    private var session: Session? = null

    @JvmStatic
    fun dismissActive() {
        session?.close()
        session = null
        val h = holder
        holder = null
        if (h != null) (h.parent as? ViewGroup)?.removeView(h)
    }

    @JvmStatic
    fun show(activity: AppCompatActivity) {
        dismissActive()
        val disks = attachedDisks()
        var unsupported: String? = null
        val qcow2 = ArrayList<String>()
        if (disks.isEmpty()) {
            unsupported = activity.getString(R.string.snapshot_unsupported_no_disk)
        } else {
            val other = ArrayList<String>()
            for (path in disks) {
                if (isQcow2(path)) qcow2.add(path) else other.add(shortName(path))
            }
            if (qcow2.isEmpty())
                unsupported = activity.getString(R.string.snapshot_unsupported_not_qcow2,
                    other.joinToString(", "))
        }

        val h = FrameLayout(activity).apply { id = android.view.View.generateViewId() }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        h.addView(composeView)
        activity.window.addContentView(h, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        holder = h

        composeView.setContent {
            MaterialTheme(
                colorScheme = dialogColorScheme(activity),
                motionScheme = androidx.compose.material3.MotionScheme.expressive()
            ) {
                if (unsupported != null) {
                    AlertDialog(
                        onDismissRequest = { dismissActive() },
                        title = { Text(stringResource(R.string.snapshot_unsupported_title)) },
                        text = { Text(unsupported) },
                        confirmButton = {
                            TextButton(onClick = { dismissActive() }) {
                                Text(stringResource(android.R.string.ok))
                            }
                        }
                    )
                } else {
                    val s = remember {
                        Session(activity).apply {
                            diskPaths.addAll(qcow2)
                            selectedDisk = if (qcow2.size == 1) qcow2[0] else null
                        }.also { session = it }
                    }
                    DisposableEffect(Unit) { onDispose { s.close() } }
                    SnapshotDialogContent(activity, s)
                }
            }
        }
    }

    @Composable
    private fun SnapshotDialogContent(activity: AppCompatActivity, s: Session) {
        var confirmLoad by remember { mutableStateOf<SnapshotInfo?>(null) }
        var confirmDelete by remember { mutableStateOf<SnapshotInfo?>(null) }
        var askName by remember { mutableStateOf(false) }
        var diskMenu by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) { s.refresh() }

        fun close() = dismissActive()

        AlertDialog(
            onDismissRequest = { close() },
            title = { Text(stringResource(R.string.snapshot_title)) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    if (s.diskPaths.size > 1) {
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.snapshot_disk_label),
                                fontWeight = FontWeight.Medium)
                            Spacer(Modifier.width(12.dp))
                            Box {
                                TextButton(onClick = { diskMenu = true }) {
                                    Text(s.selectedDisk?.let { shortName(it) }
                                        ?: stringResource(R.string.snapshot_disk_label))
                                }
                                DropdownMenu(expanded = diskMenu, onDismissRequest = { diskMenu = false }) {
                                    s.diskPaths.forEach { path ->
                                        DropdownMenuItem(
                                            text = { Text(shortName(path)) },
                                            onClick = {
                                                diskMenu = false
                                                if (path != s.selectedDisk) {
                                                    s.selectedDisk = path
                                                    if (!s.loading.value) s.refresh()
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        s.status.value,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        LazyColumn(Modifier.fillMaxWidth().height(240.dp)) {
                            items(s.snapshots.value) { info ->
                                SnapshotRow(activity, info,
                                    onClick = { confirmLoad = info },
                                    onLongClick = { confirmDelete = info })
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { askName = true }, enabled = !s.busy.value) {
                            Text(stringResource(R.string.snapshot_new))
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { s.refresh() }) {
                            Text(stringResource(R.string.snapshot_refresh))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { close() }) { Text(stringResource(R.string.close)) }
            }
        )

        confirmLoad?.let { info ->
            AlertDialog(
                onDismissRequest = { confirmLoad = null },
                title = { Text(stringResource(R.string.snapshot_confirm_title)) },
                text = { Text(activity.getString(R.string.snapshot_confirm, info.name)) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmLoad = null
                        s.loadSnapshot(info)
                    }) { Text(stringResource(android.R.string.ok)) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmLoad = null }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            )
        }

        confirmDelete?.let { info ->
            AlertDialog(
                onDismissRequest = { confirmDelete = null },
                title = { Text(stringResource(R.string.snapshot_delete_title)) },
                text = { Text(activity.getString(R.string.snapshot_delete, info.name)) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmDelete = null
                        s.deleteSnapshot(info)
                    }) { Text(stringResource(R.string.Delete)) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = null }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            )
        }

        if (askName) {
            var name by remember { mutableStateOf(defaultSnapshotName()) }
            AlertDialog(
                onDismissRequest = { askName = false },
                title = { Text(stringResource(R.string.snapshot_new_title)) },
                text = {
                    Column(Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(stringResource(R.string.snapshot_new_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.snapshot_new_help),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isEmpty()) {
                            s.toast(activity.getString(R.string.snapshot_new_empty))
                            return@TextButton
                        }
                        askName = false
                        s.saveSnapshot(trimmed)
                    }) { Text(stringResource(R.string.snapshot_new)) }
                },
                dismissButton = {
                    TextButton(onClick = { askName = false }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            )
        }
    }

    @Composable
    private fun SnapshotRow(
        activity: AppCompatActivity,
        info: SnapshotInfo,
        onClick: () -> Unit,
        onLongClick: () -> Unit
    ) {
        val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
        Column(
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 4.dp, vertical = 12.dp)
        ) {
            Text(info.name, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            val details = buildString {
                append(activity.getString(R.string.snapshot_item_device, info.device))
                val file = info.displayFile()
                if (!TextUtils.isEmpty(file)) {
                    append(" · "); append(file)
                }
                append('\n')
                if (info.hasVmState())
                    append(activity.getString(R.string.snapshot_item_vmstate,
                        formatSize(info.vmStateSize)))
                else
                    append(activity.getString(R.string.snapshot_item_diskonly))
                if (info.dateSec > 0) {
                    append(" · ")
                    append(dateFormat.format(Date(info.dateSec * 1000L)))
                }
            }
            Text(details, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    private fun formatSize(bytes: Long): String {
        if (bytes <= 0) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb < 1024) String.format(Locale.US, "%.1f MB", mb)
        else String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    private fun defaultSnapshotName(): String =
        "snap-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

    // ------------------------------------------------------------ disk probing

    private fun attachedDisks(): ArrayList<String> {
        val disks = ArrayList<String>()
        val machine: Machine = MachineController.getInstance().machine ?: return disks
        val paths = arrayOf(machine.hdaImagePath, machine.hdbImagePath,
            machine.hdcImagePath, machine.hddImagePath)
        for (path in paths) {
            if (path != null && path != "None" && path.trim().isNotEmpty()) disks.add(path)
        }
        return disks
    }

    private fun isQcow2(path: String): Boolean {
        var input: FileInputStream? = null
        return try {
            input = FileInputStream(File(path))
            val magic = ByteArray(4)
            if (input.read(magic) != 4) return false
            magic[0] == 0x51.toByte() && magic[1] == 0x46.toByte() &&
                    magic[2] == 0x49.toByte() && (magic[3].toInt() and 0xFF) == 0xFB
        } catch (e: Exception) {
            Log.w(TAG, "Cannot read disk $path: $e")
            false
        } finally {
            try { input?.close() } catch (ignored: Exception) {}
        }
    }

    private fun shortName(path: String?): String {
        if (path == null) return ""
        val slash = path.lastIndexOf('/')
        return if (slash >= 0) path.substring(slash + 1) else path
    }

    private fun sameDisk(reported: String?, chosen: String?): Boolean {
        if (reported == null || chosen == null) return false
        if (reported == chosen) return true
        val reportedName = shortName(reported)
        val chosenName = shortName(chosen)
        if (reportedName == chosenName) return true
        return chosenName.isNotEmpty() && reported.contains(chosenName)
    }
}
