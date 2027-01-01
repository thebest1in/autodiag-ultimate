package com.autodiag.pro.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance_records ORDER BY timestamp DESC")
    fun getAllMaintenanceRecords(): Flow<List<MaintenanceRecordEntity>>

    @Insert
    suspend fun insertMaintenance(record: MaintenanceRecordEntity)

    @Delete
    suspend fun deleteMaintenanceRecord(record: MaintenanceRecordEntity)

    @Query("DELETE FROM maintenance_records WHERE id IN (:ids)")
    suspend fun deleteMaintenanceRecordsByIds(ids: List<Long>)

    @Update
    suspend fun updateMaintenanceRecord(record: MaintenanceRecordEntity)
}
