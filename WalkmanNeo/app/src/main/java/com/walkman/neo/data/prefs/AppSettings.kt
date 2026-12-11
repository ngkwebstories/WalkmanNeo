package com.walkman.neo.data.prefs

import android.content.Context
import com.walkman.neo.domain.model.RepeatSetting
import com.walkman.neo.domain.model.SortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Tiny SharedPreferences-backed settings store exposing StateFlows. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("walkman_prefs", Context.MODE_PRIVATE)

    private val _filterShort = MutableStateFlow(prefs.getBoolean(K_FILTER_SHORT, true))
    val filterShortAudio: StateFlow<Boolean> = _filterShort.asStateFlow()

    private val _repeat = MutableStateFlow(
        runCatching { RepeatSetting.valueOf(prefs.getString(K_REPEAT, null) ?: "OFF") }.getOrDefault(RepeatSetting.OFF)
    )
    val repeat: StateFlow<RepeatSetting> = _repeat.asStateFlow()

    private val _shuffle = MutableStateFlow(prefs.getBoolean(K_SHUFFLE, false))
    val shuffle: StateFlow<Boolean> = _shuffle.asStateFlow()

    private val _sort = MutableStateFlow(
        runCatching { SortOption.valueOf(prefs.getString(K_SORT, null) ?: "TITLE_ASC") }.getOrDefault(SortOption.TITLE_ASC)
    )
    val sort: StateFlow<SortOption> = _sort.asStateFlow()

    fun setFilterShortAudio(value: Boolean) {
        prefs.edit().putBoolean(K_FILTER_SHORT, value).apply()
        _filterShort.value = value
    }

    fun setRepeat(value: RepeatSetting) {
        prefs.edit().putString(K_REPEAT, value.name).apply()
        _repeat.value = value
    }

    fun setShuffle(value: Boolean) {
        prefs.edit().putBoolean(K_SHUFFLE, value).apply()
        _shuffle.value = value
    }

    fun setSort(value: SortOption) {
        prefs.edit().putString(K_SORT, value.name).apply()
        _sort.value = value
    }

    private companion object {
        const val K_FILTER_SHORT = "filter_short_audio"
        const val K_REPEAT = "repeat_mode"
        const val K_SHUFFLE = "shuffle"
        const val K_SORT = "sort_option"
    }
}
