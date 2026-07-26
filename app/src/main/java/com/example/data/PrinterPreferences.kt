package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "raya_thermer_prefs")

data class PrinterSettings(
    val paperSize: String = "58mm", // "58mm" or "80mm"
    val charsPerLine: Int = 32, // 32, 42, 48
    val autoCut: Boolean = true,
    val cashDrawer: Boolean = false,
    val defaultFont: String = "Normal", // "Normal", "Bold", "Large"
    val darkMode: String = "Always Dark",
    val storeName: String = "RAYA THERMER STORE",
    val storeAddress: String = "Jl. Utama No. 88, Jakarta",
    val storePhone: String = "+62 812-3456-7890",
    val defaultCashier: String = "Cashier #1",
    val supportNote: String = "Thank you for shopping with us!",
    val storeLogoUri: String = "",
    val lastBtDeviceName: String = "",
    val lastBtMacAddress: String = "",
    val lastUsbDeviceName: String = "",
    val lastUsbVendorId: Int = 0,
    val lastUsbProductId: Int = 0,
    val activeConnectionType: String = "NONE", // "BLUETOOTH", "USB", or "NONE"
    val autoReconnect: Boolean = true,
    val lastRawText: String = ""
)

class PrinterPreferences(private val context: Context) {

    companion object {
        val KEY_PAPER_SIZE = stringPreferencesKey("paper_size")
        val KEY_CHARS_PER_LINE = intPreferencesKey("chars_per_line")
        val KEY_AUTO_CUT = booleanPreferencesKey("auto_cut")
        val KEY_CASH_DRAWER = booleanPreferencesKey("cash_drawer")
        val KEY_DEFAULT_FONT = stringPreferencesKey("default_font")
        val KEY_DARK_MODE = stringPreferencesKey("dark_mode")
        val KEY_STORE_NAME = stringPreferencesKey("store_name")
        val KEY_STORE_ADDRESS = stringPreferencesKey("store_address")
        val KEY_STORE_PHONE = stringPreferencesKey("store_phone")
        val KEY_DEFAULT_CASHIER = stringPreferencesKey("default_cashier")
        val KEY_SUPPORT_NOTE = stringPreferencesKey("support_note")
        val KEY_STORE_LOGO_URI = stringPreferencesKey("store_logo_uri")
        val KEY_LAST_BT_NAME = stringPreferencesKey("last_bt_name")
        val KEY_LAST_BT_MAC = stringPreferencesKey("last_bt_mac")
        val KEY_LAST_USB_NAME = stringPreferencesKey("last_usb_name")
        val KEY_LAST_USB_VID = intPreferencesKey("last_usb_vid")
        val KEY_LAST_USB_PID = intPreferencesKey("last_usb_pid")
        val KEY_ACTIVE_CONN_TYPE = stringPreferencesKey("active_conn_type")
        val KEY_AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val KEY_LAST_RAW_TEXT = stringPreferencesKey("last_raw_text")
    }

    val settingsFlow: Flow<PrinterSettings> = context.dataStore.data.map { prefs ->
        PrinterSettings(
            paperSize = prefs[KEY_PAPER_SIZE] ?: "58mm",
            charsPerLine = prefs[KEY_CHARS_PER_LINE] ?: 32,
            autoCut = prefs[KEY_AUTO_CUT] ?: true,
            cashDrawer = prefs[KEY_CASH_DRAWER] ?: false,
            defaultFont = prefs[KEY_DEFAULT_FONT] ?: "Normal",
            darkMode = prefs[KEY_DARK_MODE] ?: "Always Dark",
            storeName = prefs[KEY_STORE_NAME] ?: "RAYA THERMER STORE",
            storeAddress = prefs[KEY_STORE_ADDRESS] ?: "Jl. Utama No. 88, Jakarta",
            storePhone = prefs[KEY_STORE_PHONE] ?: "+62 812-3456-7890",
            defaultCashier = prefs[KEY_DEFAULT_CASHIER] ?: "Cashier #1",
            supportNote = prefs[KEY_SUPPORT_NOTE] ?: "Thank you for shopping with us!",
            storeLogoUri = prefs[KEY_STORE_LOGO_URI] ?: "",
            lastBtDeviceName = prefs[KEY_LAST_BT_NAME] ?: "",
            lastBtMacAddress = prefs[KEY_LAST_BT_MAC] ?: "",
            lastUsbDeviceName = prefs[KEY_LAST_USB_NAME] ?: "",
            lastUsbVendorId = prefs[KEY_LAST_USB_VID] ?: 0,
            lastUsbProductId = prefs[KEY_LAST_USB_PID] ?: 0,
            activeConnectionType = prefs[KEY_ACTIVE_CONN_TYPE] ?: "NONE",
            autoReconnect = prefs[KEY_AUTO_RECONNECT] ?: true,
            lastRawText = prefs[KEY_LAST_RAW_TEXT] ?: ""
        )
    }

    suspend fun updateSettings(
        paperSize: String? = null,
        charsPerLine: Int? = null,
        autoCut: Boolean? = null,
        cashDrawer: Boolean? = null,
        defaultFont: String? = null,
        storeName: String? = null,
        storeAddress: String? = null,
        storePhone: String? = null,
        defaultCashier: String? = null,
        supportNote: String? = null,
        storeLogoUri: String? = null,
        autoReconnect: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            paperSize?.let { prefs[KEY_PAPER_SIZE] = it }
            charsPerLine?.let { prefs[KEY_CHARS_PER_LINE] = it }
            autoCut?.let { prefs[KEY_AUTO_CUT] = it }
            cashDrawer?.let { prefs[KEY_CASH_DRAWER] = it }
            defaultFont?.let { prefs[KEY_DEFAULT_FONT] = it }
            storeName?.let { prefs[KEY_STORE_NAME] = it }
            storeAddress?.let { prefs[KEY_STORE_ADDRESS] = it }
            storePhone?.let { prefs[KEY_STORE_PHONE] = it }
            defaultCashier?.let { prefs[KEY_DEFAULT_CASHIER] = it }
            supportNote?.let { prefs[KEY_SUPPORT_NOTE] = it }
            storeLogoUri?.let { prefs[KEY_STORE_LOGO_URI] = it }
            autoReconnect?.let { prefs[KEY_AUTO_RECONNECT] = it }
        }
    }

    suspend fun saveLastBtPrinter(name: String, mac: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_BT_NAME] = name
            prefs[KEY_LAST_BT_MAC] = mac
            prefs[KEY_ACTIVE_CONN_TYPE] = "BLUETOOTH"
        }
    }

    suspend fun saveLastUsbPrinter(name: String, vid: Int, pid: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_USB_NAME] = name
            prefs[KEY_LAST_USB_VID] = vid
            prefs[KEY_LAST_USB_PID] = pid
            prefs[KEY_ACTIVE_CONN_TYPE] = "USB"
        }
    }

    suspend fun setConnectionType(type: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_CONN_TYPE] = type
        }
    }

    suspend fun saveLastRawText(text: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_RAW_TEXT] = text
        }
    }
}
