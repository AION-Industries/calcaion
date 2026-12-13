package com.aion.calculator.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.DateTimeAction
import com.aion.calculator.core.DateTimeCore
import com.aion.calculator.core.DateTimeField
import com.aion.calculator.core.DateTimeUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * The date-and-time screen's state and the one writer of it — [GeometryViewModel]'s arrangement
 * without its channels, because **date and time writes nothing**: no history row, no settle, no
 * commit event. The answers are read live from [DateTimeCore] on every composition, so this
 * class is a flow and a reducer and nothing else.
 *
 * ## No container field, because the core is stateless
 *
 * [DateTimeCore] is an object over `java.time` — it binds nothing, holds no engine, and needs no
 * context of its own beside the calendar. So there is no `AppContainer` field to own, and the
 * factory takes no core: the third-context precedent stops here, because a context nobody
 * writes to would be ceremony rather than isolation.
 *
 * ## Today is supplied here, once
 *
 * [setToday] is the one place today's date enters the state: the screen's Today chips dispatch
 * it by field, and the `LocalDate.now()` call lives in this file rather than in a composable,
 * so the reducer the tests pin is the only path a "today" can take into a field.
 *
 * ## Nothing is saved across a rotation, and geometry's own KDoc is the precedent
 *
 * Two date texts and a shift are retyped in seconds; the programmer screen saved its state
 * instead because a 64-bit binary constant is not.
 */
internal class DateTimeViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(DateTimeUiState())

    /** The screen's only input. */
    val uiState: StateFlow<DateTimeUiState> = _uiState.asStateFlow()

    /** The screen's only verb. */
    fun onAction(action: DateTimeAction) {
        _uiState.value = DateTimeCore.reduce(_uiState.value, action)
    }

    /** The Today chip for [field]: today's ISO date, supplied by this ViewModel. */
    fun setToday(field: DateTimeField) {
        onAction(DateTimeAction.SetToday(field, LocalDate.now()))
    }

    companion object {
        /** The factory the screen builds it through — [GeometryViewModel.factory]'s arrangement. */
        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { DateTimeViewModel() }
        }
    }
}
