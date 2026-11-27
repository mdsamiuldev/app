package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.processing.BackgroundTone
import com.example.processing.CropPreset
import kotlinx.coroutines.flow.Flow

@Database(entities = [StudioPresetEntity::class], version = 1, exportSchema = false)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun studioPresetDao(): StudioPresetDao

    companion object {
        @Volatile
        private var INSTANCE: StudioDatabase? = null

        fun getInstance(context: Context): StudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "studiosync_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class PresetRepository(private val dao: StudioPresetDao) {
    val allPresets: Flow<List<StudioPresetEntity>> = dao.observeAllPresets()

    suspend fun ensureStarterPresets() {
        if (dao.countPresets() == 0) {
            dao.insertAll(
                listOf(
                    StudioPresetEntity(
                        name = "Passport Blue Studio",
                        brightness = 0.08f,
                        contrast = 1.10f,
                        saturation = 1.05f,
                        warmth = 0.04f,
                        sharpness = 0.30f,
                        cropPresetName = CropPreset.PASSPORT_35X45.name,
                        backgroundToneName = BackgroundTone.PASSPORT_BLUE.name,
                        createdAt = System.currentTimeMillis() - 3000L
                    ),
                    StudioPresetEntity(
                        name = "Bright White Visa",
                        brightness = 0.12f,
                        contrast = 1.08f,
                        saturation = 1.0f,
                        warmth = 0.02f,
                        sharpness = 0.25f,
                        cropPresetName = CropPreset.PASSPORT_2X2.name,
                        backgroundToneName = BackgroundTone.STUDIO_WHITE.name,
                        createdAt = System.currentTimeMillis() - 2000L
                    ),
                    StudioPresetEntity(
                        name = "NID Crisp Scan",
                        brightness = 0.06f,
                        contrast = 1.28f,
                        saturation = 0.95f,
                        warmth = 0f,
                        sharpness = 0.65f,
                        cropPresetName = CropPreset.NID_CARD.name,
                        backgroundToneName = BackgroundTone.ORIGINAL.name,
                        createdAt = System.currentTimeMillis() - 1000L
                    )
                )
            )
        }
    }

    suspend fun savePreset(preset: StudioPresetEntity) {
        dao.insertPreset(preset)
    }

    suspend fun deletePreset(id: Int) {
        dao.deletePresetById(id)
    }
}
