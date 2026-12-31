@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.xiaoyumi.limbo.compose

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limbo.emu.lib.R
import com.xiaoyumi.limbo.main.Config
import com.xiaoyumi.limbo.main.LimboActivity
import com.xiaoyumi.limbo.machine.ArchDefinitions
import com.xiaoyumi.limbo.machine.Machine
import com.xiaoyumi.limbo.machine.MachineController
import com.xiaoyumi.limbo.machine.MachineProperty
import kotlinx.coroutines.delay
import java.io.File
import androidx.compose.material3.AlertDialog

private data class EditorState(
    val creating: Boolean = false,
    val title: String = "",
    val diskController: String = "ide",
    val cdController: String = "ide",
    val hda: String? = null,
    val hdb: String? = null,
    val hdc: String? = null,
    val hdd: String? = null,
    val shared: String? = null,
    val cd: String? = null,
    val cdEnabled: Boolean = false,
    val fda: String? = null,
    val fdaEnabled: Boolean = false,
    val fdb: String? = null,
    val fdbEnabled: Boolean = false,
    val sd: String? = null,
    val sdEnabled: Boolean = false,
    val boot: String = "Default",
    val firmware: String = "Default",
    val kernel: String? = null,
    val initrd: String? = null,
    val append: String? = null,
    val vga: String = "std",
    val sound: String = "None",
    val nic: String = "",
    val net: String = "None",
    val dns: String = "",
    val hostFwd: String? = null,
    val ui: String = "SDL",
    val keyboard: String? = null,
    val mouse: String? = null,
    val machineType: String = "",
    val cpu: String = "",
    val cpuNum: String = "1",
    val cpuThreads: String = "1",
    val memory: String = "256",
    val mttcg: Boolean = false,
    val kvm: Boolean = false,
    val hpet: Boolean = false,
    val tsc: Boolean = false,
    val acpi: Boolean = false,
    val extra: String? = null
)

private fun readState(activity: LimboActivity): EditorState {
    val m: Machine? = MachineController.getInstance().machine
    val creating = activity.composeCreatingEditor()
    if (m == null) return EditorState(creating = creating)
    return EditorState(
        creating = creating,
        title = m.name ?: "",
        diskController = m.hdaInterface ?: "ide",
        cdController = m.cdInterface ?: "ide",
        hda = m.hdaImagePath,
        hdb = m.hdbImagePath,
        hdc = m.hdcImagePath,
        hdd = m.hddImagePath,
        shared = m.sharedFolderPath,
        cd = m.cdImagePath,
        cdEnabled = m.isEnableCDROM,
        fda = m.fdaImagePath,
        fdaEnabled = m.isEnableFDA,
        fdb = m.fdbImagePath,
        fdbEnabled = m.isEnableFDB,
        sd = m.sdImagePath,
        sdEnabled = m.isEnableSD,
        boot = m.bootDevice ?: "Default",
        firmware = m.firmware ?: "Default",
        kernel = m.kernel,
        initrd = m.initRd,
        append = m.append,
        vga = m.vga ?: "std",
        sound = m.soundCard ?: "None",
        nic = m.networkCard ?: "",
        net = m.network ?: "None",
        dns = activity.composeGetDns(),
        hostFwd = m.hostFwd,
        ui = if (m.enableVNC == 1) "VNC" else "SDL",
        keyboard = m.keyboard ?: "en-us",
        mouse = m.mouse ?: "ps2",
        machineType = m.machineType ?: "",
        cpu = m.cpu ?: "",
        cpuNum = m.cpuNum.toString(),
        cpuThreads = m.cpuThreads.toString(),
        memory = m.memory.toString(),
        mttcg = m.enableMTTCG == 1,
        kvm = m.enableKVM == 1,
        hpet = m.disableHPET == 1,
        tsc = m.disableTSC == 1,
        acpi = m.disableACPI == 1,
        extra = m.extraParams
    )
}

private enum class EditorSection { Ui, Board, Storage, Boot, Graphics, Audio, Network, Advanced }

