package com.miaowufm.player.ui.comic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.ui.common.AppCard
import com.miaowufm.player.ui.common.AppListItemSurface
import com.miaowufm.player.ui.common.AppDimens
import com.miaowufm.player.ui.common.AppEmptyState
import com.miaowufm.player.ui.common.AppErrorState
import com.miaowufm.player.ui.common.AppMediaCover
import com.miaowufm.player.ui.common.AppMediaTitle
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.AppScaffold
import com.miaowufm.player.ui.common.MiaoWuVisualScene
import com.miaowufm.player.ui.common.MiaoWuPortraitCoverAspectRatio
import com.miaowufm.player.ui.common.AppSemanticPill
import com.miaowufm.player.ui.common.AppSemanticPillKind
import com.miaowufm.player.ui.common.AppStatusPill

@Composable
fun ComicListScreen(
    comics: List<DramaItem>,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onRetry: () -> Unit,
    bottomContentPadding: Dp = 0.dp
) {
    AppScaffold(title = "漫画馆", onBack = onBack) { padding ->
        when {
            isLoading -> ComicLoadingIndicator(modifier = Modifier.fillMaxSize().padding(padding))
            !error.isNullOrBlank() -> AppErrorState(message = error, onRetry = onRetry, modifier = Modifier.padding(padding))
            comics.isEmpty() -> AppEmptyState(title = "\u6682\u65e0\u6f2b\u753b\u6570\u636e", modifier = Modifier.padding(padding))
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 150.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(
                    start = AppDimens.PagePadding,
                    end = AppDimens.PagePadding,
                    top = AppDimens.SectionGap,
                    bottom = AppDimens.SectionGap + bottomContentPadding
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(AppDimens.SectionGap)
            ) {
                items(comics, key = { it.dramaId }) { comic ->
                    ComicGridCard(comic = comic, onClick = { onNavigateToDetail(comic.dramaId) })
                }
            }
        }
    }
}

@Composable
fun ComicListItem(
    comic: DramaItem,
    onClick: () -> Unit,
    coverShape: Shape = MaterialTheme.shapes.large
) {
    AppListItemSurface(onClick = onClick) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            AppMediaCover(
                model = comic.displayCoverUrl,
                contentDescription = comic.name,
                modifier = Modifier.width(84.dp).aspectRatio(MiaoWuPortraitCoverAspectRatio),
                shape = coverShape,
                contentScale = ContentScale.Crop,
                placeholderIcon = MiaoWuIcons.Comic,
                backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                iconTint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AppMediaTitle(
                    text = comic.name.ifBlank { "未命名漫画" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                comic.dramaLabelNameList
                    ?.firstOrNull { it.isNotBlank() }
                    ?.let { label ->
                        Text(
                            label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                comic.synopsis?.takeIf { it.isNotBlank() }?.let { synopsis ->
                    Text(
                        synopsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    if (comic.dramaSeriesTotal > 0) {
                        AppStatusPill(text = "${comic.dramaSeriesTotal}话")
                    }
                    if (comic.playNum > 0) {
                        AppStatusPill(text = "${comic.playNum}阅读")
                    }
                }
            }
        }
    }
}

@Composable
fun ComicGridCard(comic: DramaItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(7.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth().aspectRatio(MiaoWuPortraitCoverAspectRatio),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            ) {
                Box {
                    AppMediaCover(
                        model = comic.displayCoverUrl,
                        contentDescription = comic.name,
                        modifier = Modifier.fillMaxSize(),
                        shape = MaterialTheme.shapes.large,
                        contentScale = ContentScale.Crop,
                        placeholderIcon = MiaoWuIcons.Comic,
                        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        iconTint = MaterialTheme.colorScheme.primary
                    )
                    AppSemanticPill(
                        text = if (comic.dramaSeriesTotal > 0) "${comic.dramaSeriesTotal}话" else "漫画",
                        kind = AppSemanticPillKind.EpisodeCount,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.Center
            ) {
                AppMediaTitle(
                    text = comic.name.ifBlank { "未命名漫画" },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
