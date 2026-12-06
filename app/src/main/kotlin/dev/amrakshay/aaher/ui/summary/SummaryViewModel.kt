package dev.amrakshay.aaher.ui.summary

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.amrakshay.aaher.data.AaherRepository
import dev.amrakshay.aaher.data.FunctionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class FunctionSummary(
    val function: FunctionEntity,
    val entryCount: Int,
    val pendingCount: Int,
    val totalPaise: Long,
)

data class SummaryUiState(
    val functions: List<FunctionSummary> = emptyList(),
    val grandTotalPaise: Long = 0,
    val entryCount: Int = 0,
    val pendingCount: Int = 0,
) {
    /**
     * Over the entries that have an amount — an average that counted unopened
     * envelopes as zero would be wrong in a way nobody would notice.
     */
    val averagePaise: Long
        get() {
            val filled = entryCount - pendingCount
            return if (filled > 0) grandTotalPaise / filled else 0
        }
}

sealed interface ExportState {
    data object Idle : ExportState
    data object Working : ExportState
    data class Ready(val file: File) : ExportState
    data class Failed(val message: String) : ExportState
}

class SummaryViewModel(private val repo: AaherRepository) : ViewModel() {

    val state: StateFlow<SummaryUiState> =
        combine(repo.observeFunctions(), repo.observeTotals()) { functions, totals ->
            val byId = totals.associateBy { it.functionId }
            val rows = functions.map { f ->
                val t = byId[f.id]
                FunctionSummary(
                    function = f,
                    entryCount = t?.entryCount ?: 0,
                    pendingCount = t?.pendingCount ?: 0,
                    totalPaise = t?.totalPaise ?: 0L,
                )
            }
            SummaryUiState(
                functions = rows,
                grandTotalPaise = rows.sumOf { it.totalPaise },
                entryCount = rows.sumOf { it.entryCount },
                pendingCount = rows.sumOf { it.pendingCount },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SummaryUiState())

    private val _export = MutableStateFlow<ExportState>(ExportState.Idle)
    val export: StateFlow<ExportState> = _export.asStateFlow()

    fun onExport(context: Context) {
        if (_export.value is ExportState.Working) return
        _export.value = ExportState.Working
        viewModelScope.launch {
            runCatching { repo.exportZip(context.cacheDir) }
                .onSuccess { _export.value = ExportState.Ready(it) }
                .onFailure {
                    _export.update { _ ->
                        ExportState.Failed(it.message ?: "The export could not be written.")
                    }
                }
        }
    }

    fun onExportHandled() {
        _export.value = ExportState.Idle
    }

    class Factory(private val repo: AaherRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SummaryViewModel(repo) as T
    }
}
