package com.gaebriu.oiko.data

import com.gaebriu.oiko.money.Money
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.LocalDate

/** Everything in the app except the settings, as written to the backup file. */
@Serializable
data class Backup(
    val app: String = App,
    val schemaVersion: Int = Version,
    @Serializable(IsoInstant::class) val exportedAt: Long,
    val balances: List<Balance>,
    val movements: List<Movement>,
    val goals: List<Goal>,
) {
    fun toJson(): String = format.encodeToString(this)

    companion object {
        private const val App = "oiko"
        private const val Version = 1

        // Everything is written out, so a file never depends on the defaults of the version that reads it.
        private val format = Json { encodeDefaults = true; ignoreUnknownKeys = true }

        /**
         * Reads a file that can be anything, and lets through only what the app could have written itself: the rest of
         * the code counts on it, and a movement it cannot add up would close the app every time it opens.
         */
        fun read(text: String): BackupResult {
            // The version goes first, because a newer one can have a different shape. Every failure means the same
            // here, and the parsers throw several unrelated kinds.
            val header = runCatching { format.decodeFromString<Header>(text) }.getOrNull()
                ?: return if (CutShort.containsMatchIn(text)) BackupResult.Damaged else BackupResult.NotOiko
            if ((header.app as? JsonPrimitive)?.contentOrNull != App) return BackupResult.NotOiko
            val version = (header.schemaVersion as? JsonPrimitive)?.longOrNull ?: return BackupResult.Damaged
            if (version > Version) return BackupResult.Newer
            if (version < 1) return BackupResult.Damaged
            val backup = runCatching { format.decodeFromString<Backup>(text) }.getOrNull() ?: return BackupResult.Damaged
            return backup.check()
        }

        /** An Oiko file whose end is missing, such as a download that stopped. */
        private val CutShort = Regex("^\\s*\\{\\s*\"app\"\\s*:\\s*\"$App\"")
        private val Years = 1900..2100 // what the date picker can show
    }

    private fun check(): BackupResult {
        balances.firstOrNull { !Money.isValidCurrency(it.currency) }?.let { return BackupResult.UnknownCurrency(it.currency) }
        val byId = balances.associateBy { it.id }
        val lost = movements.count { it.balanceId !in byId || (it.toBalanceId != null && it.toBalanceId !in byId) }
        if (lost > 0) return BackupResult.MissingBalance(lost)

        /** An amount someone typed. */
        fun typed(amount: Long, balanceId: Long) = amount in 1..Money.largest(byId.getValue(balanceId).currency)
        val fine = listOf(balances.map { it.id }, movements.map { it.id }, goals.map { it.id })
            .all { ids -> ids.all { it > 0 } && ids.distinct().size == ids.size } &&
            balances.all { it.name.isNotBlank() } &&
            movements.all { m ->
                m.date.year in Years &&
                    (m.type == MovementType.ADJUST || typed(m.amount, m.balanceId)) &&
                    if (m.type == MovementType.TRANSFER) {
                        m.toBalanceId != null && m.toAmount != null && m.toBalanceId != m.balanceId && typed(m.toAmount, m.toBalanceId)
                    } else {
                        m.toBalanceId == null && m.toAmount == null
                    }
            } &&
            // Whatever the order they are added in, the sums fit in a Long.
            movements.sumOf { it.amount.toBigInteger().abs() + (it.toAmount ?: 0).toBigInteger() } <= Long.MAX_VALUE.toBigInteger() &&
            goals.all { it.name.isNotBlank() && it.balanceId in byId && typed(it.target, it.balanceId) && (it.deadline == null || it.deadline.year in Years) } &&
            goals.distinctBy { it.balanceId }.size == goals.size
        return if (fine) BackupResult.Valid(this) else BackupResult.Damaged
    }
}

/** What tells an Oiko file, whatever its version. */
@Serializable
private class Header(val app: JsonElement? = null, val schemaVersion: JsonElement? = null)

/** What came out of a file: a backup that is safe to import, or why it is not. */
sealed interface BackupResult {
    data class Valid(val backup: Backup) : BackupResult
    /** The phone could not open the file. */
    data object Unreadable : BackupResult
    data object NotOiko : BackupResult
    data object Newer : BackupResult
    data object Damaged : BackupResult
    data class MissingBalance(val movements: Int) : BackupResult
    data class UnknownCurrency(val code: String) : BackupResult
}

/** Milliseconds in the app, "2026-12-21T14:00:00Z" in the file. */
object IsoInstant : KSerializer<Long> {
    override val descriptor = PrimitiveSerialDescriptor("IsoInstant", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Long) = encoder.encodeString(Instant.ofEpochMilli(value).toString())
    override fun deserialize(decoder: Decoder): Long = Instant.parse(decoder.decodeString()).toEpochMilli()
}

/** "2026-12-21" */
object IsoDate : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("IsoDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

/** The movements as RFC 4180 CSV, oldest first. Dates, decimals and types are the same in every language. */
object MovementCsv {
    private const val Header = "date,type,balance,currency,amount,to_balance,to_currency,to_amount,note"

    fun of(balances: List<Balance>, movements: List<Movement>): String {
        val byId = balances.associateBy { it.id }
        val lines = movements.sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id })).map { m ->
            val from = byId.getValue(m.balanceId)
            val to = m.toBalanceId?.let(byId::getValue)
            listOf(
                m.date.toString(), m.type.name,
                from.name, from.currency, plain(m.amount, from),
                to?.name, to?.currency, to?.let { plain(m.toAmount ?: 0, it) },
                m.note,
            ).joinToString(",") { quote(it.orEmpty()) }
        }
        return (listOf(Header) + lines).joinToString("") { "$it\r\n" }
    }

    private fun plain(amount: Long, balance: Balance) = Money.toPlain(amount, Money.fractionDigits(balance.currency))

    private fun quote(field: String) = if (field.any { it in ",\"\r\n" }) "\"" + field.replace("\"", "\"\"") + "\"" else field
}
