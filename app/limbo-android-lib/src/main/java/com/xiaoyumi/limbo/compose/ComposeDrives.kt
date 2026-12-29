package com.xiaoyumi.limbo.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limbo.emu.lib.R
import com.xiaoyumi.limbo.main.LimboSDLActivity

/**
 * Removable drive sheet for the video screen. Mirrors the old BottomSheetDialog:
 * one outlined drop down per enabled drive with None / Open… / recent files.
 */
@Composable
fun DrivesSheetHost(activity: LimboSDLActivity, onDismiss: () -> Unit) {
    LimboTheme {
        DrivesSheet(activity, onDismiss)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrivesSheet(activity: LimboSDLActivity, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Re-read the machine on every recomposition so a picked file shows up here.
    val entries = activity.composeDriveEntries()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                stringResource(R.string.RemovableDrives),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            entries.forEach { entry ->
                DriveField(
                    entry = entry,
                    activity = activity,
                    onSelected = { choice ->
                        activity.composeDriveSelected(entry.type.name, choice)
                    }
                )
                Spacer(Modifier.height(12.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        }
    }
}

@Composable
private fun DriveField(
    entry: com.xiaoyumi.limbo.main.ComposeDrive,
    activity: LimboSDLActivity,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val current = remember(entry.path, expanded) { entry.path }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(entry.icon), null, Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(entry.label, fontSize = 15.sp)
        }
        Box(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            OutlinedTextField(
                value = current?.let { java.io.File(it).name } ?: context.getString(R.string.none_label),
                onValueChange = { },
                readOnly = true,
                singleLine = true,
                trailingIcon = {
                    Icon(painterResource(R.drawable.ic_arrow_drop_down), null,
                        Modifier.size(24.dp).clickable { expanded = true })
                },
                modifier = Modifier.fillMaxWidth()
            )
            // Transparent tap layer covering the whole field: the text field swallows
            // clicks on its own decoration, which used to leave only the icon active.
            Box(
                Modifier
                    .matchParentSize()
                    .clickable { expanded = true }
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                entry.options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                option,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 14.sp
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelected(option)
                        }
                    )
                }
            }
        }
    }
}
