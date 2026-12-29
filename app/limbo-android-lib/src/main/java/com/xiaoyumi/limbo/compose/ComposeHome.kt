@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.xiaoyumi.limbo.compose

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limbo.emu.lib.R
import com.xiaoyumi.limbo.files.FileUtils
import com.xiaoyumi.limbo.main.LimboActivity
import com.xiaoyumi.limbo.main.LimboApplication
import com.xiaoyumi.limbo.main.Config
import com.xiaoyumi.limbo.machine.Machine
import com.xiaoyumi.limbo.machine.MachineController
import com.xiaoyumi.limbo.network.NetworkUtils
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt
import androidx.compose.material3.AlertDialog

private enum class HomeTab { Home, Overview }

private data class VmItem(
    val name: String,
    val disk: String?,
    val arch: String,
    val running: Boolean
)

private fun loadMachines(activity: LimboActivity): List<VmItem> {
    val controller = MachineController.getInstance()
    val runningName = if (controller.isRunning()) controller.machineName else null
    val list = ArrayList<VmItem>()
    for (name in controller.storedMachines ?: ArrayList<String>()) {
        val machine = try {
            controller.getMachineByName(name)
        } catch (t: Throwable) {
            null
        }
        val disk = machine?.hdaImagePath ?: machine?.cdImagePath
        val arch = machine?.arch ?: LimboApplication.arch?.toString() ?: "x86_64"
        list.add(VmItem(name, disk, arch, name == runningName))
    }
    return list
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun LimboHomeScreen(activity: LimboActivity) {
    var tab by remember { mutableStateOf(HomeTab.Home) }
    var machines by remember { mutableStateOf(loadMachines(activity)) }
    // read the expressive specs here: they are @Composable and cannot be called
    // from inside the transitionSpec lambda
    val tabEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    LaunchedEffect(tab) {
        while (true) {
            machines = loadMachines(activity)
            delay(1000)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                NavigationBarItem(
                    selected = tab == HomeTab.Home,
                    onClick = { tab = HomeTab.Home },
                    icon = { Icon(painterResource(R.drawable.ic_home), null) },
                    label = { Text(stringResource(R.string.tab_home)) }
                )
                NavigationBarItem(
                    selected = tab == HomeTab.Overview,
                    onClick = { tab = HomeTab.Overview },
                    icon = { Icon(painterResource(R.drawable.ic_performance), null) },
                    label = { Text(stringResource(R.string.tab_performance)) }
                )
            }
        },
        floatingActionButton = {
            if (tab == HomeTab.Home) {
                ExtendedFloatingActionButton(
                    onClick = { activity.promptMachineName(activity) },
                    icon = { Icon(painterResource(R.drawable.ic_add), null) },
                    text = { Text(stringResource(R.string.compose_new_vm)) }
                )
            }
        }
    ) { padding ->
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                // let the Material 3 Expressive motion scheme drive the transition
                fadeIn(tabEffectsSpec) togetherWith fadeOut(tabEffectsSpec)
            },
            label = "tab",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) { current ->
            when (current) {
                HomeTab.Home -> HomePage(activity, machines)
                HomeTab.Overview -> OverviewPage(activity, machines)
            }
        }
    }
}

