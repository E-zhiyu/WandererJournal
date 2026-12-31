package com.wanderer.journal.auxiliary.enums.settings

import androidx.annotation.StringRes
import com.wanderer.journal.R

enum class BackupFrequency(
    @param:StringRes val titleRes: Int,
    val intervalMillis: Long,
) {
    MIN_15(titleRes = R.string.backup_frequency_15_minutes, intervalMillis = 1000 * 60 * 15),
    DAY(titleRes = R.string.backup_frequency_day, intervalMillis = 24L * 60 * 60 * 1000),
    WEEK(titleRes = R.string.backup_frequency_week, intervalMillis = 24L * 60 * 60 * 1000 * 7),
    MONTH(titleRes = R.string.backup_frequency_month, intervalMillis = 24L * 60 * 60 * 1000 * 7 * 30);
}