package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Manages real Bluetooth Low Energy (BLE / GATT) scanning, pairing, and disconnect monitoring
 * for compatible smartwatches and wearable bands.
 */
class BleWatchMonitorController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onUnexpectedDisconnect: (deviceName: String, address: String) -> Unit
) {

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private var activeGatt: BluetoothGatt? = null
    private var scanJob: Job? = null
    private var graceJob: Job? = null
    private var isMonitoringArmed = false
    private var targetAddress: String = ""
    private var targetName: String = ""
    private var gracePeriodSec: Int = 10

    private val discoveredMap = linkedMapOf<String, BleWatchDevice>()

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (!hasScanPermission()) {
            GuardRuntimeState.setBleConnectionState(BleConnectionState.PERMISSION_REQUIRED)
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            GuardRuntimeState.setBleConnectionState(BleConnectionState.BLUETOOTH_OFF)
            return
        }

        discoveredMap.clear()
        // Include bonded BLE/Dual-mode devices first if connect permission is granted
        if (hasConnectPermission()) {
            runCatching {
                adapter.bondedDevices.orEmpty()
                    .filter { it.type != BluetoothDevice.DEVICE_TYPE_CLASSIC }
                    .forEach { dev ->
                        val name = dev.name ?: "BLE Wearable"
                        discoveredMap[dev.address] = BleWatchDevice(name, dev.address, -50)
                    }
                GuardRuntimeState.setDiscoveredBleDevices(discoveredMap.values.toList())
            }
        }

        val scanner = adapter.bluetoothLeScanner ?: return
        GuardRuntimeState.setBleConnectionState(BleConnectionState.SCANNING)

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, scanCallback)
        }

        scanJob?.cancel()
        scanJob = scope.launch {
            delay(12_000L)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        if (hasScanPermission()) {
            runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        }
        if (GuardRuntimeState.bleConnectionState.value == BleConnectionState.SCANNING) {
            val next = if (activeGatt != null) BleConnectionState.CONNECTED else BleConnectionState.DISCONNECTED
            GuardRuntimeState.setBleConnectionState(next)
        }
    }

    @SuppressLint("MissingPermission")
    fun connectAndMonitor(
        address: String,
        name: String,
        graceSeconds: Int,
        armed: Boolean
    ) {
        targetAddress = address
        targetName = name
        gracePeriodSec = graceSeconds.coerceIn(5, 60)
        isMonitoringArmed = armed

        if (address.isBlank()) {
            disconnect()
            return
        }
        if (!hasConnectPermission()) {
            GuardRuntimeState.setBleConnectionState(BleConnectionState.PERMISSION_REQUIRED)
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            GuardRuntimeState.setBleConnectionState(BleConnectionState.BLUETOOTH_OFF)
            return
        }

        stopScan()
        graceJob?.cancel()
        graceJob = null

        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return
        GuardRuntimeState.setBleConnectionState(BleConnectionState.CONNECTING)

        runCatching { activeGatt?.close() }
        activeGatt = device.connectGatt(
            context,
            false,
            gattCallback,
            BluetoothDevice.TRANSPORT_LE
        )
    }

    fun updateArmedState(armed: Boolean, graceSeconds: Int) {
        isMonitoringArmed = armed
        gracePeriodSec = graceSeconds.coerceIn(5, 60)
        if (!armed) {
            graceJob?.cancel()
            graceJob = null
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        isMonitoringArmed = false
        graceJob?.cancel()
        graceJob = null
        stopScan()
        if (hasConnectPermission()) {
            runCatching {
                activeGatt?.disconnect()
                activeGatt?.close()
            }
        }
        activeGatt = null
        GuardRuntimeState.setBleConnectionState(BleConnectionState.DISCONNECTED)
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val devName = if (hasConnectPermission()) {
                device.name ?: result.scanRecord?.deviceName ?: "BLE Device"
            } else {
                result.scanRecord?.deviceName ?: "BLE Device"
            }
            discoveredMap[device.address] = BleWatchDevice(
                name = devName,
                address = device.address,
                rssi = result.rssi
            )
            GuardRuntimeState.setDiscoveredBleDevices(
                discoveredMap.values.sortedByDescending { it.rssi }
            )
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                graceJob?.cancel()
                graceJob = null
                GuardRuntimeState.setBleConnectionState(BleConnectionState.CONNECTED)
                if (hasConnectPermission()) {
                    runCatching { gatt.discoverServices() }
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                runCatching { gatt.close() }
                if (activeGatt == gatt) activeGatt = null

                if (isMonitoringArmed && targetAddress.isNotBlank()) {
                    startDisconnectGraceCountdown()
                } else {
                    GuardRuntimeState.setBleConnectionState(BleConnectionState.DISCONNECTED)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startDisconnectGraceCountdown() {
        if (graceJob?.isActive == true) return
        graceJob = scope.launch {
            for (remaining in gracePeriodSec downTo 1) {
                if (!isActive || !isMonitoringArmed) return@launch
                GuardRuntimeState.setBleConnectionState(
                    BleConnectionState.GRACE_COUNTDOWN,
                    graceRemainingSec = remaining
                )
                // Attempt gentle BLE reconnect midway through grace period
                if (remaining == gracePeriodSec / 2 && hasConnectPermission()) {
                    val device = runCatching { bluetoothAdapter?.getRemoteDevice(targetAddress) }.getOrNull()
                    if (device != null && activeGatt == null) {
                        activeGatt = device.connectGatt(
                            context,
                            false,
                            gattCallback,
                            BluetoothDevice.TRANSPORT_LE
                        )
                    }
                }
                delay(1_000L)
            }
            if (isActive && isMonitoringArmed &&
                GuardRuntimeState.bleConnectionState.value != BleConnectionState.CONNECTED
            ) {
                GuardRuntimeState.setBleConnectionState(BleConnectionState.DISCONNECTED)
                onUnexpectedDisconnect(targetName.ifBlank { "Smartwatch" }, targetAddress)
            }
        }
    }
}