@Composable
private fun HomePage(activity: LimboActivity, machines: List<VmItem>) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.compose_home_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.compose_home_subtitle, machines.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HomeMenuActions(activity)
        }
        Spacer(Modifier.height(12.dp))
        if (machines.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.home_no_machines),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(machines, key = { it.name }) { item ->
                    VmCard(activity, item, Modifier.animateItem())
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VmCard(activity: LimboActivity, item: VmItem, modifier: Modifier = Modifier) {
    var runningSheet by remember { mutableStateOf(false) }
    var stoppedSheet by remember { mutableStateOf(false) }
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { activity.composeStartVm(item.name) },
                onLongClick = {
                    if (item.running) runningSheet = true else stoppedSheet = true
                }
            )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (item.running) Color(0xFF41C07A)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    buildString {
                        append(item.arch)
                        if (item.disk != null) {
                            append(" · ")
                            append(File(item.disk).name)
                        } else {
                            append(" · ")
                            append(activity.getString(R.string.compose_no_disk))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { activity.composeEditVm(item.name) }) {
                Icon(
                    painterResource(R.drawable.ic_settings),
                    activity.getString(R.string.compose_edit),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { activity.composeDeleteVm(item.name) }) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    activity.getString(R.string.compose_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    if (runningSheet) {
        RunningMachineSheet(activity, item.name, onDismiss = { runningSheet = false })
    }
    if (stoppedSheet) {
        MachineSheet(activity, item.name, onDismiss = { stoppedSheet = false })
    }
}

@Composable
private fun OverviewPage(activity: LimboActivity, machines: List<VmItem>) {
    val context = LocalContext.current
    var storage by remember { mutableStateOf(0L to 0L) }
    var memory by remember { mutableStateOf(0L to 0L) }
    var tick by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            storage = readStorage()
            memory = readMemory(context)
            tick++
            delay(1500)
        }
    }

    val controller = MachineController.getInstance()
    val running = controller.isRunning()
    val statusText = statusLabel(activity, controller.currStatus)
    val machine: Machine? = controller.machine
    val vncOn = running && machine != null && machine.enableVNC == 1
    val vncAddress = if (vncOn) NetworkUtils.getVNCAddress(context) else null

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.tab_performance),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))

        UsageCard(
            title = stringResource(R.string.perf_storage),
            total = storage.first,
            free = storage.second
        )
        UsageCard(
            title = stringResource(R.string.perf_memory),
            total = memory.first,
            free = memory.second
        )

        InfoCard(title = stringResource(R.string.perf_qemu)) {
            InfoRow(stringResource(R.string.perf_version), LimboApplication.getQemuVersionString()?.trim() ?: "—")
            InfoRow(stringResource(R.string.perf_arch), LimboApplication.arch?.toString() ?: "—")
            InfoRow(stringResource(R.string.perf_status), statusText)
            if (running) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { activity.composeStopVm() }) {
                    Text(stringResource(R.string.perf_stop))
                }
            }
        }

        InfoCard(title = stringResource(R.string.perf_vnc)) {
            InfoRow(stringResource(R.string.perf_port), (5900 + Config.defaultVNCPort).toString())
            InfoRow(
                stringResource(R.string.perf_address),
                vncAddress ?: activity.getString(R.string.perf_vnc_off)
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun formatBytes(bytes: Long): String {
    val gb = bytes / 1024.0 / 1024.0 / 1024.0
    return if (gb >= 1) String.format(java.util.Locale.US, "%.1f GB", gb)
    else String.format(java.util.Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
}

private fun readStorage(): Pair<Long, Long> {
    return try {
        val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
        val total = stat.totalBytes
        val free = stat.availableBytes
        total to free
    } catch (t: Throwable) {
        0L to 0L
    }
}

private fun readMemory(context: Context): Pair<Long, Long> {
    return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        info.totalMem to info.availMem
    } catch (t: Throwable) {
        0L to 0L
    }
}

private fun statusLabel(activity: LimboActivity, status: MachineController.MachineStatus?): String {
    if (status == null) return activity.getString(R.string.perf_not_running)
    return when (status) {
        MachineController.MachineStatus.Running -> activity.getString(R.string.Running)
        MachineController.MachineStatus.Paused,
        MachineController.MachineStatus.Saving,
        MachineController.MachineStatus.SaveCompleted -> activity.getString(R.string.Paused)
        MachineController.MachineStatus.Stopped,
        MachineController.MachineStatus.Ready -> activity.getString(R.string.Stopped)
        else -> activity.getString(R.string.perf_not_running)
    }
}

@Composable
private fun UsageCard(title: String, total: Long, free: Long) {
    val used = (total - free).coerceAtLeast(0)
    val progress = if (total > 0) used.toFloat() / total.toFloat() else 0f
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                UsageRing(progress)
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f)) {
                    InfoRow(stringResource(R.string.perf_total), formatBytes(total))
                    Spacer(Modifier.height(8.dp))
                    InfoRow(stringResource(R.string.perf_used), formatBytes(used))
                    Spacer(Modifier.height(8.dp))
                    InfoRow(stringResource(R.string.perf_free), formatBytes(free))
                }
            }
        }
    }
}

@Composable
private fun UsageRing(progress: Float) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec<Float>(),
        label = "ring"
    )
    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            drawArc(
                color = Color(0x33808080),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color(0xFF5B6FA8),
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Text(
            "${(progress.coerceIn(0f, 1f) * 100).roundToInt()}%",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, fontSize = 15.sp)
    }
}

/** The old toolbar had Help + Install as icons and everything else in the overflow. */
@Composable
private fun HomeMenuActions(activity: LimboActivity) {
    var expanded by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(activity.composeVmRunning()) }

    LaunchedEffect(Unit) {
        while (true) {
            running = activity.composeVmRunning()
            delay(900)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { activity.composeMenuAction("help") }) {
            Icon(painterResource(R.drawable.ic_help), stringResource(R.string.help))
        }
        IconButton(onClick = { activity.composeMenuAction("install") }) {
            Icon(painterResource(R.drawable.ic_install), stringResource(R.string.InstallRoms))
        }
        Box {
            IconButton(onClick = { expanded = true }) {
                Text("⋮", style = MaterialTheme.typography.headlineMedium)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                if (!running) {
                    OverflowItem(activity, "export", R.drawable.ic_exportvms,
                        R.string.ExportMachines) { expanded = false }
                    OverflowItem(activity, "import", R.drawable.ic_importvms,
                        R.string.ImportMachines) { expanded = false }
                }
                OverflowItem(activity, "import_bios", R.drawable.ic_firmware,
                    R.string.ImportBIOSFile) { expanded = false }
                OverflowItem(activity, "settings", R.drawable.ic_settings,
                    R.string.Settings) { expanded = false }
                OverflowItem(activity, "tools", R.drawable.ic_advanced,
                    R.string.advancedTools) { expanded = false }
                OverflowItem(activity, "viewlog", R.drawable.ic_terminal,
                    R.string.ViewLog) { expanded = false }
                OverflowItem(activity, "changelog", R.drawable.ic_refresh,
                    R.string.Changelog) { expanded = false }
                OverflowItem(activity, "license", R.drawable.ic_sysfile,
                    R.string.License) { expanded = false }
                OverflowItem(activity, "quit", R.drawable.ic_shutdown,
                    R.string.Exit) { expanded = false }
            }
        }
    }
}

