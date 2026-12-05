package danilovl.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import danilovl.gallery.data.GalleryIndex
import danilovl.gallery.data.PhotoRepository
import danilovl.gallery.data.ShowcaseState
import danilovl.gallery.data.ShowcaseStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface GalleryUiState {
    data object Loading : GalleryUiState

    /**
     * @param index what the screens show: the whole library, or only the chosen photos in view mode.
     * @param library the whole library, for the photo picker.
     */
    data class Content(
        val index: GalleryIndex,
        val library: GalleryIndex,
        val showcase: ShowcaseState
    ) : GalleryUiState
}

class GalleryViewModel(
    private val repo: PhotoRepository,
    private val showcase: ShowcaseStore
) : ViewModel() {

    private val library = MutableStateFlow<GalleryIndex?>(null)

    val state: StateFlow<GalleryUiState> =
        combine(library.filterNotNull(), showcase.state) { library, showcase ->
            val index = if (showcase.active) {
                GalleryIndex.build(library.all.filter { it.id in showcase.selected })
            } else {
                library
            }
            GalleryUiState.Content(index, library, showcase)
        }
            .flowOn(Dispatchers.Default)
            .stateIn<GalleryUiState>(viewModelScope, SharingStarted.Eagerly, GalleryUiState.Loading)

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
                    library.value = withContext(Dispatchers.Default) { GalleryIndex.build(photos) }
                }
        }
    }

    fun refresh() {
        refreshRequests.tryEmit(Unit)
    }

    fun enterShowcase() = showcase.setActive(true)

    fun exitShowcase() = showcase.setActive(false)

    fun setShowcasePhotos(ids: Set<Long>) = showcase.setSelected(ids)

    companion object {
        private const val CHANGE_DEBOUNCE_MS = 500L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as GalleryApplication
                GalleryViewModel(app.photoRepository, app.showcaseStore)
            }
        }
    }
}
