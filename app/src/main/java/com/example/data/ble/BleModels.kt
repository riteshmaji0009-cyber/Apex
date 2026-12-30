package com.example.data.ble

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface BleConnectionState {
    data object BluetoothUnsupported : BleConnectionState
    data object PermissionRequired : BleConnectionState
    data object BluetoothDisabled : BleConnectionState
    data object Disconnected : BleConnectionState
    data object Scanning : BleConnectionState
    data class Connecting(val deviceName: String, val address: String) : BleConnectionState
    data class Reconnecting(val deviceName: String, val address: String, val attempt: Int) : BleConnectionState
    data class Connected(val info: DeviceHardwareInfo) : BleConnectionState
    data class Error(val message: String, val recoverable: Boolean = true) : BleConnectionState
}

data class DiscoveredBleDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val advertisedServiceUuids: List<String>,
    val isLikelyRgbController: Boolean,
    val lastSeenMillis: Long,
)

data class DiscoveredCharacteristicInfo(
    val uuid: String,
    val canWrite: Boolean,
    val canWriteWithoutResponse: Boolean,
    val canNotify: Boolean,
    val canRead: Boolean,
)

data class DiscoveredServiceInfo(
    val uuid: String,
    val label: String,
    val characteristics: List<DiscoveredCharacteristicInfo>,
)

/**
 * Hardware metadata actually exposed by the connected BLE controller via GATT.
 * Optional fields ([batteryPercent], [firmwareRevision], [manufacturerName], [modelNumber])
 * remain null when the device does not expose the corresponding standard characteristic.
 */
data class DeviceHardwareInfo(
    val name: String,
    val address: String,
    val rssi: Int,
    val negotiatedMtu: Int,
    val writeCharacteristicUuid: String?,
    val writeModeLabel: String,
    val notifyCharacteristicUuid: String?,
    val batteryPercent: Int? = null,
    val firmwareRevision: String? = null,
    val manufacturerName: String? = null,
    val modelNumber: String? = null,
    val services: List<DiscoveredServiceInfo> = emptyList(),
)

enum class DiagnosticLevel {
    INFO,
    TX,
    RX,
    WARNING,
    ERROR,
}

data class BleDiagnosticEntry(
    val id: Long,
    val timestampMillis: Long,
    val level: DiagnosticLevel,
    val message: String,
) {
    fun formattedTime(): String {
        val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        return fmt.format(Date(timestampMillis))
    }
}
