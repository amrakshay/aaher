package dev.amrakshay.aaher.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executors

/**
 * These run against a real in-memory SQLite database through Room, on the JVM
 * via Robolectric, so CI covers them without an emulator.
 *
 * The test that matters is [two_racing_taps_never_produce_the_same_number]. The
 * rest are there so that a failure points at which part broke.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SerialAllocatorTest {

    private lateinit var db: AaherDatabase
    private lateinit var allocator: SerialAllocator
    private var functionId: Long = 0

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AaherDatabase::class.java,
        ).build()
        allocator = SerialAllocator(db)
        functionId = db.functions().insert(
            FunctionEntity(
                name = "Wedding",
                prefix = "W",
                dateEpochDay = 20_800,
                createdAtEpochMillis = 1_765_000_000_000,
            ),
        )
    }

    @After
    fun tearDown() = db.close()

    private fun entry(kind: EntryKind = EntryKind.ENVELOPE) = EntryEntity(
        functionId = functionId,
        serial = 0, // ignored; the allocator decides
        kind = kind,
        capturedAtEpochMillis = 1_765_000_000_000,
    )

    @Test
    fun `first envelope of a function is number one`() = runBlocking {
        assertEquals(1, allocator.allocate(entry()).serial)
    }

    @Test
    fun `numbers run consecutively`() = runBlocking {
        val serials = (1..5).map { allocator.allocate(entry()).serial }
        assertEquals(listOf(1, 2, 3, 4, 5), serials)
    }

    @Test
    fun `cash with no envelope still takes a number`() = runBlocking {
        allocator.allocate(entry())
        val cash = allocator.allocate(entry(EntryKind.CASH))
        val next = allocator.allocate(entry())

        assertEquals(2, cash.serial)
        // The series must have no hole: the envelope after the cash is 3, not 2.
        assertEquals(3, next.serial)
    }

    @Test
    fun `each function has its own series`() = runBlocking {
        val haldi = db.functions().insert(
            FunctionEntity(
                name = "Haldi",
                prefix = "H",
                dateEpochDay = 20_798,
                createdAtEpochMillis = 1_764_000_000_000,
            ),
        )

        allocator.allocate(entry())
        allocator.allocate(entry())
        val firstHaldi = allocator.allocate(
            entry().copy(functionId = haldi),
        )

        assertEquals(1, firstHaldi.serial)
        assertEquals(3, allocator.allocate(entry()).serial)
    }

    /**
     * The one that matters.
     *
     * Fifty concurrent allocations on a real thread pool. Every one must come
     * back with a distinct serial and 1..50 must be used exactly once — no
     * duplicate, and no hole either. A duplicate here means two envelopes get
     * the same number written on them in pen at a wedding.
     */
    @Test
    fun two_racing_taps_never_produce_the_same_number() {
        val pool = Executors.newFixedThreadPool(8)
        try {
            val serials = runBlocking {
                withContext(pool.asCoroutineDispatcher()) {
                    (1..50).map { async { allocator.allocate(entry()).serial } }.awaitAll()
                }
            }

            assertEquals("every allocation returned a serial", 50, serials.size)
            assertEquals("no serial was handed out twice", 50, serials.toSet().size)
            assertEquals("1..50 used exactly once", (1..50).toList(), serials.sorted())
        } finally {
            pool.shutdown()
        }
    }

    @Test
    fun `the rows on disk agree with what was handed out`() = runBlocking {
        repeat(10) { allocator.allocate(entry()) }

        val rows = db.entries().listByFunction(functionId)
        assertEquals(10, rows.size)
        assertEquals((1..10).toList(), rows.map { it.serial }.sorted())
    }

    @Test
    fun `undo gives the last number back`() = runBlocking {
        allocator.allocate(entry())
        val second = allocator.allocate(entry())

        val released = allocator.release(functionId, second.id)

        assertNotNull(released)
        assertEquals(2, released!!.serial)
        // The number is free again, so the next envelope is 2 and not 3.
        assertEquals(2, allocator.allocate(entry()).serial)
    }

    @Test
    fun `undo refuses anything but the most recent entry`() = runBlocking {
        val first = allocator.allocate(entry())
        allocator.allocate(entry())

        // Releasing from the middle would leave a hole that the next allocation
        // would not fill, while an envelope marked "1" is already in the tray.
        assertNull(allocator.release(functionId, first.id))
        assertEquals(2, db.entries().listByFunction(functionId).size)
    }

    @Test
    fun `deleting a function takes its entries with it`() = runBlocking {
        allocator.allocate(entry())
        allocator.allocate(entry())

        val function = db.functions().byId(functionId)!!
        db.functions().delete(function)

        assertEquals(0, db.entries().listByFunction(functionId).size)
    }

    @Test
    fun `amounts are stored as given, in paise`() = runBlocking {
        val row = allocator.allocate(entry())
        db.entries().update(row.copy(amountPaise = 510_000L))

        assertEquals(510_000L, db.entries().byId(row.id)!!.amountPaise)
    }

    @Test
    fun `a fresh entry has no amount rather than a zero`() = runBlocking {
        // Pending is a real state the UI surfaces. Defaulting to zero would hide
        // an envelope nobody has opened inside a total that looks complete.
        assertNull(allocator.allocate(entry()).amountPaise)
    }
}
