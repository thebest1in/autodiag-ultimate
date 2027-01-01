package com.autodiag.pro.utils

import com.autodiag.pro.data.MaintenanceRecordEntity

data class ServiceRule(
    val serviceType: String,
    val intervalKm: Double,
    val intervalMonths: Int
)

data class ServiceReminderStatus(
    val serviceType: String,
    val lastOdometer: Double,
    val lastTimestamp: Long,
    val nextDueOdometer: Double,
    val nextDueDateMs: Long,
    val currentOdometer: Double,
    val currentTimeMs: Long,
    val isOverdueByKm: Boolean,
    val isOverdueByTime: Boolean,
    val isDueSoon: Boolean,
    val statusMessage: String
)

object MaintenanceReminderManager {

    val defaultRules = listOf(
        ServiceRule("تغيير الزيت والفلتر (Oil Change)", 10000.0, 12),
        ServiceRule("فحص الفرامل وفحمات الباكم (Brake Service)", 30000.0, 24),
        ServiceRule("تغيير شمعات الإشعال (Spark Plugs)", 60000.0, 36),
        ServiceRule("الفحص التقني السنوي (Technical Inspection)", 0.0, 12)
    )

    fun evaluateReminders(
        records: List<MaintenanceRecordEntity>,
        currentOdometer: Double,
        currentTimeMs: Long = System.currentTimeMillis()
    ): List<ServiceReminderStatus> {
        val result = mutableListOf<ServiceReminderStatus>()
        val monthMs = 30L * 24L * 60L * 60L * 1000L

        for (rule in defaultRules) {
            val latestForType = records.filter { it.serviceType.equals(rule.serviceType, ignoreCase = true) }
                .maxByOrNull { it.timestamp }

            val lastOdo = latestForType?.mileageKm ?: 0.0
            val lastTime = latestForType?.timestamp ?: currentTimeMs

            val nextOdo = if (rule.intervalKm > 0) lastOdo + rule.intervalKm else Double.MAX_VALUE
            val nextTime = lastTime + (rule.intervalMonths.toLong() * monthMs)

            val overdueKm = rule.intervalKm > 0 && currentOdometer >= nextOdo
            val overdueTime = currentTimeMs >= nextTime

            val dueSoonKm = rule.intervalKm > 0 && !overdueKm && (nextOdo - currentOdometer <= 1000.0)
            val dueSoonTime = !overdueTime && (nextTime - currentTimeMs <= 30L * 24L * 3600L * 1000L)

            val isDueSoon = dueSoonKm || dueSoonTime

            val statusMsg = when {
                overdueKm || overdueTime -> "متأخر (Overdue)"
                isDueSoon -> "قريب جداً (Due Soon)"
                else -> "سليم (OK)"
            }

            result.add(
                ServiceReminderStatus(
                    serviceType = rule.serviceType,
                    lastOdometer = lastOdo,
                    lastTimestamp = lastTime,
                    nextDueOdometer = nextOdo,
                    nextDueDateMs = nextTime,
                    currentOdometer = currentOdometer,
                    currentTimeMs = currentTimeMs,
                    isOverdueByKm = overdueKm,
                    isOverdueByTime = overdueTime,
                    isDueSoon = isDueSoon,
                    statusMessage = statusMsg
                )
            )
        }

        return result
    }
}
