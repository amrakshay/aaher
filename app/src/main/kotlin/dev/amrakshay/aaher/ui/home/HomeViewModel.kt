package dev.amrakshay.aaher.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.amrakshay.aaher.data.AaherRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(val functions: List<FunctionRowState> = emptyList())

class HomeViewModel(repo: AaherRepository) : ViewModel() {

    val state: StateFlow<HomeUiState> =
        combine(repo.observeFunctions(), repo.observeTotals()) { functions, totals ->
            val byId = totals.associateBy { it.functionId }
            HomeUiState(
                functions.map { f ->
                    val t = byId[f.id]
                    FunctionRowState(
                        function = f,
                        entryCount = t?.entryCount ?: 0,
                        pendingCount = t?.pendingCount ?: 0,
                        totalPaise = t?.totalPaise ?: 0L,
                    )
                },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    class Factory(private val repo: AaherRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(repo) as T
    }
}
