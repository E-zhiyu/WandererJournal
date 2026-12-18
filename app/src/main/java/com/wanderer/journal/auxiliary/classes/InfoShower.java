package com.wanderer.journal.auxiliary.classes;

import android.content.Context;

import androidx.annotation.NonNull;

import com.wanderer.journal.R;
import com.wanderer.journal.data.save.db.entities.LifeNoteHistoryEntity;
import com.wanderer.journal.ui.others.dialogs.MarkdownDialogBuilder;

import java.time.LocalDateTime;

/**
 * 显示各种信息的帮助器
 */
public class InfoShower {

    /**
     * 显示人生笔记修改历史记录
     *
     * @param context       上下文
     * @param historyEntity 需要展示的人生笔记修改历史记录
     */
    public static void showLifeNoteHistory(@NonNull Context context, @NonNull LifeNoteHistoryEntity historyEntity) {
        //解析数据
        String insight = historyEntity.getInsight();
        String elaboration = historyEntity.getElaboration();
        LocalDateTime updateDateTime = historyEntity.getUpdateDateTime();

        //生成 Markdown 文本
        String info =
                //插入洞见
                "**" + context.getString(R.string.life_note_insight) + ":** " +
                        insight +
                        "\n\n" +

                        //插入阐述
                        "**" + context.getString(R.string.life_note_elaboration) + ":** " +
                        (elaboration.isEmpty() ? "<无阐述>" : elaboration) +
                        "\n\n" +

                        //插入时间
                        "**" + context.getString(R.string.time) + ":** " +
                        updateDateTime.format(CustomDateTimeFormatter.DateTime) +
                        "\n\n";

        //显示对话框
        new MarkdownDialogBuilder(context, info)
                .setTitle("修改历史")
                .setNegativeButton("关闭", null)
                .show();
    }
}
