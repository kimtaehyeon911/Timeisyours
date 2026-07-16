package com.taehyeon.timeapp.util

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeKit {

    fun todayKey(): String = LocalDate.now().toString() // yyyy-MM-dd

    fun startOfTodayMillis(): Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** "1시간 25분" / "25분" */
    fun formatMinutes(min: Int): String {
        val m = if (min < 0) 0 else min
        val h = m / 60
        val r = m % 60
        return when {
            h > 0 && r > 0 -> "${h}시간 ${r}분"
            h > 0 -> "${h}시간"
            else -> "${r}분"
        }
    }

    /** mm:ss */
    fun mmss(ms: Long): String {
        val total = (if (ms < 0) 0 else ms) / 1000
        return "%02d:%02d".format(total / 60, total % 60)
    }

    private val dayHeaderFmt = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)
    fun dayHeader(dayKey: String): String = runCatching {
        LocalDate.parse(dayKey).format(dayHeaderFmt)
    }.getOrDefault(dayKey)

    private val hmFmt = DateTimeFormatter.ofPattern("HH:mm")
    fun timeOfDay(epochMillis: Long): String =
        java.time.Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(hmFmt)

    /** 연속 일수(streak) — 입금이 있었던 dayKey 목록에서 파생. 오늘 없으면 어제부터 카운트. */
    fun streak(depositDayKeys: List<String>): Int {
        if (depositDayKeys.isEmpty()) return 0
        val days = depositDayKeys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
        var cursor = LocalDate.now()
        if (cursor !in days) cursor = cursor.minusDays(1)
        var count = 0
        while (cursor in days) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }
}

object PermissionKit {

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun usageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun overlaySettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
}

object UsageKit {

    /** 오늘 차단 그룹 앱들의 포그라운드 사용 합계(분). Usage Access 필요. */
    fun todayForegroundMinutes(context: Context, packages: Set<String>): Long {
        if (packages.isEmpty()) return 0
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return 0
        val start = TimeKit.startOfTodayMillis()
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now) ?: return 0
        var totalMs = 0L
        for (s in stats) {
            if (s.packageName in packages && s.lastTimeUsed >= start) {
                totalMs += s.totalTimeInForeground
            }
        }
        return totalMs / 60_000L
    }
}
