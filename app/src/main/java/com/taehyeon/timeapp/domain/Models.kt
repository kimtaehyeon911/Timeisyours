package com.taehyeon.timeapp.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 세션 페이즈. 집중 → (완료 입금) → 휴식 → 완료. */
enum class SessionPhase { IDLE, FOCUS, REST, DONE }

data class SessionState(
    val phase: SessionPhase = SessionPhase.IDLE,
    val activity: String = "집중",
    val focusMin: Int = 25,
    val restMin: Int = 5,
    /** SystemClock.elapsedRealtime() 기준 현재 페이즈 종료 시각 (monotonic) */
    val endsAtElapsed: Long = 0L,
    /** 벽시계 기준 종료 시각 — 알림 Chronometer·프로세스 킬 복구용 */
    val endsAtWall: Long = 0L,
)

/**
 * 세션 상태의 단일 진실 공급원.
 * 쓰기는 FocusTimerService만 한다. UI는 읽기 전용으로 collect.
 */
class SessionManager {
    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = _state.asStateFlow()
    fun update(state: SessionState) { _state.value = state }
    fun idle() { _state.value = SessionState() }
}

/** 시간 통장 원장 항목. 원장은 append-only, 잔액·streak은 파생값. */
data class LedgerEntry(
    val id: Long,
    val uuid: String,
    val minutes: Int, // 입금 +, 출금 -
    val label: String,
    val source: String, // pomodoro / block_usage / demo ...
    val dayKey: String, // yyyy-MM-dd
    val createdAt: Long,
)

data class BlockedApp(val packageName: String, val label: String)

data class Profile(
    val name: String = "",
    val goalMinutes: Int = 120,
    val onboardingDone: Boolean = false,
    val blockEnabled: Boolean = false,
)

/** 활동 → 이모지 매핑 (스펙 고정. 미매칭은 ⏱️) */
object ActivityEmoji {
    private val map = mapOf(
        "집중" to "🔥", "독서" to "📖", "공부" to "📚", "운동" to "🏃",
        "작업" to "🛠️", "글쓰기" to "✍️", "코딩" to "💻", "영어" to "🔤",
        "수영" to "🏊", "요가" to "🧘", "요리" to "🍳",
    )
    val defaults = listOf("집중", "독서", "공부", "운동", "작업", "글쓰기", "코딩", "영어")

    fun emojiFor(activity: String): String = map[activity.trim()] ?: "⏱️"

    /** 입금 라벨 형식(스펙 고정): "집중 세션 (활동) 이모지" — 예: "집중 세션 (독서) 📖" */
    fun depositLabel(activity: String): String = "집중 세션 (${activity.trim()}) ${emojiFor(activity)}"
}

/** 휴식 연동 규칙(스펙 고정): 15·25분 → 5분 / 50분 → 10분 */
object RestRule {
    fun restFor(focusMin: Int): Int = if (focusMin >= 50) 10 else 5
    val focusChoices = listOf(15, 25, 50) // 오름차순 고정
}
