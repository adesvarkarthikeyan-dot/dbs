package com.example.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "media_items")
data class MediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val filePath: String,
    val thumbnailPath: String?,
    val mediaType: String,
    val title: String,
    val transformationId: String,
    val kiAttackId: String?,
    val durationMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val isExportedFromStudio: Boolean = false,
)

@Entity(tableName = "effect_presets")
data class EffectPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val transformationId: String,
    val auraColorHex: Int,
    val useCustomColor: Boolean,
    val energyIntensity: Float,
    val lightningIntensity: Float,
    val glowStrength: Float,
    val particleDensity: Float,
    val backgroundEffectId: String,
    val animationSpeed: Float,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface DragonCamDao {
    @Query("SELECT * FROM media_items ORDER BY createdAtMs DESC")
    fun observeAllMedia(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items WHERE mediaType = :type ORDER BY createdAtMs DESC")
    fun observeMediaByType(type: String): Flow<List<MediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(item: MediaEntity): Long

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteMediaById(id: Long)

    @Query("SELECT * FROM effect_presets ORDER BY createdAtMs DESC")
    fun observePresets(): Flow<List<EffectPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: EffectPresetEntity): Long

    @Query("DELETE FROM effect_presets WHERE id = :id")
    suspend fun deletePresetById(id: Long)
}
