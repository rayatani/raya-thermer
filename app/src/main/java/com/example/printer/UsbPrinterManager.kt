package com.example.printer

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

data class UsbDeviceInfo(
    val deviceName: String,
    val productName: String,
    val vendorId: Int,
    val productId: Int,
    val deviceId: Int,
    val hasPermission: Boolean,
    val usbDevice: UsbDevice
)

class UsbPrinterManager(private val context: Context) {

    private val usbManager: UsbManager? by lazy {
        context.getSystemService(Context.USB_SERVICE) as? UsbManager
    }

    private val _connectionStatus = MutableStateFlow(PrinterConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<PrinterConnectionStatus> = _connectionStatus

    private val _connectedDevice = MutableStateFlow<UsbDeviceInfo?>(null)
    val connectedDevice: StateFlow<UsbDeviceInfo?> = _connectedDevice

    private val _availableUsbPrinters = MutableStateFlow<List<UsbDeviceInfo>>(emptyList())
    val availableUsbPrinters: StateFlow<List<UsbDeviceInfo>> = _availableUsbPrinters

    private var connection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var endpointOut: UsbEndpoint? = null

    private val ACTION_USB_PERMISSION = "com.example.rayathermer.USB_PERMISSION"

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_USB_PERMISSION -> {
                    synchronized(this) {
                        val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                        val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                        if (granted && device != null) {
                            scanUsbPrinters()
                        }
                    }
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    if (device?.deviceId == _connectedDevice.value?.deviceId) {
                        disconnect()
                    }
                    scanUsbPrinters()
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    scanUsbPrinters()
                }
            }
        }
    }

    init {
        try {
            val filter = IntentFilter().apply {
                addAction(ACTION_USB_PERMISSION)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            }
            context.registerReceiver(usbReceiver, filter)
        } catch (_: Exception) {}
    }

    fun scanUsbPrinters(): List<UsbDeviceInfo> {
        val manager = usbManager ?: return emptyList()
        val deviceList = manager.deviceList
        val printers = mutableListOf<UsbDeviceInfo>()

        for ((_, device) in deviceList) {
            var isPrinter = device.deviceClass == UsbConstants.USB_CLASS_PRINTER
            if (!isPrinter) {
                for (i in 0 until device.interfaceCount) {
                    val iface = device.getInterface(i)
                    if (iface.interfaceClass == UsbConstants.USB_CLASS_PRINTER) {
                        isPrinter = true
                        break
                    }
                }
            }

            // Include printer devices or standard POS devices
            if (isPrinter || device.vendorId != 0) {
                val hasPerm = manager.hasPermission(device)
                val prodName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    try { device.productName ?: "USB ESC/POS Printer" } catch (_: Exception) { "USB ESC/POS Printer" }
                } else "USB ESC/POS Printer"

                printers.add(
                    UsbDeviceInfo(
                        deviceName = device.deviceName,
                        productName = prodName,
                        vendorId = device.vendorId,
                        productId = device.productId,
                        deviceId = device.deviceId,
                        hasPermission = hasPerm,
                        usbDevice = device
                    )
                )
            }
        }
        _availableUsbPrinters.value = printers
        return printers
    }

    fun requestPermission(deviceInfo: UsbDeviceInfo) {
        val manager = usbManager ?: return
        if (manager.hasPermission(deviceInfo.usbDevice)) return

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val intent = Intent(ACTION_USB_PERMISSION)
        val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, flags)
        manager.requestPermission(deviceInfo.usbDevice, pendingIntent)
    }

    suspend fun connect(deviceInfo: UsbDeviceInfo): Result<Boolean> = withContext(Dispatchers.IO) {
        val manager = usbManager ?: return@withContext Result.failure(Exception("USB Host not supported on device"))
        if (!manager.hasPermission(deviceInfo.usbDevice)) {
            requestPermission(deviceInfo)
            return@withContext Result.failure(Exception("USB Permission required. Please accept permission prompt."))
        }

        _connectionStatus.value = PrinterConnectionStatus.CONNECTING
        try {
            val dev = deviceInfo.usbDevice
            var targetIface: UsbInterface? = null
            var targetEndpoint: UsbEndpoint? = null

            for (i in 0 until dev.interfaceCount) {
                val iface = dev.getInterface(i)
                if (iface.interfaceClass == UsbConstants.USB_CLASS_PRINTER || dev.interfaceCount == 1) {
                    for (e in 0 until iface.endpointCount) {
                        val ep = iface.getEndpoint(e)
                        if (ep.direction == UsbConstants.USB_DIR_OUT) {
                            targetIface = iface
                            targetEndpoint = ep
                            break
                        }
                    }
                }
                if (targetEndpoint != null) break
            }

            if (targetIface == null || targetEndpoint == null) {
                _connectionStatus.value = PrinterConnectionStatus.DISCONNECTED
                return@withContext Result.failure(Exception("Could not find USB Printer output endpoint"))
            }

            val devConnection = manager.openDevice(dev)
            if (devConnection == null) {
                _connectionStatus.value = PrinterConnectionStatus.DISCONNECTED
                return@withContext Result.failure(Exception("Failed to open USB device connection"))
            }

            devConnection.claimInterface(targetIface, true)
            connection = devConnection
            usbInterface = targetIface
            endpointOut = targetEndpoint

            _connectedDevice.value = deviceInfo
            _connectionStatus.value = PrinterConnectionStatus.CONNECTED
            Result.success(true)
        } catch (e: Exception) {
            disconnect()
            Result.failure(Exception("USB connection error: ${e.localizedMessage}"))
        }
    }

    fun disconnect() {
        try {
            usbInterface?.let { connection?.releaseInterface(it) }
            connection?.close()
        } catch (_: Exception) {}
        connection = null
        usbInterface = null
        endpointOut = null
        _connectedDevice.value = null
        _connectionStatus.value = PrinterConnectionStatus.DISCONNECTED
    }

    suspend fun sendData(bytes: ByteArray): Result<Boolean> = withContext(Dispatchers.IO) {
        val conn = connection
        val ep = endpointOut
        if (_connectionStatus.value != PrinterConnectionStatus.CONNECTED || conn == null || ep == null) {
            return@withContext Result.failure(Exception("USB Printer is offline or disconnected"))
        }

        try {
            val bytesTransferred = conn.bulkTransfer(ep, bytes, bytes.size, 5000)
            if (bytesTransferred >= 0) {
                Result.success(true)
            } else {
                disconnect()
                Result.failure(Exception("USB bulk transfer failed ($bytesTransferred)"))
            }
        } catch (e: Exception) {
            disconnect()
            Result.failure(Exception("Failed to send data to USB printer: ${e.localizedMessage}"))
        }
    }

    fun cleanup() {
        try { context.unregisterReceiver(usbReceiver) } catch (_: Exception) {}
        disconnect()
    }
}
