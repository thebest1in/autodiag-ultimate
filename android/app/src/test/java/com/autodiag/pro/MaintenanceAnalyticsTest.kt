package com.autodiag.pro

import com.autodiag.pro.data.MaintenanceRecordEntity
import com.autodiag.pro.utils.MaintenanceAnalyticsManager
import org.junit.Assert.*
import org.junit.Test

class MaintenanceAnalyticsTest {

    @Test
    fun testComputeAnalytics() {
        val records = listOf(
            MaintenanceRecordEntity(
                id = 1,
                vehicleId = "v1",
                timestamp = System.currentTimeMillis(),
                serviceType = "Oil Change",
                costMad = 600.0,
                mileageKm = 50000.0,
                notes = "Oil change"
            ),
            MaintenanceRecordEntity(
                id = 2,
                vehicleId = "v1",
                timestamp = System.currentTimeMillis(),
                serviceType = "Brakes",
                costMad = 1400.0,
                mileageKm = 55000.0,
                notes = "Brake pads"
            )
        )

        val analytics = MaintenanceAnalyticsManager.computeAnalytics(records, 10000.0)

        assertEquals(2000.0, analytics.totalCostMad, 0.001)
        assertEquals(2, analytics.totalRecords)
        assertEquals(1000.0, analytics.averageCostPerService, 0.001)
        assertEquals(600.0, analytics.costByCategory["Oil Change"] ?: 0.0, 0.001)
        assertEquals(1400.0, analytics.costByCategory["Brakes"] ?: 0.0, 0.001)
        assertEquals(0.2, analytics.costPerKm, 0.001)
    }

    @Test
    fun testEmptyAnalytics() {
        val analytics = MaintenanceAnalyticsManager.computeAnalytics(emptyList(), 0.0)
        assertEquals(0.0, analytics.totalCostMad, 0.001)
        assertEquals(0, analytics.totalRecords)
        assertTrue(analytics.costByCategory.isEmpty())
    }
}
