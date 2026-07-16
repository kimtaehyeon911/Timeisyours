package com.taehyeon.timeapp.domain

import kotlinx.coroutines.flow.Flow

/**
 * 데이터 계층 추상화 — 절대 규칙:
 * 지금은 로컬 구현(Room/DataStore)만 바인딩한다.
 * Supabase(remote) 구현은 data/remote 스텁으로 존재하며,
 * 상훈(iOS)과의 합동 세션에서만 연결한다.
 */
interface LedgerRepository {
    val entries: Flow<List<LedgerEntry>>
    val balanceMinutes: Flow<Int>
    fun dayDeposits(dayKey: String): Flow<Int>
    fun dayWithdrawals(dayKey: String): Flow<Int>

    /** 포모도로 완료 등으로 입금. minutes > 0 */
    suspend fun deposit(minutes: Int, label: String, source: String)

    /** 차단 앱 사용시간 자동 차감 — 일 단위 멱등 upsert. minutes는 양수로 전달 */
    suspend fun upsertDailyWithdrawal(dayKey: String, minutes: Int, label: String)

    /** 입금이 있었던 날짜 목록(내림차순) — streak 파생용 */
    suspend fun depositDayKeys(): List<String>

    suspend fun clearAll()
}

interface ProfileRepository {
    val profile: Flow<Profile>
    suspend fun setName(name: String)
    suspend fun setGoalMinutes(minutes: Int)
    suspend fun setOnboardingDone(done: Boolean)
    suspend fun setBlockEnabled(enabled: Boolean)
    suspend fun clearAll()
}

interface BlockRepository {
    val blockedApps: Flow<List<BlockedApp>>
    suspend fun blockedPackagesOnce(): List<String>
    suspend fun setBlockedApps(apps: List<BlockedApp>)
    suspend fun clearAll()
}

// ---------------------------------------------------------------------------
// 아래 두 인터페이스는 서버 계약(Supabase public.posts / public.rests / public.follows)
// 대응 자리표시다. Phase 4에서 로컬 구현, 합동 세션에서 remote 연결.
// ---------------------------------------------------------------------------

/** 쉼표 게시물 — 서버 계약: public.posts(id, user_id, min_secured, title, memo, photo_url, created_at) */
data class Post(
    val id: Long,
    val userId: String,
    val minSecured: Int?,
    val title: String?,
    val memo: String?,
    val photoUrl: String?,
    val createdAt: Long,
)

interface FeedRepository {
    val posts: Flow<List<Post>>
    suspend fun upload(title: String, memo: String?, photoLocalPath: String?, minSecured: Int?)
    suspend fun edit(postId: Long, title: String, memo: String?, photoLocalPath: String?)
    /** "함께 쉼" — 서버 계약: public.rests(post_id, user_id) */
    suspend fun restTogether(postId: Long)
}

/** 시간 적금 — Phase 4에서 로컬 구현 예정 */
interface GoalRepository
