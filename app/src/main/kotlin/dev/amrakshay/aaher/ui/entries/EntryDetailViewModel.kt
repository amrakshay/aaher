package dev.amrakshay.aaher.ui.entries

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.amrakshay.aaher.data.AaherRepository
import dev.amrakshay.aaher.data.EntryEntity
import dev.amrakshay.aaher.data.FunctionEntity
import dev.amrakshay.aaher.domain.AmountEntry
import dev.amrakshay.aaher.domain.EntryFilters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EntryDetailUiState(
    val function: FunctionEntity? = null,
    val entry: EntryEntity? = null,
    /** Whole rupees, as typed on the keypad. */
    val digits: String = "",
    val name: String = "",
    val dirty: Boolean = false,
    val needsCheck: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
)

class EntryDetailViewModel(
    private val repo: AaherRepository,
    private val entryId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(EntryDetailUiState())
    val state: StateFlow<EntryDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val entry = repo.entry(entryId) ?: return@launch
            val function = repo.function(entry.functionId)
            _state.update {
                it.copy(
                    function = function,
                    entry = entry,
                    digits = AmountEntry.fromPaise(entry.amountPaise),
                    name = entry.giverName.orEmpty(),
                    needsCheck = EntryFilters.needsCheck(entry),
                )
            }
        }
    }

    fun onDigit(digit: Char) = _state.update {
        it.copy(digits = AmountEntry.push(it.digits, digit), dirty = true)
    }

    fun onBackspace() = _state.update {
        it.copy(digits = AmountEntry.backspace(it.digits), dirty = true)
    }

    fun onClear() = _state.update { it.copy(digits = "", dirty = true) }

    fun onName(value: String) = _state.update { it.copy(name = value, dirty = true) }

    fun onSave() {
        val entry = _state.value.entry ?: return
        val digits = _state.value.digits
        val name = _state.value.name
        viewModelScope.launch {
            repo.saveDetails(entry, AmountEntry.toPaise(digits), name)
            _state.update { it.copy(dirty = false, saved = true) }
        }
    }

    /** "The photo is fine" — takes this entry out of the Check photos list. */
    fun onPhotoIsFine() {
        val entry = _state.value.entry ?: return
        viewModelScope.launch {
            repo.setPhotoChecked(entry, true)
            _state.update { it.copy(needsCheck = false) }
        }
    }

    fun onDelete() {
        val entry = _state.value.entry ?: return
        val function = _state.value.function ?: return
        viewModelScope.launch {
            repo.deleteEntry(function, entry)
            _state.update { it.copy(deleted = true) }
        }
    }

    /** Called when coming back from a retake, so the new photo is shown. */
    fun reload() {
        viewModelScope.launch {
            val entry = repo.entry(entryId) ?: return@launch
            _state.update {
                it.copy(entry = entry, needsCheck = EntryFilters.needsCheck(entry))
            }
        }
    }

    fun onSavedShown() = _state.update { it.copy(saved = false) }

    class Factory(
        private val repo: AaherRepository,
        private val entryId: Long,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EntryDetailViewModel(repo, entryId) as T
    }
}
