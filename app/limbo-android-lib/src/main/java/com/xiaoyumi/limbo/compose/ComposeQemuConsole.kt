@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.xiaoyumi.limbo.compose

import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.limbo.emu.lib.R
import com.xiaoyumi.limbo.main.Config
import com.xiaoyumi.limbo.monitor.QemuCharClient
import com.xiaoyumi.limbo.monitor.QemuMonitorClient

/**
 * In-place Compose replacement for the SDL display-source switcher's QEMU
 * monitor, serial and parallel consoles.
 *
 * The overlay lives inside the area where the SDL surface normally renders
 * (R.id.sdl_layout), connects directly to the VM through app-private unix
 * sockets and draws the console itself. Because it never asks QEMU's SDL
 * backend to draw a text console, it behaves identically in 2D and OpenGL
 * modes.
 */
object QemuConsoleHost {
    private const val SOURCE_MONITOR = 1
    private const val SOURCE_SERIAL = 2
    private const val SOURCE_PARALLEL = 3

    private var composeView: ComposeView? = null
    private var session: Session? = null

    @JvmStatic
    fun show(activity: AppCompatActivity, container: FrameLayout, source: Int) {
        show(activity, container, source, null)
    }

    @JvmStatic
    fun show(activity: AppCompatActivity, container: FrameLayout, source: Int, onExit: Runnable?) {
        dismiss()
        container.removeAllViews()
        val cv = ComposeView(activity)
        cv.setViewTreeLifecycleOwner(activity)
        cv.setViewTreeSavedStateRegistryOwner(activity)
        container.addView(cv, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
        val s = Session(activity, source)
        composeView = cv
        session = s
        cv.setContent {
            MaterialTheme(
                colorScheme = dialogColorScheme(activity),
                motionScheme = androidx.compose.material3.MotionScheme.expressive()
            ) {
                ConsoleScreen(activity, s) { onExit?.run() }
            }
        }
        s.connect()
    }

    @JvmStatic
    fun dismiss() {
        session?.close()
        session = null
        val cv = composeView
        composeView = null
        if (cv != null) {
            (cv.parent as? ViewGroup)?.removeView(cv)
        }
    }

    private enum class ConsoleState { CONNECTING, CONNECTED, FAILED, CLOSED }

    private class Session(private val activity: AppCompatActivity, val source: Int) {
        private val handler = Handler(Looper.getMainLooper())
        private val terminal = TerminalBuffer()
        val log = mutableStateOf("")
        val input = mutableStateOf("")
        val state = mutableStateOf(ConsoleState.CONNECTING)
        val error = mutableStateOf<String?>(null)
        private var monitor: QemuMonitorClient? = null
        private var raw: QemuCharClient? = null
        private var generation = 0
        @Volatile
        private var closed = false

        val titleRes: Int
            get() = when (source) {
                SOURCE_MONITOR -> R.string.display_source_monitor
                SOURCE_SERIAL -> R.string.display_source_serial
                else -> R.string.display_source_parallel
            }

        fun connect() {
            val gen = ++generation
            state.value = ConsoleState.CONNECTING
            error.value = null
            if (source == SOURCE_MONITOR) {
                val c = QemuMonitorClient(Config.getQemuMonitorSocketPath(activity))
                monitor = c
                c.connect(object : QemuMonitorClient.Listener {
                    override fun onConnected() = post(gen) { state.value = ConsoleState.CONNECTED }
                    override fun onOutput(chunk: String?) = post(gen) { appendOutput(chunk) }
                    override fun onError(message: String?) = post(gen) {
                        error.value = message
                        state.value = ConsoleState.FAILED
                    }
                    override fun onClosed() = post(gen) {
                        if (state.value != ConsoleState.FAILED) state.value = ConsoleState.CLOSED
                    }
                })
            } else {
                val path = if (source == SOURCE_SERIAL) {
                    Config.getQemuSerialSocketPath(activity)
                } else {
                    Config.getQemuParallelSocketPath(activity)
                }
                val c = QemuCharClient(path)
                raw = c
                c.connect(object : QemuCharClient.Listener {
                    override fun onConnected() = post(gen) { state.value = ConsoleState.CONNECTED }
                    override fun onOutput(chunk: String?) = post(gen) { appendOutput(chunk) }
                    override fun onError(message: String?) = post(gen) {
                        error.value = message
                        state.value = ConsoleState.FAILED
                    }
                    override fun onClosed() = post(gen) {
                        if (state.value != ConsoleState.FAILED) state.value = ConsoleState.CLOSED
                    }
                })
            }
        }

        private fun post(gen: Int, block: () -> Unit) {
            handler.post { if (!closed && gen == generation) block() }
        }

        private fun appendOutput(chunk: String?) {
            if (chunk.isNullOrEmpty()) return
            terminal.feed(chunk)
            log.value = terminal.text
        }

        fun clear() {
            terminal.clear()
            log.value = ""
        }

        fun reconnect() {
            if (closed) return
            monitor?.close()
            monitor = null
            raw?.close()
            raw = null
            terminal.clear()
            log.value = ""
            input.value = ""
            connect()
        }

        fun send() {
            if (state.value != ConsoleState.CONNECTED) return
            val text = input.value
            if (source == SOURCE_MONITOR) {
                val command = text.trim()
                if (command.isEmpty()) return
                appendOutput("\n(qemu) $command\n")
                val ok = monitor?.send(command) ?: false
                if (!ok) {
                    error.value = null
                    state.value = ConsoleState.FAILED
                }
            } else {
                // A bare carriage return is a valid submit (e.g. accepting a
                // default login prompt), so empty input is allowed here.
                val ok = raw?.send(text + "\r") ?: false
                if (!ok) {
                    error.value = null
                    state.value = ConsoleState.FAILED
                }
            }
            input.value = ""
        }

        fun close() {
            closed = true
            generation++
            monitor?.close()
            monitor = null
            raw?.close()
            raw = null
        }
    }

    /**
     * Minimal line-oriented terminal buffer. Strips ANSI/VT escape sequences,
     * turns CRLF into LF, handles backspace and keeps a bounded scrollback.
     */
    private class TerminalBuffer {
        private val sb = StringBuilder()
        private var esc = 0
        private var pendingCr = false
        val text: String get() = sb.toString()

        fun clear() {
            sb.setLength(0)
            esc = 0
            pendingCr = false
        }

        fun feed(chunk: String) {
            for (c in chunk) {
                if (esc == 0) {
                    if (pendingCr) {
                        pendingCr = false
                        if (c != '\n') appendChar('\n')
                    }
                    when (c) {
                        '\r' -> pendingCr = true
                        '\n' -> appendChar('\n')
                        '\b' -> if (sb.isNotEmpty() && sb[sb.length - 1] != '\n') sb.setLength(sb.length - 1)
                        '\t' -> repeat(4) { appendChar(' ') }
                        '\u001b' -> esc = 1
                        else -> if (c >= ' ' && c != '\u007f') appendChar(c)
                    }
                } else {
                    when (esc) {
                        1 -> when (c) {
                            '[' -> esc = 2
                            ']' -> esc = 3
                            '(', ')', '*', '+', '#', '%' -> esc = 5
                            else -> esc = 0
                        }
                        2 -> if (c.code in 0x40..0x7e) esc = 0
                        3 -> when (c) {
                            '\u0007' -> esc = 0
                            '\u001b' -> esc = 4
                        }
                        4 -> when (c) {
                            '\\' -> esc = 0
                            '\u001b' -> esc = 4
                            else -> esc = 3
                        }
                        else -> esc = 0
                    }
                }
            }
        }

        private fun appendChar(c: Char) {
            sb.append(c)
            if (sb.length > MAX_CHARS + 8192) {
                var cut = sb.length - MAX_CHARS
                val nl = sb.indexOf("\n", cut)
                if (nl >= 0 && nl < cut + 4096) cut = nl + 1
                sb.delete(0, cut)
            }
        }

        companion object {
            private const val MAX_CHARS = 64 * 1024
        }
    }

    @Composable
    private fun ConsoleScreen(activity: AppCompatActivity, s: Session, onExit: () -> Unit) {
        val scroll = rememberScrollState()
        val logText = s.log.value
        LaunchedEffect(logText) {
            if (scroll.maxValue > 0) scroll.scrollTo(scroll.maxValue)
        }
        DisposableEffect(Unit) { onDispose { s.close() } }

        val title = stringResource(s.titleRes)
        val st = s.state.value
        val statusText = when (st) {
            ConsoleState.CONNECTING -> stringResource(R.string.qemu_console_connecting, title)
            ConsoleState.CONNECTED -> stringResource(R.string.qemu_console_connected, title)
            ConsoleState.FAILED -> stringResource(R.string.qemu_console_failed, title) +
                    (s.error.value?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
            ConsoleState.CLOSED -> stringResource(R.string.qemu_console_closed, title)
        }
        val statusColor = when (st) {
            ConsoleState.CONNECTED -> Color(0xFF3FB950)
            ConsoleState.FAILED -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { s.clear() }) {
                        Text(stringResource(R.string.qemu_monitor_clear), fontSize = 12.sp)
                    }
                    TextButton(onClick = onExit) {
                        Text(stringResource(R.string.display_source_graphic), fontSize = 12.sp)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        statusText,
                        color = statusColor,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (st == ConsoleState.FAILED || st == ConsoleState.CLOSED) {
                        TextButton(onClick = { s.reconnect() }) {
                            Text(stringResource(R.string.qemu_console_retry), fontSize = 12.sp)
                        }
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0B0F14))
                ) {
                    SelectionContainer {
                        Text(
                            text = if (logText.isEmpty()) {
                                stringResource(R.string.qemu_console_waiting)
                            } else {
                                logText
                            },
                            color = if (logText.isEmpty()) Color(0xFF8B949E) else Color(0xFFE6EDF3),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(scroll)
                                .padding(10.dp)
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = s.input.value,
                        onValueChange = { s.input.value = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(stringResource(R.string.qemu_console_input_hint), fontSize = 12.sp)
                        },
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { s.send() })
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { s.send() }, enabled = st == ConsoleState.CONNECTED) {
                        Text(stringResource(R.string.qemu_console_send))
                    }
                }
            }
        }
    }
}
