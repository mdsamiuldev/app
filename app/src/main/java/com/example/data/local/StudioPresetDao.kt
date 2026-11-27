package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StudioPresetDao {
    @Query("SELECT * FROM studio_presets ORDER BY createdAt DESC")
    fun observeAllPresets(): Flow<List<StudioPresetEntity>>

    @Query("SELECT COUNT(*) FROM studio_presets")
    suspend fun countPresets(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: StudioPresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(presets: List<StudioPresetEntity>)

    @Query("DELETE FROM studio_presets WHERE id = :id")
    suspend fun deletePresetById(id: Int)
}
