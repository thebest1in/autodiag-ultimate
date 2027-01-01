package com.autodiag.pro.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_pids")
data class CustomPidEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pidCode: String,
    val name: String,
    val description: String,
    val unit: String,
    val category: String,
    val formula: String,
    val minVal: Double,
    val maxVal: Double,
    val ecuHeader: String,
    val vehicleId: String
)
