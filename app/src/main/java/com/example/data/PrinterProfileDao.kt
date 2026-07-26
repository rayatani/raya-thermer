package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PrinterProfileDao {
    @Query("SELECT * FROM printer_profiles ORDER BY isFavorite DESC, profileName ASC")
    fun getAllProfiles(): Flow<List<PrinterProfile>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: PrinterProfile): Long

    @Update
    suspend fun updateProfile(profile: PrinterProfile)

    @Query("DELETE FROM printer_profiles WHERE id = :id")
    suspend fun deleteProfileById(id: Long)
}
