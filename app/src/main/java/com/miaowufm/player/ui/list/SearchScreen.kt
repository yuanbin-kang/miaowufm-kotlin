package com.miaowufm.player.ui.list

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.ui.MainViewModel
import com.miaowufm.player.ui.SearchTarget
import com.miaowufm.player.ui.book.BookListItem
import com.miaowufm.player.ui.comic.ComicListItem
import com.miaowufm.player.ui.common.AppChoiceChip
import com.miaowufm.player.ui.common.AppSearchEmptyState
import com.miaowufm.player.ui.common.AppInlineErrorState
import com.miaowufm.player.ui.common.FanjiaoLoadingOverlay
import com.miaowufm.player.ui.common.AppMediaCover
import com.miaowufm.player.ui.common.AppMediaTitle
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.AppSectionHeader
import com.miaowufm.player.ui.common.AppStatusPill
import com.miaowufm.player.ui.common.AppSearchField
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuScreenBackground
import com.miaowufm.player.ui.common.appSilentClickable

private const val SEARCH_HISTORY_PREF = "miaowu_search_history"
private const val SEARCH_HISTORY_KEY = "keywords"
private const val SEARCH_HISTORY_LIMIT = 24

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToComicDetail: (String) -> Unit,
    onNavigateToBookReader: (String) -> Unit
) {
    val state by viewModel.searchState.collectAsStateWithLifecycle()
    val discoveryState by viewModel.listState.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf(state.keyword) }
    var target by rememberSaveable { mutableStateOf(state.target) }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    var searchHistory by remember { mutableStateOf(loadSearchHistory(context)) }
    val isInitialPageLoading = !state.hasSearched && !state.isHotSearchLoaded

    LaunchedEffect(Unit) {
        viewModel.loadHotSearch(forceRefresh = true)
        if (discoveryState.items.isEmpty()) viewModel.loadDramaList(refresh = true)
        searchHistory = loadSearchHistory(context)
    }

    fun submitSearch(keyword: String = query) {
        val trimmed = keyword.trim()
        if (trimmed.isNotBlank()) {
            query = trimmed
            searchHistory = saveSearchHistory(context, trimmed)
            focusManager.clearFocus()
            viewModel.search(trimmed, target)
        }
    }

    MiaoWuScreenBackground {
        Box(Modifier.fillMaxSize()) {
            Scaffold(containerColor = Color.Transparent) { padding ->
                Column(Modifier.fillMaxSize().padding(padding)) {
                    SearchHeader(
                        query = query,
                        onQueryChange = { value ->
                            query = value
                            if (value.isBlank()) viewModel.clearSearch(target)
                        },
                        onBack = onBack,
                        onSearch = { submitSearch() }
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 18.dp, top = 8.dp, end = 18.dp, bottom = 126.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (state.hasSearched) {
                            item {
                                SearchTargetTabs(
                                    selected = target,
                                    onSelected = { next ->
                                        target = next
                                        if (query.isNotBlank()) viewModel.search(query, next)
                                        else viewModel.clearSearch(next)
                                    }
                                )
                            }
                        }

                        if (!state.hasSearched && searchHistory.isNotEmpty()) {
                            item {
                                SearchChipSection(
                                    title = "搜索历史",
                                    values = searchHistory.take(12),
                                    actionText = "清空",
                                    onAction = {
                                        clearSearchHistory(context)
                                        searchHistory = emptyList()
                                    },
                                    onClick = { submitSearch(it) }
                                )
                            }
                        }

                        if (!state.hasSearched && state.hotKeywords.isNotEmpty()) {
                            item {
                                HotSearchRanking(
                                    keywords = state.hotKeywords.take(10),
                                    onClick = { submitSearch(it.removePrefix("#")) }
                                )
                            }
                        }

                        if (!state.hasSearched && discoveryState.items.isNotEmpty()) {
                            item {
                                PopularDiscoverSection(
                                    items = discoveryState.items.take(8),
                                    onClick = onNavigateToDetail
                                )
                            }
                        }

                        when {
                            state.isLoading -> Unit
                            state.error != null -> item {
                                AppInlineErrorState(state.error ?: "搜索失败", onRetry = { submitSearch() })
                            }
                            state.hasSearched && state.target == SearchTarget.Drama && state.items.isEmpty() -> item {
                                AppSearchEmptyState(modifier = Modifier.fillParentMaxHeight(0.60f))
                            }
                            state.hasSearched && state.target == SearchTarget.Comic && state.comicItems.isEmpty() -> item {
                                AppSearchEmptyState(modifier = Modifier.fillParentMaxHeight(0.60f))
                            }
                            state.hasSearched && state.target == SearchTarget.Book && state.bookItems.isEmpty() -> item {
                                AppSearchEmptyState(modifier = Modifier.fillParentMaxHeight(0.60f))
                            }
                            state.target == SearchTarget.Drama && state.items.isNotEmpty() -> {
                                item { ResultCountChip(total = state.total, label = "广播剧") }
                                itemsIndexed(state.items, key = { index, item -> item.dramaId.ifBlank { "search_$index" } }) { _, item ->
                                    DramaListItem(item = item, onClick = { onNavigateToDetail(item.dramaId) })
                                }
                            }
                            state.target == SearchTarget.Comic && state.comicItems.isNotEmpty() -> {
                                item { ResultCountChip(total = state.total, label = "漫画") }
                                itemsIndexed(state.comicItems, key = { index, item -> item.dramaId.ifBlank { "comic_search_$index" } }) { _, item ->
                                    ComicListItem(
                                        comic = item,
                                        onClick = { onNavigateToComicDetail(item.dramaId) },
                                        coverShape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                            state.target == SearchTarget.Book && state.bookItems.isNotEmpty() -> {
                                item { ResultCountChip(total = state.total, label = "小说") }
                                itemsIndexed(state.bookItems, key = { index, item -> item.bookId.ifBlank { "book_search_$index" } }) { _, item ->
                                    BookListItem(
                                        book = item,
                                        onClick = { onNavigateToBookReader(item.bookId) },
                                        coverShape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (isInitialPageLoading || state.isLoading) {
                FanjiaoLoadingOverlay()
            }
        }
    }
}

@Composable
private fun SearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onSearch: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, end = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        AppSearchField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f),
            placeholder = "搜剧集、漫画或小说",
            leadingIcon = {
                Icon(
                    MiaoWuIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            },
            trailingIcon = if (query.isNotEmpty()) ({
                AppPlainIconButton(
                    icon = MiaoWuIcons.Clear,
                    contentDescription = "清空",
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(34.dp),
                    iconSize = 15.dp
                )
            }) else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() })
        )
        Text(
            text = "取消",
            modifier = Modifier.appSilentClickable(onClick = onBack).padding(vertical = 9.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SearchTargetTabs(selected: SearchTarget, onSelected: (SearchTarget) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        SearchTarget.entries.forEach { target ->
            AppChoiceChip(
                text = target.label,
                selected = target == selected,
                onClick = { onSelected(target) }
            )
        }
    }
}

@Composable
private fun HotSearchRanking(keywords: List<String>, onClick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppSectionHeader(title = "热门搜索")
        keywords.chunked(2).forEachIndexed { rowIndex, rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowItems.forEachIndexed { columnIndex, keyword ->
                    val rank = rowIndex * 2 + columnIndex + 1
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .appSilentClickable { onClick(keyword) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(23.dp),
                            shape = RoundedCornerShape(7.dp),
                            color = when (rank) {
                                1 -> Color(0xFFFF5F6D)
                                2 -> Color(0xFFFF9E57)
                                3 -> Color(0xFFFFC05C)
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    rank.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (rank <= 3) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(keyword, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PopularDiscoverSection(items: List<DramaItem>, onClick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppSectionHeader(title = "本周热播", subtitle = "大家最近都在听的优质内容")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(items, key = { it.dramaId }) { item ->
                Column(
                    modifier = Modifier.width(154.dp).appSilentClickable { onClick(item.dramaId) },
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box {
                        AppMediaCover(
                            model = item.displayCoverUrl,
                            contentDescription = item.name,
                            modifier = Modifier.fillMaxWidth().height(92.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentScale = ContentScale.Crop
                        )
                        Surface(
                            modifier = Modifier.align(Alignment.BottomStart).padding(7.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text("热门", Modifier.padding(horizontal = 7.dp, vertical = 3.dp), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    AppMediaTitle(text = item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SearchChipSection(
    title: String,
    values: List<String>,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    onClick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        AppSectionHeader(title = title, actionText = actionText, onAction = onAction)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            values.forEach { value ->
                AppChoiceChip(text = value, selected = false, onClick = { onClick(value) })
            }
        }
    }
}

@Composable
private fun ResultCountChip(total: Long, label: String) {
    AppStatusPill(text = "共找到 $total 个${label}结果")
}

private fun loadSearchHistory(context: Context): List<String> {
    val raw = context.getSharedPreferences(SEARCH_HISTORY_PREF, Context.MODE_PRIVATE)
        .getString(SEARCH_HISTORY_KEY, "")
        .orEmpty()
    return raw.split("\n")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(SEARCH_HISTORY_LIMIT)
}

private fun saveSearchHistory(context: Context, keyword: String): List<String> {
    val normalized = keyword.trim()
    if (normalized.isBlank()) return loadSearchHistory(context)
    val next = (listOf(normalized) + loadSearchHistory(context))
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(SEARCH_HISTORY_LIMIT)
    context.getSharedPreferences(SEARCH_HISTORY_PREF, Context.MODE_PRIVATE)
        .edit()
        .putString(SEARCH_HISTORY_KEY, next.joinToString("\n"))
        .apply()
    return next
}

private fun clearSearchHistory(context: Context) {
    context.getSharedPreferences(SEARCH_HISTORY_PREF, Context.MODE_PRIVATE)
        .edit()
        .remove(SEARCH_HISTORY_KEY)
        .apply()
}

