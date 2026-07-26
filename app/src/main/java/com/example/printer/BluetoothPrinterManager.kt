package com.example.printer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.util.UUID

enum class PrinterConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

data class BtDeviceInfo(
    val name: String,
    val address: String,
    val isPaired: Boolean,
    val rssi: Int = 0
)

class BluetoothPrinterManager(private val context: Context) {

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        try { BluetoothAdapter.getDefaultAdapter() } catch (_: Exception) { null }
    }

    private var socket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null

    private val _connectionStatus = MutableStateFlow(PrinterConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<PrinterConnectionStatus> = _connectionStatus

    private val _connectedDevice = MutableStateFlow<BtDeviceInfo?>(null)
    val connectedDevice: StateFlow<BtDeviceInfo?> = _connectedDevice

    private val _discoveredDevices = MutableStateFlow<List<BtDeviceInfo>>(emptyList())
    val discoveredDevices: StateFlow<List<BtDeviceInfo>> = _discoveredDevices

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    val rssi: Short = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, 0)
                    device?.let {
                        val name = try { it.name ?: "Thermal Printer" } catch (_: Exception) { "Thermal Printer" }
                        val info = BtDeviceInfo(
                            name = name,
                            address = it.address,
                            isPaired = it.bondState == BluetoothDevice.BOND_BONDED,
                            rssi = rssi.toInt()
                        )
                        val current = _discoveredDevices.value.toMutableList()
                        if (current.none { d -> d.address == info.address }) {
                            current.add(info)
                            _discoveredDevices.value = current
                        }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _isScanning.value = true
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    if (device?.address == _connectedDevice.value?.address) {
                        disconnect()
                    }
                }
            }
        }
    }

    init {
        try {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            }
            context.registerReceiver(receiver, filter)
        } catch (_: Exception) {}
    }

    fun isBluetoothSupported(): Boolean = bluetoothAdapter != null

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BtDeviceInfo> {
        val adapter = bluetoothAdapter ?: return emptyList()
        return try {
            adapter.bondedDevices.map {
                BtDeviceInfo(
                    name = it.name ?: "ESC/POS Printer",
                    address = it.address,
                    isPaired = true
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        val adapter = bluetoothAdapter ?: return
        try {
            _discoveredDevices.value = getPairedDevices()
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
            adapter.startDiscovery()
        } catch (_: Exception) {}
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        try {
            bluetoothAdapter?.cancelDiscovery()
        } catch (_: Exception) {}
        _isScanning.value = false
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(macAddress: String, deviceName: String = "BT Thermal Printer"): Result<Boolean> = withContext(Dispatchers.IO) {
        val adapter = bluetoothAdapter ?: return@withContext Result.failure(Exception("Bluetooth not supported"))
        if (!adapter.isEnabled) {
            return@withContext Result.failure(Exception("Bluetooth is turned off"))
        }

        _connectionStatus.value = PrinterConnectionStatus.CONNECTING
        try {
            stopScan()
            val device: BluetoothDevice = adapter.getRemoteDevice(macAddress)
            val btSocket = device.createRfcommSocketToServiceRecord(sppUuid)
            btSocket.connect()

            socket = btSocket
            outputStream = btSocket.outputStream

            val info = BtDeviceInfo(name = deviceName, address = macAddress, isPaired = true)
            _connectedDevice.value = info
            _connectionStatus.value = PrinterConnectionStatus.CONNECTED
            Result.success(true)
        } catch (e: Exception) {
            disconnectInternal()
            _connectionStatus.value = PrinterConnectionStatus.DISCONNECTED
            Result.failure(Exception("Could not connect to printer ($macAddress): ${e.localizedMessage}"))
        }
    }

    fun disconnect() {
        disconnectInternal()
        _connectedDevice.value = null
        _connectionStatus.value = PrinterConnectionStatus.DISCONNECTED
    }

    private fun disconnectInternal() {
        try { outputStream?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        outputStream = null
        socket = null
    }

    suspend fun sendData(bytes: ByteArray): Result<Boolean> = withContext(Dispatchers.IO) {
        if (_connectionStatus.value != PrinterConnectionStatus.CONNECTED || outputStream == null) {
            return@withContext Result.failure(Exception("Printer is offline or disconnected"))
        }
        try {
            outputStream?.write(bytes)
            outputStream?.flush()
            Result.success(true)
        } catch (e: Exception) {
            disconnect()
            Result.failure(Exception("Failed to send data to Bluetooth printer: ${e.localizedMessage}"))
        }
    }

    fun cleanup() {
        try { context.unregisterReceiver(receiver) } catch (_: Exception) {}
        disconnectInternal()
    }
}
