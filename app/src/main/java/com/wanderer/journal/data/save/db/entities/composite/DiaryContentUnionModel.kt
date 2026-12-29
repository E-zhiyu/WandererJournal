package com.wanderer.journal.data.save.db.entities.composite

import androidx.room.Embedded
import com.wanderer.journal.data.save.db.entities.DiaryEntity

/**
 * 日记列表联合查询数据模型
 *
 * @property diary 日记内容
 * @property paragraphFragment 段落摘要
 * @property hasParagraph 该日记是否有段落
 * @property charCount 段落字数（算上标点）
 */
class DiaryContentUnionModel(
    @Embedded
    val diary: DiaryEntity,
    val paragraphFragment: String?,
    val hasParagraph: Boolean,
    val charCount: Int,
)
