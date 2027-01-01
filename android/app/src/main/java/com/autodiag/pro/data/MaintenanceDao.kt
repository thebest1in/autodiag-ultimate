package com.autodiag.pro.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance_records ORDER BY timestamp DESC")
    fun getAllMaintenanceRecords(): Flow<List<MaintenanceRecordEntity>>

    @Insert
    suspend fun insertMaintenance(record: MaintenanceRecordEntity)
}
