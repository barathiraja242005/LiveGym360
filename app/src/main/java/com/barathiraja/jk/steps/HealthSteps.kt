package com.barathiraja.jk.steps

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import java.time.ZoneId

/**
 * Steps from Health Connect, Android's shared health store: the phone counts all day, so JK gets every step even when
 * it was closed. Only the daily totals are read, nothing is written, and they stay on the phone.
 */
class HealthSteps(private val context: Context) {
    /** Where Health Connect stands on this phone. */
    enum class Status { READY, NEEDS_PERMISSION, NEEDS_UPDATE, NOT_AVAILABLE }

    private val client: HealthConnectClient? by lazy {
        if (HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE) HealthConnectClient.getOrCreate(context) else null
    }

    suspend fun status(): Status = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE ->
            if (runCatching { client!!.permissionController.getGrantedPermissions().containsAll(PERMISSIONS) }.getOrDefault(false)) Status.READY
            else Status.NEEDS_PERMISSION
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Status.NEEDS_UPDATE
        else -> Status.NOT_AVAILABLE
    }

    /** Total steps on each day from [from] to [to] (epoch days), in the phone's time zone. */
    suspend fun dailyTotals(from: Long, to: Long, zone: ZoneId = ZoneId.systemDefault()): Map<Long, Int> {
        val c = client ?: return emptyMap()
        return (from..to).associateWith { day ->
            val start = LocalDate.ofEpochDay(day).atStartOfDay(zone).toInstant()
            val end = LocalDate.ofEpochDay(day + 1).atStartOfDay(zone).toInstant()
            val result = c.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(start, end)))
            (result[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
        }
    }

    companion object {
        /** All JK asks Health Connect for: reading steps. */
        val PERMISSIONS = setOf(HealthPermission.getReadPermission(StepsRecord::class))
    }
}
