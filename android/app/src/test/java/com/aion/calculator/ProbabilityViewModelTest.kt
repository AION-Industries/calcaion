package com.aion.calculator

import androidx.lifecycle.SavedStateHandle
import com.aion.calculator.core.Distribution
import com.aion.calculator.core.NormalInput
import com.aion.calculator.core.ProbabilityAction
import com.aion.calculator.core.ProbabilityField
import com.aion.calculator.core.ProbabilityMode
import com.aion.calculator.core.ProbabilityTool
import com.aion.calculator.ui.ProbabilityViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class ProbabilityViewModelTest {

    @Test
    fun `every text and choice survives into a rebuilt view model over the same handle`() {
        val handle = SavedStateHandle()
        val first = ProbabilityViewModel(handle)
        first.onAction(ProbabilityAction.SetMode(ProbabilityMode.TOOLS))
        first.onAction(ProbabilityAction.SetDistribution(Distribution.HYPERGEOMETRIC))
        first.onAction(ProbabilityAction.SetTool(ProbabilityTool.BAYES))
        first.onAction(ProbabilityAction.SetNormalInput(NormalInput.Z))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.N, "10"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.P, "0.25"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.K, "3"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.LAMBDA, "2.5"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.MU, "100"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.SIGMA, "15"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.VALUE, "115"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.BIG_N, "52"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.BIG_K, "4"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.COND_PA, "0.3"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.COND_PB, "0.4"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.COND_PAB, "0.12"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.BAYES_PA, "0.01"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.BAYES_PBA, "0.99"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.BAYES_PNOTBA, "0.05"))
        first.onAction(ProbabilityAction.SetText(ProbabilityField.EV_TABLE, "(10, 0.5), (20, 0.5)"))
        first.onAction(ProbabilityAction.FocusField(ProbabilityField.SIGMA))

        val restored = ProbabilityViewModel(handle)
        val state = restored.uiState.value
        assertEquals(ProbabilityMode.TOOLS, state.mode)
        assertEquals(Distribution.HYPERGEOMETRIC, state.distribution)
        assertEquals(ProbabilityTool.BAYES, state.tool)
        assertEquals(NormalInput.Z, state.normalInput)
        assertEquals("10", state.nText)
        assertEquals("0.25", state.pText)
        assertEquals("3", state.kText)
        assertEquals("2.5", state.lambdaText)
        assertEquals("100", state.muText)
        assertEquals("15", state.sigmaText)
        assertEquals("115", state.valueText)
        assertEquals("52", state.bigNText)
        assertEquals("4", state.bigKText)
        assertEquals("0.3", state.condPaText)
        assertEquals("0.4", state.condPbText)
        assertEquals("0.12", state.condPabText)
        assertEquals("0.01", state.bayesPaText)
        assertEquals("0.99", state.bayesPbaText)
        assertEquals("0.05", state.bayesPnotbaText)
        assertEquals("(10, 0.5), (20, 0.5)", state.evTableText)
        assertEquals(ProbabilityField.SIGMA, state.focused)
    }

    @Test
    fun `the defaults are the core's when nothing was ever typed`() {
        val viewModel = ProbabilityViewModel(SavedStateHandle())
        val state = viewModel.uiState.value
        assertEquals(ProbabilityMode.DISTRIBUTIONS, state.mode)
        assertEquals(Distribution.BINOMIAL, state.distribution)
        assertEquals(ProbabilityTool.CONDITIONAL, state.tool)
        assertEquals(NormalInput.X, state.normalInput)
        assertEquals(ProbabilityField.N, state.focused)
        assertEquals("", state.evTableText)
    }
}
