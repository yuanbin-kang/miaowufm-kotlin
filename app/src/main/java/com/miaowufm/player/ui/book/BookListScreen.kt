package com.miaowufm.player.ui.book

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.miaowufm.player.data.model.BookItem
import com.miaowufm.player.ui.common.AppDimens
import com.miaowufm.player.ui.common.AppEmptyState
import com.miaowufm.player.ui.common.AppErrorState
import com.miaowufm.player.ui.common.AppListItemSurface
import com.miaowufm.player.ui.common.AppLoadingState
import com.miaowufm.player.ui.common.AppScaffold
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.AppStatusPill
import com.miaowufm.player.ui.common.MiaoWuVisualScene
import com.miaowufm.player.ui.common.MiaoWuPortraitCoverAspectRatio
import com.miaowufm.player.ui.common.AppMediaCover
import com.miaowufm.player.ui.common.AppMediaTitle

@Composable
fun BookListScreen(
    books: List<BookItem>,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToReader: (String) -> Unit,
    onRetry: () -> Unit,
    bottomContentPadding: Dp = 0.dp
) {
    AppScaffold(title = "小说馆", onBack = onBack) { padding ->
        when {
            isLoading -> AppLoadingState(modifier = Modifier.padding(padding))
            !error.isNullOrBlank() -> AppErrorState(message = error, onRetry = onRetry, modifier = Modifier.padding(padding))
            books.isEmpty() -> AppEmptyState(title = "\u6682\u65e0\u5c0f\u8bf4\u6570\u636e", modifier = Modifier.padding(padding))
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 320.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(
                    start = AppDimens.PagePadding,
                    end = AppDimens.PagePadding,
                    top = AppDimens.SectionGap,
                    bottom = AppDimens.SectionGap + bottomContentPadding
                ),
                horizontalArrangement = Arrangement.spacedBy(AppDimens.ItemGap),
                verticalArrangement = Arrangement.spacedBy(AppDimens.ItemGap)
            ) {
                items(books, key = { it.bookId }) { book ->
                    BookListItem(
                        book = book,
                        onClick = { onNavigateToDetail(book.bookId) }
                    )
                }
            }
        }
    }
}

@Composable
fun BookListItem(
    book: BookItem,
    onClick: () -> Unit,
    coverShape: Shape = MaterialTheme.shapes.large
) {
    AppListItemSurface(onClick = onClick) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            AppMediaCover(
                model = book.displayCoverUrl,
                contentDescription = book.bookName,
                modifier = Modifier.width(84.dp).aspectRatio(MiaoWuPortraitCoverAspectRatio),
                shape = coverShape,
                contentScale = ContentScale.Crop,
                placeholderIcon = MiaoWuIcons.Book,
                backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                iconTint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AppMediaTitle(
                    text = book.bookName.ifBlank { "未命名小说" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (book.authorName.isNotBlank()) {
                    Text(
                        "作者 · ${book.authorName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (book.bookDesc.isNotBlank()) {
                    Text(
                        book.bookDesc,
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
                    if (book.wordCount > 0) {
                        AppStatusPill(text = "${book.wordCount / 10000}万字")
                    }
                    if (book.indexTotal > 0) {
                        AppStatusPill(text = "${book.indexTotal}章")
                    }
                }
            }
        }
    }
}
