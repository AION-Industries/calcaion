package com.aion.calculator.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.FinancialAction
import com.aion.calculator.core.FinancialCore
import com.aion.calculator.core.FinancialUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The financial screen's state and the one writer of it — [DateTimeViewModel]'s arrangement
 * exactly, because **financial writes nothing**: no history row, no settle, no commit event.
 * The answers are read live from [FinancialCore] on every composition, so this class is a flow
 * and a reducer and nothing else.
 *
 * ## No container field, because the core is stateless
 *
 * [FinancialCore] is an object over `BigDecimal` money — it binds nothing, holds no engine,
 * and needs no context of its own beside the arithmetic. So there is no `AppContainer` field
 * to own, and the factory takes no core: the DateTime precedent holds, because a context
 * nobody writes to would be ceremony rather than isolation.
 *
 * ## Nothing is saved across a rotation, and geometry's own KDoc is the precedent
 *
 * Ten typed numbers are retyped in seconds; the programmer screen saved its state instead
 * because a 64-bit binary constant is not.
 */
internal class FinancialViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(FinancialUiState())

    /** The screen's only input. */
    val uiState: StateFlow<FinancialUiState> = _uiState.asStateFlow()

    /** The screen's only verb. */
    fun onAction(action: FinancialAction) {
        _uiState.value = FinancialCore.reduce(_uiState.value, action)
    }

    companion object {
        /** The factory the screen builds it through — [DateTimeViewModel.factory]'s arrangement. */
        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { FinancialViewModel() }
        }
    }
}
