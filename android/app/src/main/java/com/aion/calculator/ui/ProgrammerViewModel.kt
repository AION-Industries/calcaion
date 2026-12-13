package com.aion.calculator.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aion.calculator.core.ProgrammerAction
import com.aion.calculator.core.ProgrammerCore
import com.aion.calculator.core.ProgrammerField
import com.aion.calculator.core.ProgrammerUiState
import com.aion.calculator.core.engine.Base
import com.aion.calculator.core.engine.BitWidth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The programmer screen's state and the one writer of it — [GeometryViewModel]'s arrangement,
 * with one difference the geometry screen never needed: **the state survives a rotation.**
 *
 * ## Saved, because a typed entry is work unlike a shape pick
 *
 * Geometry's KDoc records that nothing of its state is saved, because a shape and its four
 * numbers are re-typed in seconds. A programmer entry is the same shape of loss but a worse
 * one — a 64-bit binary constant reconstructed digit by digit is not retyped in seconds, and
 * the width and base beside it are part of what the digits mean. So the six state fields are
 * written to the [SavedStateHandle] on every action and restored on construction, the
 * `CalculatorViewModel` arrangement at a smaller scale: enums as names, restored through
 * `runCatching` so a corrupt saved value falls back to the default screenshots instead of
 * throwing while the screen is being built.
 */
internal class ProgrammerViewModel(
    private val savedState: SavedStateHandle,
    private val core: ProgrammerCore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(restoredState())

    /** The screen's only input. */
    val uiState: StateFlow<ProgrammerUiState> = _uiState.asStateFlow()

    /** The screen's only verb. Every reduction is persisted before it is published. */
    fun onAction(action: ProgrammerAction) {
        val next = core.reduce(_uiState.value, action)
        persist(next)
        _uiState.value = next
    }

    private fun restoredState(): ProgrammerUiState = ProgrammerUiState(
        entryText = savedState[KEY_ENTRY_TEXT] ?: ProgrammerUiState().entryText,
        operandText = savedState[KEY_OPERAND_TEXT] ?: ProgrammerUiState().operandText,
        entryBase = savedState.get<String>(KEY_ENTRY_BASE)
            ?.let { runCatching { Base.valueOf(it) }.getOrNull() }
            ?: ProgrammerUiState().entryBase,
        width = savedState.get<String>(KEY_WIDTH)
            ?.let { runCatching { BitWidth.valueOf(it) }.getOrNull() }
            ?: ProgrammerUiState().width,
        focused = savedState.get<String>(KEY_FOCUSED)
            ?.let { runCatching { ProgrammerField.valueOf(it) }.getOrNull() }
            ?: ProgrammerUiState().focused,
        refusal = savedState[KEY_REFUSAL],
    )

    private fun persist(state: ProgrammerUiState) {
        savedState[KEY_ENTRY_TEXT] = state.entryText
        savedState[KEY_OPERAND_TEXT] = state.operandText
        savedState[KEY_ENTRY_BASE] = state.entryBase.name
        savedState[KEY_WIDTH] = state.width.name
        savedState[KEY_FOCUSED] = state.focused.name
        savedState[KEY_REFUSAL] = state.refusal
    }

    companion object {
        /** The factory the screen builds it through — [GeometryViewModel.factory]'s arrangement. */
        fun factory(core: ProgrammerCore): ViewModelProvider.Factory = viewModelFactory {
            initializer { ProgrammerViewModel(createSavedStateHandle(), core) }
        }

        private const val KEY_ENTRY_TEXT = "programmer.entryText"
        private const val KEY_OPERAND_TEXT = "programmer.operandText"
        private const val KEY_ENTRY_BASE = "programmer.entryBase"
        private const val KEY_WIDTH = "programmer.width"
        private const val KEY_FOCUSED = "programmer.focused"
        private const val KEY_REFUSAL = "programmer.refusal"
    }
}
