package com.taehyeon.timeapp.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.taehyeon.timeapp.domain.BlockedApp
import com.taehyeon.timeapp.domain.LedgerEntry
import com.taehyeon.timeapp.domain.LedgerRepository
import com.taehyeon.timeapp.domain.BlockRepository
import com.taehyeon.timeapp.domain.Profile
import com.taehyeon.timeapp.domain.ProfileRepository
import com.taehyeon.timeapp.util.TimeKit
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private fun LedgerEntryEntity.toDomain() = LedgerEntry(
    id = id, uuid = uuid, minutes = minutes, label = label,
    source = source, dayKey = dayKey, createdAt = createdAt,
)

class LocalLedgerRepository(private val dao: LedgerDao) : LedgerRepository {

    override val entries: Flow<List<LedgerEntry>> =
        dao.entries().map { list -> list.map { it.toDomain() } }

    override val balanceMinutes: Flow<Int> = dao.balance()

    override fun dayDeposits(dayKey: String): Flow<Int> = dao.dayDeposits(dayKey)

    override fun dayWithdrawals(dayKey: String): Flow<Int> = dao.dayWithdrawals(dayKey)

    override suspend fun deposit(minutes: Int, label: String, source: String) {
        require(minutes > 0) { "입금은 양수만" }
        dao.insert(
            LedgerEntryEntity(
                uuid = UUID.randomUUID().toString(),
                minutes = minutes,
                label = label,
                source = source,
                dayKey = TimeKit.todayKey(),
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    override suspend fun upsertDailyWithdrawal(dayKey: String, minutes: Int, label: String) {
        if (minutes <= 0) return
        val key = "blockusage-$dayKey"
        val existing = dao.byIdempotencyKey(key)
        if (existing == null) {
            dao.insert(
                LedgerEntryEntity(
                    uuid = UUID.randomUUID().toString(),
                    minutes = -minutes,
                    label = label,
                    source = "block_usage",
                    dayKey = dayKey,
                    idempotencyKey = key,
                    createdAt = System.currentTimeMillis(),
                )
            )
        } else if (existing.minutes != -minutes) {
            dao.update(existing.copy(minutes = -minutes, createdAt = System.currentTimeMillis()))
        }
    }

    override suspend fun depositDayKeys(): List<String> = dao.depositDayKeys()

    override suspend fun clearAll() = dao.clearAll()
}

class LocalProfileRepository(private val store: DataStore<Preferences>) : ProfileRepository {

    override val profile: Flow<Profile> = store.data.map { p ->
        Profile(
            name = p[PrefKeys.NAME] ?: "",
            goalMinutes = p[PrefKeys.GOAL_MIN] ?: 120,
            onboardingDone = p[PrefKeys.ONBOARDED] ?: false,
            blockEnabled = p[PrefKeys.BLOCK_ENABLED] ?: false,
        )
    }

    override suspend fun setName(name: String) {
        store.edit { it[PrefKeys.NAME] = name }
    }

    override suspend fun setGoalMinutes(minutes: Int) {
        store.edit { it[PrefKeys.GOAL_MIN] = minutes }
    }

    override suspend fun setOnboardingDone(done: Boolean) {
        store.edit { it[PrefKeys.ONBOARDED] = done }
    }

    override suspend fun setBlockEnabled(enabled: Boolean) {
        store.edit { it[PrefKeys.BLOCK_ENABLED] = enabled }
    }

    override suspend fun clearAll() {
        store.edit { it.clear() }
    }
}

class LocalBlockRepository(private val dao: BlockDao) : BlockRepository {

    override val blockedApps: Flow<List<BlockedApp>> =
        dao.blockedApps().map { list -> list.map { BlockedApp(it.packageName, it.label) } }

    override suspend fun blockedPackagesOnce(): List<String> = dao.blockedPackagesOnce()

    override suspend fun setBlockedApps(apps: List<BlockedApp>) {
        dao.replaceAll(apps.map { BlockedAppEntity(it.packageName, it.label) })
    }

    override suspend fun clearAll() = dao.clearAll()
}
