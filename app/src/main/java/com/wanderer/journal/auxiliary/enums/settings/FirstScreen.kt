package com.wanderer.journal.auxiliary.enums.settings

import androidx.annotation.StringRes
import com.wanderer.journal.R

enum class FirstScreen(@param:StringRes val titleRes: Int) {
    DIARY(titleRes = R.string.common_nav_diary),
    HOME(titleRes = R.string.common_nav_home);
}