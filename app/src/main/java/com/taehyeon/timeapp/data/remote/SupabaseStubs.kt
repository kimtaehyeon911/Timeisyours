package com.taehyeon.timeapp.data.remote

import com.taehyeon.timeapp.domain.BlockedApp
import com.taehyeon.timeapp.domain.LedgerEntry
import com.taehyeon.timeapp.domain.LedgerRepository
import com.taehyeon.timeapp.domain.FeedRepository
import com.taehyeon.timeapp.domain.Post
import com.taehyeon.timeapp.domain.Profile
import com.taehyeon.timeapp.domain.ProfileRepository
import kotlinx.coroutines.flow.Flow

/*
 * ============================================================================
 *  Supabase 원격 구현 — ⚠️ 스텁 (절대 규칙)
 * ============================================================================
 *  백엔드(Supabase)는 iOS(상훈)와 공유하는 자산이다.
 *  - 이 파일의 구현은 상훈과의 "합동 세션"에서만 채운다. 혼자 연결 금지.
 *  - 스키마·키·RLS 수정 금지. URL/키 하드코딩·커밋 금지.
 *
 *  [서버 계약 요약 — 2026-07-16 Taehyeon 제공 SQL 기준]
 *  public.users   (id uuid→auth.users, nickname, handle unique, bio,
 *                  avatar_url, job_category, age, created_at)
 *  public.ledger  (id identity, user_id→users, min int, label, created_at)
 *  public.posts   (id identity, user_id→users, min_secured, title, memo,
 *                  photo_url, created_at)
 *  public.rests   (id identity, post_id→posts, user_id→users, created_at)  = "함께 쉼"
 *  public.follows (follower_id, following_id, created_at) PK(둘 다)
 *  Storage 버킷 'posts' / RLS: 본인 데이터만 / 인증: 소셜 로그인
 *  AI 인사이트·이미지 재검수: Edge Function 프록시 (API 키 클라이언트 금지)
 *
 *  [로컬 ↔ 서버 매핑 메모]
 *  local ledger.minutes ↔ server ledger.min
 *  local ledger.label   ↔ server ledger.label
 *  local ledger.uuid/origin → 업로드 시 중복 방지 키로 사용 (sync 설계는 합동 세션)
 *  차단 규칙·그룹은 서버 계약에 없음 → 로컬 전용 유지(계약 추가는 합동 세션 안건)
 * ============================================================================
 */

private const val JOINT = "joint-session: Supabase 연결은 상훈(iOS)과의 합동 세션에서만 구현한다"

@Suppress("unused")
class SupabaseLedgerRepository : LedgerRepository {
    override val entries: Flow<List<LedgerEntry>> get() = TODO(JOINT)
    override val balanceMinutes: Flow<Int> get() = TODO(JOINT)
    override fun dayDeposits(dayKey: String): Flow<Int> = TODO(JOINT)
    override fun dayWithdrawals(dayKey: String): Flow<Int> = TODO(JOINT)
    override suspend fun deposit(minutes: Int, label: String, source: String): Unit = TODO(JOINT)
    override suspend fun upsertDailyWithdrawal(dayKey: String, minutes: Int, label: String): Unit = TODO(JOINT)
    override suspend fun depositDayKeys(): List<String> = TODO(JOINT)
    override suspend fun clearAll(): Unit = TODO(JOINT)
}

@Suppress("unused")
class SupabaseProfileRepository : ProfileRepository {
    override val profile: Flow<Profile> get() = TODO(JOINT)
    override suspend fun setName(name: String): Unit = TODO(JOINT)
    override suspend fun setGoalMinutes(minutes: Int): Unit = TODO(JOINT)
    override suspend fun setOnboardingDone(done: Boolean): Unit = TODO(JOINT)
    override suspend fun setBlockEnabled(enabled: Boolean): Unit = TODO(JOINT)
    override suspend fun clearAll(): Unit = TODO(JOINT)
}

@Suppress("unused")
class SupabaseFeedRepository : FeedRepository {
    override val posts: Flow<List<Post>> get() = TODO(JOINT)
    override suspend fun upload(title: String, memo: String?, photoLocalPath: String?, minSecured: Int?): Unit = TODO(JOINT)
    override suspend fun edit(postId: Long, title: String, memo: String?, photoLocalPath: String?): Unit = TODO(JOINT)
    override suspend fun restTogether(postId: Long): Unit = TODO(JOINT)
}

@Suppress("unused", "UnusedPrivateProperty")
private val blockRuleContractNote: List<BlockedApp> = emptyList()
