package com.autodiag.pro

import com.autodiag.pro.data.MaintenanceRecordEntity
import com.autodiag.pro.utils.MaintenanceReminderManager
import org.junit.Assert.*
import org.junit.Test

class MaintenanceReminderTest {

    @Test
    fun testOilChangeReminderOverdue() {
        val records = listOf(
            MaintenanceRecordEntity(
                id = 1,
                vehicleId = "v1",
                timestamp = System.currentTimeMillis() - 400L * 24L * 3600L * 1000L, // 400 days ago
                serviceType = "تغيير الزيت والفلتر (Oil Change)",
                costMad = 650.0,
                mileageKm = 50000.0,
                notes = "Previous oil change"
            )
        )

        val currentOdometer = 61000.0 // Exceeds 50k + 10k interval
        val statuses = MaintenanceReminderManager.evaluateReminders(records, currentOdometer)

        val oilStatus = statuses.find { it.serviceType.contains("Oil Change") }
        assertNotNull(oilStatus)
        assertTrue(oilStatus!!.isOverdueByKm)
        assertTrue(oilStatus.isOverdueByTime)
        assertEquals("متأخر (Overdue)", oilStatus.statusMessage)
    }

    @Test
    fun testServiceDueSoon() {
        val records = listOf(
            MaintenanceRecordEntity(
                id = 1,
                vehicleId = "v1",
                timestamp = System.currentTimeMillis(),
                serviceType = "تغيير الزيت والفلتر (Oil Change)",
                costMad = 650.0,
                mileageKm = 50000.0,
                notes = "Recent"
            )
        )

        val currentOdometer = 59500.0 // Within 1000km of 60000
        val statuses = MaintenanceReminderManager.evaluateReminders(records, currentOdometer)

        val oilStatus = statuses.find { it.serviceType.contains("Oil Change") }
        assertNotNull(oilStatus)
        assertTrue(oilStatus!!.isDueSoon)
        assertEquals("قريب جداً (Due Soon)", oilStatus.statusMessage)
    }

    @Test
    fun testServiceOk() {
        val records = listOf(
            MaintenanceRecordEntity(
                id = 1,
                vehicleId = "v1",
                timestamp = System.currentTimeMillis(),
                serviceType = "تغيير الزيت والفلتر (Oil Change)",
                costMad = 650.0,
                mileageKm = 50000.0,
                notes = "Recent"
            )
        )

        val currentOdometer = 52000.0 // Well below 60000
        val statuses = MaintenanceReminderManager.evaluateReminders(records, currentOdometer)

        val oilStatus = statuses.find { it.serviceType.contains("Oil Change") }
        assertNotNull(oilStatus)
        assertFalse(oilStatus!!.isOverdueByKm)
        assertFalse(oilStatus.isDueSoon)
        assertEquals("سليم (OK)", oilStatus.statusMessage)
    }
}
