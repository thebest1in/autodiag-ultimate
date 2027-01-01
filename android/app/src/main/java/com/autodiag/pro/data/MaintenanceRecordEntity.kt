package com.autodiag.pro.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "maintenance_records")
data class MaintenanceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val timestamp: Long,
    val serviceType: String, // e.g. \"Oil Change\", \"Air Filter\", \"Brakes\"
    val costMad: Double,
    val mileageKm: Double,
    val notes: String
)
