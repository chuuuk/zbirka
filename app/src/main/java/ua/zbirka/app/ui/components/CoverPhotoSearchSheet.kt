package ua.zbirka.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.zbirka.app.R
import ua.zbirka.app.data.remote.WebImageCandidate
import ua.zbirka.app.data.remote.WebImageSearchClient
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.net.HttpURLConnection
import java.net.URL

/**
 * In-app ModalBottomSheet for searching dish cover photos on the web without leaving Zbirka.
 * Auto-populates the search query with the recipe title, renders a 2-column live photo grid,
 * and caches the selected photo locally for full offline availability.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverPhotoSearchSheet(
    initialQuery: String,
    onSearchPhotos: suspend (query: String) -> Result<List<WebImageCandidate>>,
    onDownloadCover: suspend (imageUrl: String) -> Result<String>,
    onCoverSelected: (localCoverPath: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember(initialQuery) { mutableStateOf(initialQuery.trim()) }
    var results by remember { mutableStateOf<List<WebImageCandidate>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var hasSearchedOnce by remember { mutableStateOf(false) }
    var failedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastSearchedNormalized by remember { mutableStateOf("") }

    fun triggerSearch(targetQuery: String, hideKeyboard: Boolean = false, force: Boolean = false) {
        val clean = targetQuery.trim()
        if (clean.length < 2) return
        val normalized = ua.zbirka.app.domain.policy.UkrainianSearchNormalizer.normalize(clean)
        if (!force && normalized == lastSearchedNormalized && (isSearching || hasSearchedOnce)) return
        lastSearchedNormalized = normalized
        if (hideKeyboard) keyboardController?.hide()
        scope.launch {
            isSearching = true
            searchError = null
            hasSearchedOnce = true
            onSearchPhotos(clean).onSuccess { list ->
                failedIds = emptySet()
                results = list
            }.onFailure { err ->
                searchError = err.message
                results = emptyList()
            }
            isSearching = false
        }
    }

    // Live debounced auto-search (450ms) deduplicated by normalized query
    LaunchedEffect(query) {
        val clean = query.trim()
        if (clean.length >= 2) {
            delay(450L)
            triggerSearch(clean, hideKeyboard = false, force = false)
        }
    }

    val suggestionChips = remember(initialQuery) {
        WebImageSearchClient.buildSuggestionChips(initialQuery)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetMediumTop,
        containerColor = colors.surface,
        contentColor = colors.ink,
        contentWindowInsets = { WindowInsets.ime },
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.sm, bottom = spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = sizes.sheetHandleWidth, height = sizes.sheetHandleHeight)
                        .clip(CircleShape)
                        .background(colors.outlineStrong.copy(alpha = 0.45f)),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.80f)
                .windowInsetsPadding(WindowInsets.ime)
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.cover_search_sheet_title),
                style = typography.sectionHeading,
                color = colors.ink,
            )

            // Editable search input pre-seeded with the recipe title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = sizes.searchBarHeight)
                        .clip(shapes.card)
                        .background(colors.background)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.cover_search_hint),
                                style = typography.body,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = typography.body.copy(color = colors.ink),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { triggerSearch(query, hideKeyboard = true) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(sizes.stepBadge)
                                .clip(CircleShape)
                                .clickable { query = "" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = colors.inkMuted,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(sizes.searchBarHeight)
                        .clip(shapes.button)
                        .background(if (query.isNotBlank() && !isSearching) colors.accent else colors.surfaceMuted)
                        .clickable(enabled = query.isNotBlank() && !isSearching) { triggerSearch(query, hideKeyboard = true) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cover_search_photo_action),
                        tint = if (query.isNotBlank() && !isSearching) colors.onAccent else colors.inkMuted,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                }
            }

            // Quick tappable query suggestion chips (with horizontal padding so first chip never clips)
            if (suggestionChips.size > 1) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = spacing.xxs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    lazyRowItems(suggestionChips, key = { it }) { chip ->
                        val active = query.trim().equals(chip, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(if (active) colors.accent else colors.background)
                                .border(
                                    sizes.borderThin,
                                    if (active) colors.accent else colors.cardBorder,
                                    shapes.chip,
                                )
                                .clickable {
                                    query = chip
                                    triggerSearch(chip, hideKeyboard = true)
                                }
                                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                        ) {
                            Text(
                                text = chip,
                                style = typography.caption,
                                color = if (active) colors.onAccent else colors.ink,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    isSearching -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = sizes.borderAccent,
                            )
                        }
                    }
                    searchError != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(spacing.lg),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterVertically),
                        ) {
                            Text(
                                text = stringResource(R.string.cover_search_error),
                                style = typography.body,
                                color = colors.inkMuted,
                                textAlign = TextAlign.Center,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .background(colors.accent)
                                    .clickable { triggerSearch(query) }
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                            ) {
                                Text(
                                    text = stringResource(R.string.cover_search_retry),
                                    style = typography.chip,
                                    color = colors.onAccent,
                                )
                            }
                        }
                    }
                    hasSearchedOnce && results.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(spacing.lg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.cover_search_empty),
                                style = typography.body,
                                color = colors.inkMuted,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    else -> {
                        val visibleResults = remember(results, failedIds) {
                            results.filterNot { it.id in failedIds }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(bottom = spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(visibleResults, key = { it.id }) { candidate ->
                                val isDownloading = downloadingId == candidate.id
                                WebImageGridTile(
                                    candidate = candidate,
                                    isDownloading = isDownloading,
                                    enabled = downloadingId == null,
                                    onLoadFailed = { failedIds = failedIds + candidate.id },
                                    onClick = {
                                        scope.launch {
                                            downloadingId = candidate.id
                                            onDownloadCover(candidate.fullImageUrl)
                                                .onSuccess { localPath ->
                                                    downloadingId = null
                                                    onCoverSelected(localPath)
                                                    onDismiss()
                                                }
                                                .onFailure {
                                                    downloadingId = null
                                                    searchError = "download_failed"
                                                }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface CoverTileState {
    data object Loading : CoverTileState
    data class Loaded(val bitmap: ImageBitmap) : CoverTileState
    data object Failed : CoverTileState
}

private const val COVER_BROWSER_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

private fun downloadPreviewBitmap(urlString: String): ImageBitmap? = runCatching {
    val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 4_000
        readTimeout = 4_500
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", COVER_BROWSER_USER_AGENT)
        setRequestProperty("Accept", "image/webp,image/apng,image/*,*/*;q=0.8")
    }
    try {
        if (conn.responseCode in 200..299) {
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return@runCatching null
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                ?: BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } else {
            null
        }
    } finally {
        conn.disconnect()
    }
}.getOrNull()

