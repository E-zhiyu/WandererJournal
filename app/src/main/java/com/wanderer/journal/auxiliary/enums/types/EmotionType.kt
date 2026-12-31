package com.wanderer.journal.auxiliary.enums.types

import androidx.annotation.StringRes
import com.wanderer.journal.R

/** 数据库及备份使用枚举序号，固定按积极、中性、消极排列。 */
enum class EmotionType(@StringRes val titleRes: Int) {
    POSITIVE(R.string.stats_emotion_type_positive),
    NEUTRAL(R.string.stats_emotion_type_neutral),
    NEGATIVE(R.string.stats_emotion_type_negative);

    companion object {
        fun fromOrdinal(value: Int): EmotionType = entries.getOrElse(value) { NEUTRAL }
    }
}