@Composable
internal fun EditorScreen(activity: LimboActivity) {
    // The editor is a real navigation destination now: while it is on top the
    // system back key means "leave the editor", and only then does the graph pop.
    androidx.activity.compose.BackHandler { activity.composeCancelEditor() }
    // Re-read the draft whenever a field changed; no polling, so a tap shows up
    // on the very next frame instead of up to a second later.
    val revision = activity.editorRevision.value
    val state = androidx.compose.runtime.remember(revision) { readState(activity) }
    var section by remember { mutableStateOf<EditorSection?>(null) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    var accelPicker by remember { mutableStateOf(false) }
    var accelKvmWarning by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf<EditorOptions?>(null) }

    LaunchedEffect(Unit) {
        options = EditorOptions(activity)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = { EditorTopBar(activity, state) }
    ) { padding ->
        val opt = options
        if (opt == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.compose_loading),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding)
                .padding(horizontal = 15.dp),
            contentPadding = PaddingValues(top = 15.dp, bottom = 24.dp)
        ) {
            item {
                CompactSectionCard(R.drawable.ic_ui, stringResource(R.string.ui_user_interface),
                    uiSummary(activity, state)) { section = EditorSection.Ui }
            }
            item {
                CompactSectionCard(R.drawable.ic_machinetype, stringResource(R.string.ui_board),
                    boardSummary(state)) { section = EditorSection.Board }
            }
            item {
                CompactSectionCard(R.drawable.ic_cpu, stringResource(R.string.accel_type),
                    accelLabel(state)) { accelPicker = true }
            }
            item {
                CompactSectionCard(R.drawable.ic_harddisk, stringResource(R.string.ui_storage),
                    storageSummary(activity, state)) { section = EditorSection.Storage }
            }
            item {
                CompactSectionCard(R.drawable.ic_drives, stringResource(R.string.ui_boot),
                    bootSummary(state)) { section = EditorSection.Boot }
            }
            item {
                CompactSectionCard(R.drawable.ic_screen, stringResource(R.string.ui_graphics),
                    "Video Card: " + state.vga) { section = EditorSection.Graphics }
            }
            item {
                CompactSectionCard(R.drawable.ic_audiocard, stringResource(R.string.ui_audio),
                    stringResource(R.string.AudioCard) + ": " + optionLabel(state.sound))
                { section = EditorSection.Audio }
            }
            item {
                CompactSectionCard(R.drawable.ic_network, stringResource(R.string.network),
                    networkSummary(activity, state)) { section = EditorSection.Network }
            }
            item {
                CompactSectionCard(R.drawable.ic_advanced, stringResource(R.string.ui_advanced),
                    extraSummary(activity, state)) { section = EditorSection.Advanced }
            }
        }

        if (accelPicker) {
            AccelPickerDialog(
                selected = accelLabel(state),
                onPick = { mode ->
                    accelPicker = false
                    if (mode == "KVM") accelKvmWarning = true else setAccel(activity, mode)
                },
                onDismiss = { accelPicker = false }
            )
        }
        if (accelKvmWarning) {
            AlertDialog(
                onDismissRequest = { accelKvmWarning = false },
                title = { Text(stringResource(R.string.EnableKVM)) },
                text = { Text(stringResource(R.string.EnableKVMWarning)) },
                confirmButton = {
                    TextButton(onClick = {
                        accelKvmWarning = false
                        setAccel(activity, "KVM")
                    }) { Text(stringResource(android.R.string.ok)) }
                },
                dismissButton = {
                    TextButton(onClick = { accelKvmWarning = false }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            )
        }

        val openSection = section
        if (openSection != null) {
            ModalBottomSheet(
                onDismissRequest = { section = null },
                sheetState = sheetState
            ) {
                // LazyColumn is the nested-scroll-aware container Material3 expects
                // here: dragging down at the top of the list hands the gesture to
                // the sheet instead of fighting a verticalScroll Column (which made
                // the sheet jitter and refuse to close).
                LazyColumn(
                    Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp
                    )
                ) {
                    item {
                        Text(stringResource(sectionTitleRes(openSection)),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(6.dp))
                        when (openSection) {
                            EditorSection.Ui -> UiDetails(activity, state, opt)
                            EditorSection.Board -> BoardDetails(activity, state, opt)
                            EditorSection.Storage -> StorageDetails(activity, state)
                            EditorSection.Boot -> BootDetails(activity, state, opt)
                            EditorSection.Graphics -> GraphicsDetails(activity, state, opt)
                            EditorSection.Audio -> AudioDetails(activity, state, opt)
                            EditorSection.Network -> NetworkDetails(activity, state, opt)
                            EditorSection.Advanced -> AdvancedDetails(activity, state)
                        }
                    }
                }
            }
        }
    }
}

