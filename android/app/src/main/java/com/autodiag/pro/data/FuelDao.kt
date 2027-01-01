package com.autodiag.pro.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FuelDao {
    @Query("SELECT * FROM fuel_records ORDER BY timestamp DESC")
    fun getAllFuelRecords(): Flow<List<FuelRecordEntity>>

    @Insert
    suspend fun insertFuelRecord(record: FuelRecordEntity)
}
