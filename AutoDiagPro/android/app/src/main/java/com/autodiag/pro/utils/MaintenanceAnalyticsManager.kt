package com.autodiag.pro.utils

import com.autodiag.pro.data.MaintenanceRecordEntity

data class MaintenanceAnalytics(
    val totalCostMad: Double,
    val totalRecords: Int,
    val averageCostPerService: Double,
    val costByCategory: Map<String, Double>,
    val costPerKm: Double
)

object MaintenanceAnalyticsManager {

    fun computeAnalytics(records: List<MaintenanceRecordEntity>, totalDistanceKm: Double): MaintenanceAnalytics {
        if (records.isEmpty()) {
            return MaintenanceAnalytics(0.0, 0, 0.0, emptyMap(), 0.0)
        }

        val totalCost = records.sumOf { it.costMad }
        val totalCount = records.size
        val avgCost = totalCost / totalCount

        val costByCategory = records.groupBy { it.serviceType }
            .mapValues { entry -> entry.value.sumOf { it.costMad } }

        val costPerKm = if (totalDistanceKm > 0.0) totalCost / totalDistanceKm else 0.0

        return MaintenanceAnalytics(
            totalCostMad = totalCost,
            totalRecords = totalCount,
            averageCostPerService = avgCost,
            costByCategory = costByCategory,
            costPerKm = costPerKm
        )
    }
}
