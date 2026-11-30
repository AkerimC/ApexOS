package com.krm.apexos.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.krm.apexos.data.AnimType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

data class ExerciseSpriteMeta(
    val assetFile: String,
    val frames: Int,
    val cols: Int,
    val frameWidth: Int,
    val frameHeight: Int,
    val frameDelayMs: Int,
    val englishName: String
)

private object ExerciseSpriteStore {
    private val bitmapCache = LruCache<String, ImageBitmap>(10)
    private val thumbCache = LruCache<String, ImageBitmap>(72)

    @Volatile
    private var manifestCache: Pair<Map<String, ExerciseSpriteMeta>, Map<AnimType, String>>? = null

    fun resolveMeta(context: Context, assetKey: String?, animType: AnimType): ExerciseSpriteMeta? {
        val (byKey, byAnim) = getManifest(context)
        if (!assetKey.isNullOrBlank()) {
            byKey[assetKey]?.let { return it }
        }
        val fallbackKey = byAnim[animType] ?: return null
        return byKey[fallbackKey]
    }

    suspend fun loadBitmap(context: Context, assetFile: String): ImageBitmap? {
        bitmapCache.get(assetFile)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(assetFile).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()?.also { bmp ->
                bitmapCache.put(assetFile, bmp)
            }
        }
    }

    suspend fun loadFirstFrameThumb(context: Context, assetKey: String?, customGifPath: String?): ImageBitmap? {
        val cacheId = customGifPath?.takeIf { it.isNotBlank() }?.let { "file:$it" }
            ?: assetKey?.takeIf { it.isNotBlank() }?.let { "asset:$it" }
            ?: return null
        thumbCache.get(cacheId)?.let { return it }

        return withContext(Dispatchers.IO) {
            val bmp = runCatching {
                if (!customGifPath.isNullOrBlank() && File(customGifPath).isFile) {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(customGifPath, opts)?.asImageBitmap()
                } else {
                    val meta = resolveMeta(context, assetKey, AnimType.BENCH_PRESS) ?: return@runCatching null
                    context.assets.open(meta.assetFile).use { stream ->
                        @Suppress("DEPRECATION")
                        val decoder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            BitmapRegionDecoder.newInstance(stream)
                        } else {
                            BitmapRegionDecoder.newInstance(stream, false)
                        }
                        try {
                            decoder?.decodeRegion(Rect(0, 0, meta.frameWidth, meta.frameHeight), null)?.asImageBitmap()
                        } finally {
                            decoder?.recycle()
                        }
                    }
                }
            }.getOrNull()
            bmp?.also { thumbCache.put(cacheId, it) }
        }
    }

    private fun getManifest(context: Context): Pair<Map<String, ExerciseSpriteMeta>, Map<AnimType, String>> {
        manifestCache?.let { return it }
        val parsed: Pair<Map<String, ExerciseSpriteMeta>, Map<AnimType, String>> = runCatching {
            val raw = context.assets.open("exercises/manifest.json").bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            val exObj = root.getJSONObject("exercises")
            val byKey = mutableMapOf<String, ExerciseSpriteMeta>()
            exObj.keys().forEach { key ->
                val o = exObj.getJSONObject(key)
                byKey[key] = ExerciseSpriteMeta(
                    assetFile = o.getString("assetFile"),
                    frames = o.getInt("frames").coerceAtLeast(1),
                    cols = o.getInt("cols").coerceAtLeast(1),
                    frameWidth = o.getInt("frameWidth").coerceAtLeast(1),
                    frameHeight = o.getInt("frameHeight").coerceAtLeast(1),
                    frameDelayMs = o.getInt("frameDelayMs").coerceIn(45, 500),
                    englishName = o.optString("englishName", "")
                )
            }
            val fbObj = root.optJSONObject("animTypeFallback") ?: JSONObject()
            val byAnim = mutableMapOf<AnimType, String>()
            fbObj.keys().forEach { animName ->
                runCatching { AnimType.valueOf(animName) }.getOrNull()?.let { at ->
                    byAnim[at] = fbObj.getString(animName)
                }
            }
            byKey.toMap() to byAnim.toMap()
        }.getOrElse { emptyMap<String, ExerciseSpriteMeta>() to emptyMap<AnimType, String>() }
        manifestCache = parsed
        return parsed
    }
}

