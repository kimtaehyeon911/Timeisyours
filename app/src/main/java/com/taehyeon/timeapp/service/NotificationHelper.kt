package com.taehyeon.timeapp.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.taehyeon.timeapp.MainActivity
import com.taehyeon.timeapp.R
import com.taehyeon.timeapp.domain.ActivityEmoji

/**
 * 알림 = 잠금화면 타이머 카드 (Phase0 결정 D4).
 * Android 12+ 커스텀 RemoteViews 제약 때문에 표준 템플릿 + Colorized + Chronometer로 구현.
 * 집중 = 오렌지(#F37022) / 휴식 = 세이지 그린(#4CB782). 시스템이 초 단위 카운트다운을 직접 그린다.
 */
object NotificationHelper {

    const val CHANNEL_SESSION = "session"
    const val CHANNEL_BLOCK = "block_monitor"

    const val NOTIF_ID_SESSION = 1001
    const val NOTIF_ID_SESSION_DONE = 1002
    const val NOTIF_ID_BLOCK = 2001

    private const val ACCENT = 0xFFF37022.toInt()
    private const val REST = 0xFF4CB782.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SESSION, "집중·휴식 세션", NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "세션 타이머 카드 — 잠금화면에서 남은 시간을 보여줍니다"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_BLOCK, "차단 감시", NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "차단 스위치가 켜져 있는 동안 조용히 유지됩니다"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
        )
    }

    private fun contentIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** 집중 중 — 오렌지 카드 + 카운트다운 🔥 */
    fun focusNotification(context: Context, activity: String, endsAtWall: Long): Notification =
        Notification.Builder(context, CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_stat_flame)
            .setContentTitle(ActivityEmoji.depositLabel(activity))
            .setContentText("불이 타고 있어요 — 끝나면 통장에 입금됩니다")
            .setColor(ACCENT)
            .setColorized(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setWhen(endsAtWall)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setContentIntent(contentIntent(context))
            .build()

    /** 휴식 중 — 초록 카드로 자동 전환 🌿 (잠금 상태에서도 서비스가 재발행) */
    fun restNotification(context: Context, depositedMin: Int, endsAtWall: Long): Notification =
        Notification.Builder(context, CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_stat_flame)
            .setContentTitle("고생하셨어요 — ${depositedMin}분 입금 완료 🌿")
            .setContentText("지금은 휴식 시간 · 끝나면 알려드릴게요")
            .setColor(REST)
            .setColorized(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setWhen(endsAtWall)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setContentIntent(contentIntent(context))
            .build()

    /** 휴식 종료 — 일반 알림 */
    fun doneNotification(context: Context): Notification =
        Notification.Builder(context, CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_stat_flame)
            .setContentTitle("휴식 끝 — 다음 세션도 함께해요")
            .setContentText("Time is Yours")
            .setColor(REST)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .build()

    /** 차단 감시 상주 알림 (IMPORTANCE_MIN — 조용히) */
    fun blockMonitorNotification(context: Context, blockedCount: Int): Notification =
        Notification.Builder(context, CHANNEL_BLOCK)
            .setSmallIcon(R.drawable.ic_stat_flame)
            .setContentTitle("차단 감시 중 🛡️")
            .setContentText("${blockedCount}개 앱을 지켜보는 중 · 열어본 시간은 차감됩니다")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(contentIntent(context))
            .build()
}