@Composable
private fun WebImageGridTile(
    candidate: WebImageCandidate,
    isDownloading: Boolean,
    enabled: Boolean,
    onLoadFailed: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val shapes = ZbirkaTheme.shapes
    val sizes = ZbirkaTheme.sizes

    val tileState by produceState<CoverTileState>(initialValue = CoverTileState.Loading, key1 = candidate.thumbnailUrl) {
        value = CoverTileState.Loading
        val loaded = withContext(Dispatchers.IO) {
            downloadPreviewBitmap(candidate.thumbnailUrl)
                ?: candidate.fullImageUrl.takeIf { it != candidate.thumbnailUrl }?.let { downloadPreviewBitmap(it) }
        }
        if (loaded != null) {
            value = CoverTileState.Loaded(loaded)
        } else {
            value = CoverTileState.Failed
            onLoadFailed()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.15f)
            .clip(shapes.card)
            .background(colors.surfaceMuted)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .clickable(enabled = enabled && tileState !is CoverTileState.Failed, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when (val state = tileState) {
            is CoverTileState.Loaded -> {
                Image(
                    bitmap = state.bitmap,
                    contentDescription = candidate.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            CoverTileState.Loading -> {
                CircularProgressIndicator(
                    color = colors.accent.copy(alpha = 0.5f),
                    strokeWidth = sizes.borderThin,
                    modifier = Modifier.size(sizes.iconMd),
                )
            }
            CoverTileState.Failed -> {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = null,
                    tint = colors.inkMuted.copy(alpha = 0.5f),
                    modifier = Modifier.size(sizes.iconLg),
                )
            }
        }

        if (isDownloading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.scrim),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = colors.onAccent,
                    strokeWidth = sizes.borderAccent,
                    modifier = Modifier.size(sizes.iconLg),
                )
            }
        }
    }
}
