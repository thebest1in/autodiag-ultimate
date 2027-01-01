package com.autodiag.pro.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomPidDao {
    @Query("SELECT * FROM custom_pids ORDER BY name ASC")
    fun getAllCustomPids(): Flow<List<CustomPidEntity>>

    @Insert
    suspend fun insertCustomPid(pid: CustomPidEntity)
}