@Composable
private fun OverflowItem(
    activity: LimboActivity,
    action: String,
    icon: Int,
    label: Int,
    onClose: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(painterResource(icon), null) },
        onClick = {
            onClose()
            activity.composeMenuAction(action)
        }
    )
}

// ------------------------------------------------- machine long-press sheets

@Composable
private fun SheetSection(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 20.dp, bottom = 2.dp)
    )
}

@Composable
private fun SheetRow(
    icon: Int,
    title: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit = {},
    onClick: (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
            if (!subtitle.isNullOrEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing()
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RunningMachineSheet(activity: LimboActivity, name: String, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var powerDialog by remember { mutableStateOf(false) }
    val cdEnabled = activity.composeRunningCdEnabled()
    val cdLabel = if (cdEnabled) activity.composeRunningCdLabel()
    else activity.getString(R.string.run_menu_cdrom_disabled)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text(name, style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.runningVm),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )

            SheetSection(stringResource(R.string.run_menu_manage))
            SheetRow(
                R.drawable.ic_screen,
                stringResource(R.string.run_menu_connect),
                stringResource(R.string.run_menu_connect_desc)
            ) {
                onDismiss()
                activity.composeRunningAction("connect")
            }

            SheetSection(stringResource(R.string.run_menu_options))
            SheetRow(
                R.drawable.ic_shutdown,
                stringResource(R.string.run_menu_power),
                stringResource(R.string.run_menu_power_desc)
            ) { powerDialog = true }
            SheetRow(
                R.drawable.ic_screen,
                stringResource(R.string.run_menu_screenshot),
                stringResource(R.string.run_menu_screenshot_desc)
            ) {
                onDismiss()
                activity.composeRunningAction("screenshot")
            }
            SheetRow(
                R.drawable.ic_terminal,
                stringResource(R.string.run_menu_console),
                stringResource(R.string.run_menu_console_desc)
            ) {
                onDismiss()
                activity.composeRunningAction("console")
            }
            SheetRow(R.drawable.ic_pause, stringResource(R.string.run_menu_pause)) {
                onDismiss()
                activity.composeRunningAction("pause")
            }

            SheetSection(stringResource(R.string.run_menu_media))
            SheetRow(
                R.drawable.ic_cdrom,
                stringResource(R.string.run_menu_cdrom),
                cdLabel,
                enabled = cdEnabled,
                trailing = {
                    if (cdEnabled) {
                        FilledIconButton(
                            onClick = { activity.composeRunningAction("eject_cdrom") },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_eject),
                                activity.getString(R.string.run_menu_eject),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                onClick = if (cdEnabled) ({ activity.composeRunningAction("cdrom") }) else null
            )
            SheetRow(
                R.drawable.ic_drives,
                stringResource(R.string.run_menu_other_devices)
            ) {
                onDismiss()
                activity.composeRunningAction("other_devices")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (powerDialog) {
        AlertDialog(
            onDismissRequest = { powerDialog = false },
            title = { Text(stringResource(R.string.run_menu_power)) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.ShutdownVM),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                powerDialog = false
                                onDismiss()
                                activity.composeRunningAction("shutdown")
                            }
                            .padding(vertical = 14.dp)
                    )
                    Text(
                        stringResource(R.string.ResetVM),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                powerDialog = false
                                onDismiss()
                                activity.composeRunningAction("restart")
                            }
                            .padding(vertical = 14.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { powerDialog = false }) {
                    Text(stringResource(R.string.run_menu_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MachineSheet(activity: LimboActivity, name: String, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text(name, style = MaterialTheme.typography.headlineSmall)
            SheetRow(R.drawable.ic_settings, activity.getString(R.string.edit_machine)) {
                onDismiss()
                activity.composeEditVm(name)
            }
            SheetRow(
                R.drawable.ic_delete,
                activity.getString(R.string.DeleteMachine)
            ) {
                onDismiss()
                activity.composeDeleteVm(name)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
