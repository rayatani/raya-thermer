package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "print_history")
data class PrintHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val dateFormatted: String,
    val timeFormatted: String,
    val title: String,
    val printerName: String,
    val printerType: String, // "BLUETOOTH" or "USB"
    val isSuccess: Boolean,
    val errorMessage: String = "",
    val receiptSummary: String = ""
)
