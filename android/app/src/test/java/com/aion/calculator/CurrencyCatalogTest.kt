package com.aion.calculator

import com.aion.calculator.core.CONVERTER_CATEGORIES
import com.aion.calculator.core.ConvertAction
import com.aion.calculator.core.ConvertCore
import com.aion.calculator.core.ConvertUiState
import com.aion.calculator.core.CURRENCY_AS_OF_DISPLAY
import com.aion.calculator.core.CURRENCY_CATEGORY_ID
import com.aion.calculator.core.CURRENCY_OFFLINE_CAPTION
import com.aion.calculator.core.CURRENCY_RATES_AS_OF
import com.aion.calculator.core.CurrencyCatalog
import com.aion.calculator.core.engine.EvalContext
import com.aion.calculator.core.engine.UnitCatalog
import com.aion.calculator.core.engine.approximately
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CurrencyCatalogTest {

    private val core = ConvertCore(EvalContext())

    private fun ConvertUiState.on(action: ConvertAction): ConvertUiState =
        core.reduce(this, action).state

    private fun currencyState(input: String): ConvertUiState {
        var state = ConvertUiState().on(ConvertAction.SelectCategory(CURRENCY_CATEGORY_ID))
        for (ch in input) {
            state = state.on(
                if (ch == '.') ConvertAction.Decimal else ConvertAction.InsertDigit(ch),
            )
        }
        return state
    }

    private fun ConvertUiState.rowOf(symbol: String): BigDecimal =
        BigDecimal(rows.first { it.symbol == symbol }.value.replace(",", ""))

    @Test
    fun `currency joins the converter last with sixteen majors and usd base`() {
        assertEquals(17, UnitCatalog.categories.size)
        assertEquals(18, CONVERTER_CATEGORIES.size)
        val currency = CONVERTER_CATEGORIES.last()
        assertEquals(CURRENCY_CATEGORY_ID, currency.id)
        assertEquals("Currency", currency.name)
        assertEquals("USD", currency.baseSymbol)
        assertEquals("USD", currency.base.symbol)
        assertEquals(
            listOf(
                "USD", "EUR", "GBP", "JPY", "CHF", "CAD", "AUD", "NZD",
                "CNY", "INR", "KRW", "SEK", "NOK", "DKK", "SGD", "HKD",
            ),
            currency.units.map { it.symbol },
        )
        assertEquals("length", UnitCatalog.default.id)
        assertTrue(CurrencyCatalog.UNITS_PER_USD.values.all { it.signum() > 0 })
        assertEquals(16, CurrencyCatalog.UNITS_PER_USD.size)
    }

    @Test
    fun `the rates carry their as-of date in iso and display form`() {
        assertEquals("2026-12-11", CURRENCY_RATES_AS_OF)
        assertEquals("11 Dec 2026", CURRENCY_AS_OF_DISPLAY)
        assertEquals("Offline rates · 11 Dec 2026", CURRENCY_OFFLINE_CAPTION)
    }

    @Test
    fun `one hundred usd becomes ninety-two euro at the table rate`() {
        val state = currencyState("100")
        assertEquals("USD", state.fromSymbol)
        assertEquals("EUR", state.toSymbol)
        val euroRate = CurrencyCatalog.UNITS_PER_USD.getValue("EUR")
        val expected = BigDecimal("100").multiply(euroRate)
        assertTrue(state.target.value.replace(",", "").let { BigDecimal(it).approximately(expected) })
        assertTrue(state.rowOf("EUR").approximately(expected))
        assertFalse(state.error != null)
    }

    @Test
    fun `the reverse direction divides back into usd`() {
        var state = currencyState("100")
        state = state.on(ConvertAction.SelectSourceUnit("EUR"))
        val euroRate = CurrencyCatalog.UNITS_PER_USD.getValue("EUR")
        val expected = BigDecimal("100").divide(euroRate, com.aion.calculator.core.engine.ENGINE_CONTEXT)
        assertTrue(state.rowOf("USD").approximately(expected))
    }

    @Test
    fun `yen pin the direction at a large rate`() {
        val state = currencyState("1")
        val jpyRate = CurrencyCatalog.UNITS_PER_USD.getValue("JPY")
        assertEquals(0, BigDecimal("157.50").compareTo(jpyRate))
        assertTrue(state.rowOf("JPY").approximately(jpyRate))
    }

    @Test
    fun `selecting currency opens on usd to euro with sixteen rows`() {
        val state = ConvertUiState().on(ConvertAction.SelectCategory(CURRENCY_CATEGORY_ID))
        assertEquals(CURRENCY_CATEGORY_ID, state.categoryId)
        assertEquals("USD", state.fromSymbol)
        assertEquals("EUR", state.toSymbol)
        assertEquals(16, state.rows.size)
        assertEquals(null, state.error)
    }
}