@Composable
fun ExerciseThumbnail(
    assetKey: String?,
    customGifPath: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var thumb by remember(assetKey, customGifPath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(assetKey, customGifPath) {
        thumb = ExerciseSpriteStore.loadFirstFrameThumb(context, assetKey, customGifPath)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        val img = thumb
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(2.dp)
            )
        } else {
            Text("🏋️", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun ExerciseCanvas(
    animType: AnimType,
    tempoCue: String,
    modifier: Modifier = Modifier,
    assetKey: String? = null,
    customGifPath: String? = null,
    exerciseName: String = ""
) {
    val context = LocalContext.current
    val hasCustomMedia = remember(customGifPath) {
        !customGifPath.isNullOrBlank() && File(customGifPath).isFile
    }
    val meta = remember(assetKey, animType, hasCustomMedia) {
        if (hasCustomMedia) null else ExerciseSpriteStore.resolveMeta(context, assetKey, animType)
    }

    var spriteBitmap by remember(meta?.assetFile) { mutableStateOf<ImageBitmap?>(null) }
    var customDrawable by remember(customGifPath) { mutableStateOf<Drawable?>(null) }
    var customStaticBmp by remember(customGifPath) { mutableStateOf<ImageBitmap?>(null) }

    var playing by remember { mutableStateOf(true) }
    var slowMode by remember { mutableStateOf(false) }
    var fullscreenOpen by remember { mutableStateOf(false) }
    var frameIndex by remember(meta?.assetFile) { mutableIntStateOf(0) }

    LaunchedEffect(hasCustomMedia, customGifPath) {
        if (hasCustomMedia && customGifPath != null) {
            withContext(Dispatchers.IO) {
                val file = File(customGifPath)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val dr = runCatching {
                        val src = ImageDecoder.createSource(file)
                        ImageDecoder.decodeDrawable(src)
                    }.getOrNull()
                    customDrawable = dr
                    if (dr == null) {
                        customStaticBmp = runCatching { BitmapFactory.decodeFile(customGifPath)?.asImageBitmap() }.getOrNull()
                    }
                } else {
                    customStaticBmp = runCatching { BitmapFactory.decodeFile(customGifPath)?.asImageBitmap() }.getOrNull()
                }
            }
        } else {
            customDrawable = null
            customStaticBmp = null
        }
    }

    DisposableEffect(customDrawable) {
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                (customDrawable as? AnimatedImageDrawable)?.stop()
            }
        }
    }

    LaunchedEffect(meta?.assetFile, hasCustomMedia) {
        spriteBitmap = if (!hasCustomMedia && meta != null) {
            ExerciseSpriteStore.loadBitmap(context, meta.assetFile)
        } else null
    }

    LaunchedEffect(playing, slowMode, meta?.assetFile, spriteBitmap) {
        if (hasCustomMedia || meta == null || spriteBitmap == null || meta.frames <= 1 || !playing) return@LaunchedEffect
        val stepMs = if (slowMode) (meta.frameDelayMs * 2L) else meta.frameDelayMs.toLong()
        while (true) {
            delay(stepMs)
            frameIndex = (frameIndex + 1) % meta.frames
        }
    }

    val totalFrames = (meta?.frames ?: 1).coerceAtLeast(1)
    val safeFrame = frameIndex.coerceIn(0, totalFrames - 1)
    val progressRatio = if (totalFrames > 1) safeFrame.toFloat() / (totalFrames - 1) else 0f
    val phaseLabel = if (hasCustomMedia) {
        "Özel GIF / Görsel"
    } else when {
        progressRatio < 0.25f -> "Başlangıç / Esneme"
        progressRatio in 0.40f..0.65f -> "Tepe Kasılma (Sık!)"
        else -> "Kontrollü Hareket"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text(
                    text = phaseLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                val subtitle = if (hasCustomMedia) exerciseName else meta?.englishName.orEmpty()
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!hasCustomMedia) {
                    FilterChip(
                        selected = slowMode,
                        onClick = { slowMode = !slowMode },
                        label = { Text(if (slowMode) "0.5×" else "1×") }
                    )
                }
                FilterChip(
                    selected = playing,
                    onClick = { playing = !playing },
                    label = { Text(if (playing) "Duraklat" else "Oynat") }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                .clickable { fullscreenOpen = true },
            contentAlignment = Alignment.Center
        ) {
            if (hasCustomMedia) {
                CustomMediaView(
                    drawable = customDrawable,
                    staticBitmap = customStaticBmp,
                    playing = playing,
                    modifier = Modifier.fillMaxSize().padding(6.dp)
                )
            } else {
                val bmp = spriteBitmap
                if (bmp != null && meta != null) {
                    SpriteFrameCanvas(
                        bitmap = bmp,
                        meta = meta,
                        frameIndex = safeFrame,
                        modifier = Modifier.size(200.dp).padding(4.dp)
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }

            Surface(
                color = Color(0xCC0F172A),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = "Tam Ekran",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        if (!hasCustomMedia && totalFrames > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${safeFrame + 1}/$totalFrames",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = safeFrame.toFloat(),
                    onValueChange = {
                        playing = false
                        frameIndex = it.roundToInt().coerceIn(0, totalFrames - 1)
                    },
                    valueRange = 0f..(totalFrames - 1).toFloat(),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (tempoCue.isNotBlank()) {
            Text(
                text = tempoCue,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }

    if (fullscreenOpen) {
        Dialog(
            onDismissRequest = { fullscreenOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = exerciseName.ifBlank { meta?.englishName ?: "Hareket Önizleme" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { fullscreenOpen = false }) { Text("Kapat") }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasCustomMedia) {
                            CustomMediaView(
                                drawable = customDrawable,
                                staticBitmap = customStaticBmp,
                                playing = playing,
                                modifier = Modifier.fillMaxSize().padding(8.dp)
                            )
                        } else if (spriteBitmap != null && meta != null) {
                            SpriteFrameCanvas(
                                bitmap = spriteBitmap!!,
                                meta = meta,
                                frameIndex = safeFrame,
                                modifier = Modifier.fillMaxSize().padding(8.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!hasCustomMedia) {
                            FilterChip(
                                selected = slowMode,
                                onClick = { slowMode = !slowMode },
                                label = { Text(if (slowMode) "Hız: 0.5×" else "Hız: 1×") }
                            )
                        }
                        FilterChip(
                            selected = playing,
                            onClick = { playing = !playing },
                            label = { Text(if (playing) "Duraklat" else "Oynat") }
                        )
                    }
                    if (tempoCue.isNotBlank()) {
                        Text(
                            text = tempoCue,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomMediaView(
    drawable: Drawable?,
    staticBitmap: ImageBitmap?,
    playing: Boolean,
    modifier: Modifier = Modifier
) {
    if (drawable != null) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    adjustViewBounds = true
                }
            },
            update = { iv ->
                iv.setImageDrawable(drawable)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable) {
                    if (playing) {
                        if (!drawable.isRunning) drawable.start()
                    } else {
                        if (drawable.isRunning) drawable.stop()
                    }
                }
            }
        )
    } else if (staticBitmap != null) {
        Image(
            bitmap = staticBitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    } else {
        CircularProgressIndicator(modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun SpriteFrameCanvas(
    bitmap: ImageBitmap,
    meta: ExerciseSpriteMeta,
    frameIndex: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val safeIdx = frameIndex.coerceIn(0, meta.frames - 1)
        val col = safeIdx % meta.cols
        val row = safeIdx / meta.cols
        val srcX = col * meta.frameWidth
        val srcY = row * meta.frameHeight
        if (srcX + meta.frameWidth <= bitmap.width && srcY + meta.frameHeight <= bitmap.height) {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset(srcX, srcY),
                srcSize = IntSize(meta.frameWidth, meta.frameHeight),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.High
            )
        }
    }
}
