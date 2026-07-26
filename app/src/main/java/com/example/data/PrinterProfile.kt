package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "printer_profiles")
data class PrinterProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileName: String,
    val connectionType: String, // "BLUETOOTH" or "USB"
    val macOrUsbId: String,
    val deviceName: String,
    val isFavorite: Boolean = false,
    val paperSize: String = "58mm", // "58mm" or "80mm"
    val charsPerLine: Int = 32, // 32, 42, 48
    val autoCut: Boolean = true,
    val cashDrawer: Boolean = false,
    val fontStyle: String = "Normal"
)
