package com.wanderer.journal.auxiliary.enums.types

import androidx.annotation.StringRes
import com.wanderer.journal.R

/** 数据库和备份按枚举序号保存隐私类别，需保持顺序。 */
enum class ParagraphPrivacyType(@StringRes val titleRes: Int) {
    PUBLIC(R.string.paragraph_privacy_type_public),
    HIDE_CONTENT(R.string.paragraph_privacy_type_hide_content),
    HIDE_FROM_LIST(R.string.paragraph_privacy_type_hide_from_list);
}
