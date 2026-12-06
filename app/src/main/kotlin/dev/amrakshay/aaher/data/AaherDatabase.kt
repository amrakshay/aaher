package dev.amrakshay.aaher.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [FunctionEntity::class, EntryEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AaherDatabase : RoomDatabase() {

    abstract fun functions(): FunctionDao
    abstract fun entries(): EntryDao

    companion object {
        private const val NAME = "aaher.db"

        @Volatile
        private var instance: AaherDatabase? = null

        fun get(context: Context): AaherDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(context: Context): AaherDatabase =
            Room.databaseBuilder(context, AaherDatabase::class.java, NAME)
                // Write-ahead logging: a read (the entries list redrawing) never
                // blocks the write that matters (the next envelope being saved).
                // Room enables foreign-key enforcement itself, so CASCADE on
                // EntryEntity works without a pragma here.
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
