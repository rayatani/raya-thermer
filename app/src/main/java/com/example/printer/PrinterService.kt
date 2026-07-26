package com.example.printer

import android.content.Context
import android.graphics.Bitmap
import com.example.data.AppDatabase
import com.example.data.PrintHistory
import com.example.data.PrinterPreferences
import com.example.data.PrinterSettings
import com.example.firebase.FirebaseAuthService
import com.example.firebase.FirestoreService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ActivePrinterState(
    val connectionType: String = "NONE", // "BLUETOOTH", "USB", "NONE"
    val name: String = "No Printer Connected",
    val identifier: String = "",
    val status: PrinterConnectionStatus = PrinterConnectionStatus.DISCONNECTED
)

class PrinterService(
    private val context: Context,
    val bluetoothManager: BluetoothPrinterManager,
    val usbManager: UsbPrinterManager,
    val preferences: PrinterPreferences,
    private val authService: FirebaseAuthService,
    private val firestoreService: FirestoreService
) {
    private val db = AppDatabase.getDatabase(context)
    private val historyDao = db.printHistoryDao()

    private val _activePrinterState = MutableStateFlow(ActivePrinterState())
    val activePrinterState: StateFlow<ActivePrinterState> = _activePrinterState

    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        scope.launch {
            bluetoothManager.connectionStatus.collect { btStatus ->
                val btDev = bluetoothManager.connectedDevice.value
                if (btStatus == PrinterConnectionStatus.CONNECTED && btDev != null) {
                    _activePrinterState.value = ActivePrinterState(
                        connectionType = "BLUETOOTH",
                        name = btDev.name,
                        identifier = btDev.address,
                        status = PrinterConnectionStatus.CONNECTED
                    )
                } else if (_activePrinterState.value.connectionType == "BLUETOOTH") {
                    _activePrinterState.value = _activePrinterState.value.copy(status = btStatus)
                }
            }
        }

        scope.launch {
            usbManager.connectionStatus.collect { usbStatus ->
                val usbDev = usbManager.connectedDevice.value
                if (usbStatus == PrinterConnectionStatus.CONNECTED && usbDev != null) {
                    _activePrinterState.value = ActivePrinterState(
                        connectionType = "USB",
                        name = usbDev.productName,
                        identifier = "VID:${usbDev.vendorId} PID:${usbDev.productId}",
                        status = PrinterConnectionStatus.CONNECTED
                    )
                } else if (_activePrinterState.value.connectionType == "USB") {
                    _activePrinterState.value = _activePrinterState.value.copy(status = usbStatus)
                }
            }
        }
    }

    suspend fun printBytes(title: String, bytes: ByteArray, summaryText: String = ""): Result<Boolean> {
        val activeState = _activePrinterState.value
        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val now = Date()

        if (activeState.status != PrinterConnectionStatus.CONNECTED) {
            val history = PrintHistory(
                dateFormatted = dateFormat.format(now),
                timeFormatted = timeFormat.format(now),
                title = title,
                printerName = activeState.name,
                printerType = activeState.connectionType,
                isSuccess = false,
                errorMessage = "Printer Offline / Disconnected",
                receiptSummary = summaryText
            )
            saveHistory(history)
            return Result.failure(Exception("Printer Offline. Please connect a Bluetooth or USB printer first."))
        }

        val sendResult = when (activeState.connectionType) {
            "BLUETOOTH" -> bluetoothManager.sendData(bytes)
            "USB" -> usbManager.sendData(bytes)
            else -> Result.failure(Exception("No connection type selected"))
        }

        val isSuccess = sendResult.isSuccess
        val history = PrintHistory(
            dateFormatted = dateFormat.format(now),
            timeFormatted = timeFormat.format(now),
            title = title,
            printerName = activeState.name,
            printerType = activeState.connectionType,
            isSuccess = isSuccess,
            errorMessage = if (isSuccess) "" else (sendResult.exceptionOrNull()?.localizedMessage ?: "Print Error"),
            receiptSummary = summaryText
        )
        saveHistory(history)
        return sendResult
    }

    private suspend fun saveHistory(history: PrintHistory) {
        withContext(Dispatchers.IO) {
            historyDao.insertHistory(history)
            val user = authService.authState.value.user
            if (user != null) {
                firestoreService.saveHistoryToCloud(user.uid, history)
            }
        }
    }

    suspend fun printTest(): Result<Boolean> {
        val settings = preferences.settingsFlow.first()
        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val now = Date()

        val builder = EscPosBuilder(charsPerLine = settings.charsPerLine)
        builder.reset()
            .setAlignment(Alignment.CENTER)
            .printDoubleLineDivider()
            .printTextFormatted(settings.storeName, bold = true, doubleWidth = true, doubleHeight = true)
            .printTextFormatted("Bluetooth & USB Printer Test", bold = true)
            .printLineDivider()
            .printRow("Date:", dateFormat.format(now))
            .printRow("Time:", timeFormat.format(now))
            .printRow("Chars/Line:", "${settings.charsPerLine} cols")
            .printRow("Paper Size:", settings.paperSize)
            .printLineDivider()
            .setAlignment(Alignment.LEFT)
            .printText("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
            .printText("abcdefghijklmnopqrstuvwxyz")
            .printText("1234567890 !@#$%^&*()")
            .printDoubleLineDivider()
            .setAlignment(Alignment.CENTER)
            .printTextFormatted("RAYA THERMER SUCCESS", bold = true)

        if (settings.cashDrawer) {
            builder.openCashDrawer()
        }
        if (settings.autoCut) {
            builder.autoCut()
        }

        return printBytes("Print Test", builder.build(), "Printer Self Test Diagnostics")
    }
}
