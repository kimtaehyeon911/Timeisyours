package com.taehyeon.timeapp

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.room.Room
import com.taehyeon.timeapp.data.AppDatabase
import com.taehyeon.timeapp.data.LocalBlockRepository
import com.taehyeon.timeapp.data.LocalLedgerRepository
import com.taehyeon.timeapp.data.LocalProfileRepository
import com.taehyeon.timeapp.data.PrefKeys
import com.taehyeon.timeapp.data.dataStore
import com.taehyeon.timeapp.domain.ActivityEmoji
import com.taehyeon.timeapp.domain.BlockRepository
import com.taehyeon.timeapp.domain.LedgerRepository
import com.taehyeon.timeapp.domain.ProfileRepository
import com.taehyeon.timeapp.domain.SessionManager
import com.taehyeon.timeapp.domain.SessionPhase
import com.taehyeon.timeapp.service.NotificationHelper
import kotlinx.coroutines.flow.first

/**
 * 수동 DI 컨테이너 (MVP 결정: Hilt는 다음 빌드에서 도입 검토 — 빌드 안정성 우선).
 * Repository 인터페이스에만 의존하므로 합동 세션에서 remote+sync 조합으로 교체하면 된다.
 */
class AppContainer(private val appContext: Context) {

    val database: AppDatabase by lazy {
        Room.databaseBuilder(appContext, AppDatabase::class.java, "times.db").build()
    }

    val ledgerRepository: LedgerRepository by lazy { LocalLedgerRepository(database.ledgerDao()) }
    val profileRepository: ProfileRepository by lazy { LocalProfileRepository(appContext.dataStore) }
    val blockRepository: BlockRepository by lazy { LocalBlockRepository(database.blockDao()) }
    val sessionManager = SessionManager()

    // TODO(joint-session): Supabase 연결 시 Local ↔ Remote 조합(sync 레이어)으로 교체.
    //  data/remote/SupabaseStubs.kt 참고. URL·키는 절대 하드코딩하지 않는다.

    /**
     * 프로세스가 죽었던 세션 복구:
     * FOCUS 상태로 저장돼 있고 종료 시각이 지났다면 → 입금 처리 후 정리.
     * 반환값: 복구 입금된 분(없으면 null)
     */
    suspend fun recoverSessionIfNeeded(): Int? {
        if (sessionManager.state.value.phase != SessionPhase.IDLE) return null
        val prefs = appContext.dataStore.data.first()
        val phase = prefs[PrefKeys.S_PHASE] ?: return null
        val endsWall = prefs[PrefKeys.S_ENDS_WALL] ?: 0L
        val focusMin = prefs[PrefKeys.S_FOCUS_MIN] ?: 25
        val activity = prefs[PrefKeys.S_ACTIVITY] ?: "집중"
        val now = System.currentTimeMillis()
        var recovered: Int? = null
        if (phase == SessionPhase.FOCUS.name && now >= endsWall) {
            ledgerRepository.deposit(focusMin, ActivityEmoji.depositLabel(activity), "pomodoro")
            recovered = focusMin
        }
        // 여기 도달했다는 건 서비스가 죽어 세션이 끊긴 상태 — 항상 정리한다.
        // (FOCUS 미완료 세션은 입금 없이 소멸: "완료 시에만 입금" 원칙)
        appContext.dataStore.edit {
            it.remove(PrefKeys.S_PHASE)
            it.remove(PrefKeys.S_ACTIVITY)
            it.remove(PrefKeys.S_FOCUS_MIN)
            it.remove(PrefKeys.S_REST_MIN)
            it.remove(PrefKeys.S_ENDS_WALL)
        }
        return recovered
    }

    /** 데모 컨트롤 전용 — 전체 초기화 */
    suspend fun resetAll() {
        ledgerRepository.clearAll()
        blockRepository.clearAll()
        profileRepository.clearAll()
        sessionManager.idle()
    }
}

class TimeApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as TimeApp).container
