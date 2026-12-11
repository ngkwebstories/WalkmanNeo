package com.walkman.neo.util

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import kotlin.random.Random

fun audioUri(id: Long): Uri =
    ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

/** True in-place Fisher–Yates shuffle on a copy of the list. */
fun <T> List<T>.fisherYates(random: Random = Random.Default): MutableList<T> {
    val out = toMutableList()
    for (i in out.lastIndex downTo 1) {
        val j = random.nextInt(i + 1)
        val tmp = out[i]
        out[i] = out[j]
        out[j] = tmp
    }
    return out
}

fun formatTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L)) / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
