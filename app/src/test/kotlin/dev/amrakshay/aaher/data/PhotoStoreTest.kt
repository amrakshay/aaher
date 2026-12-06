package dev.amrakshay.aaher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

/**
 * Plain JVM tests — [PhotoStore] only touches [File], deliberately, so the file
 * lifecycle that makes Cancel safe can be checked without an Android runtime.
 */
class PhotoStoreTest {

    @get:Rule val temp = TemporaryFolder()

    private fun store() = PhotoStore(temp.root)

    private val wedding = FunctionEntity(
        id = 1,
        name = "Wedding",
        prefix = "W",
        // Derived, not a magic number: an epoch-day constant written by hand is
        // off by one often enough that it tests the test rather than the code.
        dateEpochDay = LocalDate.of(2026, 12, 14).toEpochDay(),
        createdAtEpochMillis = 0,
    )

    private fun staged(store: PhotoStore, content: String = "photo"): File =
        store.newStagingFile(1_765_000_000_000).apply { parentFile?.mkdirs(); writeText(content) }

    @Test
    fun `folder name is date first, so it sorts, and readable over USB`() {
        assertEquals("2026-12-14_wedding", store().folderName(wedding))
    }

    @Test
    fun `odd function names become safe folder names`() {
        val s = store()
        assertEquals(
            "2026-12-14_wedding-gate-2",
            s.folderName(wedding.copy(name = "Wedding — gate 2")),
        )
        assertEquals("2026-12-14_function", s.folderName(wedding.copy(name = "  ")))
    }

    @Test
    fun `keeping a shot moves it to its number`() {
        val s = store()
        val shot = staged(s)

        val path = s.commit(shot, wedding, 128)

        assertEquals("2026-12-14_wedding/W-128.jpg", path)
        assertFalse("the staging file should be gone", shot.exists())
        assertTrue(s.resolve(path).exists())
    }

    @Test
    fun `two shots in the same millisecond do not collide`() {
        val s = store()
        val a = s.newStagingFile(1_765_000_000_000)
        val b = s.newStagingFile(1_765_000_000_000)
        assertFalse(a.name == b.name)
    }

    @Test
    fun `a retake keeps the photo it replaces`() {
        val s = store()
        s.commit(staged(s, "first"), wedding, 12)
        s.commit(staged(s, "second"), wedding, 12)

        val folder = File(temp.root, "2026-12-14_wedding")
        assertEquals("second", File(folder, "W-12.jpg").readText())
        // Storage is cheap and "the retake came out worse" is a real thing.
        assertEquals("first", File(folder, "W-12_prev1.jpg").readText())
    }

    @Test
    fun `repeated retakes keep stacking rather than overwriting`() {
        val s = store()
        s.commit(staged(s, "one"), wedding, 5)
        s.commit(staged(s, "two"), wedding, 5)
        s.commit(staged(s, "three"), wedding, 5)

        val folder = File(temp.root, "2026-12-14_wedding")
        assertEquals("three", File(folder, "W-5.jpg").readText())
        assertEquals("one", File(folder, "W-5_prev1.jpg").readText())
        assertEquals("two", File(folder, "W-5_prev2.jpg").readText())
    }

    @Test
    fun `discarding a shot leaves nothing behind and no number is used`() {
        val s = store()
        val shot = staged(s)

        s.discard(shot)

        assertFalse(shot.exists())
        assertFalse(File(temp.root, "2026-12-14_wedding").exists())
    }

    @Test
    fun `clearing staging removes shots abandoned by a crash`() {
        val s = store()
        staged(s); staged(s); staged(s)

        assertEquals(3, s.clearStaging())
        assertEquals(0, s.clearStaging())
    }

    @Test
    fun `clearing staging never touches a kept photo`() {
        val s = store()
        val path = s.commit(staged(s), wedding, 1)
        staged(s)

        s.clearStaging()

        assertTrue(s.resolve(path).exists())
    }

    @Test
    fun `undo removes the photo and its previous versions`() {
        val s = store()
        s.commit(staged(s, "first"), wedding, 9)
        s.commit(staged(s, "second"), wedding, 9)
        s.commit(staged(s), wedding, 10)

        s.deleteFor(wedding, 9)

        val folder = File(temp.root, "2026-12-14_wedding")
        assertFalse(File(folder, "W-9.jpg").exists())
        assertFalse(File(folder, "W-9_prev1.jpg").exists())
        // and leaves its neighbour alone
        assertTrue(File(folder, "W-10.jpg").exists())
    }

    @Test
    fun `deleting number 1 does not touch number 10`() {
        // "W-1" is a prefix of "W-10" as a string; the match must be exact.
        val s = store()
        s.commit(staged(s), wedding, 1)
        s.commit(staged(s), wedding, 10)

        s.deleteFor(wedding, 1)

        val folder = File(temp.root, "2026-12-14_wedding")
        assertFalse(File(folder, "W-1.jpg").exists())
        assertTrue(File(folder, "W-10.jpg").exists())
    }

    @Test
    fun `each function keeps its photos apart`() {
        val s = store()
        val haldi = wedding.copy(
            id = 2,
            name = "Haldi",
            prefix = "H",
            dateEpochDay = LocalDate.of(2026, 12, 12).toEpochDay(),
        )

        val w = s.commit(staged(s), wedding, 1)
        val h = s.commit(staged(s), haldi, 1)

        assertEquals("2026-12-14_wedding/W-1.jpg", w)
        assertEquals("2026-12-12_haldi/H-1.jpg", h)
    }
}
