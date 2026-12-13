package com.aion.calculator.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.Distribution
import com.aion.calculator.core.NormalInput
import com.aion.calculator.core.ProbabilityAction
import com.aion.calculator.core.ProbabilityCore
import com.aion.calculator.core.ProbabilityField
import com.aion.calculator.core.ProbabilityMode
import com.aion.calculator.core.ProbabilityTool
import com.aion.calculator.core.ProbabilityUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The probability screen's state and the one writer of it — [StatisticsViewModel]'s
 * arrangement: every typed parameter text (the fifteen keypad fields, the three Bayes and
 * conditional fields among them, and the expected-value table) plus the mode, the selected
 * distribution or tool, the normal's x/z reading and the focused field are written to the
 * [SavedStateHandle] on every action and restored on construction (D-P6-8), enums as names
 * through `runCatching` so a corrupt saved value falls back to the default rather than
 * throwing while the screen is being built.
 *
 * Unlike the statistics screen there is **no last-good cache** here: the core withholds its
 * answers silently while a parameter is blank or half-typed and refuses in one sentence once
 * a value parses outside its domain, and spec §7's keep-the-last-good rule is stated for the
 * statistics token refusal, not for a parameter going quiet. The screen draws the live
 * answers and nothing behind them.
 */
internal class ProbabilityViewModel(
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(restoredState())

    /** The screen's only input. */
    val uiState: StateFlow<ProbabilityUiState> = _uiState.asStateFlow()

    /** The screen's only verb. Every reduction is persisted before it is published. */
    fun onAction(action: ProbabilityAction) {
        val next = ProbabilityCore.reduce(_uiState.value, action)
        persist(next)
        _uiState.value = next
    }

    private fun restoredState(): ProbabilityUiState = ProbabilityUiState(
        mode = restoredEnum(KEY_MODE) ?: ProbabilityUiState().mode,
        distribution = restoredEnum(KEY_DISTRIBUTION) ?: ProbabilityUiState().distribution,
        tool = restoredEnum(KEY_TOOL) ?: ProbabilityUiState().tool,
        normalInput = restoredEnum(KEY_NORMAL_INPUT) ?: ProbabilityUiState().normalInput,
        nText = savedState[KEY_N_TEXT] ?: ProbabilityUiState().nText,
        pText = savedState[KEY_P_TEXT] ?: ProbabilityUiState().pText,
        kText = savedState[KEY_K_TEXT] ?: ProbabilityUiState().kText,
        lambdaText = savedState[KEY_LAMBDA_TEXT] ?: ProbabilityUiState().lambdaText,
        muText = savedState[KEY_MU_TEXT] ?: ProbabilityUiState().muText,
        sigmaText = savedState[KEY_SIGMA_TEXT] ?: ProbabilityUiState().sigmaText,
        valueText = savedState[KEY_VALUE_TEXT] ?: ProbabilityUiState().valueText,
        bigNText = savedState[KEY_BIG_N_TEXT] ?: ProbabilityUiState().bigNText,
        bigKText = savedState[KEY_BIG_K_TEXT] ?: ProbabilityUiState().bigKText,
        condPaText = savedState[KEY_COND_PA_TEXT] ?: ProbabilityUiState().condPaText,
        condPbText = savedState[KEY_COND_PB_TEXT] ?: ProbabilityUiState().condPbText,
        condPabText = savedState[KEY_COND_PAB_TEXT] ?: ProbabilityUiState().condPabText,
        bayesPaText = savedState[KEY_BAYES_PA_TEXT] ?: ProbabilityUiState().bayesPaText,
        bayesPbaText = savedState[KEY_BAYES_PBA_TEXT] ?: ProbabilityUiState().bayesPbaText,
        bayesPnotbaText = savedState[KEY_BAYES_PNOTBA_TEXT] ?: ProbabilityUiState().bayesPnotbaText,
        evTableText = savedState[KEY_EV_TABLE_TEXT] ?: ProbabilityUiState().evTableText,
        focused = restoredEnum(KEY_FOCUSED) ?: ProbabilityUiState().focused,
    )

    private inline fun <reified T : Enum<T>> restoredEnum(key: String): T? =
        savedState.get<String>(key)?.let { runCatching { enumValueOf<T>(it) }.getOrNull() }

    private fun persist(state: ProbabilityUiState) {
        savedState[KEY_MODE] = state.mode.name
        savedState[KEY_DISTRIBUTION] = state.distribution.name
        savedState[KEY_TOOL] = state.tool.name
        savedState[KEY_NORMAL_INPUT] = state.normalInput.name
        savedState[KEY_N_TEXT] = state.nText
        savedState[KEY_P_TEXT] = state.pText
        savedState[KEY_K_TEXT] = state.kText
        savedState[KEY_LAMBDA_TEXT] = state.lambdaText
        savedState[KEY_MU_TEXT] = state.muText
        savedState[KEY_SIGMA_TEXT] = state.sigmaText
        savedState[KEY_VALUE_TEXT] = state.valueText
        savedState[KEY_BIG_N_TEXT] = state.bigNText
        savedState[KEY_BIG_K_TEXT] = state.bigKText
        savedState[KEY_COND_PA_TEXT] = state.condPaText
        savedState[KEY_COND_PB_TEXT] = state.condPbText
        savedState[KEY_COND_PAB_TEXT] = state.condPabText
        savedState[KEY_BAYES_PA_TEXT] = state.bayesPaText
        savedState[KEY_BAYES_PBA_TEXT] = state.bayesPbaText
        savedState[KEY_BAYES_PNOTBA_TEXT] = state.bayesPnotbaText
        savedState[KEY_EV_TABLE_TEXT] = state.evTableText
        savedState[KEY_FOCUSED] = state.focused.name
    }

    companion object {
        /** The factory the screen builds it through — [StatisticsViewModel.factory]'s arrangement. */
        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { ProbabilityViewModel(createSavedStateHandle()) }
        }

        private const val KEY_MODE = "probability.mode"
        private const val KEY_DISTRIBUTION = "probability.distribution"
        private const val KEY_TOOL = "probability.tool"
        private const val KEY_NORMAL_INPUT = "probability.normalInput"
        private const val KEY_N_TEXT = "probability.nText"
        private const val KEY_P_TEXT = "probability.pText"
        private const val KEY_K_TEXT = "probability.kText"
        private const val KEY_LAMBDA_TEXT = "probability.lambdaText"
        private const val KEY_MU_TEXT = "probability.muText"
        private const val KEY_SIGMA_TEXT = "probability.sigmaText"
        private const val KEY_VALUE_TEXT = "probability.valueText"
        private const val KEY_BIG_N_TEXT = "probability.bigNText"
        private const val KEY_BIG_K_TEXT = "probability.bigKText"
        private const val KEY_COND_PA_TEXT = "probability.condPaText"
        private const val KEY_COND_PB_TEXT = "probability.condPbText"
        private const val KEY_COND_PAB_TEXT = "probability.condPabText"
        private const val KEY_BAYES_PA_TEXT = "probability.bayesPaText"
        private const val KEY_BAYES_PBA_TEXT = "probability.bayesPbaText"
        private const val KEY_BAYES_PNOTBA_TEXT = "probability.bayesPnotbaText"
        private const val KEY_EV_TABLE_TEXT = "probability.evTableText"
        private const val KEY_FOCUSED = "probability.focused"
    }
}
