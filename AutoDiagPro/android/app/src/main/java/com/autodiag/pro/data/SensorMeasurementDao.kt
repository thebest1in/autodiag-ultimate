package com.autodiag.pro.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SensorMeasurementDao {
    @Query("SELECT * FROM sensor_measurements ORDER BY timestampMs DESC LIMIT 1000")
    fun getAllMeasurements(): Flow<List<SensorMeasurementEntity>>

    @Insert
    suspend fun insertMeasurement(measurement: SensorMeasurementEntity)

    @Query("DELETE FROM sensor_measurements")
    suspend fun clearMeasurements()
}
