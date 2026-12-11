package com.walkman.neo.playback

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.media3.common.util.BitmapLoader
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.ListeningExecutorService
import com.google.common.util.concurrent.MoreExecutors
import com.walkman.neo.data.scanner.ArtLoader
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Supplies lock-screen / notification artwork: embedded ID3 art when present,
 * otherwise a drawn retro cassette so the shade never shows a blank square.
 */
class WalkmanBitmapLoader(private val context: Context) : BitmapLoader {
    private val executor: ListeningExecutorService =
        MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

    override fun supportsMimeType(mimeType: String): Boolean = mimeType.startsWith("image/")

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> =
        executor.submit(Callable<Bitmap> {
            BitmapFactory.decodeByteArray(data, 0, data.size) ?: fallback()
        })

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> =
        executor.submit(Callable<Bitmap> {
            val id = runCatching { ContentUris.parseId(uri) }.getOrNull()
            (id?.let { ArtLoader.loadBlocking(context, it, 512) }) ?: fallback()
        })

    private fun fallback(): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xFF000000.toInt())
        p.style = Paint.Style.STROKE
        p.strokeWidth = 8f
        p.color = 0xFFFF9E00.toInt()
        c.drawRoundRect(RectF(56f, 140f, 456f, 372f), 24f, 24f, p)
        c.drawCircle(176f, 256f, 52f, p)
        c.drawCircle(336f, 256f, 52f, p)
        p.style = Paint.Style.FILL
        p.color = 0xFFFF6D00.toInt()
        c.drawRect(96f, 168f, 416f, 184f, p)
        p.color = 0xFFFF9E00.toInt()
        c.drawCircle(176f, 256f, 14f, p)
        c.drawCircle(336f, 256f, 14f, p)
        return bmp
    }
}
