package com.gaebriu.oiko

import com.gaebriu.oiko.data.Balance
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementCsv
import com.gaebriu.oiko.data.MovementType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class MovementCsvTest {
    private val header = "date,type,balance,currency,amount,to_balance,to_currency,to_amount,note\r\n"
    private val balances = listOf(
        Balance(1, "Conta, à ordem", "EUR", "circle", 0, createdAt = 0),
        Balance(2, "Ienes", "JPY", "gem", 1, createdAt = 0),
        Balance(3, "Dinares", "BHD", "gem", 2, createdAt = 0),
    )
    private val day = LocalDate.of(2026, 12, 21)

    @Test fun oldestFirstWithEachCurrencysDecimals() = assertEquals(
        header +
            "2026-12-20,ADJUST,\"Conta, à ordem\",EUR,-0.05,,,,\r\n" +
            "2026-12-21,IN,Dinares,BHD,1.234,,,,\r\n" +
            "2026-12-21,TRANSFER,\"Conta, à ordem\",EUR,50.00,Ienes,JPY,8120,Troca\r\n",
        MovementCsv.of(
            balances,
            listOf(
                Movement(3, MovementType.TRANSFER, 1, 5000, 2, 8120, day, "Troca", createdAt = 9),
                Movement(4, MovementType.IN, 3, 1234, date = day, createdAt = 8),
                Movement(5, MovementType.ADJUST, 1, -5, date = day.minusDays(1), createdAt = 10),
            ),
        ),
    )

    @Test fun quotesWhatWouldBreakTheLine() {
        fun note(text: String) = MovementCsv.of(balances, listOf(Movement(1, MovementType.OUT, 2, 7, date = day, note = text, createdAt = 0)))
            .removePrefix(header + "2026-12-21,OUT,Ienes,JPY,7,,,,")
        assertEquals("\"a \"\"b\"\"\"\r\n", note("a \"b\""))
        assertEquals("\"a\nb\"\r\n", note("a\nb"))
        assertEquals("a; b\r\n", note("a; b"))
    }

    @Test fun onlyTheHeaderWithoutMovements() = assertEquals(header, MovementCsv.of(balances, emptyList()))
}
