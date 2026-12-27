package com.alessio.forza.data.health

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import java.time.Period


enum class HcAvailability { AVAILABLE, NEEDS_UPDATE, UNAVAILABLE }

// Reads steps from Health Connect: read only, nothing else than StepsRecord, summed per local day
class HealthConnectSteps(private val context: Context) {
    val permissions: Set<String> = setOf(HealthPermission.getReadPermission(StepsRecord::class))

    fun availability(): HcAvailability = when (HealthConnectClient.getSdkStatus(context, PROVIDER)) {
        HealthConnectClient.SDK_AVAILABLE -> HcAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HcAvailability.NEEDS_UPDATE
        else -> HcAvailability.UNAVAILABLE
    }

    private fun client() = HealthConnectClient.getOrCreate(context)

    suspend fun hasPermission(): Boolean = availability() == HcAvailability.AVAILABLE && client().permissionController.getGrantedPermissions().containsAll(permissions)

    // Steps per day (YYYY-MM-DD) in the last x days, today included
    // The aggregate already removes the doubles when phone and watch count the same walk
    suspend fun readDaily(days: Int, today: LocalDate = LocalDate.now()): Map<String, Long> {
        val start = today.minusDays((days - 1).toLong()).atStartOfDay()
        val end = today.plusDays(1).atStartOfDay()
        val groups = client().aggregateGroupByPeriod(AggregateGroupByPeriodRequest(metrics = setOf(
            StepsRecord.COUNT_TOTAL), timeRangeFilter = TimeRangeFilter.between(start, end), timeRangeSlicer = Period.ofDays(1)))
        return groups.associate { g -> g.startTime.toLocalDate().toString() to (g.result[StepsRecord.COUNT_TOTAL] ?: 0L) }
    }

    // Opens the Play Store to install or update Health Connect (Android 13 and older)
    fun installIntent(): Intent = Intent(Intent.ACTION_VIEW).apply {
        data = "market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding".toUri()
        setPackage("com.android.vending")
        putExtra("overlay", true)
        putExtra("callerId", context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    companion object {
        const val PROVIDER = "com.google.android.apps.healthdata"
    }

}