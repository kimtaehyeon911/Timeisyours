package com.taehyeon.timeapp.service

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.taehyeon.timeapp.appContainer
import com.taehyeon.timeapp.util.PermissionKit
import com.taehyeon.timeapp.util.TimeKit
import com.taehyeon.timeapp.util.UsageKit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 차단 감시 — Phase0 결정 D1: (A) UsageStats 폴링 + TYPE_APPLICATION_OVERLAY.
 * AccessibilityService 미사용.
 *
 * 알려진 플랫폼 한계(카피에도 반영):
 * - 감지 지연 0.5~수초 → 차단 앱 첫 화면이 잠깐 보일 수 있음
 * - 사용자가 설정에서 권한을 회수할 수 있음
 * - OEM 배터리 최적화가 서비스를 죽일 수 있음 → START_STICKY + 앱 재진입 시 재가동
 */
class BlockMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile private var blockedPackages: Set<String> = emptySet()
    private var overlayView: View? = null
    private var lastOverlayAt = 0L
    private var started = false

    private val container get() = appContainer

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            NotificationHelper.NOTIF_ID_BLOCK,
            NotificationHelper.blockMonitorNotification(this, blockedPackages.size),
        )
        if (!started) {
            started = true

            // 차단 목록 실시간 반영
            scope.launch {
                container.blockRepository.blockedApps.collect { apps ->
                    blockedPackages = apps.map { it.packageName }.toSet()
                    val nm = getSystemService(android.app.NotificationManager::class.java)
                    nm.notify(
                        NotificationHelper.NOTIF_ID_BLOCK,
                        NotificationHelper.blockMonitorNotification(this@BlockMonitorService, blockedPackages.size),
                    )
                }
            }
            // 차단 스위치 꺼지면 종료
            scope.launch {
                container.profileRepository.profile.collect { p ->
                    if (!p.blockEnabled) {
                        stopSelf()
                    }
                }
            }
            scope.launch { monitorLoop() }
            scope.launch { withdrawalLoop() }
        }
        return START_STICKY
    }

    /** 포그라운드 앱 감지 (~1초 폴링) → 차단 앱이면 오버레이 */
    private suspend fun monitorLoop() {
        val usm = getSystemService(UsageStatsManager::class.java) ?: return
        var since = System.currentTimeMillis() - 5_000
        val event = UsageEvents.Event()
        while (true) {
            delay(1_000)
            if (blockedPackages.isEmpty()) continue
            if (!PermissionKit.hasUsageAccess(this)) continue
            if (!PermissionKit.canDrawOverlays(this)) continue

            val now = System.currentTimeMillis()
            val events = usm.queryEvents(since, now)
            since = now - 500 // 창을 살짝 겹쳐 이벤트 누락 방지
            var foreground: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    foreground = event.packageName
                }
            }
            val pkg = foreground ?: continue
            if (pkg == packageName) continue
            if (pkg in blockedPackages &&
                SystemClock.elapsedRealtime() - lastOverlayAt > 1_500
            ) {
                lastOverlayAt = SystemClock.elapsedRealtime()
                val label = appLabel(pkg)
                mainHandler.post { showOverlay(label) }
            }
        }
    }

    /** 차단 그룹 사용시간 자동 차감 — 일 단위 멱등 upsert (1분 주기) */
    private suspend fun withdrawalLoop() {
        while (true) {
            runCatching {
                if (PermissionKit.hasUsageAccess(this) && blockedPackages.isNotEmpty()) {
                    val minutes = UsageKit.todayForegroundMinutes(this, blockedPackages)
                    if (minutes > 0) {
                        container.ledgerRepository.upsertDailyWithdrawal(
                            dayKey = TimeKit.todayKey(),
                            minutes = minutes.toInt(),
                            label = "차단 앱 사용 📵",
                        )
                    }
                }
            }
            delay(60_000)
        }
    }

    private fun appLabel(pkg: String): String = runCatching {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    // ---------------- 오버레이 차단 화면 ----------------
    // 담백한 톤 · 사용자 탓 금지("설계의 피해자" 프레이밍) — 브랜드 원칙

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt()

    private fun showOverlay(appLabel: String) {
        if (overlayView != null) return
        if (!PermissionKit.canDrawOverlays(this)) return

        val root = FrameLayout(this).apply { setBackgroundColor(0xFF161618.toInt()) }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(32f), dp(32f), dp(32f), dp(32f))
        }

        column.addView(TextView(this).apply {
            text = "🛡️"
            textSize = 44f
            gravity = Gravity.CENTER
        })
        column.addView(TextView(this).apply {
            text = "지금은 지키는 시간이에요"
            textSize = 21f
            setTextColor(0xFFF5F5F7.toInt())
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
        }, lp(top = 18f))
        column.addView(TextView(this).apply {
            text = "‘$appLabel’ 은(는) 차단 중이에요.\n당신의 의지가 약해서가 아니라,\n계속 보게 만드는 설계였을 뿐."
            textSize = 14.5f
            setTextColor(0xFFC2C2C8.toInt())
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.45f)
        }, lp(top = 10f))
        column.addView(TextView(this).apply {
            text = "돌아가기"
            textSize = 15.5f
            setTextColor(Color.WHITE)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(16f).toFloat()
                setColor(0xFFF37022.toInt())
            }
            setPadding(dp(44f), dp(14f), dp(44f), dp(14f))
            setOnClickListener {
                removeOverlay()
                goHome()
            }
        }, lp(top = 28f))
        column.addView(TextView(this).apply {
            text = "TIME IS YOURS"
            textSize = 11f
            letterSpacing = 0.14f
            setTextColor(0xFF5D5D64.toInt())
            gravity = Gravity.CENTER
        }, lp(top = 18f))

        root.addView(
            column,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        )
        runCatching {
            getSystemService(WindowManager::class.java).addView(root, params)
            overlayView = root
        }
    }

    private fun lp(top: Float): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(top) }

    private fun removeOverlay() {
        overlayView?.let { v ->
            runCatching { getSystemService(WindowManager::class.java).removeView(v) }
        }
        overlayView = null
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    override fun onDestroy() {
        scope.cancel()
        mainHandler.post { removeOverlay() }
        super.onDestroy()
    }

    companion object {
        fun ensureRunning(context: Context) {
            ContextCompat.startForegroundService(
                context, Intent(context, BlockMonitorService::class.java)
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BlockMonitorService::class.java))
        }

        /** 켜도 되는 상태인지 (권한 + 목록) */
        suspend fun canRun(context: Context): Boolean {
            val apps = context.appContainer.blockRepository.blockedApps.first()
            return apps.isNotEmpty() &&
                PermissionKit.hasUsageAccess(context) &&
                PermissionKit.canDrawOverlays(context)
        }
    }
}