private fun sectionTitleRes(section: EditorSection): Int = when (section) {
    EditorSection.Ui -> R.string.ui_user_interface
    EditorSection.Board -> R.string.ui_board
    EditorSection.Storage -> R.string.ui_storage
    EditorSection.Boot -> R.string.ui_boot
    EditorSection.Graphics -> R.string.ui_graphics
    EditorSection.Audio -> R.string.ui_audio
    EditorSection.Network -> R.string.network
    EditorSection.Advanced -> R.string.ui_advanced
}

private class EditorOptions(activity: LimboActivity) {
    val diskControllerLabels = activity.composeDiskControllerLabels().toList()
    private val diskControllerValues = activity.composeDiskControllerValues()
    val cdControllerLabels = activity.composeCdControllerLabels().toList()
    private val cdControllerValues = activity.composeCdControllerValues()
    val cpuValues = ArchDefinitions.getCpuValues(activity)
    val machineTypes = ArchDefinitions.getMachineTypeValues(activity)
    val vgaValues = ArchDefinitions.getVGAValues(activity)
    val soundValues = ArrayList<String>().apply {
        add("None")
        addAll(ArchDefinitions.getSoundcards(activity))
    }
    val nicValues = ArchDefinitions.getNetworkDevices(activity)
    val keyboards = ArchDefinitions.getKeyboardValues(activity)
    val mice = ArchDefinitions.getMouseValues(activity)
    val uiValues = ArchDefinitions.getUIValues()
    val bootDevices = ArrayList<String>().apply {
        add("Default")
        add("CDROM")
        add("Hard Disk")
        if (Config.enableEmulatedFloppy) add("Floppy")
    }
    val networks = listOf("None", "User", "TAP")
    private val firmwareValues = listOf("Default", "OVMF x64", "OVMF ia32")
    private val firmwareLabels = listOf(
        activity.getString(R.string.firmware_default),
        activity.getString(R.string.firmware_ovmf_x64),
        activity.getString(R.string.firmware_ovmf_ia32)
    )
    val cpuNums = (1..Config.MAX_CPU_NUM).map { it.toString() }
    val ramValues = ArrayList<String>().apply {
        add("4")
        var v = 8
        while (v <= 2048) {
            add(v.toString())
            v += 8
        }
    }

    fun diskControllerLabel(value: String) =
        diskControllerLabels.getOrElse(diskControllerValues.indexOf(value)) { "IDE" }

    fun diskControllerValue(label: String) =
        diskControllerValues.getOrElse(diskControllerLabels.indexOf(label)) { "ide" }

    fun cdControllerLabel(value: String) =
        cdControllerLabels.getOrElse(cdControllerValues.indexOf(value)) { "IDE" }

    fun cdControllerValue(label: String) =
        cdControllerValues.getOrElse(cdControllerLabels.indexOf(label)) { "ide" }

    fun firmwareLabel(value: String) =
        firmwareLabels.getOrElse(firmwareValues.indexOf(value)) { firmwareLabels[0] }

    fun firmwareValue(label: String) =
        firmwareValues.getOrElse(firmwareLabels.indexOf(label)) { firmwareValues[0] }

    val firmwareLabelsList: List<String> get() = firmwareLabels
}

// ------------------------------------------------------------------ summaries

private fun drivePart(path: String?, drive: String, allowEmpty: Boolean): String? {
    if (path == null) return null
    if (path.isEmpty() || path == "None")
        return if (allowEmpty) "$drive: Empty" else null
    return drive + ": " + File(path).name
}

private fun joinPart(existing: String?, item: String?): String? {
    if (existing == null) return item
    if (item == null) return existing
    return "$existing, $item"
}

private fun storageSummary(activity: LimboActivity, s: EditorState): String {
    var text: String? = null
    text = joinPart(text, drivePart(s.hda, "HDA", false))
    text = joinPart(text, drivePart(s.hdb, "HDB", false))
    text = joinPart(text, drivePart(s.hdc, "HDC", false))
    text = joinPart(text, drivePart(s.hdd, "HDD", false))
    if (Config.enableSharedFolder)
        text = joinPart(text, drivePart(s.shared, activity.getString(R.string.SharedFolder), false))
    return if (text == null || text == "'") activity.getString(R.string.none_label) else text
}

private fun bootSummary(s: EditorState): String {
    var text = "Boot from: " + s.boot
    text = joinPart(text, drivePart(s.kernel, "kernel", false)) ?: text
    text = joinPart(text, drivePart(s.initrd, "initrd", false)) ?: text
    text = joinPart(text, drivePart(s.append, "append", false)) ?: text
    return text
}

