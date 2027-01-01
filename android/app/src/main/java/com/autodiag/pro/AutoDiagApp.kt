package com.autodiag.pro

import android.app.Application
import androidx.room.Room
import com.autodiag.pro.data.AppDatabase

class AutoDiagApp : Application() {
    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "autodiag_db"
        ).fallbackToDestructiveMigration().build()
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: AutoDiagApp
            private set
    }
}
