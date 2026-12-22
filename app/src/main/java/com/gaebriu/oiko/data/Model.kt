// The backup file is written from these classes: renaming a field here changes its format (see BackupTest).
@file:UseSerializers(IsoDate::class)

package com.gaebriu.oiko.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate

@Serializable
@Entity(tableName = "balance")
data class Balance(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** ISO 4217 code. */
    val currency: String,
    /** Key of one of the balance shapes (see BalanceShape). */
    val shape: String,
    val position: Int,
    val archived: Boolean = false,
    @Serializable(IsoInstant::class) val createdAt: Long,
)

enum class MovementType { IN, OUT, TRANSFER, ADJUST }

@Serializable
@Entity(
    tableName = "movement",
    foreignKeys = [
        ForeignKey(Balance::class, ["id"], ["balanceId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Balance::class, ["id"], ["toBalanceId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("balanceId"), Index("toBalanceId"), Index("date")],
)
data class Movement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: MovementType,
    val balanceId: Long,
    /** Minor units of [balanceId]'s currency. Positive, except ADJUST, which carries its sign. */
    val amount: Long,
    /** TRANSFER only: where the money went and how much arrived, in that balance's currency. */
    val toBalanceId: Long? = null,
    val toAmount: Long? = null,
    val date: LocalDate,
    val note: String? = null,
    @Serializable(IsoInstant::class) val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "goal",
    foreignKeys = [ForeignKey(Balance::class, ["id"], ["balanceId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("balanceId", unique = true)],
)
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Minor units of the linked balance's currency. */
    val target: Long,
    val balanceId: Long,
    val deadline: LocalDate? = null,
    /** Set the first time the balance reaches the target; stays set if the balance drops later. */
    @Serializable(IsoInstant::class) val reachedAt: Long? = null,
    val position: Int,
    @Serializable(IsoInstant::class) val createdAt: Long,
)

class Converters {
    @TypeConverter fun fromDate(date: LocalDate?): Long? = date?.toEpochDay()
    @TypeConverter fun toDate(epochDay: Long?): LocalDate? = epochDay?.let(LocalDate::ofEpochDay)
}
