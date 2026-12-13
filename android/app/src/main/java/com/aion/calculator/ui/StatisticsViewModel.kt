package com.aion.calculator.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.AnswerRow
import com.aion.calculator.core.StatisticsAction
import com.aion.calculator.core.StatisticsCore
import com.aion.calculator.core.StatisticsField
import com.aion.calculator.core.StatisticsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The statistics screen's state and the one writer of it — [ProgrammerViewModel]'s arrangement,
 * because a typed data list is expensive to retype (D-P6-8): the four texts and the focused
 * field are written to the [SavedStateHandle] on every action and restored on construction,
 * enums as names through `runCatching` so a corrupt saved value falls back to the default
 * rather than throwing while the screen is being built.
 *
 * ## The last good answers stay behind a refusal
 *
 * Spec §7: a non-numeric token refuses in one sentence **and the last good answers stay
 * visible**. A live reading cannot remember, so this ViewModel caches the last non-null
 * descriptive and regression row lists it computed and publishes them beside the live refusal;
 * the screen draws the cache only while the live reading refuses, and clearing a field to
 * blank — silence, not a refusal — draws no card at all.
 */
internal class StatisticsViewModel(
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(restoredState())

    /** The screen's only input. */
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    private val _lastGoodDescriptiveRows =
        MutableStateFlow(StatisticsCore.answers(_uiState.value).descriptiveRows)

    /** The last descriptive rows that answered, kept visible behind a token refusal (spec §7). */
    val lastGoodDescriptiveRows: StateFlow<List<AnswerRow>?> = _lastGoodDescriptiveRows.asStateFlow()

    private val _lastGoodRegressionRows =
        MutableStateFlow(StatisticsCore.answers(_uiState.value).regressionRows)

    /** The last regression rows that answered, kept visible behind a points refusal (spec §7). */
    val lastGoodRegressionRows: StateFlow<List<AnswerRow>?> = _lastGoodRegressionRows.asStateFlow()

    /** The screen's only verb. Every reduction is persisted before it is published. */
    fun onAction(action: StatisticsAction) {
        val next = StatisticsCore.reduce(_uiState.value, action)
        persist(next)
        _uiState.value = next
        val answers = StatisticsCore.answers(next)
        answers.descriptiveRows?.let { _lastGoodDescriptiveRows.value = it }
        answers.regressionRows?.let { _lastGoodRegressionRows.value = it }
    }

    private fun restoredState(): StatisticsUiState = StatisticsUiState(
        dataText = savedState[KEY_DATA_TEXT] ?: StatisticsUiState().dataText,
        pointsText = savedState[KEY_POINTS_TEXT] ?: StatisticsUiState().pointsText,
        percentileText = savedState[KEY_PERCENTILE_TEXT] ?: StatisticsUiState().percentileText,
        predictionXText = savedState[KEY_PREDICTION_X_TEXT] ?: StatisticsUiState().predictionXText,
        focused = savedState.get<String>(KEY_FOCUSED)
            ?.let { runCatching { StatisticsField.valueOf(it) }.getOrNull() }
            ?: StatisticsUiState().focused,
    )

    private fun persist(state: StatisticsUiState) {
        savedState[KEY_DATA_TEXT] = state.dataText
        savedState[KEY_POINTS_TEXT] = state.pointsText
        savedState[KEY_PERCENTILE_TEXT] = state.percentileText
        savedState[KEY_PREDICTION_X_TEXT] = state.predictionXText
        savedState[KEY_FOCUSED] = state.focused.name
    }

    companion object {
        /** The factory the screen builds it through — [ProgrammerViewModel.factory]'s arrangement. */
        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { StatisticsViewModel(createSavedStateHandle()) }
        }

        private const val KEY_DATA_TEXT = "statistics.dataText"
        private const val KEY_POINTS_TEXT = "statistics.pointsText"
        private const val KEY_PERCENTILE_TEXT = "statistics.percentileText"
        private const val KEY_PREDICTION_X_TEXT = "statistics.predictionXText"
        private const val KEY_FOCUSED = "statistics.focused"
    }
}
