package com.aion.calculator.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.SolverAction
import com.aion.calculator.core.SolverCore
import com.aion.calculator.core.SolverField
import com.aion.calculator.core.SolverMethod
import com.aion.calculator.core.SolverUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The solver screen's state and the one writer of it — [ProgrammerViewModel]'s arrangement,
 * because **the equation is the expensive re-type** (spec §3): a long expression in `x`, with its
 * bracket or guess beside it, is not reconstructed in seconds the way two whole numbers are.
 * So the five state fields are written to the [SavedStateHandle] on every action and restored
 * on construction, enums as names through `runCatching` so a corrupt saved value falls back to
 * the default (Brent, expression field) instead of throwing while the screen is being built.
 *
 * The answers are **not** saved: they are derived on read by [SolverCore.answers] from the
 * texts, so a restored state re-derives its steps rather than carrying a stale copy of them.
 */
internal class SolverViewModel(
    private val savedState: SavedStateHandle,
    private val core: SolverCore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(restoredState())

    /** The screen's only input. */
    val uiState: StateFlow<SolverUiState> = _uiState.asStateFlow()

    /** The screen's only verb. Every reduction is persisted before it is published. */
    fun onAction(action: SolverAction) {
        val next = core.reduce(_uiState.value, action)
        persist(next)
        _uiState.value = next
    }

    private fun restoredState(): SolverUiState = SolverUiState(
        expressionText = savedState[KEY_EXPRESSION_TEXT] ?: SolverUiState().expressionText,
        method = savedState.get<String>(KEY_METHOD)
            ?.let { runCatching { SolverMethod.valueOf(it) }.getOrNull() }
            ?: SolverUiState().method,
        aText = savedState[KEY_A_TEXT] ?: SolverUiState().aText,
        bText = savedState[KEY_B_TEXT] ?: SolverUiState().bText,
        x0Text = savedState[KEY_X0_TEXT] ?: SolverUiState().x0Text,
        focused = savedState.get<String>(KEY_FOCUSED)
            ?.let { runCatching { SolverField.valueOf(it) }.getOrNull() }
            ?: SolverUiState().focused,
    )

    private fun persist(state: SolverUiState) {
        savedState[KEY_EXPRESSION_TEXT] = state.expressionText
        savedState[KEY_METHOD] = state.method.name
        savedState[KEY_A_TEXT] = state.aText
        savedState[KEY_B_TEXT] = state.bText
        savedState[KEY_X0_TEXT] = state.x0Text
        savedState[KEY_FOCUSED] = state.focused.name
    }

    companion object {
        /** The factory the screen builds it through — [ProgrammerViewModel.factory]'s arrangement. */
        fun factory(core: SolverCore): ViewModelProvider.Factory = viewModelFactory {
            initializer { SolverViewModel(createSavedStateHandle(), core) }
        }

        private const val KEY_EXPRESSION_TEXT = "solver.expressionText"
        private const val KEY_METHOD = "solver.method"
        private const val KEY_A_TEXT = "solver.aText"
        private const val KEY_B_TEXT = "solver.bText"
        private const val KEY_X0_TEXT = "solver.x0Text"
        private const val KEY_FOCUSED = "solver.focused"
    }
}
