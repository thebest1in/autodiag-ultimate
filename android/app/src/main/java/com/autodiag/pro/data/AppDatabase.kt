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
        SensorMeasurementEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun dtcDao(): DtcDao
    abstract fun fuelDao(): FuelDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun customPidDao(): CustomPidDao
    abstract fun sensorMeasurementDao(): SensorMeasurementDao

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
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `fuel_records` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`timestamp` INTEGER NOT NULL, " +
                            "`liters` REAL NOT NULL, " +
                            "`cost` REAL NOT NULL, " +
                            "`odometer` INTEGER NOT NULL)"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `maintenance_records` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`title` TEXT NOT NULL, " +
                            "`date` INTEGER NOT NULL, " +
                            "`cost` REAL NOT NULL, " +
                            "`odometer` INTEGER NOT NULL)"
                )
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

        val MIGRATION_2_4 = object : Migration(2, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `maintenance_records` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`title` TEXT NOT NULL, " +
                            "`date` INTEGER NOT NULL, " +
                            "`cost` REAL NOT NULL, " +
                            "`odometer` INTEGER NOT NULL)"
                )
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
    }
}
