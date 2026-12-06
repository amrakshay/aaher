package dev.amrakshay.aaher.data

import android.content.Context
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Where envelope photos live, and what they are called.
 *
 * Files go in app-specific external storage: no storage permission is needed on
 * any supported API level, and the folder is still visible over USB, which is
 * how the "copy it to the laptop" backup works.
 *
 * ```
 * Android/data/dev.amrakshay.aaher/files/
 *   2026-12-14_wedding/
 *     W-1.jpg
 *     W-2.jpg
 *     W-2_prev1.jpg      <- replaced by a retake, kept until export
 *   staging/
 *     shot-1765...jpg    <- taken, not yet kept
 * ```
 *
 * ### Staging is the whole point
 *
 * The shutter writes into `staging/`, which belongs to no function and no
 * number. Only **Keep** moves the file to its final name, in the same step that
 * takes the serial. That is what makes **Cancel** free of consequences: a
 * cancelled shot is a deleted staging file and nothing else, so the app's
 * numbering and the physical envelopes cannot drift apart.
 */
class PhotoStore(private val root: File) {

    constructor(context: Context) : this(
        requireNotNull(context.getExternalFilesDir(null)) {
            "no app-specific external storage available"
        },
    )

    private val staging: File get() = File(root, STAGING_DIR).apply { mkdirs() }

    /** `2026-12-14_wedding` — sorts by date, readable when seen over USB. */
    fun folderName(function: FunctionEntity): String {
        val date = LocalDate.ofEpochDay(function.dateEpochDay).format(DATE)
        val slug = function.name.trim().lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "function" }
        return "${date}_$slug"
    }

    fun folderFor(function: FunctionEntity): File =
        File(root, folderName(function)).apply { mkdirs() }

    /** A fresh, unique file for a shot that has not been kept yet. */
    fun newStagingFile(nowMillis: Long): File =
        File(staging, "shot-$nowMillis-${STAGING_COUNTER.incrementAndGet()}.jpg")

    /**
     * Moves a kept shot to its final name and returns the path to store on the
     * row, relative to [root] so the database survives the app being moved
     * between external storage volumes.
     *
     * An existing photo for that number is not overwritten: it becomes
     * `W-12_prev1.jpg`. Storage is cheap and "the retake came out worse" is a
     * real thing to want back.
     */
    fun commit(staged: File, function: FunctionEntity, serial: Int): String {
        val folder = folderFor(function)
        val target = File(folder, "${function.prefix}-$serial.jpg")

        if (target.exists()) {
            var n = 1
            while (File(folder, "${function.prefix}-${serial}_prev$n.jpg").exists()) n++
            target.renameTo(File(folder, "${function.prefix}-${serial}_prev$n.jpg"))
        }

        // rename() fails across filesystems; copy as a fallback rather than
        // losing the photo. Both files are under the same root here, so the
        // fallback should never fire — but a lost envelope photo is worse than
        // a redundant branch.
        if (!staged.renameTo(target)) {
            staged.copyTo(target, overwrite = true)
            staged.delete()
        }
        return "${folderName(function)}/${target.name}"
    }

    /** Resolves a stored relative path back to a file. */
    fun resolve(relativePath: String): File = File(root, relativePath)

    fun discard(staged: File) {
        staged.delete()
    }

    /**
     * Deletes every staging file. Called when the capture screen opens, to clear
     * shots abandoned by a crash or by the app being killed mid-review. A
     * staging file is by definition one nobody chose to keep.
     */
    fun clearStaging(): Int {
        val files = staging.listFiles().orEmpty()
        files.forEach { it.delete() }
        return files.size
    }

    /** Deletes the photo for an entry being undone, previous versions included. */
    fun deleteFor(function: FunctionEntity, serial: Int) {
        val folder = folderFor(function)
        folder.listFiles().orEmpty()
            .filter {
                it.name == "${function.prefix}-$serial.jpg" ||
                    it.name.startsWith("${function.prefix}-${serial}_prev")
            }
            .forEach { it.delete() }
    }

    private companion object {
        const val STAGING_DIR = "staging"
        val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

        /** Two shots in the same millisecond would otherwise collide. */
        val STAGING_COUNTER = AtomicInteger(0)
    }
}
