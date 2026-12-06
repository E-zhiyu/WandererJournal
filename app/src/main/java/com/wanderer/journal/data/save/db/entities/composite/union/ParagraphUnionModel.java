package com.wanderer.journal.data.save.db.entities.composite.union;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Embedded;
import androidx.room.Relation;

import com.wanderer.journal.data.save.db.entities.DiaryEntity;
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity;
import com.wanderer.journal.data.save.db.entities.LocationEntity;
import com.wanderer.journal.data.save.db.entities.MediaEntity;
import com.wanderer.journal.data.save.db.entities.ParagraphEntity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public class ParagraphUnionModel {
    @Embedded
    private final ParagraphEntity paragraph;                  //段落实体
    @Relation(
            parentColumn = "paragraphId",
            entityColumn = "paragraphId",
            entity = EmotionParagraphRefEntity.class
    )
    private final List<EmotionTagRefUnionModel> emotionModelList;  //情绪标签（带情绪程度）列表
    @Relation(
            parentColumn = "paragraphId",
            entityColumn = "parentParagraphId",
            entity = MediaEntity.class
    )
    private List<MediaEntity> mediaList;                            //媒体列表
    @Nullable
    @Relation(
            parentColumn = "paragraphId",
            entityColumn = "paragraphId",
            entity = LocationEntity.class
    )
    private final LocationEntity location;                          //段落位置信息
    @Nullable
    @Relation(
            parentColumn = "parentDiaryId",
            entityColumn = "diaryId",
            entity = DiaryEntity.class
    )
    private DiaryEntity diary;                                      //段落所属的日记，提供日期部分

    public ParagraphUnionModel(ParagraphEntity paragraph, List<EmotionTagRefUnionModel> emotionModelList, @Nullable LocationEntity location) {
        this.paragraph = paragraph;
        this.emotionModelList = emotionModelList;
        this.location = location;
    }

    public ParagraphEntity getParagraph() {
        return paragraph;
    }

    public List<EmotionTagRefUnionModel> getEmotionModelList() {
        return emotionModelList;
    }

    public List<MediaEntity> getMediaList() {
        return mediaList;
    }

    public void setMediaList(List<MediaEntity> mediaList) {
        this.mediaList = mediaList;
    }

    @Nullable
    public LocationEntity getLocation() {
        return location;
    }

    @Nullable
    public DiaryEntity getDiary() {
        return diary;
    }

    public void setDiary(@Nullable DiaryEntity diary) {
        this.diary = diary;
    }

    /**
     * 获取段落的日期。
     * 段落只保存时刻，日期由所属日记的 {@code diaryDate} 提供。
     *
     * @return 段落所属日记的日期
     */
    @NonNull
    public LocalDate getDate() {
        if (diary != null) {
            return diary.getDiaryDate();
        }
        return LocalDate.now();
    }

    /**
     * 获取段落的完整记录时间。
     * 由所属日记的日期与段落的时刻组合而成，时刻为空时按当日零时处理。
     *
     * @return 段落的完整记录时间
     */
    @NonNull
    public LocalDateTime getDateTime() {
        LocalTime time = paragraph.getCreateTime();
        return getDate().atTime(time != null ? time : LocalTime.MIDNIGHT);
    }
}
