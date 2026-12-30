package com.example.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.NeonRgbApplication
import com.example.data.ble.BleConnectionState
import com.example.data.ble.DiagnosticLevel
import com.example.data.ble.DiscoveredBleDevice
import com.example.domain.protocol.ChecksumMode
import com.example.domain.protocol.PreferredWriteType
import com.example.domain.protocol.ProtocolConfig
import com.example.domain.protocol.ProtocolType
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.NeonUiState

private enum class DevicesTab(val label: String) {
    SCAN("Scan"),
    INFO("Device Info"),
    PROTOCOL("Protocol"),
    LOGS("Diagnostics"),
}

@Composable
fun DevicesScreen(
    state: NeonUiState,
    onRefreshEnvironment: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnect: (DiscoveredBleDevice) -> Unit,
    onReconnectLast: () -> Unit,
    onDisconnect: () -> Unit,
    onUpdateProtocol: (ProtocolConfig) -> Unit,
    onSendRawHex: (String) -> Unit,
    onClearDiagnostics: () -> Unit,
    onAutoReconnectChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onPureOledChange: (Boolean) -> Unit,
    onResetSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bleService = (context.applicationContext as NeonRgbApplication).container.bleService
    var selectedTab by remember { mutableStateOf(DevicesTab.SCAN) }
    var showResetDialog by remember { mutableStateOf(false) }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshEnvironment()
        if (bleService.hasBlePermissions()) {
            onStartScan()
        }
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshEnvironment()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "BLUETOOTH & SETUP",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "Real BLE GATT scanning, protocol UUIDs & live diagnostics",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        // Sub-section Switcher Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DevicesTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                            selectedLabelColor = NeonCyan,
                        ),
                    )
                }
            }
        }

        when (selectedTab) {
            DevicesTab.SCAN -> {
                // Status & Primary Scan Action Card
                item {
                    val isScanning = state.connectionState is BleConnectionState.Scanning
                    val connectedInfo = (state.connectionState as? BleConnectionState.Connected)?.info

                    NeonGlassCard(
                        glowAccent = when (state.connectionState) {
                            is BleConnectionState.Connected -> NeonGreen
                            is BleConnectionState.Scanning, is BleConnectionState.Connecting -> NeonCyan
                            is BleConnectionState.Error -> NeonCoral
                            else -> null
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (val cs = state.connectionState) {
                                        is BleConnectionState.Connected -> cs.info.name
                                        is BleConnectionState.Scanning -> "Scanning Nearby BLE…"
                                        is BleConnectionState.Connecting -> "Connecting to ${cs.deviceName}…"
                                        is BleConnectionState.Reconnecting -> "Reconnecting (${cs.attempt}/3)…"
                                        is BleConnectionState.BluetoothDisabled -> "Bluetooth is Turned Off"
                                        is BleConnectionState.PermissionRequired -> "BLE Permission Needed"
                                        is BleConnectionState.BluetoothUnsupported -> "No BLE Hardware"
                                        is BleConnectionState.Error -> "Connection Error"
                                        is BleConnectionState.Disconnected -> "Ready to Scan"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = when (val cs = state.connectionState) {
                                        is BleConnectionState.Connected -> "${cs.info.address} • ${cs.info.rssi} dBm • MTU ${cs.info.negotiatedMtu}"
                                        is BleConnectionState.Error -> cs.message
                                        is BleConnectionState.PermissionRequired -> "Grant Bluetooth Scan & Connect to discover LED strips"
                                        is BleConnectionState.BluetoothDisabled -> "Enable Bluetooth to connect to your neon controller"
                                        else -> "Active protocol: ${state.protocolConfig.protocolType.displayName}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (state.connectionState is BleConnectionState.Error) NeonCoral else TextSecondary,
                                )
                            }
                            if (isScanning || state.connectionState is BleConnectionState.Connecting) {
                                CircularProgressIndicator(
                                    color = NeonCyan,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            when (state.connectionState) {
                                is BleConnectionState.PermissionRequired -> {
                                    NeonGradientButton(
                                        text = "Grant Permissions",
                                        onClick = { blePermissionLauncher.launch(bleService.requiredBlePermissions()) },
                                        testTag = "grant_ble_permission_button",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                is BleConnectionState.BluetoothDisabled -> {
                                    NeonGradientButton(
                                        text = "Enable Bluetooth",
                                        onClick = {
                                            enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                        },
                                        colors = listOf(NeonAmber, NeonMagenta),
                                        testTag = "enable_bluetooth_button",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                else -> {
                                    NeonGradientButton(
                                        text = if (isScanning) "Stop Scan" else "Scan Devices",
                                        colors = if (isScanning) listOf(NeonCoral, NeonMagenta) else listOf(NeonCyan, NeonPurple),
                                        enabled = state.connectionState !is BleConnectionState.BluetoothUnsupported,
                                        onClick = {
                                            if (isScanning) {
                                                onStopScan()
                                            } else if (bleService.hasBlePermissions()) {
                                                onStartScan()
                                            } else {
                                                blePermissionLauncher.launch(bleService.requiredBlePermissions())
                                            }
                                        },
                                        testTag = "scan_ble_button",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            if (connectedInfo != null) {
                                Box(
                                    modifier = Modifier
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(NeonCoral.copy(alpha = 0.2f))
                                        .border(1.dp, NeonCoral.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                                        .clickable(onClick = onDisconnect)
                                        .padding(horizontal = 16.dp)
                                        .testTag("disconnect_ble_button"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Disconnect",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonCoral,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            } else if (!state.lastDeviceAddress.isNullOrBlank()) {
                                IconButton(
                                    onClick = onReconnectLast,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(GlassSurface)
                                        .border(1.dp, GlassBorder, RoundedCornerShape(16.dp)),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Reconnect last device",
                                        tint = NeonCyan,
                                    )
                                }
                            }
                        }
                    }
                }

                // Discovered Devices List
                item {
                    SectionHeader(title = "Discovered Devices (${state.discoveredDevices.size})")
                }
                if (state.discoveredDevices.isEmpty()) {
                    item {
                        NeonGlassCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = if (state.connectionState is BleConnectionState.BluetoothDisabled) {
                                        Icons.Rounded.BluetoothDisabled
                                    } else {
                                        Icons.Rounded.Bluetooth
                                    },
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(38.dp),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "No real BLE devices discovered yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Power on your RGB LED controller nearby and tap Scan Devices. This app never lists fake devices.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                } else {
                    items(state.discoveredDevices, key = { it.address }) { device ->
                        val isConnected = (state.connectionState as? BleConnectionState.Connected)?.info?.address == device.address
                        DiscoveredDeviceCard(
                            device = device,
                            isConnected = isConnected,
                            onConnect = { onConnect(device) },
                            onDisconnect = onDisconnect,
                        )
                    }
                }

                // App Settings Card
                item {
                    NeonGlassCard {
                        SectionHeader(title = "Preferences & Reset")
                        Spacer(Modifier.height(8.dp))
                        SettingSwitchRow(
                            title = "Auto-reconnect last controller",
                            subtitle = state.lastDeviceName ?: "No previous device saved",
                            checked = state.autoReconnect,
                            onCheckedChange = onAutoReconnectChange,
                        )
                        SettingSwitchRow(
                            title = "Haptic feedback",
                            subtitle = "Tactile pulse on power, colors & presets",
                            checked = state.hapticsEnabled,
                            onCheckedChange = onHapticsChange,
                        )
                        SettingSwitchRow(
                            title = "Pure OLED black mode",
                            subtitle = "Use #000000 true black canvas",
                            checked = state.pureOledMode,
                            onCheckedChange = onPureOledChange,
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NeonCoral.copy(alpha = 0.12f))
                                .border(1.dp, NeonCoral.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .clickable { showResetDialog = true }
                                .testTag("reset_settings_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Restore,
                                    contentDescription = null,
                                    tint = NeonCoral,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Reset All Settings",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonCoral,
                                )
                            }
                        }
                    }
                }
            }

            DevicesTab.INFO -> {
                item {
                    val info = (state.connectionState as? BleConnectionState.Connected)?.info
                    if (info == null) {
                        NeonGlassCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeveloperBoard,
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(40.dp),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Connect a controller to inspect hardware info",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Firmware, manufacturer, model, and battery level are displayed strictly when exposed by the device's GATT services.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    } else {
                        NeonGlassCard(glowAccent = NeonGreen) {
                            SectionHeader(title = "Connected Hardware")
                            Spacer(Modifier.height(10.dp))
                            InfoRow("Device Name", info.name)
                            InfoRow("MAC Address", info.address)
                            InfoRow("Signal Strength", "${info.rssi} dBm")
                            InfoRow("Negotiated MTU", "${info.negotiatedMtu} bytes (payload ${info.negotiatedMtu - 3}B)")
                            InfoRow("Write Characteristic", info.writeCharacteristicUuid ?: "None found")
                            InfoRow("Write Mode", info.writeModeLabel)
                            InfoRow("Notify Characteristic", info.notifyCharacteristicUuid ?: "Not used")
                            if (info.manufacturerName != null) InfoRow("Manufacturer", info.manufacturerName)
                            if (info.modelNumber != null) InfoRow("Model", info.modelNumber)
                            if (info.firmwareRevision != null) InfoRow("Firmware", info.firmwareRevision)
                            if (info.batteryPercent != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.BatteryChargingFull,
                                            contentDescription = null,
                                            tint = NeonGreen,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Battery Level", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                    Text("${info.batteryPercent}%", style = MaterialTheme.typography.labelMedium, color = NeonGreen)
                                }
                            } else {
                                InfoRow("Battery Level", "Not exposed by controller")
                            }
                        }
                    }
                }
                val services = (state.connectionState as? BleConnectionState.Connected)?.info?.services.orEmpty()
                if (services.isNotEmpty()) {
                    item { SectionHeader(title = "Discovered GATT Services (${services.size})") }
                    items(services, key = { it.uuid }) { svc ->
                        NeonGlassCard {
                            Text(
                                text = svc.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = NeonCyan,
                            )
                            Text(
                                text = svc.uuid,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                            Spacer(Modifier.height(8.dp))
                            svc.characteristics.forEach { ch ->
                                val props = buildList {
                                    if (ch.canWrite) add("WRITE")
                                    if (ch.canWriteWithoutResponse) add("WNR")
                                    if (ch.canNotify) add("NOTIFY")
                                    if (ch.canRead) add("READ")
                                }.joinToString(" • ").ifEmpty { "NONE" }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = ch.uuid.substring(4, 8).uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = props,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonPurple,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            DevicesTab.PROTOCOL -> {
                item {
                    ProtocolConfigCard(
                        config = state.protocolConfig,
                        onSave = onUpdateProtocol,
                    )
                }
            }

            DevicesTab.LOGS -> {
                item {
                    RawHexAndDiagnosticsHeader(
                        onSendRawHex = onSendRawHex,
                        onClear = onClearDiagnostics,
                        lastTxHex = state.lastTxHex,
                    )
                }
                if (state.diagnostics.isEmpty()) {
                    item {
                        NeonGlassCard {
                            Text(
                                text = "No BLE diagnostic events yet. Start scanning or change a color to inspect encoded hex packets.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                } else {
                    items(state.diagnostics, key = { it.id }) { entry ->
                        val color = when (entry.level) {
                            DiagnosticLevel.TX -> NeonCyan
                            DiagnosticLevel.RX -> NeonGreen
                            DiagnosticLevel.WARNING -> NeonAmber
                            DiagnosticLevel.ERROR -> NeonCoral
                            DiagnosticLevel.INFO -> TextSecondary
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0A0D18))
                                .border(1.dp, GlassBorder.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = entry.level.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = color,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(42.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = entry.formattedTime(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = Color(0xFF101424),
            title = {
                Text("Reset All Settings?", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            },
            text = {
                Text(
                    "This restores default presets, DIY effects, protocol UUIDs, colors, and preferences.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                NeonGradientButton(
                    text = "Reset",
                    colors = listOf(NeonCoral, NeonMagenta),
                    onClick = {
                        onResetSettings()
                        showResetDialog = false
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun DiscoveredDeviceCard(
    device: DiscoveredBleDevice,
    isConnected: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val signalColor = when {
        device.rssi >= -62 -> NeonGreen
        device.rssi >= -78 -> NeonCyan
        else -> NeonAmber
    }

    NeonGlassCard(
        glowAccent = if (isConnected) NeonGreen else if (device.isLikelyRgbController) NeonCyan else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(signalColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = signalColor,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (device.isLikelyRgbController) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "RGB",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SignalCellularAlt,
                            contentDescription = null,
                            tint = signalColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${device.rssi} dBm • ${device.address}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isConnected) NeonCoral.copy(alpha = 0.2f) else NeonCyan.copy(alpha = 0.2f))
                    .border(
                        1.dp,
                        if (isConnected) NeonCoral.copy(alpha = 0.6f) else NeonCyan.copy(alpha = 0.6f),
                        RoundedCornerShape(14.dp),
                    )
                    .clickable(onClick = if (isConnected) onDisconnect else onConnect)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isConnected) "Drop" else "Connect",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isConnected) NeonCoral else NeonCyan,
                )
            }
        }
    }
}

@Composable
private fun ProtocolConfigCard(
    config: ProtocolConfig,
    onSave: (ProtocolConfig) -> Unit,
) {
    var selectedType by remember(config) { mutableStateOf(config.protocolType) }
    var serviceUuid by remember(config) { mutableStateOf(config.serviceUuid) }
    var writeUuid by remember(config) { mutableStateOf(config.writeCharacteristicUuid) }
    var notifyUuid by remember(config) { mutableStateOf(config.notifyCharacteristicUuid) }
    var writeType by remember(config) { mutableStateOf(config.preferredWriteType) }
    var colorTemplate by remember(config) { mutableStateOf(config.customColorTemplate) }
    var powerTemplate by remember(config) { mutableStateOf(config.customPowerTemplate) }
    var checksumMode by remember(config) { mutableStateOf(config.checksumMode) }

    NeonGlassCard {
        SectionHeader(title = "Controller Protocol Adapter")
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProtocolType.entries.forEach { type ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = {
                        selectedType = type
                        serviceUuid = type.defaultServiceUuid
                        writeUuid = type.defaultWriteUuid
                        notifyUuid = type.defaultNotifyUuid
                    },
                    label = { Text(type.shortCode) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                        selectedLabelColor = NeonCyan,
                    ),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = selectedType.documentationNote,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(12.dp))
        ProtocolField("Service UUID", serviceUuid) { serviceUuid = it }
        Spacer(Modifier.height(8.dp))
        ProtocolField("Write Characteristic UUID", writeUuid) { writeUuid = it }
        Spacer(Modifier.height(8.dp))
        ProtocolField("Notify Characteristic UUID", notifyUuid) { notifyUuid = it }

        Spacer(Modifier.height(12.dp))
        SectionHeader(title = "Write Property")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PreferredWriteType.entries.forEach { wt ->
                FilterChip(
                    selected = writeType == wt,
                    onClick = { writeType = wt },
                    label = { Text(wt.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonPurple.copy(alpha = 0.22f),
                        selectedLabelColor = NeonCyan,
                    ),
                )
            }
        }

        if (selectedType == ProtocolType.CUSTOM_HEX) {
            Spacer(Modifier.height(12.dp))
            ProtocolField("Custom Color Template", colorTemplate) { colorTemplate = it }
            Spacer(Modifier.height(8.dp))
            ProtocolField("Custom Power Template", powerTemplate) { powerTemplate = it }
            Spacer(Modifier.height(10.dp))
            SectionHeader(title = "Checksum Mode")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChecksumMode.entries.forEach { cm ->
                    FilterChip(
                        selected = checksumMode == cm,
                        onClick = { checksumMode = cm },
                        label = { Text(cm.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonMagenta.copy(alpha = 0.2f),
                            selectedLabelColor = NeonMagenta,
                        ),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        NeonGradientButton(
            text = "Apply Protocol Config",
            onClick = {
                onSave(
                    config.copy(
                        protocolType = selectedType,
                        serviceUuid = serviceUuid.trim(),
                        writeCharacteristicUuid = writeUuid.trim(),
                        notifyCharacteristicUuid = notifyUuid.trim(),
                        preferredWriteType = writeType,
                        customColorTemplate = colorTemplate.trim(),
                        customPowerTemplate = powerTemplate.trim(),
                        checksumMode = checksumMode,
                    )
                )
            },
            testTag = "save_protocol_button",
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ProtocolField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelSmall.copy(color = TextPrimary),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = NeonCyan,
            unfocusedBorderColor = GlassBorder,
            focusedLabelColor = NeonCyan,
            unfocusedLabelColor = TextSecondary,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RawHexAndDiagnosticsHeader(
    onSendRawHex: (String) -> Unit,
    onClear: () -> Unit,
    lastTxHex: String?,
) {
    var rawHex by remember { mutableStateOf("7E 00 04 01 00 00 00 00 EF") }
    NeonGlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Live Packet Log", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    text = "Last TX: ${lastTxHex ?: "None"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                )
            }
            IconButton(onClick = onClear) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = "Clear diagnostics log",
                    tint = TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = rawHex,
                onValueChange = { rawHex = it },
                label = { Text("Send Raw Hex") },
                singleLine = true,
                textStyle = MaterialTheme.typography.labelSmall.copy(color = TextPrimary),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = GlassBorder,
                ),
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { onSendRawHex(rawHex) },
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(NeonCyan.copy(alpha = 0.2f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Send,
                    contentDescription = "Send raw hex command",
                    tint = NeonCyan,
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF05060C),
                checkedTrackColor = NeonCyan,
            ),
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
