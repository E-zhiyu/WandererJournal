package com.wanderer.journal.ui.pages.main.settings.sub.media

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.wanderer.journal.R

/**
 * 媒体列表的排序方式。
 */
enum class Ordering(@StringRes val titleRes: Int, @DrawableRes val iconRes: Int) {
    TIME(R.string.media_order_by_time, R.drawable.outline_nest_clock_farsight_analog_24),
    SIZE(R.string.media_order_by_size, R.drawable.outline_storage_24),
    NAME(R.string.media_order_by_name, R.drawable.outline_sort_by_alpha_24),
}
