package dev.amrakshay.aaher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Everything the UI is allowed to touch.
 *
 * Deliberately not an interface with an implementation behind it: there is one
 * implementation, it will never be swapped, and an interface here would exist
 * only to be mocked in tests that are better written against the real database.
 */
class AaherRepository(
    private val db: AaherDatabase,
    val photos: PhotoStore,
    private val allocator: SerialAllocator = SerialAllocator(db),
) {

    fun observeFunctions(): Flow<List<FunctionEntity>> = db.functions().observeAll()

    fun observeTotals(): Flow<List<FunctionTotals>> = db.entries().observeTotals()

    fun observeEntries(functionId: Long): Flow<List<EntryEntity>> =
        db.entries().observeByFunction(functionId)

    fun observeEntry(id: Long): Flow<EntryEntity?> = db.entries().observeById(id)

    suspend fun function(id: Long): FunctionEntity? = db.functions().byId(id)

    suspend fun entry(id: Long): EntryEntity? = db.entries().byId(id)

    suspend fun createFunction(
        name: String,
        prefix: String,
        dateEpochDay: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long = db.functions().insert(
        FunctionEntity(
            name = name.trim(),
            prefix = prefix.trim().uppercase(),
            dateEpochDay = dateEpochDay,
            createdAtEpochMillis = nowMillis,
        ),
    )

    suspend fun countFor(functionId: Long): Int =
        db.entries().listByFunction(functionId).size

    /**
     * The number the next kept envelope will get — for the viewfinder's hint.
     *
     * Only a hint: nothing is reserved, and the authoritative number is the one
     * [keep] returns. Showing a stale hint is harmless; reserving a number that
     * a Cancel then abandons is not.
     */
    suspend fun nextSerialHint(functionId: Long): Int =
        (db.entries().maxSerial(functionId) ?: 0) + 1

    /**
     * Commits a staged shot: takes the next serial, moves the photo to its final
     * name, writes the row. Returns the entry as stored.
     *
     * The blur check runs here rather than on the capture thread, so the review
     * screen is never waiting on it.
     */
    suspend fun keep(
        function: FunctionEntity,
        staged: File?,
        kind: EntryKind,
        giverName: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): EntryEntity = withContext(Dispatchers.IO) {
        val sharpness = staged?.let { runCatching { PhotoAnalysis.sharpnessOf(it) }.getOrNull() }

        // The serial is taken first, inside the allocator's transaction, and the
        // photo is renamed to match. If the rename failed we would rather have a
        // row with a missing photo than a photo with no number: the number is
        // what is written on the envelope.
        val placeholder = EntryEntity(
            functionId = function.id,
            serial = 0,
            kind = kind,
            photoPath = null,
            capturedAtEpochMillis = nowMillis,
            giverName = giverName,
            sharpness = sharpness,
        )
        val stored = allocator.allocate(placeholder)

        val path = staged?.let {
            runCatching { photos.commit(it, function, stored.serial) }.getOrNull()
        }
        if (path != null) {
            val withPhoto = stored.copy(photoPath = path)
            db.entries().update(withPhoto)
            withPhoto
        } else {
            stored
        }
    }

    /**
     * Everything, for the export: each function with its entries in order.
     */
    suspend fun everything(): List<FunctionWithEntries> = withContext(Dispatchers.IO) {
        db.functions().listAll().map { function ->
            FunctionWithEntries(function, db.entries().listByFunction(function.id))
        }
    }

    /**
     * Writes the export ZIP into [cacheDir] and returns it.
     *
     * It goes in the cache rather than next to the photos: the file is a copy
     * meant to be handed to another app, and leaving old ones in the data folder
     * would grow without limit. Nothing is deleted from the phone by exporting.
     */
    suspend fun exportZip(cacheDir: File, nowMillis: Long = System.currentTimeMillis()): File =
        withContext(Dispatchers.IO) {
            val dir = File(cacheDir, "exports").apply { mkdirs() }
            // One export at a time is enough to keep; the share sheet copies
            // what it needs before the next one is written.
            dir.listFiles().orEmpty().forEach { it.delete() }
            Exporter.writeZip(
                data = everything(),
                photoRoot = photos.root,
                destination = File(dir, Exporter.fileName(nowMillis)),
                nowMillis = nowMillis,
            )
        }

    /** Throws away a shot nobody kept. Takes no number and writes no row. */
    suspend fun discard(staged: File?) = withContext(Dispatchers.IO) {
        staged?.let { photos.discard(it) }
        Unit
    }

    /**
     * Undoes the most recent entry of a function: deletes the row, gives the
     * number back and removes the photo. Returns the entry undone, or null if
     * there was nothing to undo.
     */
    suspend fun undoLast(function: FunctionEntity): EntryEntity? = withContext(Dispatchers.IO) {
        val last = db.entries().lastEntry(function.id) ?: return@withContext null
        val released = allocator.release(function.id, last.id) ?: return@withContext null
        photos.deleteFor(function, released.serial)
        released
    }

    suspend fun setAmount(entry: EntryEntity, amountPaise: Long?) =
        db.entries().update(entry.copy(amountPaise = amountPaise))

    suspend fun setName(entry: EntryEntity, name: String?) =
        db.entries().update(entry.copy(giverName = name?.trim()?.ifEmpty { null }))

    /** Both fields of the detail screen, in one write. */
    suspend fun saveDetails(entry: EntryEntity, amountPaise: Long?, name: String?) =
        db.entries().update(
            entry.copy(
                amountPaise = amountPaise,
                giverName = name?.trim()?.ifEmpty { null },
            ),
        )

    /** "This photo is fine" — takes the entry out of the Check photos list. */
    suspend fun setPhotoChecked(entry: EntryEntity, checked: Boolean) =
        db.entries().update(entry.copy(photoChecked = checked))

    /**
     * Replaces the photo of an entry that is already numbered.
     *
     * The serial does not move: the envelope has the number written on it in
     * pen. [PhotoStore.commit] keeps the photo being replaced as `W-12_prev1.jpg`
     * until export, because "the retake came out worse" is a real thing. The
     * check flag is cleared so a retake that is also blurry comes back into the
     * Check photos list rather than being taken as settled.
     */
    suspend fun retake(
        function: FunctionEntity,
        entry: EntryEntity,
        staged: File,
    ): EntryEntity = withContext(Dispatchers.IO) {
        val sharpness = runCatching { PhotoAnalysis.sharpnessOf(staged) }.getOrNull()
        val path = photos.commit(staged, function, entry.serial)
        val updated = entry.copy(
            photoPath = path,
            sharpness = sharpness,
            photoChecked = false,
            retakeCount = entry.retakeCount + 1,
        )
        db.entries().update(updated)
        updated
    }

    /**
     * Deletes one entry and its photos.
     *
     * The number is **not** given back and nothing is renumbered: it is written
     * on a physical envelope somewhere, and a gap in the series is a far smaller
     * problem than two envelopes carrying the same number. Undo on the capture
     * screen is the one path that releases a serial, and only for the most
     * recent entry.
     */
    suspend fun deleteEntry(function: FunctionEntity, entry: EntryEntity) =
        withContext(Dispatchers.IO) {
            db.entries().delete(entry)
            photos.deleteFor(function, entry.serial)
        }

    companion object {
        @Volatile
        private var instance: AaherRepository? = null

        fun get(context: Context): AaherRepository =
            instance ?: synchronized(this) {
                instance ?: AaherRepository(
                    db = AaherDatabase.get(context),
                    photos = PhotoStore(context.applicationContext),
                ).also { instance = it }
            }
    }
}
