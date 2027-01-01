package com.autodiag.pro.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fuel_records")
data class FuelRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val timestamp: Long,
    val liters: Double,
    val pricePerLiterMad: Double,
    val totalCostMad: Double,
    val odometerKm: Double,
    val fullTank: Boolean,
    val notes: String
)
