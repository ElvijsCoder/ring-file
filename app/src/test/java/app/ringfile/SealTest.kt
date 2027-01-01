package app.ringfile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SealTest {
    private val backup = Backup(
        mapOf("days" to mapOf("start" to "2027-01-01", "2027-01-01" to setOf("learn", "med")), "training" to mapOf("pushup" to 14, "tested" to true, "height" to 180.5f, "long" to 5L, "log" to "x".repeat(100_000))),
        mapOf("photo-1.jpg" to byteArrayOf(1, 2, 3)),
    )

    @Test fun whatGoesInComesOut() {
        val out = unseal("correct horse", seal("correct horse", backup))!!
        assertEquals(backup.prefs, out.prefs)
        assertEquals(listOf<Byte>(1, 2, 3), out.files.getValue("photo-1.jpg").toList())
    }

    @Test fun wrongPasswordOrDamageGivesNothing() {
        val sealed = seal("correct horse", backup)
        assertTrue(unseal("wrong horse", sealed) == null)
        assertTrue(unseal("correct horse", sealed.copyOf(sealed.size - 5)) == null)
        assertTrue(unseal("correct horse", byteArrayOf(1, 2, 3)) == null)
        sealed[sealed.size - 1] = (sealed[sealed.size - 1] + 1).toByte()
        assertTrue(unseal("correct horse", sealed) == null)
    }

    @Test fun aKeptKeyMakesABackupThePasswordOpens() {
        val kept = locker("correct horse")
        assertEquals(backup.prefs, unseal("correct horse", seal(kept, backup))!!.prefs)
    }

    @Test fun aBackupCannotWriteElsewhere() {
        assertTrue(!safeFileName("../shared_prefs/days.xml"))
        assertTrue(safeFileName("cover-123.jpg"))
        assertTrue(unseal("p", seal("p", Backup(emptyMap(), mapOf("../x" to byteArrayOf(1))))) == null)
    }

    @Test fun mindAndSpiritRules() {
        val today = LocalDate.of(2027, 1, 15)
        assertTrue(recallDue(null, today))
        assertTrue(!recallDue(today.minusDays(6), today))
        assertTrue(recallDue(today.minusDays(7), today))
        assertEquals(today.plusDays(10), finishBy(today, 100, listOf(today.minusDays(1) to 10, today to 10)))
        assertEquals(null, finishBy(today, 100, emptyList()))
        val sits = List(3) { Sat("Rain", 10, "Calm") } + List(3) { Sat("Drone", 5, "Busy") }
        assertEquals("Rain" to 10, calmest(sits))
        assertEquals(null, calmest(sits.take(2)))
    }
}
