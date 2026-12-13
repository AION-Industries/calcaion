package com.aion.calculator

import androidx.lifecycle.SavedStateHandle
import com.aion.calculator.core.StatisticsAction
import com.aion.calculator.core.StatisticsCore
import com.aion.calculator.core.StatisticsField
import com.aion.calculator.ui.StatisticsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatisticsViewModelTest {

    @Test
    fun `typed texts survive into a rebuilt view model over the same handle`() {
        val handle = SavedStateHandle()
        val first = StatisticsViewModel(handle)
        first.onAction(StatisticsAction.SetText(StatisticsField.DATA, "1, 2, 3"))
        first.onAction(StatisticsAction.SetText(StatisticsField.POINTS, "(1, 2), (2, 4)"))
        first.onAction(StatisticsAction.SetText(StatisticsField.PERCENTILE, "75"))
        first.onAction(StatisticsAction.SetText(StatisticsField.PREDICTION_X, "5"))
        first.onAction(StatisticsAction.FocusField(StatisticsField.POINTS))

        val restored = StatisticsViewModel(handle)
        assertEquals("1, 2, 3", restored.uiState.value.dataText)
        assertEquals("(1, 2), (2, 4)", restored.uiState.value.pointsText)
        assertEquals("75", restored.uiState.value.percentileText)
        assertEquals("5", restored.uiState.value.predictionXText)
        assertEquals(StatisticsField.POINTS, restored.uiState.value.focused)
    }

    @Test
    fun `the percentile default survives when nothing was ever typed`() {
        val viewModel = StatisticsViewModel(SavedStateHandle())
        assertEquals("90", viewModel.uiState.value.percentileText)
        assertNull(viewModel.lastGoodDescriptiveRows.value)
        assertNull(viewModel.lastGoodRegressionRows.value)
    }

    @Test
    fun `a refused edit keeps the last good descriptive rows cached`() {
        val viewModel = StatisticsViewModel(SavedStateHandle())
        viewModel.onAction(StatisticsAction.SetText(StatisticsField.DATA, "10, 20, 30"))
        val good = viewModel.lastGoodDescriptiveRows.value
        assertNotNull(good)
        assertTrue(good!!.any { it.label == "Mean" && it.value == "20" })

        // The bad token refuses live, but the cache the screen draws behind it is untouched.
        viewModel.onAction(StatisticsAction.SetText(StatisticsField.DATA, "10, oops, 30"))
        val live = StatisticsCore.answers(viewModel.uiState.value)
        assertEquals("\"oops\" is not a number", live.descriptiveRefusal)
        assertNull(live.descriptiveRows)
        assertEquals(good, viewModel.lastGoodDescriptiveRows.value)
    }

    @Test
    fun `a refused points edit keeps the last good regression rows cached`() {
        val viewModel = StatisticsViewModel(SavedStateHandle())
        viewModel.onAction(StatisticsAction.SetText(StatisticsField.POINTS, "(1, 3), (2, 5)"))
        val good = viewModel.lastGoodRegressionRows.value
        assertNotNull(good)
        assertTrue(good!!.any { it.label == "Slope" && it.value == "2" })

        viewModel.onAction(StatisticsAction.SetText(StatisticsField.POINTS, "(1, 3)"))
        assertEquals(good, viewModel.lastGoodRegressionRows.value)
    }

    @Test
    fun `restoring over a handle whose text already answers seeds the cache`() {
        val handle = SavedStateHandle()
        val first = StatisticsViewModel(handle)
        first.onAction(StatisticsAction.SetText(StatisticsField.DATA, "2, 4, 6"))

        val restored = StatisticsViewModel(handle)
        assertNotNull(restored.lastGoodDescriptiveRows.value)
        assertTrue(restored.lastGoodDescriptiveRows.value!!.any { it.label == "Mean" && it.value == "4" })
    }
}
