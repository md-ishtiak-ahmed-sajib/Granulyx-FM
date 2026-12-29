package com.granulyx.fm.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.LruCache
import androidx.compose.runtime.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

internal sealed interface DisplayImageState {
    data object Loading : DisplayImageState
    data class Ready(val bitmap: Bitmap) : DisplayImageState
    data object Unavailable : DisplayImageState
}

/** Display copies only. Original measurement files are never changed or cached here. */
internal object DisplayImages {
    private const val BUDGET = 16 * 1024 * 1024
    private val mutex = Mutex()
    private val cache = object : LruCache<String, Bitmap>(BUDGET) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
        // Eviction drops the reference. A visible Canvas may still own the bitmap.
    }
    val cachedBytes: Int get() = cache.size()
    /** Drop only cache ownership. Composed images remain valid until their owners release them. */
    fun trim() { cache.evictAll() }
    suspend fun load(path: String, orient: Boolean, maxEdge: Int = 2048): Bitmap? = withContext(Dispatchers.IO) {
        require(maxEdge in 1..2048) { "Display size must stay within the image budget." }
        mutex.withLock {
            val file = File(path)
            if (!file.isFile) return@withLock null
            val key = "${file.canonicalPath}:${file.length()}:${file.lastModified()}:$orient:$maxEdge"
            cache.get(key)?.let { return@withLock it }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withLock null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxEdge) sample *= 2
            val decoded = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@withLock null
            val transform = Matrix()
            if (orient) when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                2 -> transform.setScale(-1f, 1f)
                3 -> transform.setRotate(180f)
                4 -> { transform.setRotate(180f); transform.postScale(-1f, 1f) }
                5 -> { transform.setRotate(90f); transform.postScale(-1f, 1f) }
                6 -> transform.setRotate(90f)
                7 -> { transform.setRotate(-90f); transform.postScale(-1f, 1f) }
                8 -> transform.setRotate(-90f)
            }
            val image = if (transform.isIdentity) decoded else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, transform, true)
            cache.put(key, image)
            image
        }
    }
}

@Composable internal fun rememberDisplayImage(path: String, orient: Boolean = false): State<DisplayImageState> {
    val state = remember(path, orient) { mutableStateOf<DisplayImageState>(DisplayImageState.Loading) }
    LaunchedEffect(path, orient) {
        try { state.value = DisplayImages.load(path, orient)?.let { DisplayImageState.Ready(it) } ?: DisplayImageState.Unavailable }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { state.value = DisplayImageState.Unavailable }
    }
    return state
}