private fun accelLabel(s: EditorState): String = when {
    s.kvm -> "KVM"
    s.mttcg -> "MTTCG"
    else -> "TCG"
}

private fun boardSummary(s: EditorState): String {
    var text = s.machineType.ifEmpty { "Default" } + " · " + s.cpu +
            " · " + s.cpuNum + "×" + s.cpuThreads +
            " · " + s.memory + " MB"
    if (s.acpi) text += " · ACPI off"
    if (s.hpet) text += " · HPET off"
    if (s.tsc) text += " · TSC off"
    return text
}

private fun uiSummary(activity: LimboActivity, s: EditorState): String {
    var text = s.ui
    if (s.ui == "VNC")
        text += " · " + activity.composeVncAddress() + ":" + Config.defaultVNCPort
    if (s.keyboard != null) text += " · " + s.keyboard
    if (s.mouse != null) text += " · " + s.mouse
    return text
}

private fun networkSummary(activity: LimboActivity, s: EditorState): String {
    val netLabel = if (s.net == "None" || s.net.isEmpty())
        activity.getString(R.string.none_label) else s.net
    var text = activity.getString(R.string.Network) + ": " + netLabel
    if (s.net != "None") {
        text += ", " + activity.getString(R.string.NicCard) + ": " + s.nic
        text += ", " + activity.getString(R.string.DNSServer) + ": " + s.dns
        if (!s.hostFwd.isNullOrEmpty())
            text += ", " + activity.getString(R.string.HostForward) + ": " + s.hostFwd
    }
    return text
}

private fun extraSummary(activity: LimboActivity, s: EditorState): String =
    if (!s.extra.isNullOrEmpty())
        activity.getString(R.string.ExtraParams) + ": " + s.extra else ""

// ------------------------------------------------------------------ cards & rows

@Composable
private fun EditorTopBar(activity: LimboActivity, state: EditorState) {
    var showCommand by remember { mutableStateOf(false) }
    var command by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { activity.composeCancelEditor() }) {
                Icon(painterResource(R.drawable.ic_arrow_back), null,
                    tint = MaterialTheme.colorScheme.onPrimary)
            }
            Text(
                if (state.title.isNotEmpty()) state.title
                else stringResource(if (state.creating) R.string.compose_new_vm else R.string.compose_edit_vm),
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = {
                command = activity.composeExportCommand()
                showCommand = true
            }) {
                Icon(painterResource(R.drawable.ic_terminal), stringResource(R.string.export_command),
                    tint = MaterialTheme.colorScheme.onPrimary)
            }
            IconButton(onClick = { activity.composeFinishEditor() }) {
                Icon(painterResource(R.drawable.ic_check), stringResource(R.string.done),
                    tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }

    if (showCommand) {
        ExportCommandDialog(
            command = command,
            title = stringResource(R.string.export_command),
            warning = stringResource(R.string.export_command_warning),
            emptyText = stringResource(R.string.export_command_empty),
            copyText = stringResource(R.string.copy),
            copiedText = stringResource(R.string.copied),
            onDismiss = { showCommand = false }
        )
    }
}

/** Read-only view of the generated qemu command line, with a copy button. */
@Composable
private fun ExportCommandDialog(
    command: String?,
    title: String,
    warning: String,
    emptyText: String,
    copyText: String,
    copiedText: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(warning, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                if (command.isNullOrEmpty()) {
                    Text(emptyText, fontSize = 14.sp)
                } else {
                    SelectionContainer {
                        Text(command, fontSize = 11.sp, lineHeight = 16.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = {
            if (!command.isNullOrEmpty()) {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("qemu", command))
                    copied = true
                }) { Text(if (copied) copiedText else copyText) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) }
        }
    )
}

@Composable
private fun CompactSectionCard(icon: Int, title: String, summary: String, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(icon), null, Modifier.size(26.dp),
                tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (summary.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(summary, fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(6.dp))
            Icon(painterResource(R.drawable.ic_arrow_drop_down), null,
                Modifier.size(22.dp).rotate(-90f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun optionLabel(value: String): String = when (value) {
    "", "None" -> stringResource(R.string.none_label)
    "New" -> stringResource(R.string.new_label)
    else -> value
}

@Composable
private fun DropField(value: String, options: List<String>, onSelect: (String) -> Unit,
                       modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(optionLabel(value), fontSize = 15.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f))
            Icon(painterResource(R.drawable.ic_arrow_drop_down), null,
                Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(optionLabel(option)) }, onClick = {
                    expanded = false
                    onSelect(option)
                })
            }
        }
    }
}

