package com.xiaoyumi.limbo.compose

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.limbo.emu.lib.R
import com.xiaoyumi.limbo.files.FileUtils
import com.xiaoyumi.limbo.main.Config

/**
 * Full log viewer built on Compose; it replaces the old black Material dialog that
 * "view log" used to open. The crash dialog and the SDL menu both land here.
 */
class LogViewerActivity : AppCompatActivity() {

    private var logText: String = ""

    private var notifySaved: (() -> Unit)? = null

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(com.xiaoyumi.limbo.main.LocaleHelper.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logText = try {
            FileUtils.getFileContents(Config.logFilePath) ?: ""
        } catch (t: Throwable) {
            ""
        }
        val view = ComposeView(this)
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
        setContentView(view)
        val colors = limboColorScheme(this)
        view.setContent {
            val snackbar = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            notifySaved = { scope.launch { snackbar.showSnackbar(getString(R.string.log_saved)) } }
            MaterialTheme(colorScheme = colors, motionScheme = MotionScheme.expressive()) {
                LogViewerScreen(
                    title = getString(R.string.LimboLog),
                    log = logText,
                    copyText = getString(R.string.Copy),
                    saveText = getString(R.string.SaveAs),
                    closeText = getString(R.string.close),
                    snackbar = snackbar,
                    onCopy = {
                        copyToClipboard()
                        scope.launch { snackbar.showSnackbar(getString(R.string.log_copied)) }
                    },
                    onSave = { pickSaveLocation() },
                    onClose = { finish() }
                )
            }
        }
    }

    private fun copyToClipboard() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(getString(R.string.log_caption), logText))
    }

    private fun pickSaveLocation() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, "limbo-log.txt")
        }
        try {
            startActivityForResult(intent, SAVE_LOG_REQUEST)
        } catch (t: Throwable) {
            android.util.Log.w("LogViewer", "Could not open the document picker", t)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != SAVE_LOG_REQUEST)
            return
        val uri = data?.data
        if (resultCode != Activity.RESULT_OK || uri == null)
            return
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(logText.toByteArray()) }
            notifySaved?.invoke()
        } catch (t: Throwable) {
            android.util.Log.w("LogViewer", "Could not write the log", t)
        }
        notifySaved = null
    }

    companion object {
        private const val SAVE_LOG_REQUEST = 2013
    }
}

@Composable
private fun LogViewerScreen(
    title: String,
    log: String,
    copyText: String,
    saveText: String,
    closeText: String,
    snackbar: SnackbarHostState,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 380.dp, max = 560.dp),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 6.dp
    ) {
        Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            )
            Text(
                log,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .verticalScroll(rememberScrollState())
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onCopy) { Text(copyText) }
                TextButton(onClick = onSave) { Text(saveText) }
                TextButton(onClick = onClose) { Text(closeText) }
            }
        }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}
