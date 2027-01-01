package com.autodiag.pro.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DtcDao {
    @Query("SELECT * FROM dtc_history ORDER BY timestamp DESC")
    fun getAllDtc(): Flow<List<DtcEntity>>

    @Insert
    suspend fun insertDtc(dtc: DtcEntity)
}
