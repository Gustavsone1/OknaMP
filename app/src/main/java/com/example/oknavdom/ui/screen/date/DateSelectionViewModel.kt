package com.example.oknavdom.ui.screen.date

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class DateSelectionViewModel @Inject constructor() : ViewModel() {
    
    private val _uiState = MutableStateFlow(DateSelectionUiState())
    val uiState: StateFlow<DateSelectionUiState> = _uiState.asStateFlow()
    
    fun selectDate(date: String) {
        _uiState.value = _uiState.value.copy(selectedDate = date)
    }
}

data class DateSelectionUiState(
    val selectedDate: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
)
