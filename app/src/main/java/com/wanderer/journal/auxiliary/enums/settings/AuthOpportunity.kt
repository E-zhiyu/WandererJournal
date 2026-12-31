package com.wanderer.journal.auxiliary.enums.settings

import androidx.annotation.StringRes
import com.wanderer.journal.R

enum class AuthOpportunity(
    private val second: Int,
    @param:StringRes val titleRes: Int,
) {
    EVERY_TIME(second = 0, titleRes = R.string.settings_auth_opportunity_every_time),
    SECOND_10(second = 10, titleRes = R.string.settings_auth_opportunity_10_seconds),
    SECOND_30(second = 30, titleRes = R.string.settings_auth_opportunity_30_seconds),
    SECOND_60(second = 60, titleRes = R.string.settings_auth_opportunity_60_seconds);

    /**
     * 获取间隔时间
     *
     * @return 间隔时间时间戳（毫秒）
     */
    val timeMilli: Long
        get() = second * 1000L
}