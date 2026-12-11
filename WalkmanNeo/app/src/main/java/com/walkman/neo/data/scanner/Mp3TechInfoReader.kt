package com.walkman.neo.data.scanner

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.walkman.neo.domain.model.TechInfo

object Mp3TechInfoReader {
    fun read(context: Context, uri: Uri): TechInfo {
        var bitrate: Int? = null
        var sampleRate: Int? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.let { it / 1000 }
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            if (extractor.trackCount > 0) {
                val f = extractor.getTrackFormat(0)
                if (f.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            }
        } catch (_: Exception) {
        } finally {
            runCatching { extractor.release() }
        }
        return TechInfo(bitrate, sampleRate)
    }
}
