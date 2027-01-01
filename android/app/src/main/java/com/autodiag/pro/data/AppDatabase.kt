package com.autodiag.pro.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        TripEntity::class,
        DtcEntity::class,
        FuelRecordEntity::class,
        MaintenanceRecordEntity::class,
        CustomPidEntity::class,
        SensorMeasurementEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun dtcDao(): DtcDao
    abstract fun fuelDao(): FuelDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun customPidDao(): CustomPidDao
    abstract fun sensorMeasurementDao(): SensorMeasurementDao
}
