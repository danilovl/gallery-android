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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import danilovl.gallery.GalleryUiState
import danilovl.gallery.GalleryViewModel
import danilovl.gallery.R
import danilovl.gallery.data.GalleryIndex
import danilovl.gallery.ui.icons.GalleryIcons
import danilovl.gallery.ui.screens.DayScreen
import danilovl.gallery.ui.screens.MonthScreen
import danilovl.gallery.ui.screens.OnThisDayScreen
import danilovl.gallery.ui.screens.TimelineScreen
import danilovl.gallery.util.LocaleHelper
import danilovl.gallery.util.MediaAccess
import danilovl.gallery.util.MediaPermissions

private enum class Tab(@get:StringRes val titleRes: Int, val icon: ImageVector) {
    LANGUAGE(R.string.tab_language, GalleryIcons.Language),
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

    // The user can change access in system settings while the app is in background.
    LifecycleResumeEffect(Unit) {
        access = MediaPermissions.access(context)
        onPauseOrDispose { }
    }

    LaunchedEffect(access) {
        if (access != MediaAccess.NONE) viewModel.start()
    }

    val pagerState = rememberPagerState(initialPage = Tab.ON_THIS_DAY.ordinal) { Tab.entries.size }
    val state by viewModel.state.collectAsStateWithLifecycle()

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

            Column(Modifier.fillMaxSize()) {
                if (access == MediaAccess.PARTIAL) {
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
                            onLanguageSelected = onLanguageSelected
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
        }
    }
}

@Composable
private fun TabsPager(
    index: GalleryIndex,
    pagerState: androidx.compose.foundation.pager.PagerState,
    onLanguageSelected: (String) -> Unit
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
                Tab.LANGUAGE -> LanguageScreen(onLanguageSelected)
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
private fun LanguageScreen(onLanguageSelected: (String) -> Unit) {
    val context = LocalContext.current
    val current = remember { LocaleHelper.effectiveLanguage(context) }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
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
