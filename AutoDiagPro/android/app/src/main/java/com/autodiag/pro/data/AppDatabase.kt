package com.autodiag.pro.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TripEntity::class,
        DtcEntity::class,
        FuelRecordEntity::class,
        MaintenanceRecordEntity::class,
        CustomPidEntity::class,
        SensorMeasurementEntity::class,
        GpsPointEntity::class
    ],
    version = 6,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun dtcDao(): DtcDao
    abstract fun fuelDao(): FuelDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun customPidDao(): CustomPidDao
    abstract fun sensorMeasurementDao(): SensorMeasurementDao
    abstract fun gpsPointDao(): GpsPointDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `fuel_records` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`timestamp` INTEGER NOT NULL, " +
                            "`liters` REAL NOT NULL, " +
                            "`cost` REAL NOT NULL, " +
                            "`odometer` INTEGER NOT NULL)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `maintenance_records` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`title` TEXT NOT NULL, " +
                            "`date` INTEGER NOT NULL, " +
                            "`cost` REAL NOT NULL, " +
                            "`odometer` INTEGER NOT NULL)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `custom_pids` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`name` TEXT NOT NULL, " +
                            "`formula` TEXT NOT NULL, " +
                            "`header` TEXT NOT NULL, " +
                            "`mode_pid` TEXT NOT NULL)"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sensor_measurements` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`vehicleId` TEXT NOT NULL, " +
                            "`code` TEXT NOT NULL, " +
                            "`name` TEXT NOT NULL, " +
                            "`rawValue` TEXT NOT NULL, " +
                            "`unit` TEXT NOT NULL, " +
                            "`timestampMs` INTEGER NOT NULL, " +
                            "`source` TEXT NOT NULL)"
                )
            }
        }

        val MIGRATION_1_4 = object : Migration(1, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {}
        }

        val MIGRATION_2_4 = object : Migration(2, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {}
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE trips ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE trips ADD COLUMN gpsDistanceKm REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE trips ADD COLUMN obdDistanceKm REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE trips ADD COLUMN recordingMode TEXT NOT NULL DEFAULT 'DUAL'")
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `gps_points` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`tripId` INTEGER NOT NULL, " +
                            "`latitude` REAL NOT NULL, " +
                            "`longitude` REAL NOT NULL, " +
                            "`altitude` REAL NOT NULL, " +
                            "`speed` REAL NOT NULL, " +
                            "`bearing` REAL NOT NULL, " +
                            "`accuracy` REAL NOT NULL, " +
                            "`timestampMs` INTEGER NOT NULL, " +
                            "`signalAvailable` INTEGER NOT NULL, " +
                            "`isDrift` INTEGER NOT NULL)"
                )
            }
        }
    }
}
