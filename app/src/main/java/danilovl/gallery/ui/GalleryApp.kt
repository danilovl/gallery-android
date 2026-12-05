package danilovl.gallery.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import danilovl.gallery.GalleryUiState
import danilovl.gallery.GalleryViewModel
import danilovl.gallery.R
import danilovl.gallery.data.GalleryIndex
import danilovl.gallery.data.ShowcaseState
import danilovl.gallery.ui.icons.GalleryIcons
import danilovl.gallery.ui.screens.DayScreen
import danilovl.gallery.ui.screens.MonthScreen
import danilovl.gallery.ui.screens.OnThisDayScreen
import danilovl.gallery.ui.screens.ShowcaseEditorScreen
import danilovl.gallery.ui.screens.TimelineScreen
import danilovl.gallery.util.LocaleHelper
import danilovl.gallery.util.MediaAccess
import danilovl.gallery.util.MediaPermissions
import danilovl.gallery.util.rememberDeviceAuth
import kotlinx.coroutines.launch

private enum class Tab(@get:StringRes val titleRes: Int, val icon: ImageVector) {
    SETTINGS(R.string.tab_settings, GalleryIcons.Language),
    ON_THIS_DAY(R.string.tab_on_this_day, GalleryIcons.Calendar),
    DAY(R.string.tab_day, GalleryIcons.Day),
    MONTH(R.string.tab_month, GalleryIcons.Month),
    TIMELINE(R.string.tab_timeline, GalleryIcons.Timeline)
}

@Composable
fun GalleryApp(
    viewModel: GalleryViewModel,
    onLanguageSelected: (String) -> Unit
) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(MediaPermissions.access(context)) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        access = MediaPermissions.access(context)
        // In partial mode the level may stay the same while the selection changed.
        if (access != MediaAccess.NONE) viewModel.refresh()
    }

    val auth = rememberDeviceAuth()
    var canLock by remember { mutableStateOf(auth.isAvailable) }

    // The user can change access and the screen lock in system settings while the app is in background.
    LifecycleResumeEffect(Unit) {
        access = MediaPermissions.access(context)
        canLock = auth.isAvailable
        onPauseOrDispose { }
    }

    LaunchedEffect(access) {
        if (access != MediaAccess.NONE) viewModel.start()
    }

    val pagerState = rememberPagerState(initialPage = Tab.ON_THIS_DAY.ordinal) { Tab.entries.size }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var editing by rememberSaveable { mutableStateOf(false) }

    val exitTitle = stringResource(R.string.showcase_exit)
    val editTitle = stringResource(R.string.showcase_select)
    val showcaseActive = (state as? GalleryUiState.Content)?.showcase?.active == true

    val exitShowcase: () -> Unit = { auth.authenticate(exitTitle) { viewModel.exitShowcase() } }
    // Always confirmed, so nobody can change the list while the phone is unlocked in someone else's hands.
    val editShowcase: () -> Unit = { auth.authenticate(editTitle) { editing = true } }
    val enterShowcase: () -> Unit = {
        viewModel.enterShowcase()
        // "On this day" is usually empty for a small selection: start on the full list.
        scope.launch { pagerState.animateScrollToPage(Tab.TIMELINE.ordinal) }
    }

    Scaffold { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        ) {
            if (access == MediaAccess.NONE) {
                PermissionScreen { launcher.launch(MediaPermissions.toRequest) }
                return@Box
            }

            val content = state as? GalleryUiState.Content
            if (editing && content != null) {
                ShowcaseEditorScreen(
                    library = content.library.all,
                    initialSelection = content.showcase.selected,
                    onDone = {
                        viewModel.setShowcasePhotos(it)
                        editing = false
                    },
                    onCancel = { editing = false }
                )
                return@Box
            }

            Column(Modifier.fillMaxSize()) {
                // In view mode a guest must not be able to change the photo access.
                if (access == MediaAccess.PARTIAL && !showcaseActive) {
                    PartialAccessBar { launcher.launch(MediaPermissions.toRequest) }
                }
                Box(Modifier.weight(1f)) {
                    when (val s = state) {
                        GalleryUiState.Loading -> CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )

                        is GalleryUiState.Content -> TabsPager(
                            index = s.index,
                            pagerState = pagerState,
                            settings = {
                                SettingsScreen(
                                    showcase = s.showcase,
                                    library = s.library,
                                    canLock = canLock,
                                    onEnter = enterShowcase,
                                    onExit = exitShowcase,
                                    onEdit = editShowcase,
                                    onLanguageSelected = onLanguageSelected
                                )
                            }
                        )
                    }
                }
            }

            PagerIndicator(
                count = Tab.entries.size,
                currentPage = pagerState.currentPage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            )

            if (showcaseActive) {
                ShowcaseLockButton(
                    onClick = exitShowcase,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun TabsPager(
    index: GalleryIndex,
    pagerState: androidx.compose.foundation.pager.PagerState,
    settings: @Composable () -> Unit
) {
    val stateHolder = rememberSaveableStateHolder()
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 1
    ) { page ->
        val tab = Tab.entries[page]
        stateHolder.SaveableStateProvider(tab) {
            when (tab) {
                Tab.SETTINGS -> settings()
                Tab.ON_THIS_DAY -> OnThisDayScreen(index)
                Tab.DAY -> DayScreen(index.byDayOfWeek)
                Tab.MONTH -> MonthScreen(index.byMonth)
                Tab.TIMELINE -> TimelineScreen(index.all)
            }
        }
    }
}

@Composable
private fun PartialAccessBar(onManage: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.permission_partial),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onManage) { Text(stringResource(R.string.permission_manage)) }
    }
}

