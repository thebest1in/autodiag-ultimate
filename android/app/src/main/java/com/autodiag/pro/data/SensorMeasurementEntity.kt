package com.autodiag.pro.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sensor_measurements")
data class SensorMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String = "default",
    val code: String,
    val name: String,
    val rawValue: String,
    val unit: String,
    val timestampMs: Long,
    val source: String
)
