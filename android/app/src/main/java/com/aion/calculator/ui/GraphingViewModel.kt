package com.aion.calculator.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.GraphingAction
import com.aion.calculator.core.GraphingCore
import com.aion.calculator.core.GraphingUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The graphing screen's state and the one writer of it — [CalculusViewModel]'s arrangement,
 * because **graphing writes nothing**: no history row, no settle, no commit event. The series
 * are read live from the core on every composition, so this class is a flow and a reducer and
 * nothing else.
 *
 * ## Nothing is saved across a rotation, by the spec's own ruling
 *
 * Spec §8.3 states it directly: "screen state is plain (an equation is re-typed in seconds —
 * the Geometry ruling), the viewport is not saved (the Number Theory ruling: geometry of
 * view is not identity)." The solver screen saved its state instead because a long typed
 * equation with its bracket is not reconstructed in seconds; the graphing screen inherits
 * the geometry ruling the spec names for it, and the batch cost is stated here rather than
 * discovered.
 */
internal class GraphingViewModel(private val core: GraphingCore) : ViewModel() {

    private val _uiState = MutableStateFlow(GraphingUiState())

    /** The screen's only input. */
    val uiState: StateFlow<GraphingUiState> = _uiState.asStateFlow()

    /** The screen's only verb. */
    fun onAction(action: GraphingAction) {
        _uiState.value = core.reduce(_uiState.value, action)
    }

    companion object {
        /** The factory the screen builds it through — [CalculusViewModel.factory]'s arrangement. */
        fun factory(core: GraphingCore): ViewModelProvider.Factory = viewModelFactory {
            initializer { GraphingViewModel(core) }
        }
    }
}
