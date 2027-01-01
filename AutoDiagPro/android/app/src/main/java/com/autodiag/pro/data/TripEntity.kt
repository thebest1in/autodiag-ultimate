package com.autodiag.pro.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTime: Long,
    val durationSeconds: Long,
    val distanceKm: Double,
    val avgSpeed: Double,
    val maxSpeed: Double,
    val fuelConsumedLiters: Double,
    val estimatedCostMad: Double,
    val notes: String = ""
)
