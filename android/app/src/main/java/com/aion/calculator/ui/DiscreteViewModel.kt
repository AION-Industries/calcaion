package com.aion.calculator.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.DiscreteAction
import com.aion.calculator.core.DiscreteCore
import com.aion.calculator.core.DiscreteUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The discrete mathematics screen's state and the one writer of it —
 * [ProbabilityViewModel]'s arrangement verbatim: every one of the twenty-two field
 * texts (the typed logic/set/graph/recurrence texts and the keypad scalars among
 * them, the CRT pair list included), the section, the modular sub-tool and the
 * focused field are written to the [SavedStateHandle] on every action and restored
 * on construction (D-P7-10), enums as names through `runCatching` so a corrupt
 * saved value falls back to the default rather than throwing while the screen is
 * being built.
 *
 * Like the probability screen there is **no last-good cache**: the core withholds
 * its answers silently while a required field is blank and refuses in one sentence
 * once an entered text is judged wrong, and a card cached from another section
 * would mislead on a five-section screen. The screen draws the live answers and
 * nothing behind them.
 */
internal class DiscreteViewModel(
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(restoredState())

    /** The screen's only input. */
    val uiState: StateFlow<DiscreteUiState> = _uiState.asStateFlow()

    /** The screen's only verb. Every reduction is persisted before it is published. */
    fun onAction(action: DiscreteAction) {
        val next = DiscreteCore.reduce(_uiState.value, action)
        persist(next)
        _uiState.value = next
    }

    private fun restoredState(): DiscreteUiState = DiscreteUiState(
        section = restoredEnum(KEY_SECTION) ?: DiscreteUiState().section,
        modularTool = restoredEnum(KEY_MODULAR_TOOL) ?: DiscreteUiState().modularTool,
        logicExprText = savedState[KEY_LOGIC_EXPR_TEXT] ?: DiscreteUiState().logicExprText,
        logicExpr2Text = savedState[KEY_LOGIC_EXPR2_TEXT] ?: DiscreteUiState().logicExpr2Text,
        setAText = savedState[KEY_SET_A_TEXT] ?: DiscreteUiState().setAText,
        setBText = savedState[KEY_SET_B_TEXT] ?: DiscreteUiState().setBText,
        setUText = savedState[KEY_SET_U_TEXT] ?: DiscreteUiState().setUText,
        verticesText = savedState[KEY_VERTICES_TEXT] ?: DiscreteUiState().verticesText,
        edgesText = savedState[KEY_EDGES_TEXT] ?: DiscreteUiState().edgesText,
        sourceText = savedState[KEY_SOURCE_TEXT] ?: DiscreteUiState().sourceText,
        destText = savedState[KEY_DEST_TEXT] ?: DiscreteUiState().destText,
        invAText = savedState[KEY_INV_A_TEXT] ?: DiscreteUiState().invAText,
        invMText = savedState[KEY_INV_M_TEXT] ?: DiscreteUiState().invMText,
        gcdAText = savedState[KEY_GCD_A_TEXT] ?: DiscreteUiState().gcdAText,
        gcdBText = savedState[KEY_GCD_B_TEXT] ?: DiscreteUiState().gcdBText,
        crtPairsText = savedState[KEY_CRT_PAIRS_TEXT] ?: DiscreteUiState().crtPairsText,
        dlogGText = savedState[KEY_DLOG_G_TEXT] ?: DiscreteUiState().dlogGText,
        dlogHText = savedState[KEY_DLOG_H_TEXT] ?: DiscreteUiState().dlogHText,
        dlogPText = savedState[KEY_DLOG_P_TEXT] ?: DiscreteUiState().dlogPText,
        recOrderText = savedState[KEY_REC_ORDER_TEXT] ?: DiscreteUiState().recOrderText,
        recSeedsText = savedState[KEY_REC_SEEDS_TEXT] ?: DiscreteUiState().recSeedsText,
        recCoeffsText = savedState[KEY_REC_COEFFS_TEXT] ?: DiscreteUiState().recCoeffsText,
        recNText = savedState[KEY_REC_N_TEXT] ?: DiscreteUiState().recNText,
        infixText = savedState[KEY_INFIX_TEXT] ?: DiscreteUiState().infixText,
        focused = restoredEnum(KEY_FOCUSED) ?: DiscreteUiState().focused,
    )

    private inline fun <reified T : Enum<T>> restoredEnum(key: String): T? =
        savedState.get<String>(key)?.let { runCatching { enumValueOf<T>(it) }.getOrNull() }

    private fun persist(state: DiscreteUiState) {
        savedState[KEY_SECTION] = state.section.name
        savedState[KEY_MODULAR_TOOL] = state.modularTool.name
        savedState[KEY_LOGIC_EXPR_TEXT] = state.logicExprText
        savedState[KEY_LOGIC_EXPR2_TEXT] = state.logicExpr2Text
        savedState[KEY_SET_A_TEXT] = state.setAText
        savedState[KEY_SET_B_TEXT] = state.setBText
        savedState[KEY_SET_U_TEXT] = state.setUText
        savedState[KEY_VERTICES_TEXT] = state.verticesText
        savedState[KEY_EDGES_TEXT] = state.edgesText
        savedState[KEY_SOURCE_TEXT] = state.sourceText
        savedState[KEY_DEST_TEXT] = state.destText
        savedState[KEY_INV_A_TEXT] = state.invAText
        savedState[KEY_INV_M_TEXT] = state.invMText
        savedState[KEY_GCD_A_TEXT] = state.gcdAText
        savedState[KEY_GCD_B_TEXT] = state.gcdBText
        savedState[KEY_CRT_PAIRS_TEXT] = state.crtPairsText
        savedState[KEY_DLOG_G_TEXT] = state.dlogGText
        savedState[KEY_DLOG_H_TEXT] = state.dlogHText
        savedState[KEY_DLOG_P_TEXT] = state.dlogPText
        savedState[KEY_REC_ORDER_TEXT] = state.recOrderText
        savedState[KEY_REC_SEEDS_TEXT] = state.recSeedsText
        savedState[KEY_REC_COEFFS_TEXT] = state.recCoeffsText
        savedState[KEY_REC_N_TEXT] = state.recNText
        savedState[KEY_INFIX_TEXT] = state.infixText
        savedState[KEY_FOCUSED] = state.focused.name
    }

    companion object {
        /** The factory the screen builds it through — [ProbabilityViewModel.factory]'s arrangement. */
        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { DiscreteViewModel(createSavedStateHandle()) }
        }

        private const val KEY_SECTION = "discrete.section"
        private const val KEY_MODULAR_TOOL = "discrete.modularTool"
        private const val KEY_LOGIC_EXPR_TEXT = "discrete.logicExprText"
        private const val KEY_LOGIC_EXPR2_TEXT = "discrete.logicExpr2Text"
        private const val KEY_SET_A_TEXT = "discrete.setAText"
        private const val KEY_SET_B_TEXT = "discrete.setBText"
        private const val KEY_SET_U_TEXT = "discrete.setUText"
        private const val KEY_VERTICES_TEXT = "discrete.verticesText"
        private const val KEY_EDGES_TEXT = "discrete.edgesText"
        private const val KEY_SOURCE_TEXT = "discrete.sourceText"
        private const val KEY_DEST_TEXT = "discrete.destText"
        private const val KEY_INV_A_TEXT = "discrete.invAText"
        private const val KEY_INV_M_TEXT = "discrete.invMText"
        private const val KEY_GCD_A_TEXT = "discrete.gcdAText"
        private const val KEY_GCD_B_TEXT = "discrete.gcdBText"
        private const val KEY_CRT_PAIRS_TEXT = "discrete.crtPairsText"
        private const val KEY_DLOG_G_TEXT = "discrete.dlogGText"
        private const val KEY_DLOG_H_TEXT = "discrete.dlogHText"
        private const val KEY_DLOG_P_TEXT = "discrete.dlogPText"
        private const val KEY_REC_ORDER_TEXT = "discrete.recOrderText"
        private const val KEY_REC_SEEDS_TEXT = "discrete.recSeedsText"
        private const val KEY_REC_COEFFS_TEXT = "discrete.recCoeffsText"
        private const val KEY_REC_N_TEXT = "discrete.recNText"
        private const val KEY_INFIX_TEXT = "discrete.infixText"
        private const val KEY_FOCUSED = "discrete.focused"
    }
}