@Composable
private fun DropRow(icon: Int?, label: String, value: String, options: List<String>,
                    onSelect: (String) -> Unit, onIconClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.width(150.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    painterResource(icon), null,
                    Modifier
                        .size(20.dp)
                        .then(if (onIconClick != null) Modifier.clickable { onIconClick() } else Modifier)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(label, fontSize = 15.sp)
        }
        DropField(value, options, onSelect, Modifier.weight(1f))
    }
}

/** Strips the trailing colon the legacy labels carry, so rows read like titles. */
private fun cleanLabel(text: String): String = text.trimEnd(' ', ':', '：')

/** One board setting row on a white card; the shape can be segmented for grouped rows. */
@Composable
private fun BoardItemCard(
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    content: @Composable () -> Unit
) {
    val dark = limboDark(LocalContext.current)
    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = if (dark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White,
        shadowElevation = if (dark) 0.dp else 1.dp
    ) {
        Column(Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
private fun BoardSectionDivider() {
    HorizontalDivider(
        Modifier.padding(vertical = 10.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

/** ListItem with a headline, the current value as supporting text, and a ChevronRight. */
@Composable
private fun PickerRow(label: String, value: String, onClick: () -> Unit) {
    ListItem(
        supportingContent = if (value.isNotEmpty()) {
            {
                Text(value, fontSize = 13.sp, lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else null,
        trailingContent = {
            Icon(painterResource(R.drawable.ic_chevron_right), null,
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        elevation = ListItemDefaults.elevation(),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 60.dp)
            .clickable { onClick() }
    ) {
        Text(label, fontSize = 15.sp, lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** ListItem with the checkbox in the trailing slot; the whole row toggles it. */
@Composable
private fun CheckRowCard(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        trailingContent = {
            Checkbox(checked = checked, onCheckedChange = null)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        elevation = ListItemDefaults.elevation(),
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }
    ) {
        Text(label, fontSize = 15.sp, lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Memory field: an ExposedDropdownMenuBox around an editable OutlinedTextField.
 * The box itself takes typed input (debounced so a three digit value is one
 * write, not three); its labelled trailing arrow opens the preset sizes.
 */
@Composable
private fun MemoryRow(label: String, value: String, presets: List<String>,
                      onCommit: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        if (text != value) {
            delay(600)
            val amount = text.toIntOrNull()
            if (amount != null && amount > 0) onCommit(text)
        }
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { input ->
                if (input.length <= 6 && input.all { it.isDigit() }) text = input
            },
            label = { Text(label) },
            trailingIcon = { Spacer(Modifier.width(40.dp)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                textAlign = TextAlign.End
            ),
            modifier = Modifier.fillMaxWidth()
        )
        // The preset arrow is its own touch target above the text field, so tapping
        // the arrow always opens the menu while the rest of the field edits text.
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .size(48.dp)
                .clickable { expanded = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(R.drawable.ic_arrow_drop_down), null,
                Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                presets.forEach { preset ->
                    DropdownMenuItem(text = { Text(preset) }, onClick = {
                        expanded = false
                        text = preset
                        onCommit(preset)
                    })
                }
            }
        }
    }
}

/** Acceleration chooser, opened straight from its card. */
@Composable
private fun AccelPickerDialog(selected: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.accel_type)) },
        text = {
            Column {
                OptionRow("TCG", selected == "TCG") { onPick("TCG") }
                OptionRow("MTTCG", selected == "MTTCG") { onPick("MTTCG") }
                OptionRow("KVM", selected == "KVM") { onPick("KVM") }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        }
    )
}

/** Plain list dialog used by the board rows; the current value is ticked. */
@Composable
private fun OptionPickerDialog(title: String, options: List<String>, selected: String,
                               onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEach { option ->
                    OptionRow(option, option == selected) { onPick(option) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        }
    )
}

/** Switches the acceleration mode: MTTCG and KVM are mutually exclusive flags. */
private fun setAccel(activity: LimboActivity, mode: String) {
    activity.composeFieldChange(MachineProperty.ENABLE_MTTCG, mode == "MTTCG")
    activity.composeFieldChange(MachineProperty.ENABLE_KVM, mode == "KVM")
}

@Composable
private fun OptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (selected) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit,
                     checkFirst: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (checkFirst) {
            Checkbox(checked = checked, onCheckedChange = onChange)
            Spacer(Modifier.width(4.dp))
        }
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (!checkFirst) Checkbox(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun TextRow(icon: Int?, label: String, value: String?, hint: String,
                    onCommit: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value ?: "") }
    LaunchedEffect(text) {
        if (text != (value ?: "")) {
            delay(400)
            onCommit(text)
        }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.width(140.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(painterResource(icon), null, Modifier.size(20.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(label, fontSize = 15.sp)
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.End),
            placeholder = { Text(hint, fontSize = 13.sp) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DriveRow(activity: LimboActivity, icon: Int, label: String, path: String?,
                     fileType: Machine.FileType, checkable: Boolean, checked: Boolean,
                     onToggle: ((Boolean) -> Unit)?, onInterface: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (checkable) {
            Checkbox(checked = checked, onCheckedChange = { onToggle?.invoke(it) })
            Spacer(Modifier.width(4.dp))
        }
        Row(Modifier.width(110.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null,
                Modifier.size(20.dp).clickable { onInterface() })
            Spacer(Modifier.width(5.dp))
            Text(label, fontSize = 15.sp)
        }
        DropField(
            path?.takeIf { it.isNotEmpty() && it != "None" }?.let { File(it).name } ?: "None",
            activity.composeDriveOptions(fileType).toList(),
            { choice -> activity.composeDriveChoice(fileType, choice) },
            Modifier.weight(1f)
        )
    }
}

// ------------------------------------------------------------------ details

@Composable
private fun UiDetails(activity: LimboActivity, s: EditorState, opt: EditorOptions) {
    DropRow(R.drawable.ic_keyboard, stringResource(R.string.keyboard), s.keyboard ?: "", opt.keyboards, onSelect = {
        activity.composeFieldChange(MachineProperty.KEYBOARD, it)
    })
    DropRow(R.drawable.ic_mouse, stringResource(R.string.mouse), s.mouse ?: "", opt.mice, onSelect = {
        activity.composeFieldChange(MachineProperty.MOUSE, it)
    })
    DropRow(R.drawable.ic_ui, cleanLabel(stringResource(R.string.display)), s.ui, opt.uiValues,
        onSelect = { activity.composeFieldChange(MachineProperty.UI, it) })
}

/** Rows of the board sheet that open a picker dialog when tapped. */
private enum class BoardPicker { MachineType, Cpu, Cores, Threads }

@Composable
private fun BoardDetails(activity: LimboActivity, s: EditorState, opt: EditorOptions) {
    var picker by remember { mutableStateOf<BoardPicker?>(null) }
    val machineType = s.machineType.ifEmpty { "Default" }
    val cpuModel = s.cpu.ifEmpty { "Default" }

    // Machine type: standalone card.
    BoardItemCard {
        PickerRow(cleanLabel(stringResource(R.string.ui_machine_type)), machineType) {
            picker = BoardPicker.MachineType
        }
    }
    BoardSectionDivider()
    // CPU model / cores / threads: one segmented group, top and bottom rounded only.
    BoardItemCard(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)) {
        PickerRow(cleanLabel(stringResource(R.string.ui_cpu_model)), cpuModel) {
            picker = BoardPicker.Cpu
        }
    }
    Spacer(Modifier.height(6.dp))
    BoardItemCard(RoundedCornerShape(0.dp)) {
        PickerRow(cleanLabel(stringResource(R.string.ui_cpu_cores)), s.cpuNum) {
            picker = BoardPicker.Cores
        }
    }
    Spacer(Modifier.height(6.dp))
    BoardItemCard(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)) {
        PickerRow(cleanLabel(stringResource(R.string.ui_cpu_threads)), s.cpuThreads) {
            picker = BoardPicker.Threads
        }
    }
    BoardSectionDivider()
    // Memory: no card background, placed directly.
    MemoryRow(stringResource(R.string.ui_ram_memory), s.memory, opt.ramValues) {
        activity.composeFieldChange(MachineProperty.MEMORY, it)
    }
    BoardSectionDivider()
    // HPET / TSC / ACPI: segmented group.
    BoardItemCard(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)) {
        CheckRowCard(stringResource(R.string.ui_disable_hpet), s.hpet) {
            activity.composeFieldChange(MachineProperty.DISABLE_HPET, it)
        }
    }
    Spacer(Modifier.height(6.dp))
    BoardItemCard(RoundedCornerShape(0.dp)) {
        CheckRowCard(stringResource(R.string.ui_disable_tsc), s.tsc) {
            activity.composeFieldChange(MachineProperty.DISABLE_TSC, it)
        }
    }
    Spacer(Modifier.height(6.dp))
    BoardItemCard(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)) {
        CheckRowCard(stringResource(R.string.ui_disable_acpi), s.acpi) {
            activity.composeFieldChange(MachineProperty.DISABLE_ACPI, it)
        }
    }

    val open = picker
    if (open != null) {
        val title: String
        val options: List<String>
        when (open) {
            BoardPicker.MachineType -> { title = cleanLabel(stringResource(R.string.ui_machine_type)); options = opt.machineTypes }
            BoardPicker.Cpu -> { title = cleanLabel(stringResource(R.string.ui_cpu_model)); options = opt.cpuValues }
            BoardPicker.Cores -> { title = cleanLabel(stringResource(R.string.ui_cpu_cores)); options = opt.cpuNums }
            BoardPicker.Threads -> {
                title = cleanLabel(stringResource(R.string.ui_cpu_threads))
                val cores = s.cpuNum.toIntOrNull() ?: 1
                options = (1..cores).filter { cores % it == 0 }.map { it.toString() }
            }
        }
        val current = when (open) {
            BoardPicker.MachineType -> machineType
            BoardPicker.Cpu -> cpuModel
            BoardPicker.Cores -> s.cpuNum
            BoardPicker.Threads -> s.cpuThreads
        }
        OptionPickerDialog(title, options, current, onPick = { choice ->
            picker = null
            when (open) {
                BoardPicker.MachineType -> activity.composeFieldChange(MachineProperty.MACHINETYPE, choice)
                BoardPicker.Cpu -> activity.composeFieldChange(MachineProperty.CPU, choice)
                BoardPicker.Cores -> {
                    activity.composeFieldChange(MachineProperty.CPUNUM, choice)
                    // a thread count that no longer divides the cores would make qemu
                    // refuse to start, so fall back to one thread
                    val cores = choice.toIntOrNull() ?: 1
                    val threads = s.cpuThreads.toIntOrNull() ?: 1
                    if (threads > cores || cores % threads != 0)
                        activity.composeFieldChange(MachineProperty.CPU_THREADS, "1")
                }
                BoardPicker.Threads -> activity.composeFieldChange(MachineProperty.CPU_THREADS, choice)
            }
        }, onDismiss = { picker = null })
    }
}

@Composable
private fun StorageDetails(activity: LimboActivity, s: EditorState) {
    DriveRow(activity, R.drawable.ic_harddisk, stringResource(R.string.ui_hard_disk_a), s.hda,
        Machine.FileType.HDA, false, false, null) {
        activity.composePromptDriveInterface(MachineProperty.HDA)
    }
    DriveRow(activity, R.drawable.ic_harddisk, stringResource(R.string.ui_hard_disk_b), s.hdb,
        Machine.FileType.HDB, false, false, null) {
        activity.composePromptDriveInterface(MachineProperty.HDB)
    }
    DriveRow(activity, R.drawable.ic_harddisk, stringResource(R.string.ui_hard_disk_c), s.hdc,
        Machine.FileType.HDC, false, false, null) {
        activity.composePromptDriveInterface(MachineProperty.HDC)
    }
    DriveRow(activity, R.drawable.ic_harddisk, stringResource(R.string.ui_hard_disk_d), s.hdd,
        Machine.FileType.HDD, false, false, null) {
        activity.composePromptDriveInterface(MachineProperty.HDD)
    }
    if (Config.enableSharedFolder) {
        DriveRow(activity, R.drawable.ic_folder, stringResource(R.string.ui_shared_folder), s.shared,
            Machine.FileType.SHARED_DIR, false, false, null) {}
    }
    Text(stringResource(R.string.ui_removable), fontSize = 15.sp,
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
    DriveRow(activity, R.drawable.ic_cdrom, stringResource(R.string.ui_cdrom), s.cd,
        Machine.FileType.CDROM, true, s.cdEnabled,
        { on -> activity.composeFieldChange(MachineProperty.DRIVE_ENABLED,
            arrayOf<Any?>(MachineProperty.CDROM, on)) }) {
        activity.composePromptDriveInterface(MachineProperty.CDROM)
    }
    if (Config.enableEmulatedFloppy) {
        DriveRow(activity, R.drawable.ic_floppy, stringResource(R.string.ui_floppy_a), s.fda,
            Machine.FileType.FDA, true, s.fdaEnabled,
            { on -> activity.composeFieldChange(MachineProperty.DRIVE_ENABLED,
                arrayOf<Any?>(MachineProperty.FDA, on)) }) {}
        DriveRow(activity, R.drawable.ic_floppy, stringResource(R.string.ui_floppy_b), s.fdb,
            Machine.FileType.FDB, true, s.fdbEnabled,
            { on -> activity.composeFieldChange(MachineProperty.DRIVE_ENABLED,
                arrayOf<Any?>(MachineProperty.FDB, on)) }) {}
    }
    if (Config.enableEmulatedSDCard) {
        DriveRow(activity, R.drawable.ic_sdcard, stringResource(R.string.ui_sd_card), s.sd,
            Machine.FileType.SD, true, s.sdEnabled,
            { on -> activity.composeFieldChange(MachineProperty.DRIVE_ENABLED,
                arrayOf<Any?>(MachineProperty.SD, on)) }) {}
    }
}

@Composable
private fun BootDetails(activity: LimboActivity, s: EditorState, opt: EditorOptions) {
    DropRow(R.drawable.ic_drives, stringResource(R.string.ui_boot_from_device), s.boot,
        opt.bootDevices, onSelect = {
        activity.composeFieldChange(MachineProperty.BOOT_CONFIG, it)
    })
    DropRow(R.drawable.ic_firmware, stringResource(R.string.ui_firmware),
        opt.firmwareLabel(s.firmware), opt.firmwareLabelsList, onSelect = {
        activity.composeFieldChange(MachineProperty.FIRMWARE, opt.firmwareValue(it))
    })
    DriveRow(activity, R.drawable.ic_sysfile, stringResource(R.string.ui_kernel), s.kernel,
        Machine.FileType.KERNEL, false, false, null) {}
    DriveRow(activity, R.drawable.ic_sysfile, stringResource(R.string.ui_initrd), s.initrd,
        Machine.FileType.INITRD, false, false, null) {}
    TextRow(null, stringResource(R.string.ui_append), s.append, "ie: root=/dev/sda1", onCommit = {
        activity.composeFieldChange(MachineProperty.APPEND, it)
    })
}

@Composable
private fun GraphicsDetails(activity: LimboActivity, s: EditorState, opt: EditorOptions) {
    DropRow(R.drawable.ic_screen, stringResource(R.string.ui_video_display), s.vga, opt.vgaValues, onSelect = {
        activity.composeFieldChange(MachineProperty.VGA, it)
    })
}

@Composable
private fun AudioDetails(activity: LimboActivity, s: EditorState, opt: EditorOptions) {
    DropRow(R.drawable.ic_audiocard, stringResource(R.string.ui_sound_card), s.sound,
        opt.soundValues, onSelect = {
        activity.composeFieldChange(MachineProperty.SOUNDCARD, it)
    })
}

@Composable
private fun NetworkDetails(activity: LimboActivity, s: EditorState, opt: EditorOptions) {
    DropRow(R.drawable.ic_network, stringResource(R.string.ui_network_backend), s.net, opt.networks, onSelect = {
        activity.composeFieldChange(MachineProperty.NETCONFIG, it)
    })
    DropRow(R.drawable.ic_networkcard, stringResource(R.string.ui_network_card), s.nic,
        opt.nicValues, onSelect = {
        activity.composeFieldChange(MachineProperty.NICCONFIG, it)
    })
    TextRow(R.drawable.ic_dnsserver, stringResource(R.string.ui_dns_server), s.dns,
        stringResource(R.string.ui_default_dns)) {
        activity.composeSetDns(it)
    }
    TextRow(null, stringResource(R.string.ui_host_forward), s.hostFwd,
        "tcp:hostport1:guestport1,udp:...", onCommit = {
        activity.composeFieldChange(MachineProperty.HOSTFWD, it)
    })
}

@Composable
private fun AdvancedDetails(activity: LimboActivity, s: EditorState) {
    TextRow(R.drawable.ic_advanced, stringResource(R.string.ui_extra_params), s.extra,
        "ie: root=/dev/sda1", onCommit = {
        activity.composeFieldChange(MachineProperty.EXTRA_PARAMS, it)
    })
}
