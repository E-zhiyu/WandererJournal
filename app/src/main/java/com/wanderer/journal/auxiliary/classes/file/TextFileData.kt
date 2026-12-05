package com.wanderer.journal.auxiliary.classes.file

import java.time.LocalDateTime

/**
 * 文本文件数据
 *
 * @property content        文本内容
 * @property lastModifyTime 最后编辑时间
 */
data class TextFileData(
    val content: String,
    val lastModifyTime: LocalDateTime,
)