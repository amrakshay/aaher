package dev.amrakshay.aaher.ui.entries

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.amrakshay.aaher.data.AaherRepository
import dev.amrakshay.aaher.data.EntryEntity
import dev.amrakshay.aaher.data.FunctionEntity
import dev.amrakshay.aaher.domain.EntryFilter
import dev.amrakshay.aaher.domain.EntryFilters
import dev.amrakshay.aaher.domain.FilterCounts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EntriesUiState(
    val function: FunctionEntity? = null,
    val visible: List<EntryEntity> = emptyList(),
    val counts: FilterCounts = FilterCounts(),
    val filter: EntryFilter = EntryFilter.ALL,
    /** Across every entry, not just the visible ones: this is the function's total. */
    val totalPaise: Long = 0,
    val pendingCount: Int = 0,
)

class EntriesViewModel(
    private val repo: AaherRepository,
    private val functionId: Long,
) : ViewModel() {

    private val filter = MutableStateFlow(EntryFilter.ALL)
    private val function = MutableStateFlow<FunctionEntity?>(null)

    init {
        viewModelScope.launch { function.value = repo.function(functionId) }
    }

    val state: StateFlow<EntriesUiState> =
        combine(repo.observeEntries(functionId), filter, function) { entries, f, fn ->
            val counts = EntryFilters.counts(entries)
            EntriesUiState(
                function = fn,
                visible = EntryFilters.apply(entries, f),
                counts = counts,
                filter = f,
                totalPaise = EntryFilters.totalPaise(entries),
                pendingCount = counts.pending,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EntriesUiState())

    fun onFilter(next: EntryFilter) {
        // Tapping the filter you are already on returns to All, so there is
        // always a way back out without hunting for the right chip.
        filter.value = if (filter.value == next) EntryFilter.ALL else next
    }

    class Factory(
        private val repo: AaherRepository,
        private val functionId: Long,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EntriesViewModel(repo, functionId) as T
    }
}
