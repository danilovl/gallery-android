package danilovl.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import danilovl.gallery.data.GalleryIndex
import danilovl.gallery.data.PhotoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface GalleryUiState {
    data object Loading : GalleryUiState
    data class Content(val index: GalleryIndex) : GalleryUiState
}

class GalleryViewModel(private val repo: PhotoRepository) : ViewModel() {

    private val _state = MutableStateFlow<GalleryUiState>(GalleryUiState.Loading)
    val state: StateFlow<GalleryUiState> = _state.asStateFlow()

    private val refreshRequests = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private var started = false

    /**
     * Starts loading and observing the library. Safe to call repeatedly:
     * later calls just trigger a reload (e.g. after the permission level changed).
     */
    @OptIn(FlowPreview::class)
    fun start() {
        if (started) {
            refresh()
            return
        }
        started = true
        viewModelScope.launch {
            merge(repo.changes().debounce(CHANGE_DEBOUNCE_MS), refreshRequests)
                .onStart { emit(Unit) }
                .conflate()
                .collect {
                    val photos = withContext(Dispatchers.IO) { repo.loadPhotos() }
                    val index = withContext(Dispatchers.Default) { GalleryIndex.build(photos) }
                    _state.value = GalleryUiState.Content(index)
                }
        }
    }

    fun refresh() {
        refreshRequests.tryEmit(Unit)
    }

    companion object {
        private const val CHANGE_DEBOUNCE_MS = 500L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as GalleryApplication
                GalleryViewModel(app.photoRepository)
            }
        }
    }
}
