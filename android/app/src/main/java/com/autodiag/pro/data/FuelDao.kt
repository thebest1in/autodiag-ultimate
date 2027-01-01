package com.autodiag.pro.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FuelDao {
    @Query("SELECT * FROM fuel_records ORDER BY timestamp DESC")
    fun getAllFuelRecords(): Flow<List<FuelRecordEntity>>

    @Insert
    suspend fun insertFuelRecord(record: FuelRecordEntity)

    @Delete
    suspend fun deleteFuelRecord(record: FuelRecordEntity)

    @Query("DELETE FROM fuel_records WHERE id IN (:ids)")
    suspend fun deleteFuelRecordsByIds(ids: List<Long>)

    @Update
    suspend fun updateFuelRecord(record: FuelRecordEntity)
}
