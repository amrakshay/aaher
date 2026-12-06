package dev.amrakshay.aaher.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FunctionDao {

    @Insert
    suspend fun insert(function: FunctionEntity): Long

    @Update
    suspend fun update(function: FunctionEntity)

    @Delete
    suspend fun delete(function: FunctionEntity)

    @Query("SELECT * FROM functions ORDER BY dateEpochDay ASC, id ASC")
    fun observeAll(): Flow<List<FunctionEntity>>

    @Query("SELECT * FROM functions WHERE id = :id")
    suspend fun byId(id: Long): FunctionEntity?

    @Query("SELECT * FROM functions ORDER BY dateEpochDay ASC, id ASC")
    suspend fun listAll(): List<FunctionEntity>
}

/** What the home screen shows per function, in one query rather than N. */
data class FunctionTotals(
    val functionId: Long,
    val entryCount: Int,
    val pendingCount: Int,
    val totalPaise: Long,
)

@Dao
interface EntryDao {

    @Insert
    suspend fun insert(entry: EntryEntity): Long

    @Update
    suspend fun update(entry: EntryEntity)

    @Delete
    suspend fun delete(entry: EntryEntity)

    /**
     * The highest serial used so far, or null when the function is empty.
     *
     * Only ever called inside the allocator's transaction. Calling it outside
     * one and inserting afterwards is exactly the race the unique index exists
     * to catch.
     */
    @Query("SELECT MAX(serial) FROM entries WHERE functionId = :functionId")
    suspend fun maxSerial(functionId: Long): Int?

    @Query("SELECT * FROM entries WHERE functionId = :functionId ORDER BY serial DESC")
    fun observeByFunction(functionId: Long): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE functionId = :functionId ORDER BY serial DESC")
    suspend fun listByFunction(functionId: Long): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun byId(id: Long): EntryEntity?

    /** The detail screen follows one row, so a retake elsewhere shows up here. */
    @Query("SELECT * FROM entries WHERE id = :id")
    fun observeById(id: Long): Flow<EntryEntity?>

    @Query("SELECT * FROM entries WHERE functionId = :functionId AND serial = :serial")
    suspend fun bySerial(functionId: Long, serial: Int): EntryEntity?

    /** The most recent entry, for Undo. */
    @Query("SELECT * FROM entries WHERE functionId = :functionId ORDER BY serial DESC LIMIT 1")
    suspend fun lastEntry(functionId: Long): EntryEntity?

    @Query(
        """
        SELECT functionId AS functionId,
               COUNT(*) AS entryCount,
               SUM(CASE WHEN amountPaise IS NULL THEN 1 ELSE 0 END) AS pendingCount,
               COALESCE(SUM(amountPaise), 0) AS totalPaise
        FROM entries
        GROUP BY functionId
        """,
    )
    fun observeTotals(): Flow<List<FunctionTotals>>

    /**
     * Entries whose photo looked blurry and that nobody has confirmed yet.
     * Surfaced as the "Check photos" filter, while the envelopes are still in
     * the tray and can be re-shot.
     */
    @Query(
        """
        SELECT * FROM entries
        WHERE functionId = :functionId
          AND photoChecked = 0
          AND sharpness IS NOT NULL
          AND sharpness < :threshold
        ORDER BY serial ASC
        """,
    )
    fun observeSuspectPhotos(functionId: Long, threshold: Float): Flow<List<EntryEntity>>
}
