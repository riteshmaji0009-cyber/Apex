package com.example.data.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.domain.model.LightingEffect
import com.example.domain.model.RgbColor
import com.example.domain.protocol.PreferredWriteType
import com.example.domain.protocol.ProtocolAdapterFactory
import com.example.domain.protocol.ProtocolConfig
import com.example.domain.protocol.ProtocolType
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Real Android Bluetooth Low Energy (BLE) controller engine.
 *
 * Strictly decoupled from Jetpack Compose UI. Handles scanning, GATT connection,
 * MTU negotiation, service discovery, characteristic write-property inspection,
 * serialized write queueing, optional Device Information/Battery reads,
 * exponential-backoff auto-reconnect, and honest diagnostic logging.
 *
 * This class NEVER simulates successful hardware writes when disconnected.
 */
class BleControllerService(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _connectionState = MutableStateFlow<BleConnectionState>(BleConnectionState.Disconnected)
    val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredBleDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredBleDevice>> = _discoveredDevices.asStateFlow()

    private val _diagnostics = MutableStateFlow<List<BleDiagnosticEntry>>(emptyList())
    val diagnostics: StateFlow<List<BleDiagnosticEntry>> = _diagnostics.asStateFlow()

    private val _lastTxHex = MutableStateFlow<String?>(null)
    val lastTxHex: StateFlow<String?> = _lastTxHex.asStateFlow()

    private val logIdCounter = AtomicLong(1L)
    private val deviceMap = LinkedHashMap<String, DiscoveredBleDevice>()

    @Volatile private var activeConfig: ProtocolConfig = ProtocolConfig()
    @Volatile private var activeGatt: BluetoothGatt? = null
    @Volatile private var writeCharacteristic: BluetoothGattCharacteristic? = null
    @Volatile private var notifyCharacteristic: BluetoothGattCharacteristic? = null
    @Volatile private var negotiatedMtu: Int = DEFAULT_MTU
    @Volatile private var lastKnownRssi: Int = -65
    @Volatile private var autoReconnectEnabled: Boolean = true
    @Volatile private var lastConnectedAddress: String? = null
    @Volatile private var lastConnectedName: String? = null
    @Volatile private var userRequestedDisconnect: Boolean = false
    @Volatile private var currentDeviceInfo: DeviceHardwareInfo? = null

    private val pendingWrites = ConcurrentLinkedQueue<ByteArray>()
    private val pendingReads = ConcurrentLinkedQueue<BluetoothGattCharacteristic>()
    private val isGattBusy = AtomicBoolean(false)
    private var scanTimeoutJob: Job? = null
    private var connectTimeoutJob: Job? = null
    private var reconnectJob: Job? = null
    private var rssiPollJob: Job? = null
    private var receiverRegistered = false
    private var isScanningInternal = false

    private val adapterStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                when (state) {
                    BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                        stopScanInternal()
                        closeGatt()
                        _connectionState.value = BleConnectionState.BluetoothDisabled
                        appendLog(DiagnosticLevel.WARNING, "Bluetooth adapter turned off")
                    }
                    BluetoothAdapter.STATE_ON -> {
                        appendLog(DiagnosticLevel.INFO, "Bluetooth adapter is ON")
                        if (_connectionState.value is BleConnectionState.BluetoothDisabled) {
                            _connectionState.value = BleConnectionState.Disconnected
                        }
                        maybeAttemptAutoReconnect()
                    }
                }
            }
        }
    }

    init {
        registerAdapterReceiver()
        refreshEnvironmentState()
    }

    fun updateProtocolConfig(config: ProtocolConfig) {
        activeConfig = config
        appendLog(
            DiagnosticLevel.INFO,
            "Protocol adapter set to ${config.protocolType.displayName} (write UUID ${config.writeCharacteristicUuid.take(8)}…)",
        )
        activeGatt?.let { resolveTargetCharacteristics(it) }
    }

    fun setAutoReconnect(enabled: Boolean, lastAddress: String?, lastName: String?) {
        autoReconnectEnabled = enabled
        if (!lastAddress.isNullOrBlank()) {
            lastConnectedAddress = lastAddress
            lastConnectedName = lastName
        }
    }

    fun requiredBlePermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
    } else {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
    }

    fun hasBlePermissions(): Boolean = requiredBlePermissions().all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshEnvironmentState(): BleConnectionState {
        val state = when {
            bluetoothAdapter == null -> BleConnectionState.BluetoothUnsupported
            !hasBlePermissions() -> BleConnectionState.PermissionRequired
            !bluetoothAdapter.isEnabled -> BleConnectionState.BluetoothDisabled
            _connectionState.value is BleConnectionState.Connected -> _connectionState.value
            _connectionState.value is BleConnectionState.Connecting -> _connectionState.value
            _connectionState.value is BleConnectionState.Scanning -> _connectionState.value
            else -> BleConnectionState.Disconnected
        }
        _connectionState.value = state
        return state
    }

    @SuppressLint("MissingPermission")
    fun startScan(timeoutMs: Long = SCAN_TIMEOUT_MS) {
        val adapter = bluetoothAdapter ?: run {
            _connectionState.value = BleConnectionState.BluetoothUnsupported
            appendLog(DiagnosticLevel.ERROR, "Device does not report Bluetooth LE hardware")
            return
        }
        if (!hasBlePermissions()) {
            _connectionState.value = BleConnectionState.PermissionRequired
            appendLog(DiagnosticLevel.WARNING, "BLE scan blocked: runtime Bluetooth permission not granted")
            return
        }
        if (!adapter.isEnabled) {
            _connectionState.value = BleConnectionState.BluetoothDisabled
            appendLog(DiagnosticLevel.WARNING, "BLE scan blocked: Bluetooth adapter is disabled")
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            _connectionState.value = BleConnectionState.Error("BLE scanner unavailable on this adapter")
            appendLog(DiagnosticLevel.ERROR, "BluetoothLeScanner returned null")
            return
        }

        if (isScanningInternal) return
        stopScanInternal()

        synchronized(deviceMap) {
            deviceMap.clear()
        }
        _discoveredDevices.value = emptyList()

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, scanCallback)
            isScanningInternal = true
            _connectionState.value = BleConnectionState.Scanning
            appendLog(DiagnosticLevel.INFO, "Started BLE scan (${timeoutMs / 1000}s window)")
        }.onFailure { err ->
            _connectionState.value = BleConnectionState.Error("Scan failed: ${err.message}")
            appendLog(DiagnosticLevel.ERROR, "startScan exception: ${err.message}")
        }

        scanTimeoutJob?.cancel()
        scanTimeoutJob = scope.launch {
            delay(timeoutMs)
            if (isScanningInternal) {
                stopScanInternal()
                if (_connectionState.value is BleConnectionState.Scanning) {
                    _connectionState.value = currentDeviceInfo?.let { BleConnectionState.Connected(it) }
                        ?: BleConnectionState.Disconnected
                }
                appendLog(DiagnosticLevel.INFO, "BLE scan finished (${deviceMap.size} devices found)")
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        stopScanInternal()
        if (_connectionState.value is BleConnectionState.Scanning) {
            _connectionState.value = currentDeviceInfo?.let { BleConnectionState.Connected(it) }
                ?: BleConnectionState.Disconnected
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String, displayName: String? = null) {
        val adapter = bluetoothAdapter ?: run {
            _connectionState.value = BleConnectionState.BluetoothUnsupported
            return
        }
        if (!hasBlePermissions()) {
            _connectionState.value = BleConnectionState.PermissionRequired
            return
        }
        if (!adapter.isEnabled) {
            _connectionState.value = BleConnectionState.BluetoothDisabled
            return
        }

        userRequestedDisconnect = false
        reconnectJob?.cancel()
        stopScanInternal()
        closeGatt()

        val device = runCatching { adapter.getRemoteDevice(address) }.getOrElse { err ->
            _connectionState.value = BleConnectionState.Error("Invalid MAC address: ${err.message}")
            appendLog(DiagnosticLevel.ERROR, "getRemoteDevice($address) failed: ${err.message}")
            return
        }
        val resolvedName = displayName ?: runCatching { device.name }.getOrNull() ?: "LED Controller"
        _connectionState.value = BleConnectionState.Connecting(resolvedName, address)
        appendLog(DiagnosticLevel.INFO, "Connecting GATT to $resolvedName [$address]")

        runCatching {
            activeGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            startConnectTimeout(resolvedName, address)
        }.onFailure { err ->
            _connectionState.value = BleConnectionState.Error("Connection error: ${err.message}")
            appendLog(DiagnosticLevel.ERROR, "connectGatt failed: ${err.message}")
        }
    }

    fun disconnect() {
        userRequestedDisconnect = true
        reconnectJob?.cancel()
        connectTimeoutJob?.cancel()
        rssiPollJob?.cancel()
        closeGatt()
        _connectionState.value = BleConnectionState.Disconnected
        appendLog(DiagnosticLevel.INFO, "Disconnected by user")
    }

    fun maybeAttemptAutoReconnect() {
        if (!autoReconnectEnabled || userRequestedDisconnect) return
        val address = lastConnectedAddress ?: return
        val name = lastConnectedName ?: "Last LED Strip"
        if (!hasBlePermissions() || bluetoothAdapter?.isEnabled != true) return
        if (_connectionState.value is BleConnectionState.Connected ||
            _connectionState.value is BleConnectionState.Connecting
        ) return

        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            var attempt = 1
            while (attempt <= 3 && autoReconnectEnabled && !userRequestedDisconnect) {
                _connectionState.value = BleConnectionState.Reconnecting(name, address, attempt)
                appendLog(DiagnosticLevel.INFO, "Auto-reconnect attempt $attempt/3 → $address")
                connect(address, name)
                delay(4500L * attempt)
                if (_connectionState.value is BleConnectionState.Connected) return@launch
                attempt++
            }
            if (_connectionState.value is BleConnectionState.Reconnecting) {
                _connectionState.value = BleConnectionState.Disconnected
                appendLog(DiagnosticLevel.WARNING, "Auto-reconnect timed out for $address")
            }
        }
    }

    /**
     * Encodes and transmits a power command if connected.
     * Returns true ONLY if the command was genuinely queued onto an active GATT write characteristic.
     */
    fun sendPower(isOn: Boolean): Boolean {
        val adapter = ProtocolAdapterFactory.create(activeConfig)
        val payload = adapter.encodePower(isOn)
        return enqueuePayload(payload, label = if (isOn) "POWER ON" else "POWER OFF")
    }

    fun sendColor(color: RgbColor, brightnessPercent: Int, warmWhite: Int = 0): Boolean {
        val adapter = ProtocolAdapterFactory.create(activeConfig)
        val payload = adapter.encodeColor(color, brightnessPercent, warmWhite)
        return enqueuePayload(payload, label = "RGB ${color.toHex()} @${brightnessPercent}%")
    }

    fun sendBrightness(brightnessPercent: Int): Boolean {
        val adapter = ProtocolAdapterFactory.create(activeConfig)
        val payload = adapter.encodeBrightness(brightnessPercent)
        return enqueuePayload(payload, label = "BRIGHTNESS ${brightnessPercent}%")
    }

    fun sendHardwareEffect(effect: LightingEffect, speedPercent: Int): Boolean {
        val adapter = ProtocolAdapterFactory.create(activeConfig)
        val payload = adapter.encodeEffect(effect, speedPercent) ?: return false
        return enqueuePayload(payload, label = "EFFECT ${effect.displayName} @${speedPercent}%")
    }

    fun sendZoneColor(zoneIndex: Int, color: RgbColor, brightnessPercent: Int): Boolean {
        val adapter = ProtocolAdapterFactory.create(activeConfig)
        val payload = adapter.encodeZoneColor(zoneIndex, color, brightnessPercent) ?: return false
        return enqueuePayload(payload, label = "ZONE $zoneIndex ${color.toHex()}")
    }

    fun sendRawHex(hexInput: String): Boolean {
        val bytes = hexInput
            .replace(",", " ")
            .replace("0x", "", ignoreCase = true)
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .mapNotNull { it.toIntOrNull(16)?.and(0xFF)?.toByte() }
            .toByteArray()
        if (bytes.isEmpty()) {
            appendLog(DiagnosticLevel.WARNING, "Invalid raw hex command: '$hexInput'")
            return false
        }
        return enqueuePayload(bytes, label = "RAW")
    }

    fun clearDiagnostics() {
        _diagnostics.value = emptyList()
    }

    fun dispose() {
        stopScanInternal()
        reconnectJob?.cancel()
        connectTimeoutJob?.cancel()
        rssiPollJob?.cancel()
        closeGatt()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(adapterStateReceiver) }
            receiverRegistered = false
        }
        scope.cancel()
    }

    private fun enqueuePayload(payload: ByteArray, label: String): Boolean {
        val hex = ProtocolAdapterFactory.toHexString(payload)
        _lastTxHex.value = hex

        val gatt = activeGatt
        val ch = writeCharacteristic
        if (gatt == null || ch == null || _connectionState.value !is BleConnectionState.Connected) {
            appendLog(DiagnosticLevel.WARNING, "[$label] Queued preview only — no BLE device connected ($hex)")
            return false
        }

        val chunks = ProtocolAdapterFactory.chunkForMtu(payload, negotiatedMtu)
        if (chunks.size > 1) {
            appendLog(
                DiagnosticLevel.INFO,
                "[$label] Split ${payload.size}B payload into ${chunks.size} MTU chunks (MTU=$negotiatedMtu)",
            )
        }
        chunks.forEach { pendingWrites.offer(it) }
        appendLog(DiagnosticLevel.TX, "[$label] $hex")
        drainNextOperation()
        return true
    }

    @SuppressLint("MissingPermission")
    private fun drainNextOperation() {
        val gatt = activeGatt ?: run {
            isGattBusy.set(false)
            return
        }
        if (!hasBlePermissions()) {
            isGattBusy.set(false)
            return
        }
        if (!isGattBusy.compareAndSet(false, true)) return

        val nextRead = pendingReads.poll()
        if (nextRead != null) {
            val ok = runCatching { gatt.readCharacteristic(nextRead) }.getOrDefault(false)
            if (!ok) {
                isGattBusy.set(false)
                drainNextOperation()
            }
            return
        }

        val nextChunk = pendingWrites.poll() ?: run {
            isGattBusy.set(false)
            return
        }
        val ch = writeCharacteristic ?: run {
            isGattBusy.set(false)
            return
        }

        val writeType = resolveWriteType(ch)
        val success = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(ch, nextChunk, writeType) == android.bluetooth.BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                ch.writeType = writeType
                @Suppress("DEPRECATION")
                ch.value = nextChunk
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(ch)
            }
        }.onFailure { err ->
            appendLog(DiagnosticLevel.ERROR, "Write failed: ${err.message}")
        }.getOrDefault(false)

        if (!success) {
            isGattBusy.set(false)
            appendLog(DiagnosticLevel.ERROR, "GATT writeCharacteristic rejected payload")
        } else if (writeType == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE && Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            scope.launch {
                delay(activeConfig.packetDelayMs.coerceAtLeast(15L))
                isGattBusy.set(false)
                drainNextOperation()
            }
        }
    }

    private fun resolveWriteType(ch: BluetoothGattCharacteristic): Int {
        val props = ch.properties
        val supportsNoResp = (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
        val supportsWithResp = (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
        return when (activeConfig.preferredWriteType) {
            PreferredWriteType.WRITE_WITHOUT_RESPONSE ->
                if (supportsNoResp) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            PreferredWriteType.WRITE_WITH_RESPONSE ->
                if (supportsWithResp) BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT else BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            PreferredWriteType.AUTO ->
                if (supportsNoResp) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val rawName = result.scanRecord?.deviceName
                ?: runCatching { device.name }.getOrNull()
                ?: "Unknown BLE Device"
            val uuids = result.scanRecord?.serviceUuids?.map { it.uuid.toString().lowercase() }.orEmpty()
            val likelyRgb = isLikelyLedController(rawName, uuids)

            val entry = DiscoveredBleDevice(
                address = address,
                name = rawName,
                rssi = result.rssi,
                advertisedServiceUuids = uuids,
                isLikelyRgbController = likelyRgb,
                lastSeenMillis = System.currentTimeMillis(),
            )
            synchronized(deviceMap) {
                deviceMap[address] = entry
                _discoveredDevices.value = deviceMap.values
                    .sortedWith(compareByDescending<DiscoveredBleDevice> { it.isLikelyRgbController }.thenByDescending { it.rssi })
            }
        }

        override fun onScanFailed(errorCode: Int) {
            isScanningInternal = false
            val msg = "BLE scan failed (code $errorCode)"
            _connectionState.value = BleConnectionState.Error(msg)
            appendLog(DiagnosticLevel.ERROR, msg)
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            connectTimeoutJob?.cancel()
            when {
                newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS -> {
                    val addr = gatt.device?.address.orEmpty()
                    val name = runCatching { gatt.device?.name }.getOrNull() ?: "LED Controller"
                    lastConnectedAddress = addr
                    lastConnectedName = name
                    appendLog(DiagnosticLevel.INFO, "Connected to $name. Requesting MTU 247…")
                    negotiatedMtu = DEFAULT_MTU
                    val requested = runCatching { gatt.requestMtu(247) }.getOrDefault(false)
                    if (!requested) {
                        gatt.discoverServices()
                    }
                    startRssiPolling()
                }
                newState == BluetoothProfile.STATE_DISCONNECTED -> {
                    rssiPollJob?.cancel()
                    isGattBusy.set(false)
                    pendingWrites.clear()
                    pendingReads.clear()
                    currentDeviceInfo = null
                    writeCharacteristic = null
                    notifyCharacteristic = null
                    closeGatt()

                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        appendLog(DiagnosticLevel.ERROR, "Disconnected unexpectedly (GATT status $status)")
                    } else {
                        appendLog(DiagnosticLevel.INFO, "GATT link closed")
                    }
                    _connectionState.value = BleConnectionState.Disconnected
                    if (!userRequestedDisconnect) {
                        maybeAttemptAutoReconnect()
                    }
                }
                else -> {
                    appendLog(DiagnosticLevel.WARNING, "GATT state=$newState status=$status")
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                negotiatedMtu = mtu
                appendLog(DiagnosticLevel.INFO, "Negotiated MTU=$mtu (max payload ${mtu - 3}B)")
            } else {
                appendLog(DiagnosticLevel.WARNING, "MTU request failed (status $status), using default 23")
            }
            gatt.discoverServices()
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _connectionState.value = BleConnectionState.Error("Service discovery failed (status $status)")
                appendLog(DiagnosticLevel.ERROR, "onServicesDiscovered error status=$status")
                return
            }
            resolveTargetCharacteristics(gatt)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog(DiagnosticLevel.WARNING, "Characteristic write status=$status")
            }
            scope.launch {
                delay(activeConfig.packetDelayMs.coerceAtLeast(10L))
                isGattBusy.set(false)
                drainNextOperation()
            }
        }

        @Deprecated("Legacy API < 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            @Suppress("DEPRECATION")
            val data = characteristic.value ?: ByteArray(0)
            handleCharacteristicRead(characteristic.uuid, data, status)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            handleCharacteristicRead(characteristic.uuid, value, status)
        }

        @Deprecated("Legacy API < 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            @Suppress("DEPRECATION")
            val data = characteristic.value ?: ByteArray(0)
            appendLog(DiagnosticLevel.RX, "NOTIFY ${ProtocolAdapterFactory.toHexString(data)}")
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            appendLog(DiagnosticLevel.RX, "NOTIFY ${ProtocolAdapterFactory.toHexString(value)}")
        }

        override fun onReadRemoteRssi(gatt: BluetoothGatt, rssi: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                lastKnownRssi = rssi
                currentDeviceInfo?.let { info ->
                    val updated = info.copy(rssi = rssi)
                    currentDeviceInfo = updated
                    if (_connectionState.value is BleConnectionState.Connected) {
                        _connectionState.value = BleConnectionState.Connected(updated)
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveTargetCharacteristics(gatt: BluetoothGatt) {
        val targetSvcUuid = activeConfig.parsedServiceUuid()
        val targetWriteUuid = activeConfig.parsedWriteUuid()
        val targetNotifyUuid = activeConfig.parsedNotifyUuid()

        var matchedWrite: BluetoothGattCharacteristic? = null
        var fallbackWrite: BluetoothGattCharacteristic? = null
        var matchedNotify: BluetoothGattCharacteristic? = null

        val serviceInfos = gatt.services.map { service ->
            val chars = service.characteristics.map { ch ->
                val props = ch.properties
                val canW = (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                val canWnr = (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                val canN = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                val canR = (props and BluetoothGattCharacteristic.PROPERTY_READ) != 0

                if (ch.uuid == targetWriteUuid && (canW || canWnr)) {
                    matchedWrite = ch
                } else if (fallbackWrite == null && (canW || canWnr) && (targetSvcUuid == null || service.uuid == targetSvcUuid)) {
                    fallbackWrite = ch
                } else if (fallbackWrite == null && (canW || canWnr)) {
                    fallbackWrite = ch
                }

                if (ch.uuid == targetNotifyUuid && canN) {
                    matchedNotify = ch
                }

                // Queue optional Device Info & Battery reads only if truly exposed by hardware
                if (canR && ch.uuid in OPTIONAL_INFO_UUIDS) {
                    pendingReads.offer(ch)
                }

                DiscoveredCharacteristicInfo(
                    uuid = ch.uuid.toString(),
                    canWrite = canW,
                    canWriteWithoutResponse = canWnr,
                    canNotify = canN,
                    canRead = canR,
                )
            }
            DiscoveredServiceInfo(
                uuid = service.uuid.toString(),
                label = serviceLabel(service.uuid),
                characteristics = chars,
            )
        }

        writeCharacteristic = matchedWrite ?: fallbackWrite
        notifyCharacteristic = matchedNotify

        notifyCharacteristic?.let { nChar ->
            runCatching {
                gatt.setCharacteristicNotification(nChar, true)
                val cccd = nChar.getDescriptor(CCCD_UUID)
                if (cccd != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    } else {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        gatt.writeDescriptor(cccd)
                    }
                }
            }
        }

        val writeModeLabel = writeCharacteristic?.let { ch ->
            if (resolveWriteType(ch) == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) {
                "Write Without Response"
            } else {
                "Write With Response"
            }
        } ?: "No writable characteristic found"

        val info = DeviceHardwareInfo(
            name = runCatching { gatt.device?.name }.getOrNull() ?: lastConnectedName ?: "LED Controller",
            address = gatt.device?.address.orEmpty(),
            rssi = lastKnownRssi,
            negotiatedMtu = negotiatedMtu,
            writeCharacteristicUuid = writeCharacteristic?.uuid?.toString(),
            writeModeLabel = writeModeLabel,
            notifyCharacteristicUuid = notifyCharacteristic?.uuid?.toString(),
            services = serviceInfos,
        )
        currentDeviceInfo = info
        _connectionState.value = BleConnectionState.Connected(info)

        appendLog(
            if (writeCharacteristic != null) DiagnosticLevel.INFO else DiagnosticLevel.WARNING,
            "Discovered ${serviceInfos.size} services • write=${writeCharacteristic?.uuid?.toString()?.take(8) ?: "NONE"} ($writeModeLabel)",
        )
        drainNextOperation()
    }

    private fun handleCharacteristicRead(uuid: UUID, value: ByteArray, status: Int) {
        if (status == BluetoothGatt.GATT_SUCCESS && value.isNotEmpty()) {
            val info = currentDeviceInfo
            if (info != null) {
                val updated = when (uuid) {
                    BATTERY_LEVEL_UUID -> info.copy(batteryPercent = value[0].toInt() and 0xFF)
                    FIRMWARE_REV_UUID -> info.copy(firmwareRevision = String(value, Charsets.UTF_8).trim())
                    MANUFACTURER_UUID -> info.copy(manufacturerName = String(value, Charsets.UTF_8).trim())
                    MODEL_NUMBER_UUID -> info.copy(modelNumber = String(value, Charsets.UTF_8).trim())
                    else -> info
                }
                currentDeviceInfo = updated
                if (_connectionState.value is BleConnectionState.Connected) {
                    _connectionState.value = BleConnectionState.Connected(updated)
                }
                appendLog(DiagnosticLevel.RX, "READ ${uuid.toString().substring(4, 8).uppercase()} = ${ProtocolAdapterFactory.toHexString(value)}")
            }
        }
        isGattBusy.set(false)
        drainNextOperation()
    }

    private fun startConnectTimeout(name: String, address: String) {
        connectTimeoutJob?.cancel()
        connectTimeoutJob = scope.launch {
            delay(CONNECT_TIMEOUT_MS)
            if (_connectionState.value is BleConnectionState.Connecting) {
                closeGatt()
                _connectionState.value = BleConnectionState.Error("Connection timed out for $name ($address)")
                appendLog(DiagnosticLevel.ERROR, "Connection timeout after ${CONNECT_TIMEOUT_MS / 1000}s")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startRssiPolling() {
        rssiPollJob?.cancel()
        rssiPollJob = scope.launch {
            while (activeGatt != null) {
                delay(4000L)
                runCatching { activeGatt?.readRemoteRssi() }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopScanInternal() {
        scanTimeoutJob?.cancel()
        if (!isScanningInternal) return
        isScanningInternal = false
        runCatching {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeGatt() {
        val g = activeGatt
        activeGatt = null
        if (g != null) {
            runCatching { g.disconnect() }
            runCatching { g.close() }
        }
    }

    private fun registerAdapterReceiver() {
        runCatching {
            val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
            ContextCompat.registerReceiver(
                context,
                adapterStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    private fun appendLog(level: DiagnosticLevel, message: String) {
        Log.d(TAG, "[${level.name}] $message")
        val entry = BleDiagnosticEntry(
            id = logIdCounter.getAndIncrement(),
            timestampMillis = System.currentTimeMillis(),
            level = level,
            message = message,
        )
        _diagnostics.update { existing -> (listOf(entry) + existing).take(MAX_LOG_ENTRIES) }
    }

    private fun isLikelyLedController(name: String, serviceUuids: List<String>): Boolean {
        val upper = name.uppercase()
        val nameKeywords = listOf("ELK", "BLEDOM", "LED", "RGB", "NEON", "TRIONES", "QHM", "MAGIC", "LOTUS", "SP105", "SP110", "GOVEE", "STRIP")
        if (nameKeywords.any { upper.contains(it) }) return true
        val knownPrefixes = ProtocolType.entries.map { it.defaultServiceUuid.lowercase() }
        return serviceUuids.any { it in knownPrefixes || it.contains("fff0") || it.contains("ffd5") || it.contains("ffe0") }
    }

    private fun serviceLabel(uuid: UUID): String = when (uuid.toString().lowercase()) {
        "00001800-0000-1000-8000-00805f9b34fb" -> "Generic Access"
        "00001801-0000-1000-8000-00805f9b34fb" -> "Generic Attribute"
        "0000180a-0000-1000-8000-00805f9b34fb" -> "Device Information"
        "0000180f-0000-1000-8000-00805f9b34fb" -> "Battery Service"
        "0000fff0-0000-1000-8000-00805f9b34fb" -> "LED Control (FFF0)"
        "0000ffd5-0000-1000-8000-00805f9b34fb" -> "Triones Control (FFD5)"
        "0000ffe0-0000-1000-8000-00805f9b34fb" -> "Magic Home (FFE0)"
        else -> "Custom Service"
    }

    companion object {
        private const val TAG = "BleControllerService"
        private const val DEFAULT_MTU = 23
        private const val SCAN_TIMEOUT_MS = 12_000L
        private const val CONNECT_TIMEOUT_MS = 12_000L
        private const val MAX_LOG_ENTRIES = 120

        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private val BATTERY_LEVEL_UUID: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
        private val MODEL_NUMBER_UUID: UUID = UUID.fromString("00002a24-0000-1000-8000-00805f9b34fb")
        private val FIRMWARE_REV_UUID: UUID = UUID.fromString("00002a26-0000-1000-8000-00805f9b34fb")
        private val MANUFACTURER_UUID: UUID = UUID.fromString("00002a29-0000-1000-8000-00805f9b34fb")
        private val OPTIONAL_INFO_UUIDS = setOf(
            BATTERY_LEVEL_UUID,
            MODEL_NUMBER_UUID,
            FIRMWARE_REV_UUID,
            MANUFACTURER_UUID,
        )
    }
}
