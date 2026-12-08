package com.example.data.local.room

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_match_states")
data class CachedMatchStateEntity(
    @PrimaryKey val matchId: String,
    val leagueId: String,
    val matchTitle: String,
    val teamAName: String,
    val teamAShort: String,
    val teamBName: String,
    val teamBShort: String,
    val status: String,
    val currentInnings: Long,
    val innings1Runs: Long,
    val innings1Wickets: Long,
    val innings1LegalBalls: Long,
    val innings2Runs: Long,
    val innings2Wickets: Long,
    val innings2LegalBalls: Long,
    val isLocalGully: Boolean,
    val isPendingCloudSync: Boolean,
    val pendingDeliveriesCount: Int,
    val bundleJson: String,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val lastSyncedAtEpochMs: Long = 0L
)

@Entity(tableName = "cached_player_stats")
data class CachedPlayerStatEntity(
    @PrimaryKey val playerKey: String, // "${leagueId}_${playerId}"
    val playerId: String,
    val leagueId: String,
    val matchId: String,
    val teamId: String,
    val name: String,
    val role: String,
    val matchesPlayed: Long,
    val inningsBatted: Long,
    val runs: Long,
    val ballsFaced: Long,
    val fours: Long,
    val sixes: Long,
    val highestScore: Long,
    val inningsBowled: Long,
    val ballsBowled: Long,
    val runsConceded: Long,
    val wickets: Long,
    val catches: Long,
    val runOuts: Long,
    val stumpings: Long,
    val mvpPoints: Double,
    val isPendingSync: Boolean = false,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_sync_actions")
data class PendingSyncActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val leagueId: String,
    val matchId: String,
    val actionType: String, // "DELIVERY", "UNDO", "RENAME_PLAYER", "CREASE_UPDATE", "SECOND_INNINGS", "END_INNINGS"
    val payloadJson: String,
    val scorerName: String,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Dao
interface MatchCacheDao {

    @Query("SELECT * FROM cached_match_states ORDER BY updatedAtEpochMs DESC")
    fun observeAllCachedMatches(): Flow<List<CachedMatchStateEntity>>

    @Query("SELECT * FROM cached_match_states WHERE matchId = :matchId LIMIT 1")
    fun observeCachedMatch(matchId: String): Flow<CachedMatchStateEntity?>

    @Query("SELECT * FROM cached_match_states WHERE leagueId = :leagueId ORDER BY updatedAtEpochMs DESC")
    fun observeCachedMatchesForLeague(leagueId: String): Flow<List<CachedMatchStateEntity>>

    @Query("SELECT * FROM cached_player_stats WHERE leagueId = :leagueId ORDER BY runs DESC, wickets DESC")
    fun observeCachedPlayerStatsForLeague(leagueId: String): Flow<List<CachedPlayerStatEntity>>

    @Query("SELECT * FROM cached_player_stats WHERE matchId = :matchId ORDER BY runs DESC, wickets DESC")
    fun observeCachedPlayerStatsForMatch(matchId: String): Flow<List<CachedPlayerStatEntity>>

    @Query("SELECT * FROM pending_sync_actions ORDER BY createdAtEpochMs ASC")
    fun observePendingSyncActions(): Flow<List<PendingSyncActionEntity>>

    @Query("SELECT COUNT(*) FROM pending_sync_actions WHERE matchId = :matchId")
    fun observePendingSyncCountForMatch(matchId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM pending_sync_actions")
    fun observeTotalPendingSyncCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatchState(entity: CachedMatchStateEntity)

    @Query("SELECT * FROM cached_match_states WHERE matchId = :matchId LIMIT 1")
    suspend fun getMatchStateOnce(matchId: String): CachedMatchStateEntity?

    @Query("SELECT * FROM cached_match_states ORDER BY updatedAtEpochMs DESC")
    suspend fun getAllMatchStatesOnce(): List<CachedMatchStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayerStats(entities: List<CachedPlayerStatEntity>)

    @Query("SELECT * FROM cached_player_stats WHERE leagueId = :leagueId")
    suspend fun getPlayerStatsForLeagueOnce(leagueId: String): List<CachedPlayerStatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingSyncAction(action: PendingSyncActionEntity): Long

    @Query("SELECT * FROM pending_sync_actions WHERE matchId = :matchId ORDER BY createdAtEpochMs ASC")
    suspend fun getPendingSyncActionsForMatchOnce(matchId: String): List<PendingSyncActionEntity>

    @Query("SELECT * FROM pending_sync_actions ORDER BY createdAtEpochMs ASC")
    suspend fun getAllPendingSyncActionsOnce(): List<PendingSyncActionEntity>

    @Query("DELETE FROM pending_sync_actions WHERE id = :id")
    suspend fun deletePendingSyncActionById(id: Long)

    @Query("DELETE FROM pending_sync_actions WHERE matchId = :matchId")
    suspend fun clearPendingActionsForMatch(matchId: String)

    @Query("UPDATE cached_match_states SET isPendingCloudSync = 0, pendingDeliveriesCount = 0, lastSyncedAtEpochMs = :syncedAtMs WHERE matchId = :matchId")
    suspend fun markMatchSynced(matchId: String, syncedAtMs: Long)

    @Query("UPDATE cached_player_stats SET isPendingSync = 0 WHERE matchId = :matchId")
    suspend fun markPlayersSyncedForMatch(matchId: String)

    @Query("DELETE FROM cached_match_states WHERE matchId = :matchId")
    suspend fun deleteCachedMatch(matchId: String)

    @Query("DELETE FROM cached_player_stats WHERE matchId = :matchId")
    suspend fun deleteCachedPlayersForMatch(matchId: String)
}

@Database(
    entities = [
        CachedMatchStateEntity::class,
        CachedPlayerStatEntity::class,
        PendingSyncActionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CreasePulseRoomDatabase : RoomDatabase() {
    abstract fun matchCacheDao(): MatchCacheDao

    companion object {
        private const val DB_NAME = "creasepulse_local_cache.db"

        @Volatile
        private var INSTANCE: CreasePulseRoomDatabase? = null

        fun getInstance(context: Context): CreasePulseRoomDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CreasePulseRoomDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }

        fun createInMemory(context: Context): CreasePulseRoomDatabase =
            Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                CreasePulseRoomDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
    }
}
