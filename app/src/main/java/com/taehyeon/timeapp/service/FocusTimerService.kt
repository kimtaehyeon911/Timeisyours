package com.taehyeon.timeapp.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.edit
import com.taehyeon.timeapp.appContainer
import com.taehyeon.timeapp.data.PrefKeys
import com.taehyeon.timeapp.data.dataStore
import com.taehyeon.timeapp.domain.ActivityEmoji
import com.taehyeon.timeapp.domain.RestRule
import com.taehyeon.timeapp.domain.SessionPhase
import com.taehyeon.timeapp.domain.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 집중/휴식 세션 타이머 — Foreground Service (specialUse).
 *
 * Android가 iOS보다 유리한 지점(스펙 4-2):
 * 서비스가 살아 있으므로 집중이 끝나는 순간, 사용자가 손대지 않아도
 * 잠금화면 알림을 휴식(초록 🌿)으로 자동 갱신하고 카운트다운을 이어간다.
 *
 * 시간 계산은 elapsedRealtime(monotonic) 기준. 벽시계는 알림 표시·복구용.
 */
class FocusTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val container get() = appContainer
    private val sessionManager get() = container.sessionManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val activity = intent.getStringExtra(EXTRA_ACTIVITY) ?: "집중"
                val focusMin = intent.getIntExtra(EXTRA_FOCUS_MIN, 25)
                val debugFocusSec = intent.getIntExtra(EXTRA_DEBUG_FOCUS_SEC, 0)
                startSession(activity, focusMin, debugFocusSec)
            }
            ACTION_ABORT -> abortSession()
        }
        return START_NOT_STICKY
    }

    private fun startSession(activityName: String, focusMin: Int, debugFocusSec: Int) {
        job?.cancel()
        val restMin = RestRule.restFor(focusMin)
        // 데모 컨트롤(디버그 빌드 전용): 초 단위로 압축된 세션. 입금액은 focusMin 그대로.
        val focusMs = if (debugFocusSec > 0) debugFocusSec * 1000L else focusMin * 60_000L
        val restMs = if (debugFocusSec > 0) 10_000L else restMin * 60_000L

        val focusEndsElapsed = SystemClock.elapsedRealtime() + focusMs
        val focusEndsWall = System.currentTimeMillis() + focusMs
        val session = SessionState(
            phase = SessionPhase.FOCUS,
            activity = activityName,
            focusMin = focusMin,
            restMin = restMin,
            endsAtElapsed = focusEndsElapsed,
            endsAtWall = focusEndsWall,
        )
        sessionManager.update(session)
        startForeground(
            NotificationHelper.NOTIF_ID_SESSION,
            NotificationHelper.focusNotification(this, activityName, focusEndsWall),
        )

        job = scope.launch {
            persistSession(session)
            delayUntil(focusEndsElapsed)

            // ── 집중 완료: 통장 입금 (완료 시에만 입금 — 절대 결정) ──
            container.ledgerRepository.deposit(
                minutes = focusMin,
                label = ActivityEmoji.depositLabel(activityName),
                source = "pomodoro",
            )

            // ── 잠금 상태 그대로 휴식 카드로 자동 전환 ──
            val restEndsElapsed = SystemClock.elapsedRealtime() + restMs
            val restEndsWall = System.currentTimeMillis() + restMs
            val restSession = session.copy(
                phase = SessionPhase.REST,
                endsAtElapsed = restEndsElapsed,
                endsAtWall = restEndsWall,
            )
            sessionManager.update(restSession)
            persistSession(restSession)
            startForeground(
                NotificationHelper.NOTIF_ID_SESSION,
                NotificationHelper.restNotification(this@FocusTimerService, focusMin, restEndsWall),
            )

            delayUntil(restEndsElapsed)

            // ── 휴식 종료 ──
            getSystemService(NotificationManager::class.java)
                .notify(NotificationHelper.NOTIF_ID_SESSION_DONE, NotificationHelper.doneNotification(this@FocusTimerService))
            sessionManager.update(restSession.copy(phase = SessionPhase.DONE))
            clearPersisted()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun abortSession() {
        job?.cancel()
        job = null
        sessionManager.idle()
        scope.launch {
            clearPersisted()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private suspend fun delayUntil(targetElapsed: Long) {
        while (SystemClock.elapsedRealtime() < targetElapsed) {
            delay(500)
        }
    }

    private suspend fun persistSession(s: SessionState) {
        dataStore.edit {
            it[PrefKeys.S_PHASE] = s.phase.name
            it[PrefKeys.S_ACTIVITY] = s.activity
            it[PrefKeys.S_FOCUS_MIN] = s.focusMin
            it[PrefKeys.S_REST_MIN] = s.restMin
            it[PrefKeys.S_ENDS_WALL] = s.endsAtWall
        }
    }

    private suspend fun clearPersisted() {
        dataStore.edit {
            it.remove(PrefKeys.S_PHASE)
            it.remove(PrefKeys.S_ACTIVITY)
            it.remove(PrefKeys.S_FOCUS_MIN)
            it.remove(PrefKeys.S_REST_MIN)
            it.remove(PrefKeys.S_ENDS_WALL)
        }
    }

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START = "com.taehyeon.timeapp.action.SESSION_START"
        private const val ACTION_ABORT = "com.taehyeon.timeapp.action.SESSION_ABORT"
        private const val EXTRA_ACTIVITY = "extra_activity"
        private const val EXTRA_FOCUS_MIN = "extra_focus_min"
        private const val EXTRA_DEBUG_FOCUS_SEC = "extra_debug_focus_sec"

        fun start(context: Context, activity: String, focusMin: Int, debugFocusSec: Int = 0) {
            val intent = Intent(context, FocusTimerService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_ACTIVITY, activity)
                .putExtra(EXTRA_FOCUS_MIN, focusMin)
                .putExtra(EXTRA_DEBUG_FOCUS_SEC, debugFocusSec)
            ContextCompat.startForegroundService(context, intent)
        }

        fun abort(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).setAction(ACTION_ABORT)
            context.startService(intent)
        }
    }
}
