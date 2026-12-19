package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_scans")
data class LocalScanEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val blockId: String?,
    val blockName: String,
    val cropName: String,
    val diseaseName: String,
    val pathogenType: String,
    val confidencePercent: Int,
    val severity: String,
    val summary: String,
    val organicTreatment: String,
    val chemicalTreatment: String,
    val preventionTips: String,
    val alternativesJoined: String,
    val analysisMode: String,
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val thumbnailBase64: String?,
    val createdAtMillis: Long,
    val pendingSync: Boolean
)

@Entity(tableName = "local_garden_blocks")
data class LocalGardenBlockEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val cropName: String,
    val areaHa: Double,
    val locationName: String,
    val notes: String,
    val healthStatus: String,
    val scanCount: Int,
    val createdAtMillis: Long
)

@Entity(tableName = "local_weather_cache")
data class LocalWeatherCacheEntity(
    @PrimaryKey val id: String = "latest_weather",
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val temperatureC: Double,
    val humidityPercent: Int,
    val rainfallMm: Double,
    val windSpeedKmh: Double,
    val weatherCondition: String,
    val timezoneLabel: String,
    val localTimeFormatted: String,
    val updatedAtMillis: Long
)

@Dao
interface DaunSehatDao {
    @Query("SELECT * FROM local_scans WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeScans(userId: String): Flow<List<LocalScanEntity>>

    @Query("SELECT * FROM local_scans WHERE userId = :userId AND pendingSync = 1")
    suspend fun getPendingSyncScans(userId: String): List<LocalScanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScan(scan: LocalScanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScans(scans: List<LocalScanEntity>)

    @Query("DELETE FROM local_scans WHERE id = :scanId")
    suspend fun deleteScanById(scanId: String)

    @Query("DELETE FROM local_scans WHERE userId = :userId")
    suspend fun deleteAllScansForUser(userId: String)

    @Query("SELECT * FROM local_garden_blocks WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeBlocks(userId: String): Flow<List<LocalGardenBlockEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlock(block: LocalGardenBlockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlocks(blocks: List<LocalGardenBlockEntity>)

    @Query("DELETE FROM local_garden_blocks WHERE id = :blockId")
    suspend fun deleteBlockById(blockId: String)

    @Query("DELETE FROM local_garden_blocks WHERE userId = :userId")
    suspend fun deleteAllBlocksForUser(userId: String)

    @Query("SELECT * FROM local_weather_cache WHERE id = 'latest_weather' LIMIT 1")
    suspend fun getLatestWeatherCache(): LocalWeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeatherCache(cache: LocalWeatherCacheEntity)
}

@Database(
    entities = [
        LocalScanEntity::class,
        LocalGardenBlockEntity::class,
        LocalWeatherCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DaunSehatDatabase : RoomDatabase() {
    abstract fun daunSehatDao(): DaunSehatDao

    companion object {
        @Volatile
        private var INSTANCE: DaunSehatDatabase? = null

        fun getInstance(context: Context): DaunSehatDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DaunSehatDatabase::class.java,
                    "daunsehat_offline.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
