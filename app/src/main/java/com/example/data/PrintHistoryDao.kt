package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PrintHistoryDao {
    @Query("SELECT * FROM print_history ORDER BY timestamp DESC")
    fun getAllHistory(): Flow<List<PrintHistory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: PrintHistory): Long

    @Query("DELETE FROM print_history WHERE id = :id")
    suspend fun deleteHistoryById(id: Long)

    @Query("DELETE FROM print_history")
    suspend fun clearAllHistory()
}
