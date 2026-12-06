package dev.amrakshay.aaher.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/**
 * What the entries screen does to the database and to the photo folder.
 *
 * Real Room, real files in a temporary folder — the rules worth testing here are
 * about the two staying in step: a retake must not move a number, and a delete
 * must not give one back.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AaherRepositoryTest {

    @get:Rule val temp = TemporaryFolder()

    private lateinit var db: AaherDatabase
    private lateinit var repo: AaherRepository
    private lateinit var wedding: FunctionEntity

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AaherDatabase::class.java,
        ).build()
        repo = AaherRepository(db, PhotoStore(temp.root))
        val id = repo.createFunction("Wedding", "W", LocalDate.of(2026, 12, 14).toEpochDay())
        wedding = requireNotNull(repo.function(id))
    }

    @After
    fun tearDown() = db.close()

    private fun shot(content: String): File =
        repo.photos.newStagingFile(System.currentTimeMillis())
            .apply { parentFile?.mkdirs(); writeText(content) }

    private fun folder() = File(temp.root, "2026-12-14_wedding")

    @Test
    fun `a retake replaces the photo and keeps the number`() = runBlocking {
        val first = repo.keep(wedding, shot("first"), EntryKind.ENVELOPE)
        assertEquals(1, first.serial)

        val again = repo.retake(wedding, first, shot("second"))

        assertEquals("the number is in pen on the envelope", 1, again.serial)
        assertEquals(first.id, again.id)
        assertEquals(1, again.retakeCount)
        assertEquals("second", File(folder(), "W-1.jpg").readText())
        // The replaced photo stays until export: "the retake came out worse" is
        // a real thing to want back.
        assertEquals("first", File(folder(), "W-1_prev1.jpg").readText())
    }

    @Test
    fun `a retake puts the entry back up for checking`() = runBlocking {
        val kept = repo.keep(wedding, shot("x"), EntryKind.ENVELOPE)
        repo.setPhotoChecked(kept, true)
        assertTrue(requireNotNull(repo.entry(kept.id)).photoChecked)

        repo.retake(wedding, requireNotNull(repo.entry(kept.id)), shot("y"))

        // Otherwise a blurry retake inherits the old "this is fine" and never
        // comes back into the Check photos list.
        assertFalse(requireNotNull(repo.entry(kept.id)).photoChecked)
    }

    @Test
    fun `a retake does not move the next number`() = runBlocking {
        val first = repo.keep(wedding, shot("a"), EntryKind.ENVELOPE)
        repo.keep(wedding, shot("b"), EntryKind.ENVELOPE)

        repo.retake(wedding, first, shot("a2"))

        assertEquals(3, repo.nextSerialHint(wedding.id))
    }

    @Test
    fun `deleting an entry leaves a gap and never reuses the number`() = runBlocking {
        repo.keep(wedding, shot("a"), EntryKind.ENVELOPE)
        val second = repo.keep(wedding, shot("b"), EntryKind.ENVELOPE)
        repo.keep(wedding, shot("c"), EntryKind.ENVELOPE)

        repo.deleteEntry(wedding, second)

        assertNull(repo.entry(second.id))
        assertFalse(File(folder(), "W-2.jpg").exists())
        // W-3 is untouched and the next envelope is W-4: somewhere there may
        // still be an envelope with 2 written on it, and a second W-2 could not
        // be untangled afterwards.
        assertTrue(File(folder(), "W-3.jpg").exists())
        assertEquals(4, repo.nextSerialHint(wedding.id))
    }

    @Test
    fun `deleting removes the replaced photos too`() = runBlocking {
        val kept = repo.keep(wedding, shot("a"), EntryKind.ENVELOPE)
        repo.retake(wedding, kept, shot("b"))
        assertTrue(File(folder(), "W-1_prev1.jpg").exists())

        repo.deleteEntry(wedding, requireNotNull(repo.entry(kept.id)))

        assertFalse(File(folder(), "W-1.jpg").exists())
        assertFalse(File(folder(), "W-1_prev1.jpg").exists())
    }

    @Test
    fun `saving details writes the amount in paise and trims the name`() = runBlocking {
        val kept = repo.keep(wedding, shot("a"), EntryKind.ENVELOPE)

        repo.saveDetails(kept, 510_000L, "  Kulkarni kaka  ")

        val stored = requireNotNull(repo.entry(kept.id))
        assertEquals(510_000L, stored.amountPaise)
        assertEquals("Kulkarni kaka", stored.giverName)
    }

    @Test
    fun `an empty name is stored as nothing rather than as a blank`() = runBlocking {
        val kept = repo.keep(wedding, shot("a"), EntryKind.ENVELOPE)

        repo.saveDetails(kept, null, "   ")

        val stored = requireNotNull(repo.entry(kept.id))
        assertNull(stored.giverName)
        assertNull("no amount typed must stay pending", stored.amountPaise)
    }

    @Test
    fun `undo is still the only thing that gives a number back`() = runBlocking {
        repo.keep(wedding, shot("a"), EntryKind.ENVELOPE)
        val second = repo.keep(wedding, shot("b"), EntryKind.ENVELOPE)
        assertEquals(3, repo.nextSerialHint(wedding.id))

        val undone = repo.undoLast(wedding)

        assertNotNull(undone)
        assertEquals(second.id, undone?.id)
        assertEquals(2, repo.nextSerialHint(wedding.id))
    }
}
