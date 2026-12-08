package com.wanderer.journal.data.save.db.entities.composite.union

import androidx.room.Embedded
import androidx.room.Relation
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity
import com.wanderer.journal.data.save.db.entities.LocationEntity
import com.wanderer.journal.data.save.db.entities.MediaEntity
import com.wanderer.journal.data.save.db.entities.ParagraphEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class ParagraphUnionModel(
    @Embedded
    val paragraph: ParagraphEntity,

    @Relation(
        parentColumn = "paragraphId",
        entityColumn = "paragraphId",
        entity = EmotionParagraphRefEntity::class,
    )
    val emotionModelList: List<EmotionTagRefUnionModel>,

    @Relation(
        parentColumn = "paragraphId",
        entityColumn = "paragraphId",
        entity = LocationEntity::class,
    )
    val location: LocationEntity?,

    @Relation(
        parentColumn = "paragraphId",
        entityColumn = "parentParagraphId",
        entity = MediaEntity::class,
    )
    val mediaList: List<MediaEntity>,

    @Relation(
        parentColumn = "parentDiaryId",
        entityColumn = "diaryId",
        entity = DiaryEntity::class,
    )
    val diary: DiaryEntity,
) {

    /**
     * 段落的日期。
     * 段落只保存时刻，日期由所属日记的 [DiaryEntity.diaryDate] 提供。
     *
     * @return 段落所属日记的日期
     */
    val date: LocalDate
        get() = diary.diaryDate

    /**
     * 段落的完整记录时间。
     * 由所属日记的日期与段落的时刻组合而成，时刻为空时按当日零时处理。
     *
     * @return 段落的完整记录时间
     */
    val dateTime: LocalDateTime
        get() = date.atTime(paragraph.createTime ?: LocalTime.MIDNIGHT)
}