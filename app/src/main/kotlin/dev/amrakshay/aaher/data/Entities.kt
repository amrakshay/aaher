package dev.amrakshay.aaher.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

/**
 * One function of the wedding — haldi, mehendi, the wedding itself.
 *
 * Dates and times are stored as plain [Long]s (epoch day, epoch millis) rather
 * than `LocalDate`/`Instant`. It avoids type converters for no real loss: the
 * app never does date arithmetic, it only shows the date it was given.
 */
@Entity(tableName = "functions")
data class FunctionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Written on every envelope of this function: the `W` of `W-128`. */
    val prefix: String,
    val dateEpochDay: Long,
    val createdAtEpochMillis: Long,
)

enum class EntryKind {
    /** An envelope, photographed. The usual case. */
    ENVELOPE,

    /** Loose cash with no envelope. Still takes a number, so the series has no holes. */
    CASH,
}

class Converters {
    @TypeConverter
    fun kindToString(kind: EntryKind): String = kind.name

    @TypeConverter
    fun stringToKind(value: String): EntryKind = EntryKind.valueOf(value)
}

/**
 * One envelope (or one handful of loose cash).
 *
 * The **unique index on `(functionId, serial)` is the point of this table.** It is
 * what makes it impossible for two envelopes to end up both marked `W-57`, which
 * is the one bug in this app that silently costs real money: the numbers are
 * written on physical envelopes in pen, and a duplicate cannot be untangled
 * afterwards. [dev.amrakshay.aaher.data.SerialAllocator] allocates inside a
 * transaction and relies on this index as the backstop.
 */
@Entity(
    tableName = "entries",
    indices = [
        Index(value = ["functionId", "serial"], unique = true),
        Index(value = ["functionId"]),
    ],
    foreignKeys = [
        ForeignKey(
            entity = FunctionEntity::class,
            parentColumns = ["id"],
            childColumns = ["functionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val functionId: Long,
    /** 1, 2, 3 … within this function. Combined with the prefix for display. */
    val serial: Int,
    val kind: EntryKind,
    /** Relative to the function's photo folder. Null only for cash with no photo. */
    val photoPath: String? = null,
    val capturedAtEpochMillis: Long,
    /**
     * **Paise, not rupees, and never a floating-point number.** ₹5,100 is
     * 510_000. Null means the envelope has not been opened yet, which is a real
     * state the UI surfaces rather than a zero.
     */
    val amountPaise: Long? = null,
    val giverName: String? = null,
    val note: String? = null,
    /** Laplacian variance from the capture check; low means probably blurry. */
    val sharpness: Float? = null,
    /** Set once a human has confirmed the photo is readable. */
    @ColumnInfo(defaultValue = "0") val photoChecked: Boolean = false,
    @ColumnInfo(defaultValue = "0") val retakeCount: Int = 0,
)
