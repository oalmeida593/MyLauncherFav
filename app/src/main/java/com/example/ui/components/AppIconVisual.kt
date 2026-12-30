package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.example.data.LayoutRepository
import com.example.ui.theme.HairlineOrange
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LauncherOrangeContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppItem
import com.example.model.GridEntry
import com.example.ui.theme.FolderSurfaceTranslucent
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LauncherOrange

private object AppIconBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(120)

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

@Composable
fun rememberDrawableBitmap(
    cacheKey: String?,
    drawable: Drawable?,
    sizePx: Int = 96,
): ImageBitmap? {
    return remember(cacheKey, drawable, sizePx) {
        drawable?.let { d ->
            val key = cacheKey?.let { "$it@${System.identityHashCode(d)}@$sizePx" }
            if (key != null) {
                AppIconBitmapCache.get(key)?.let { return@let it }
            }
            runCatching {
                val isHardware = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                    d is BitmapDrawable &&
                    d.bitmap?.config == Bitmap.Config.HARDWARE
                val bmp = if (
                    d is BitmapDrawable &&
                    d.bitmap != null &&
                    !d.bitmap.isRecycled &&
                    !isHardware &&
                    d.bitmap.width <= sizePx * 2 &&
                    d.bitmap.height <= sizePx * 2
                ) {
                    d.bitmap
                } else {
                    val rawW = d.intrinsicWidth.takeIf { it > 0 } ?: sizePx
                    val rawH = d.intrinsicHeight.takeIf { it > 0 } ?: sizePx
                    val maxDim = maxOf(rawW, rawH)
                    val scale = if (maxDim > sizePx) sizePx.toFloat() / maxDim else 1f
                    val outW = (rawW * scale).toInt().coerceIn(1, sizePx)
                    val outH = (rawH * scale).toInt().coerceIn(1, sizePx)
                    val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(out)
                    val safeCopy = d.constantState?.newDrawable()?.mutate() ?: d
                    safeCopy.setBounds(0, 0, canvas.width, canvas.height)
                    safeCopy.draw(canvas)
                    out
                }
                bmp.asImageBitmap().also { img ->
                    if (key != null) {
                        AppIconBitmapCache.put(key, img)
                    }
                }
            }.getOrNull()
        }
    }
}

@Composable
fun AppIconImage(
    app: AppItem?,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    val bmp = rememberDrawableBitmap(cacheKey = app?.id, drawable = app?.icon)
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = app?.displayLabel,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(iconSize)
                .clip(RoundedCornerShape(iconSize * 0.24f)),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(iconSize)
                .clip(RoundedCornerShape(iconSize * 0.24f))
                .background(Color(0xFF202026)),
        ) {
            Icon(
                imageVector = Icons.Outlined.Android,
                contentDescription = app?.displayLabel,
                tint = LauncherOrange,
                modifier = Modifier.size(iconSize * 0.58f),
            )
        }
    }
}

@Composable
fun AppTileContent(
    app: AppItem,
    iconSize: Dp,
    labelSizeSp: Float,
    showLabel: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(horizontal = 2.dp),
    ) {
        AppIconImage(app = app, iconSize = iconSize)
        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = app.displayLabel,
                color = InkPrimary,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = labelSizeSp.sp,
                lineHeight = (labelSizeSp + 2f).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 84.dp),
            )
        }
    }
}

@Composable
fun FolderTileContent(
    folder: GridEntry.Folder,
    appsById: Map<String, AppItem>,
    iconSize: Dp,
    labelSizeSp: Float,
    modifier: Modifier = Modifier,
) {
    val isHiddenFolder = folder.folderId == LayoutRepository.HIDDEN_FOLDER_ID
    val previewApps = folder.appIds.take(4).mapNotNull { appsById[it] }
    val miniSize = (iconSize - 10.dp) / 2f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(horizontal = 2.dp),
    ) {
        if (isHiddenFolder) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(iconSize)
                    .clip(RoundedCornerShape(iconSize * 0.26f))
                    .background(LauncherOrangeContainer.copy(alpha = 0.72f))
                    .border(1.dp, HairlineOrange, RoundedCornerShape(iconSize * 0.26f)),
            ) {
                Icon(
                    imageVector = Icons.Outlined.VisibilityOff,
                    contentDescription = folder.name,
                    tint = LauncherOrange,
                    modifier = Modifier.size(iconSize * 0.48f),
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xE00C0C0F))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "${folder.appIds.size}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = LauncherOrange,
                    )
                }
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(iconSize)
                    .clip(RoundedCornerShape(iconSize * 0.26f))
                    .background(FolderSurfaceTranslucent)
                    .border(1.dp, HairlineSubtle, RoundedCornerShape(iconSize * 0.26f))
                    .padding(3.5.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        AppIconMini(previewApps.getOrNull(0), miniSize)
                        AppIconMini(previewApps.getOrNull(1), miniSize)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        AppIconMini(previewApps.getOrNull(2), miniSize)
                        AppIconMini(previewApps.getOrNull(3), miniSize)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = folder.name,
            color = InkPrimary,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = labelSizeSp.sp,
            lineHeight = (labelSizeSp + 2f).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 84.dp),
        )
    }
}

@Composable
private fun AppIconMini(app: AppItem?, size: Dp) {
    if (app == null) {
        Spacer(modifier = Modifier.size(size))
    } else {
        AppIconImage(app = app, iconSize = size)
    }
}
