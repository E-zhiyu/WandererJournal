package com.wanderer.journal.auxiliary.enums.unique;

public enum KeyStrings {
    BACKUP_CHOICES("backup_choices"),                   //备份时的选择情况
    BACKUP_TARGET("backup_target"),                     //备份时的目标文件(夹)
    LIFE_NOTE_ID("life_note_id"),                       //人生笔记 ID
    ROLE_ID("role_id"),                                 //角色 ID
    EMOTION_TAG_ID("emotion_tag_id");                   //情绪标签的 ID
    private final String s;

    KeyStrings(String s) {
        this.s = s;
    }

    public String v() {
        return s;
    }
}
