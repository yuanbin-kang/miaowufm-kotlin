package com.miaowufm.player.ui.common

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.google.gson.Gson
import com.miaowufm.player.ui.CommunityUploadInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val CATGIRL_MANIFEST_ASSET = "emotes/catgirl/manifest.json"
private const val CATGIRL_DECODE_CACHE_BYTES = 32 * 160 * 160 * 4

private data class CatgirlEmoteManifest(
    val version: Int = 1,
    val format: String = "webp",
    val pixelSize: Int = 160,
    val packs: List<CatgirlEmotePack> = emptyList()
)

private data class CatgirlEmotePack(
    val id: String = "",
    val items: List<CatgirlEmoteItem> = emptyList()
)

private data class CatgirlEmoteItem(
    val id: String = "",
    val asset: String = "",
    val width: Int = 160,
    val height: Int = 160
)

private sealed interface CatgirlManifestState {
    data object Loading : CatgirlManifestState
    data class Ready(val manifest: CatgirlEmoteManifest) : CatgirlManifestState
    data class Error(val message: String) : CatgirlManifestState
}

/** 将 android_asset 表情 URI 转成项目现有评论图片上传模型，不做二次转码。 */
suspend fun catgirlEmoteUploadFromAssetUri(context: Context, uri: Uri): CommunityUploadInput? {
    val rawPath = uri.path.orEmpty()
    val marker = "/android_asset/"
    if (!uri.scheme.equals("file", ignoreCase = true) || !rawPath.startsWith(marker)) return null
    val assetPath = rawPath.removePrefix(marker).trimStart('/')
    if (assetPath.isBlank() || !assetPath.endsWith(".webp", ignoreCase = true)) return null
    return withContext(Dispatchers.IO) {
        runCatching {
            context.assets.open(assetPath).use { stream ->
                val bytes = stream.readBytes()
                if (bytes.isEmpty() || bytes.size > 20 * 1024 * 1024) return@runCatching null
                CommunityUploadInput(bytes, assetPath.substringAfterLast('/'), "image/webp")
            }
        }.getOrNull()
    }
}

/**
 * 猫娘表情选择器。
 *
 * 资源由 assets/emotes/catgirl/manifest.json 驱动；网格只渲染当前 pack，
 * 并使用独立、约 32 张 160x160 RGBA 大小的 Coil 内存缓存。
 * Dialog 关闭后 ImageLoader 会 shutdown，从而释放本面板不再需要的 decoded bitmap。
 */
@Composable
fun CatgirlEmotePickerDialog(
    onDismiss: () -> Unit,
    onSelect: (Uri) -> Unit
) {
    val context = LocalContext.current
    val manifestState by produceState<CatgirlManifestState>(
        initialValue = CatgirlManifestState.Loading,
        key1 = context.applicationContext
    ) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(CATGIRL_MANIFEST_ASSET).bufferedReader(Charsets.UTF_8).use { reader ->
                    Gson().fromJson(reader, CatgirlEmoteManifest::class.java)
                }
            }.fold(
                onSuccess = { manifest ->
                    val valid = manifest.packs
                        .filter { it.id.isNotBlank() }
                        .map { pack ->
                            pack.copy(items = pack.items.filter { it.id.isNotBlank() && it.asset.isNotBlank() })
                        }
                    if (valid.isEmpty()) {
                        CatgirlManifestState.Error("猫娘表情资源为空")
                    } else {
                        CatgirlManifestState.Ready(manifest.copy(packs = valid))
                    }
                },
                onFailure = { error ->
                    CatgirlManifestState.Error(error.message ?: "猫娘表情资源加载失败")
                }
            )
        }
    }

    val emoteImageLoader = remember(context.applicationContext) {
        ImageLoader.Builder(context.applicationContext)
            .memoryCache {
                MemoryCache.Builder(context.applicationContext)
                    .maxSizeBytes(CATGIRL_DECODE_CACHE_BYTES)
                    .build()
            }
            .build()
    }
    DisposableEffect(emoteImageLoader) {
        onDispose { emoteImageLoader.shutdown() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f))
                .appSilentClickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.62f)
                    .appSilentClickable(onClick = {}),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 8.dp
            ) {
                when (val state = manifestState) {
                    CatgirlManifestState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            MiaoWuLoadingIndicator()
                        }
                    }

                    is CatgirlManifestState.Error -> {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = state.message,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AppTextButton(text = "关闭", onClick = onDismiss)
                            }
                        }
                    }

                    is CatgirlManifestState.Ready -> {
                        CatgirlEmoteGrid(
                            manifest = state.manifest,
                            imageLoader = emoteImageLoader,
                            onSelect = onSelect,
                            onDismiss = onDismiss
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatgirlEmoteGrid(
    manifest: CatgirlEmoteManifest,
    imageLoader: ImageLoader,
    onSelect: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedPackIndex by remember(manifest.version, manifest.packs.size) { mutableIntStateOf(0) }
    val packs = manifest.packs
    val selectedPack = packs.getOrNull(selectedPackIndex) ?: packs.first()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "猫娘",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${packs.size} 个表情包 · ${packs.sumOf { it.items.size }} 个表情",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AppTextButton(text = "关闭", onClick = onDismiss)
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(packs, key = { _, pack -> pack.id }) { index, pack ->
                val selected = index == selectedPackIndex
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .appSilentClickable { selectedPackIndex = index },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Text(
                        text = pack.id.removePrefix("pack").toIntOrNull()?.let { "第 $it 组" } ?: pack.id,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(selectedPack.items, key = { it.id }) { item ->
                val assetUri = remember(item.asset) {
                    Uri.parse("file:///android_asset/${item.asset.trimStart('/')}")
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .appSilentClickable { onSelect(assetUri) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(assetUri)
                                .size(manifest.pixelSize.coerceAtLeast(1))
                                .crossfade(false)
                                .diskCachePolicy(CachePolicy.DISABLED)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .build(),
                            imageLoader = imageLoader,
                            contentDescription = "猫娘表情 ${item.id}",
                            modifier = Modifier.size(58.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        }
    }
}
