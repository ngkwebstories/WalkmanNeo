package com.walkman.neo.data.scanner

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import android.util.Size
import com.walkman.neo.util.audioUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** Loads embedded album art (ID3 APIC) through MediaStore thumbnails, with an in-memory LRU cache. */
object ArtLoader {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val misses = ConcurrentHashMap.newKeySet<String>()

    fun loadBlocking(context: Context, trackId: Long, px: Int): Bitmap? {
        val key = "$trackId@$px"
        cache.get(key)?.let { return it }
        if (misses.contains(key)) return null
        return try {
            val bmp = context.contentResolver.loadThumbnail(audioUri(trackId), Size(px, px), null)
            cache.put(key, bmp)
            bmp
        } catch (_: Exception) {
            misses.add(key)
            null
        }
    }

    suspend fun load(context: Context, trackId: Long, px: Int): Bitmap? =
        withContext(Dispatchers.IO) { loadBlocking(context, trackId, px) }
}
