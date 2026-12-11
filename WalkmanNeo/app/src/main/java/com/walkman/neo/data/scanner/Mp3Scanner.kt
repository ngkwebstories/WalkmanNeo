package com.walkman.neo.data.scanner

import android.content.Context
import android.provider.MediaStore
import com.walkman.neo.domain.model.Track

/**
 * MP3-only MediaStore scanner.
 *
 * Rules enforced twice (SQL selection AND in-code check):
 *  - MIME_TYPE == "audio/mpeg"
 *  - DISPLAY_NAME ends with ".mp3" (case-insensitive)
 * Everything else (wav, flac, ogg, m4a, aac, opus voice notes…) is never indexed.
 */
class Mp3Scanner(private val context: Context) {

    fun scan(filterShortAudio: Boolean): List<Track> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.RELATIVE_PATH
        )
        val selection = buildString {
            append("${MediaStore.Audio.Media.MIME_TYPE} = ? AND LOWER(${MediaStore.Audio.Media.DISPLAY_NAME}) LIKE ?")
            if (filterShortAudio) append(" AND ${MediaStore.Audio.Media.DURATION} >= $MIN_DURATION_MS")
        }
        val args = arrayOf("audio/mpeg", "%.mp3")

        val out = ArrayList<Track>(1024)
        context.contentResolver.query(
            collection, projection, selection, args,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iName = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iDate = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val iSize = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val iMime = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val iRel = c.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)

            while (c.moveToNext()) {
                val name = c.getString(iName) ?: continue
                val mime = c.getString(iMime) ?: continue
                if (!mime.equals("audio/mpeg", ignoreCase = true)) continue
                if (!name.endsWith(".mp3", ignoreCase = true)) continue

                val folder = toFolderPath(c.getString(iRel))
                if (filterShortAudio && isNoisePath(folder)) continue

                out += Track(
                    id = c.getLong(iId),
                    title = cleanTitle(c.getString(iTitle), name),
                    artist = cleanTag(c.getString(iArtist), "Unknown artist"),
                    album = cleanTag(c.getString(iAlbum), "Unknown album"),
                    durationMs = c.getLong(iDur),
                    dateAddedSec = c.getLong(iDate),
                    folderPath = folder,
                    displayName = name,
                    sizeBytes = c.getLong(iSize)
                )
            }
        }
        return out
    }

    private fun toFolderPath(relative: String?): String {
        val trimmed = relative.orEmpty().trim().trim('/')
        return if (trimmed.isEmpty()) "/" else "/$trimmed"
    }

    private fun cleanTag(value: String?, fallback: String): String {
        val v = value?.trim().orEmpty()
        return if (v.isEmpty() || v == MediaStore.UNKNOWN_STRING) fallback else v
    }

    private fun cleanTitle(value: String?, displayName: String): String {
        val v = value?.trim().orEmpty()
        return if (v.isEmpty() || v == MediaStore.UNKNOWN_STRING) displayName.substringBeforeLast('.') else v
    }

    /** Call recordings & WhatsApp voice-note folders, dropped while the "short audio" filter is on. */
    private fun isNoisePath(folder: String): Boolean {
        val f = folder.lowercase()
        return f.contains("whatsapp voice notes") ||
            f.contains("call recordings") ||
            f.contains("/recordings/call") ||
            f.contains("callrecord") ||
            f.contains("call_recording")
    }

    companion object {
        const val MIN_DURATION_MS = 15_000L
    }
}
