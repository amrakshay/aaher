package dev.amrakshay.aaher.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.amrakshay.aaher.data.AaherRepository
import dev.amrakshay.aaher.data.EntryEntity
import dev.amrakshay.aaher.data.EntryKind
import dev.amrakshay.aaher.data.FunctionEntity
import dev.amrakshay.aaher.domain.Sharpness
import dev.amrakshay.aaher.domain.displayNumber
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * The capture loop's state machine: **Viewfinder → Review → Viewfinder**.
 *
 * Kept apart from the Compose code so the transitions can be reasoned about and
 * tested without a camera. The rules it enforces:
 *
 * - the shutter takes **no** serial — it only produces a staging file;
 * - Keep is the only path that takes a number and writes a row;
 * - Retake and Cancel both discard, and leave the next number unchanged;
 * - Undo only ever touches the most recent kept entry.
 */
sealed interface CaptureStage {
    /** Live viewfinder, waiting for the shutter. */
    data object Viewfinder : CaptureStage

    /** Shutter pressed, photo not yet on disk. Blocks a second shutter press. */
    data object Capturing : CaptureStage

    /** A shot is on disk and the operator is choosing what to do with it. */
    data class Review(
        val staged: File?,
        val kind: EntryKind,
        val suspectBlurry: Boolean,
    ) : CaptureStage
}

data class CaptureUiState(
    val function: FunctionEntity? = null,
    val stage: CaptureStage = CaptureStage.Viewfinder,
    /** What the next kept envelope will be called, e.g. "W-128". */
    val nextNumber: String = "",
    val keptCount: Int = 0,
    /** The number just kept, shown large for a moment. */
    val justKept: String? = null,
    val canUndo: Boolean = false,
    val error: String? = null,
    /**
     * Set when this screen was opened to re-shoot one existing envelope. The
     * serial does not move and no new row is written — the number is already in
     * pen on the envelope.
     */
    val retakeOf: EntryEntity? = null,
    /** A retake has been kept; the screen's work is done. */
    val finished: Boolean = false,
) {
    val isRetake: Boolean get() = retakeOf != null
    val isReviewing: Boolean get() = stage is CaptureStage.Review
    val isBusy: Boolean get() = stage is CaptureStage.Capturing
}

class CaptureViewModel(
    private val repo: AaherRepository,
    private val functionId: Long,
    private val retakeEntryId: Long? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(CaptureUiState())
    val state: StateFlow<CaptureUiState> = _state.asStateFlow()

    /**
     * Which button started the shot in flight. Cash and envelope take the same
     * photo down the same path; only the row's kind differs.
     */
    private var pendingKind = EntryKind.ENVELOPE

    init {
        viewModelScope.launch {
            val function = repo.function(functionId)
            // Shots abandoned by a crash or by the app being killed mid-review
            // belong to nobody. Clearing them here is the only safe moment.
            repo.photos.clearStaging()
            val retakeOf = retakeEntryId?.let { repo.entry(it) }
            _state.update { it.copy(retakeOf = retakeOf) }
            refresh(function)
        }
    }

    private suspend fun refresh(function: FunctionEntity?) {
        if (function == null) {
            _state.update { it.copy(error = "That function no longer exists.") }
            return
        }
        val next = repo.nextSerialHint(function.id)
        val retakeOf = _state.value.retakeOf
        _state.update {
            it.copy(
                function = function,
                // In a retake the number on screen is the envelope's own, not
                // the next one: that is the number being re-photographed.
                nextNumber = displayNumber(function.prefix, retakeOf?.serial ?: next),
                keptCount = next - 1,
                canUndo = retakeOf == null && next > 1,
                error = null,
            )
        }
    }

    /** The shutter was pressed. Only legal from the viewfinder. */
    fun onShutterPressed(): Boolean = beginCapture(EntryKind.ENVELOPE)

    /** CameraX finished writing [staged]. */
    fun onPhotoTaken(staged: File, sharpness: Float?) {
        _state.update {
            it.copy(
                stage = CaptureStage.Review(
                    staged = staged,
                    kind = pendingKind,
                    suspectBlurry = Sharpness.isSuspect(sharpness),
                ),
            )
        }
    }

    fun onCaptureFailed(message: String) {
        _state.update {
            it.copy(stage = CaptureStage.Viewfinder, error = message)
        }
    }

    /**
     * Cash with no envelope. It photographs the notes exactly like an envelope
     * and takes a number the same way — the series has no hole, and there is
     * still a picture to check the amount against later. Only the row's kind
     * and the wording on screen differ.
     */
    fun onCashPressed(): Boolean = beginCapture(EntryKind.CASH)

    private fun beginCapture(kind: EntryKind): Boolean {
        if (_state.value.stage != CaptureStage.Viewfinder) return false
        pendingKind = kind
        _state.update { it.copy(stage = CaptureStage.Capturing, justKept = null) }
        return true
    }

    fun onKeep() {
        val review = _state.value.stage as? CaptureStage.Review ?: return
        val function = _state.value.function ?: return
        val retakeOf = _state.value.retakeOf

        if (retakeOf != null) {
            val staged = review.staged ?: return
            viewModelScope.launch {
                runCatching { repo.retake(function, retakeOf, staged) }
                    .onSuccess { _state.update { s -> s.copy(finished = true) } }
                    .onFailure { e ->
                        _state.update { s ->
                            s.copy(error = e.message ?: "Could not replace that photo.")
                        }
                    }
            }
            return
        }

        // Leave the review screen up until the row is written: the number it
        // shows must be the number that was actually taken.
        viewModelScope.launch {
            val stored = runCatching { repo.keep(function, review.staged, review.kind) }
            stored.onSuccess { entry ->
                val label = displayNumber(function.prefix, entry.serial)
                _state.update {
                    it.copy(stage = CaptureStage.Viewfinder, justKept = label)
                }
                refresh(function)
            }.onFailure { e ->
                _state.update {
                    it.copy(error = e.message ?: "Could not save that envelope.")
                }
            }
        }
    }

    /** Retake and Cancel do the same thing; they are separate so the operator never has to think about it. */
    fun onRetake() = discardAndReturn()

    fun onCancel() = discardAndReturn()

    private fun discardAndReturn() {
        val review = _state.value.stage as? CaptureStage.Review ?: return
        _state.update { it.copy(stage = CaptureStage.Viewfinder, justKept = null) }
        viewModelScope.launch { repo.discard(review.staged) }
    }

    fun onUndo() {
        val function = _state.value.function ?: return
        if (_state.value.stage != CaptureStage.Viewfinder) return
        viewModelScope.launch {
            repo.undoLast(function)
            _state.update { it.copy(justKept = null) }
            refresh(function)
        }
    }

    fun onErrorShown() = _state.update { it.copy(error = null) }

    fun onJustKeptShown() = _state.update { it.copy(justKept = null) }

    class Factory(
        private val repo: AaherRepository,
        private val functionId: Long,
        private val retakeEntryId: Long? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CaptureViewModel(repo, functionId, retakeEntryId) as T
    }
}
