package com.aion.calculator.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.GeometryAction
import com.aion.calculator.core.GeometryCore
import com.aion.calculator.core.GeometryUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The geometry screen's state and the one writer of it — [ConvertViewModel]'s arrangement without
 * its channels, because **geometry writes nothing**: no history row, no settle, no commit event.
 * A screen that only ever recomputes has nothing to hand out, so this class is a flow and a
 * reducer and nothing else.
 *
 * ## Nothing is saved across a rotation, and the converter's own KDoc is the precedent
 *
 * `ConvertViewModel` ships without a `SavedStateHandle` and records that as a stated batch cost —
 * the state is derivable from what the user retypes in seconds — and geometry inherits the same
 * reasoning with its name attached rather than silently. **A shape and its four numbers are the
 * whole of what is lost**, and the shape list is one tap away.
 */
internal class GeometryViewModel(private val core: GeometryCore) : ViewModel() {

    private val _uiState = MutableStateFlow(GeometryUiState())

    /** The screen's only input. */
    val uiState: StateFlow<GeometryUiState> = _uiState.asStateFlow()

    /** The screen's only verb. */
    fun onAction(action: GeometryAction) {
        _uiState.value = core.reduce(_uiState.value, action)
    }

    companion object {
        /** The factory the screen builds it through — [ConvertViewModel.factory]'s arrangement. */
        fun factory(core: GeometryCore): ViewModelProvider.Factory = viewModelFactory {
            initializer { GeometryViewModel(core) }
        }
    }
}
