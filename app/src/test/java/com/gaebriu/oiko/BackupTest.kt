package com.gaebriu.oiko

import com.gaebriu.oiko.data.Backup
import com.gaebriu.oiko.data.BackupResult
import com.gaebriu.oiko.data.Balance
import com.gaebriu.oiko.data.Goal
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class BackupTest {
    private val at = Instant.parse("2026-12-21T14:00:00.123Z").toEpochMilli()

    /**
     * What version 1 of the format looks like, byte for byte. If this fails, backups people already have would stop
     * opening: raise the version and convert the old ones instead of changing this text.
     */
    private val v1 = """{"app":"oiko","schemaVersion":1,"exportedAt":"2026-12-21T14:00:00.123Z",""" +
        """"balances":[""" +
        """{"id":1,"name":"Mealheiro","currency":"EUR","shape":"flower","position":0,"archived":false,"createdAt":"2026-12-21T14:00:00.123Z"},""" +
        """{"id":7,"name":"Ienes \"já\"","currency":"JPY","shape":"gem","position":1,"archived":true,"createdAt":"1970-01-01T00:00:00Z"}],""" +
        """"movements":[""" +
        """{"id":1,"type":"ADJUST","balanceId":1,"amount":-8620,"toBalanceId":null,"toAmount":null,"date":"2026-12-01","note":null,"createdAt":"1970-01-01T00:00:00Z"},""" +
        """{"id":3,"type":"TRANSFER","balanceId":1,"amount":5000,"toBalanceId":7,"toAmount":812,"date":"2026-12-02","note":"Troca\nna loja","createdAt":"1970-01-01T00:00:00Z"}],""" +
        """"goals":[""" +
        """{"id":2,"name":"Viagem","target":120000,"balanceId":1,"deadline":"2027-03-31","reachedAt":null,"position":0,"createdAt":"1970-01-01T00:00:00Z"}]}"""

    private val backup = Backup(
        exportedAt = at,
        balances = listOf(
            Balance(1, "Mealheiro", "EUR", "flower", 0, createdAt = at),
            Balance(7, "Ienes \"já\"", "JPY", "gem", 1, archived = true, createdAt = 0),
        ),
        movements = listOf(
            Movement(1, MovementType.ADJUST, 1, -8620, date = LocalDate.of(2026, 12, 1), createdAt = 0),
            Movement(3, MovementType.TRANSFER, 1, 5000, 7, 812, LocalDate.of(2026, 12, 2), "Troca\nna loja", 0),
        ),
        goals = listOf(Goal(2, "Viagem", 120000, 1, LocalDate.of(2027, 3, 31), null, 0, 0)),
    )

    private fun refused(from: String, to: String): BackupResult {
        assertEquals("the text to break must be there once: $from", 2, v1.split(from).size)
        return Backup.read(v1.replace(from, to))
    }

    @Test fun writesVersion1() = assertEquals(v1, backup.toJson())

    @Test fun readsVersion1() = assertEquals(BackupResult.Valid(backup), Backup.read(v1))

    @Test fun anEmptyAppRoundTrips() {
        val empty = Backup(exportedAt = at, balances = emptyList(), movements = emptyList(), goals = emptyList())
        assertEquals(BackupResult.Valid(empty), Backup.read(empty.toJson()))
    }

    @Test fun otherFilesAreNotOiko() {
        val files = listOf("", "olá", "[]", "{}", "\u0000\u0001\uFFFD", """{"app":"outra","schemaVersion":1}""", """{"app":["oiko"]}""", "[".repeat(100_000))
        for (file in files) assertEquals(file.take(40), BackupResult.NotOiko, Backup.read(file))
    }

    @Test fun newerVersionsAreToldApartEvenWithAnotherFormat() {
        assertEquals(BackupResult.Newer, refused(""""schemaVersion":1""", """"schemaVersion":2"""))
        assertEquals(BackupResult.Newer, Backup.read("""{"app":"oiko","schemaVersion":99999999999,"accounts":{}}"""))
    }

    @Test fun aFileCutShortIsDamagedAndNotForeign() {
        for (length in listOf(20, 200, v1.length - 1)) assertEquals(BackupResult.Damaged, Backup.read(v1.take(length)))
    }

    @Test fun countsTheMovementsWithoutBalance() {
        assertEquals(BackupResult.MissingBalance(1), refused(""""toBalanceId":7""", """"toBalanceId":8"""))
        assertEquals(BackupResult.MissingBalance(2), refused("""{"id":1,"name":"Mealheiro"""", """{"id":5,"name":"Mealheiro""""))
    }

    @Test fun namesTheUnknownCurrency() {
        assertEquals(BackupResult.UnknownCurrency("XYZ"), refused("JPY", "XYZ"))
        assertEquals(BackupResult.UnknownCurrency("jpy"), refused("JPY", "jpy"))
    }

    @Test fun whatTheAppCouldNeverWriteIsDamaged() {
        val breaks = listOf(
            """"schemaVersion":1""" to """"schemaVersion":0""",
            """"schemaVersion":1,""" to "",
            """"exportedAt":"2026-12-21T14:00:00.123Z"""" to """"exportedAt":"ontem"""",
            """"exportedAt":"2026-12-21T14:00:00.123Z"""" to """"exportedAt":"+1000000000-12-31T23:59:59Z"""", // no room in a Long
            """"balances":[""" to """"balances":[{"id":1,"name":"Outro","currency":"EUR","shape":"gem","position":2,"createdAt":"1970-01-01T00:00:00Z"},""", // repeated id
            """{"id":3""" to """{"id":1""",
            """{"id":3""" to """{"id":0""", // Room would give it a new one
            """{"id":3,""" to """{""",
            """"name":"Mealheiro"""" to """"name":" """",
            """"name":"Viagem"""" to """"name":""""",
            """"amount":5000""" to """"amount":0""",
            """"amount":5000""" to """"amount":-5000""",
            """"amount":5000""" to """"amount":50.5""",
            """"amount":5000""" to """"amount":100000000000000""", // one digit more than the keypad takes
            """"toAmount":812""" to """"toAmount":0""",
            """"toAmount":812""" to """"toAmount":null""",
            """"toAmount":812""" to """"toAmount":1000000000000""",
            """"toBalanceId":7""" to """"toBalanceId":null""",
            """"toBalanceId":7""" to """"toBalanceId":1""", // to itself
            "TRANSFER" to "OUT", // with a destination
            "TRANSFER" to "GIFT",
            """"amount":-8620""" to """"amount":-9223372036854775808""",
            """"amount":-8620""" to """"amount":-9223372036854775000""", // the sum does not fit
            """"date":"2026-12-01"""" to """"date":"2026-02-30"""",
            """"date":"2026-12-01"""" to """"date":"+20261-12-01"""",
            """"deadline":"2027-03-31"""" to """"deadline":"1026-03-31"""",
            """"target":120000""" to """"target":0""",
            """"target":120000""" to """"target":100000000000000""",
            """"target":120000,"balanceId":1""" to """"target":120000,"balanceId":9""",
            """"position":0,"createdAt":"1970-01-01T00:00:00Z"}]}""" to
                """"position":0,"createdAt":"1970-01-01T00:00:00Z"},{"id":3,"name":"Outra","target":5,"balanceId":1,"position":1,"createdAt":"1970-01-01T00:00:00Z"}]}""",
        )
        for ((from, to) in breaks) assertEquals("$from -> $to", BackupResult.Damaged, refused(from, to))
    }

    /** An adjustment is the difference between two amounts, so it can be larger than what the keypad takes. */
    @Test fun acceptsTheLargestAmountsTheAppWrites() {
        val most = 99_999_999_999_999L
        val day = LocalDate.of(2026, 12, 21)
        val large = backup.copy(
            movements = listOf(
                Movement(1, MovementType.IN, 1, most, date = day, createdAt = 0),
                Movement(2, MovementType.OUT, 1, most, date = day, createdAt = 0),
                Movement(3, MovementType.ADJUST, 1, -2 * most, date = day, createdAt = 0),
            ),
            goals = listOf(Goal(1, "Tudo", most, 1, position = 0, createdAt = 0, reachedAt = at)),
        )
        assertEquals(BackupResult.Valid(large), Backup.read(large.toJson()))
    }
}
