package com.aion.calculator.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.NumberTheoryAction
import com.aion.calculator.core.NumberTheoryCore
import com.aion.calculator.core.NumberTheoryUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The number-theory screen's state and the one writer of it — [GeometryViewModel]'s arrangement
 * without its channels, because **number theory writes nothing**: no history row, no settle, no
 * commit event. The answers are read live from the core on every composition, so this class is a
 * flow and a reducer and nothing else.
 *
 * ## Nothing is saved across a rotation, and geometry's own KDoc is the precedent
 *
 * `GeometryViewModel` ships without a `SavedStateHandle` and records that as a stated batch cost —
 * the state is derivable from what the user retypes in seconds — and number theory inherits the
 * same reasoning: two whole numbers are the whole of what is lost, and the A field is one tap
 * away. The programmer screen saved its state instead because a 64-bit binary constant is not
 * retyped in seconds; a typed integer is.
 */
internal class NumberTheoryViewModel(private val core: NumberTheoryCore) : ViewModel() {

    private val _uiState = MutableStateFlow(NumberTheoryUiState())

    /** The screen's only input. */
    val uiState: StateFlow<NumberTheoryUiState> = _uiState.asStateFlow()

    /** The screen's only verb. */
    fun onAction(action: NumberTheoryAction) {
        _uiState.value = core.reduce(_uiState.value, action)
    }

    companion object {
        /** The factory the screen builds it through — [GeometryViewModel.factory]'s arrangement. */
        fun factory(core: NumberTheoryCore): ViewModelProvider.Factory = viewModelFactory {
            initializer { NumberTheoryViewModel(core) }
        }
    }
}
