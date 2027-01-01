package com.autodiag.pro.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GpsPointDao {
    @Insert
    suspend fun insertPoint(point: GpsPointEntity): Long

    @Insert
    suspend fun insertPoints(points: List<GpsPointEntity>)

    @Query("SELECT * FROM gps_points WHERE tripId = :tripId ORDER BY timestampMs ASC")
    fun getPointsForTrip(tripId: Long): Flow<List<GpsPointEntity>>

    @Query("SELECT * FROM gps_points WHERE tripId = :tripId ORDER BY timestampMs ASC")
    suspend fun getPointsForTripSync(tripId: Long): List<GpsPointEntity>

    @Query("DELETE FROM gps_points WHERE tripId = :tripId")
    suspend fun deletePointsForTrip(tripId: Long)
}
