package com.aion.calculator.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.CalculusAction
import com.aion.calculator.core.CalculusCore
import com.aion.calculator.core.CalculusUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The calculus screen's state and the one writer of it — [NumberTheoryViewModel]'s arrangement,
 * because **calculus writes nothing**: no history row, no settle, no commit event. The answers
 * are read live from the core on every composition, so this class is a flow and a reducer and
 * nothing else.
 *
 * ## Nothing is saved across a rotation, and geometry's own KDoc is the precedent
 *
 * `GeometryViewModel` ships without a `SavedStateHandle` and records that as a stated batch
 * cost — the state is derivable from what the user retypes in seconds — and calculus inherits
 * the same reasoning for its point, bounds and degree. The solver screen saved its state
 * instead because a long typed equation is not retyped in seconds; the calculus expression is
 * the same shape of loss, and by the same reasoning it is the one field a future saved-state
 * round would carry first. Until then the batch cost is stated here rather than discovered.
 */
internal class CalculusViewModel(private val core: CalculusCore) : ViewModel() {

    private val _uiState = MutableStateFlow(CalculusUiState())

    /** The screen's only input. */
    val uiState: StateFlow<CalculusUiState> = _uiState.asStateFlow()

    /** The screen's only verb. */
    fun onAction(action: CalculusAction) {
        _uiState.value = core.reduce(_uiState.value, action)
    }

    companion object {
        /** The factory the screen builds it through — [NumberTheoryViewModel.factory]'s arrangement. */
        fun factory(core: CalculusCore): ViewModelProvider.Factory = viewModelFactory {
            initializer { CalculusViewModel(core) }
        }
    }
}
