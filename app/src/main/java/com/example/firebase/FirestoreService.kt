package com.example.firebase

import com.example.data.PrintHistory
import com.example.data.PrinterProfile
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class FirestoreService {
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    suspend fun saveHistoryToCloud(userId: String, history: PrintHistory) {
        try {
            val historyMap = hashMapOf(
                "timestamp" to history.timestamp,
                "dateFormatted" to history.dateFormatted,
                "timeFormatted" to history.timeFormatted,
                "title" to history.title,
                "printerName" to history.printerName,
                "printerType" to history.printerType,
                "isSuccess" to history.isSuccess,
                "errorMessage" to history.errorMessage,
                "summary" to history.receiptSummary
            )
            db.collection("users")
                .document(userId)
                .collection("history")
                .add(historyMap)
                .await()
        } catch (_: Exception) {
            // Offline fallback silently handles errors
        }
    }

    suspend fun saveProfileToCloud(userId: String, profile: PrinterProfile) {
        try {
            val profileMap = hashMapOf(
                "profileName" to profile.profileName,
                "connectionType" to profile.connectionType,
                "macOrUsbId" to profile.macOrUsbId,
                "deviceName" to profile.deviceName,
                "isFavorite" to profile.isFavorite,
                "paperSize" to profile.paperSize,
                "charsPerLine" to profile.charsPerLine,
                "autoCut" to profile.autoCut,
                "cashDrawer" to profile.cashDrawer,
                "fontStyle" to profile.fontStyle
            )
            db.collection("users")
                .document(userId)
                .collection("profiles")
                .document(profile.macOrUsbId)
                .set(profileMap)
                .await()
        } catch (_: Exception) {
            // Offline fallback
        }
    }
}