@Composable
private fun PagerIndicator(
    count: Int,
    currentPage: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { iteration ->
            val color = if (currentPage == iteration) {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            }
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(color, CircleShape)
            )
        }
    }
}

@Composable
private fun ShowcaseLockButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = GalleryIcons.Lock,
            contentDescription = stringResource(R.string.showcase_exit),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsScreen(
    showcase: ShowcaseState,
    library: GalleryIndex,
    canLock: Boolean,
    onEnter: () -> Unit,
    onExit: () -> Unit,
    onEdit: () -> Unit,
    onLanguageSelected: (String) -> Unit
) {
    val context = LocalContext.current
    val current = remember { LocaleHelper.effectiveLanguage(context) }
    // Ids of deleted photos may stay in the selection: count only the existing ones.
    val selectedCount = remember(library, showcase.selected) {
        library.all.count { it.id in showcase.selected }
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "showcase") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsTitle(stringResource(R.string.showcase_title))
                Text(
                    text = stringResource(
                        if (showcase.active) R.string.showcase_active else R.string.showcase_description
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(R.string.showcase_selected_count, selectedCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                if (!showcase.active && !canLock) {
                    Text(
                        text = stringResource(R.string.showcase_no_lock),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.showcase_select))
                }
                if (showcase.active) {
                    Button(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.showcase_exit))
                    }
                } else {
                    Button(
                        onClick = onEnter,
                        enabled = canLock && selectedCount > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.showcase_enter))
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp)
        }

        item(key = "language") {
            Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)) {
                SettingsTitle(stringResource(R.string.tab_language))
            }
        }

        items(LocaleHelper.languages, key = { it.code }) { language ->
            val isSelected = language.code == current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLanguageSelected(language.code) }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.label,
                    style = MaterialTheme.typography.bodyMedium
                )
                RadioButton(
                    selected = isSelected,
                    onClick = { onLanguageSelected(language.code) },
                    modifier = Modifier.size(36.dp),
                    colors = RadioButtonDefaults.colors(
                        selectedColor = MaterialTheme.colorScheme.onSurface,
                        unselectedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                )
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
        }
    }
}

@Composable
private fun SettingsTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun PermissionScreen(onRequest: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.permission_rationale),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRequest) { Text(stringResource(R.string.permission_grant)) }
    }
}
