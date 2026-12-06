package com.wanderer.journal.auxiliary.enums.types

enum class ParagraphPrivacyType(val title: String) {
    PUBLIC("公开"),                   // 公开
    HIDE_CONTENT("不显示内容"),        // 仅隐藏内容，但在列表中可见
    HIDE_FROM_LIST("从列表中隐藏");    // 在列表中隐藏，需要验证身份后才能显示
}