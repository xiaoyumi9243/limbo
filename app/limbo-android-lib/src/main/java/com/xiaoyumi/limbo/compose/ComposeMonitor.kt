@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.xiaoyumi.limbo.compose

import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.selection.SelectionContainer
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.limbo.emu.lib.R
import com.xiaoyumi.limbo.main.Config
import com.xiaoyumi.limbo.monitor.QemuMonitorClient
import androidx.compose.material3.AlertDialog

/**
 * The QEMU HMP console as a Compose dialog. Same behaviour as the old
 * Material dialog: one client per console, live output, Clear/Run, and the
 * socket is released as soon as the dialog goes away.
 */
object ComposeMonitorHost {
    private const val MAX_LOG_CHARS = 64 * 1024

    private class Session(val activity: AppCompatActivity) {
        private val handler = Handler(Looper.getMainLooper())
        private val buffer = StringBuilder()
        val log = mutableStateOf("")
        var input = mutableStateOf("")
        private var client: QemuMonitorClient? = null
        var closed = false
            private set

        fun connect() {
            appendLine(activity.getString(R.string.qemu_monitor_connecting))
            val c = QemuMonitorClient(Config.getQemuMonitorSocketPath(activity))
            client = c
            c.connect(object : QemuMonitorClient.Listener {
                override fun onConnected() = post { appendLine(activity.getString(R.string.qemu_monitor_connected)) }
                override fun onOutput(chunk: String?) = post { append(chunk) }
                override fun onError(message: String?) = post {
                    appendLine(activity.getString(R.string.qemu_monitor_failed) +
                            (if (message == null) "" else ": $message"))
                }
                override fun onClosed() = post { appendLine(activity.getString(R.string.qemu_monitor_closed)) }
            })
        }

        private fun post(block: () -> Unit) {
            handler.post { if (!closed) block() }
        }

        fun append(text: String?) {
            if (text.isNullOrEmpty()) return
            buffer.append(text.replace("\r", ""))
            if (buffer.length > MAX_LOG_CHARS)
                buffer.delete(0, buffer.length - MAX_LOG_CHARS)
            log.value = buffer.toString()
        }

        fun appendLine(line: String) = append("\n$line\n")

        fun clear() {
            buffer.setLength(0)
            log.value = ""
        }

        fun send() {
            val command = input.value.trim()
            if (command.isEmpty()) {
                appendLine(activity.getString(R.string.qemu_monitor_empty))
                return
            }
            append("\n(qemu) $command\n")
            val sent = client?.send(command) ?: false
            if (!sent) appendLine(activity.getString(R.string.qemu_monitor_failed))
            input.value = ""
        }

        fun close() {
            closed = true
            client?.close()
            client = null
        }
    }

    private var holder: FrameLayout? = null
    private var session: Session? = null

    /** Closes the console that belongs to a screen which is going away. */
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
        val h = FrameLayout(activity).apply { id = android.view.View.generateViewId() }
        val composeView = ComposeView(activity)
        composeView.setViewTreeLifecycleOwner(activity)
        composeView.setViewTreeSavedStateRegistryOwner(activity)
        h.addView(composeView)
        activity.window.addContentView(h, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        holder = h
        val s = Session(activity)
        session = s

        fun close() {
            if (session === s) dismissActive()
        }

        composeView.setContent {
            MaterialTheme(
                colorScheme = dialogColorScheme(activity),
                motionScheme = androidx.compose.material3.MotionScheme.expressive()
            ) {
                MonitorDialog(activity, s, ::close)
            }
        }
        s.connect()
    }

    @Composable
    private fun MonitorDialog(activity: AppCompatActivity, s: Session, onClose: () -> Unit) {
        val scroll = rememberScrollState()
        LaunchedEffect(s.log.value) {
            scroll.scrollTo(if (scroll.maxValue > 0) scroll.maxValue else 0)
        }
        DisposableEffect(Unit) { onDispose { s.close() } }
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text(stringResource(R.string.qemu_monitor_title)) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.qemu_monitor_help),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        SelectionContainer {
                            Text(
                                s.log.value,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(scroll)
                                    .padding(8.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = s.input.value,
                        onValueChange = { s.input.value = it },
                        label = { Text(stringResource(R.string.qemu_monitor_hint)) },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { s.send() }),
                        modifier = Modifier
   
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { s.clear() }) {
                            Text(stringResource(R.string.qemu_monitor_clear))
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { s.send() }) {
                            Text(stringResource(R.string.qemu_monitor_run))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onClose) { Text(stringResource(R.string.qemu_monitor_close)) }
            }
        )
    }
}
