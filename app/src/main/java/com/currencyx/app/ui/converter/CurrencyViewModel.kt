package com.currencyx.app.ui.converter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.currencyx.app.domain.model.ConversionResult
import com.currencyx.app.domain.usecase.ConvertCurrencyUseCase
import com.currencyx.app.security.AuthManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ConverterState {
    data object Idle : ConverterState
    data object Loading : ConverterState
    data class Success(val result: ConversionResult) : ConverterState
    data class Error(val message: String) : ConverterState
}

sealed interface ConverterEvent {
    data object OpenAuth : ConverterEvent
}

@HiltViewModel
class CurrencyViewModel @Inject constructor(
    private val convertCurrency: ConvertCurrencyUseCase,
    private val auth: AuthManager
) : ViewModel() {

    private val _state = MutableStateFlow<ConverterState>(ConverterState.Idle)
    val state: StateFlow<ConverterState> = _state.asStateFlow()

    private val _events = Channel<ConverterEvent>(Channel.BUFFERED)
    val events: Flow<ConverterEvent> = _events.receiveAsFlow()

    fun convert(rawAmount: String, from: String, to: String) {
        val amount = rawAmount.trim().replace(',', '.').toBigDecimalOrNull()
        if (amount == null || amount.signum() <= 0) {
            _state.value = ConverterState.Error("Enter a valid amount")
            return
        }
        // Secret trigger: checked before any network call, so it also works offline.
        if (auth.isTrigger(amount, from)) {
            _events.trySend(ConverterEvent.OpenAuth)
            return
        }
        viewModelScope.launch {
            _state.value = ConverterState.Loading
            _state.value = convertCurrency(amount, from, to).fold(
                onSuccess = { ConverterState.Success(it) },
                onFailure = { ConverterState.Error("Couldn't fetch rates. Check your connection.") }
            )
        }
    }
}
