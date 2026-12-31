package com.wanderer.journal.auxiliary.enums.settings

import androidx.annotation.StringRes
import com.wanderer.journal.R

enum class FirstScreen(@param:StringRes val titleRes: Int) {
    DIARY(titleRes = R.string.diary),
    HOME(titleRes = R.string.home_page);
}