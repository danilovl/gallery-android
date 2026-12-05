package danilovl.gallery.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * View mode: while [active], the app shows only the photos in [selected].
 * Leaving the mode or changing the list requires device authentication (handled by the UI).
 */
@Immutable
data class ShowcaseState(
    val active: Boolean,
    val selected: Set<Long>
)

/** Persists [ShowcaseState] so view mode survives app restarts. */
class ShowcaseStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        ShowcaseState(
            active = prefs.getBoolean(KEY_ACTIVE, false),
            selected = prefs.getStringSet(KEY_SELECTED, null)
                .orEmpty()
                .mapNotNullTo(HashSet()) { it.toLongOrNull() }
        )
    )
    val state: StateFlow<ShowcaseState> = _state.asStateFlow()

    fun setActive(active: Boolean) {
        // commit: the mode must not be lost if the process is killed right after entering it.
        prefs.edit(commit = true) { putBoolean(KEY_ACTIVE, active) }
        _state.update { it.copy(active = active) }
    }

    fun setSelected(ids: Set<Long>) {
        prefs.edit { putStringSet(KEY_SELECTED, ids.mapTo(HashSet()) { it.toString() }) }
        _state.update { it.copy(selected = ids) }
    }

    private companion object {
        const val PREFS_NAME = "showcase"
        const val KEY_ACTIVE = "active"
        const val KEY_SELECTED = "selected"
    }
}
