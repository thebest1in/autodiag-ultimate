package com.autodiag.pro.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "dtc_history")
data class DtcEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val system: String,
    val description: String,
    val possibleCauses: String,
    val recommendedInspection: String,
    val timestamp: Long
)
