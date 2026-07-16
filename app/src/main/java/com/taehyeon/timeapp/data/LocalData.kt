package com.taehyeon.timeapp.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

// ---------------- Room ----------------

@Entity(tableName = "ledger", indices = [Index(value = ["idempotencyKey"], unique = true)])
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String,
    val minutes: Int,
    val label: String,
    val source: String,
    val dayKey: String,
    val idempotencyKey: String? = null,
    val createdAt: Long,
    /** 서버 병합 대비 — 로컬 생성 레코드 마킹 (합동 세션에서 sync 시 사용) */
    val origin: String = "local",
)

@Entity(tableName = "blocked_apps")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val label: String,
)

@Dao
interface LedgerDao {
    @Query("SELECT * FROM ledger ORDER BY createdAt DESC")
    fun entries(): Flow<List<LedgerEntryEntity>>

    @Query("SELECT COALESCE(SUM(minutes), 0) FROM ledger")
    fun balance(): Flow<Int>

    @Query("SELECT COALESCE(SUM(minutes), 0) FROM ledger WHERE dayKey = :dayKey AND minutes > 0")
    fun dayDeposits(dayKey: String): Flow<Int>

    @Query("SELECT COALESCE(SUM(minutes), 0) FROM ledger WHERE dayKey = :dayKey AND minutes < 0")
    fun dayWithdrawals(dayKey: String): Flow<Int>

    @Insert
    suspend fun insert(entity: LedgerEntryEntity): Long

    @Update
    suspend fun update(entity: LedgerEntryEntity)

    @Query("SELECT * FROM ledger WHERE idempotencyKey = :key LIMIT 1")
    suspend fun byIdempotencyKey(key: String): LedgerEntryEntity?

    @Query("SELECT DISTINCT dayKey FROM ledger WHERE minutes > 0 ORDER BY dayKey DESC")
    suspend fun depositDayKeys(): List<String>

    @Query("DELETE FROM ledger")
    suspend fun clearAll()
}

@Dao
interface BlockDao {
    @Query("SELECT * FROM blocked_apps ORDER BY label")
    fun blockedApps(): Flow<List<BlockedAppEntity>>

    @Query("SELECT packageName FROM blocked_apps")
    suspend fun blockedPackagesOnce(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(apps: List<BlockedAppEntity>)

    @Query("DELETE FROM blocked_apps")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(apps: List<BlockedAppEntity>) {
        clearAll()
        insertAll(apps)
    }
}

@Database(
    entities = [LedgerEntryEntity::class, BlockedAppEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun ledgerDao(): LedgerDao
    abstract fun blockDao(): BlockDao
}

// ---------------- DataStore ----------------

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "times_prefs")

object PrefKeys {
    val NAME = stringPreferencesKey("profile_name")
    val GOAL_MIN = intPreferencesKey("goal_minutes")
    val ONBOARDED = booleanPreferencesKey("onboarding_done")
    val BLOCK_ENABLED = booleanPreferencesKey("block_enabled")

    // 세션 복구용 (프로세스 킬 대비 — FocusTimerService가 기록)
    val S_PHASE = stringPreferencesKey("session_phase")
    val S_ACTIVITY = stringPreferencesKey("session_activity")
    val S_FOCUS_MIN = intPreferencesKey("session_focus_min")
    val S_REST_MIN = intPreferencesKey("session_rest_min")
    val S_ENDS_WALL = longPreferencesKey("session_ends_wall")
}
