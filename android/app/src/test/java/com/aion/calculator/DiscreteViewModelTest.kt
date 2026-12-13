package com.aion.calculator

import androidx.lifecycle.SavedStateHandle
import com.aion.calculator.core.DiscreteAction
import com.aion.calculator.core.DiscreteField
import com.aion.calculator.core.DiscreteSection
import com.aion.calculator.core.ModularTool
import com.aion.calculator.ui.DiscreteViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class DiscreteViewModelTest {

    @Test
    fun `every text and choice survives into a rebuilt view model over the same handle`() {
        val handle = SavedStateHandle()
        val first = DiscreteViewModel(handle)
        first.onAction(DiscreteAction.SetSection(DiscreteSection.RECURRENCES))
        first.onAction(DiscreteAction.SetModularTool(ModularTool.CRT))
        // One typed text (the logic expression) and one keypad scalar (the inverse's
        // a) stand for their classes; every other text is set as well, the CRT pairs
        // among them, so a dropped key in persist() or restoredState() goes red.
        first.onAction(DiscreteAction.SetText(DiscreteField.LOGIC_EXPR, "P -> Q"))
        first.onAction(DiscreteAction.SetText(DiscreteField.LOGIC_EXPR2, "P or Q"))
        first.onAction(DiscreteAction.SetText(DiscreteField.SET_A, "{1, 2, 3}"))
        first.onAction(DiscreteAction.SetText(DiscreteField.SET_B, "{3, 4}"))
        first.onAction(DiscreteAction.SetText(DiscreteField.SET_U, "{1, 2, 3, 4, 5}"))
        first.onAction(DiscreteAction.SetText(DiscreteField.VERTICES, "A, B, C"))
        first.onAction(DiscreteAction.SetText(DiscreteField.EDGES, "A-B:2, B-C:3"))
        first.onAction(DiscreteAction.SetText(DiscreteField.SOURCE, "A"))
        first.onAction(DiscreteAction.SetText(DiscreteField.DEST, "C"))
        first.onAction(DiscreteAction.SetText(DiscreteField.INV_A, "3"))
        first.onAction(DiscreteAction.SetText(DiscreteField.INV_M, "11"))
        first.onAction(DiscreteAction.SetText(DiscreteField.GCD_A, "30"))
        first.onAction(DiscreteAction.SetText(DiscreteField.GCD_B, "18"))
        first.onAction(DiscreteAction.SetText(DiscreteField.CRT_PAIRS, "(2, 3), (3, 5)"))
        first.onAction(DiscreteAction.SetText(DiscreteField.DLOG_G, "2"))
        first.onAction(DiscreteAction.SetText(DiscreteField.DLOG_H, "8"))
        first.onAction(DiscreteAction.SetText(DiscreteField.DLOG_P, "13"))
        first.onAction(DiscreteAction.SetText(DiscreteField.REC_ORDER, "2"))
        first.onAction(DiscreteAction.SetText(DiscreteField.REC_SEEDS, "0, 1"))
        first.onAction(DiscreteAction.SetText(DiscreteField.REC_COEFFS, "1, 1"))
        first.onAction(DiscreteAction.SetText(DiscreteField.REC_N, "10"))
        first.onAction(DiscreteAction.SetText(DiscreteField.INFIX, "2 + 3 * 4"))
        first.onAction(DiscreteAction.FocusField(DiscreteField.CRT_PAIRS))

        val restored = DiscreteViewModel(handle)
        val state = restored.uiState.value
        assertEquals(DiscreteSection.RECURRENCES, state.section)
        assertEquals(ModularTool.CRT, state.modularTool)
        assertEquals("P -> Q", state.logicExprText)
        assertEquals("P or Q", state.logicExpr2Text)
        assertEquals("{1, 2, 3}", state.setAText)
        assertEquals("{3, 4}", state.setBText)
        assertEquals("{1, 2, 3, 4, 5}", state.setUText)
        assertEquals("A, B, C", state.verticesText)
        assertEquals("A-B:2, B-C:3", state.edgesText)
        assertEquals("A", state.sourceText)
        assertEquals("C", state.destText)
        assertEquals("3", state.invAText)
        assertEquals("11", state.invMText)
        assertEquals("30", state.gcdAText)
        assertEquals("18", state.gcdBText)
        assertEquals("(2, 3), (3, 5)", state.crtPairsText)
        assertEquals("2", state.dlogGText)
        assertEquals("8", state.dlogHText)
        assertEquals("13", state.dlogPText)
        assertEquals("2", state.recOrderText)
        assertEquals("0, 1", state.recSeedsText)
        assertEquals("1, 1", state.recCoeffsText)
        assertEquals("10", state.recNText)
        assertEquals("2 + 3 * 4", state.infixText)
        assertEquals(DiscreteField.CRT_PAIRS, state.focused)
    }

    @Test
    fun `the defaults are the core's when nothing was ever typed`() {
        val viewModel = DiscreteViewModel(SavedStateHandle())
        val state = viewModel.uiState.value
        assertEquals(DiscreteSection.LOGIC, state.section)
        assertEquals(ModularTool.INVERSE, state.modularTool)
        assertEquals(DiscreteField.LOGIC_EXPR, state.focused)
        assertEquals("", state.logicExprText)
        assertEquals("", state.crtPairsText)
        assertEquals("", state.infixText)
    }
}
