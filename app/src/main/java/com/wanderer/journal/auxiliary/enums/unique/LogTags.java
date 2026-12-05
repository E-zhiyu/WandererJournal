package com.wanderer.journal.auxiliary.enums.unique;

public enum LogTags {
    RESTORE_WORKER("RestoreWorker"),
    BACKUP_WORKER("BackupWorker"),
    WORK_STATS("WorkStats"),
    APPLICATION("WandererJournal"),
    WRITE_ACTIVITY("WriteActivity"),
    READ_ACTIVITY("ReadActivity"),
    ROLE_SELECT_BOTTOM_SHEET("RoleSelectBottomSheet"),
    SAF_HELPER("SAFHelper"),
    AUTH_ACTIVITY("AuthActivity"),
    BIOMETRIC_HELPER("BiometricHelper"),
    DATA_IO_HELPER("DataIOHelper"),
    FILE_HELPER("FileHelper"),
    SCROLL_HELPER("ScrollHelper"),
    LOCATION_HELPER("LocationHelper"),
    BOOT_RECEIVER("BootReceiver"),
    DIARY_ALARM_RECEIVER("DiaryAlarmReceiver"),
    ALARM_HELPER("AlarmHelper"),
    MEDIA_HELPER("MediaHelper"),
    SHARE_PREVIEW_ACTIVITY("SharePreviewActivity"),
    SHARE_WEB_VIEW("ShareWebView"),
    ZIP_HELPER("ZipHelper"),
    PARAGRAPH_INNER_MEDIA_ADAPTER("ParagraphInnerMediaAdapter");
    private final String tagName;

    LogTags(String tagName) {
        this.tagName = tagName;
    }

    /**
     * 获取标签名称
     *
     * @return 标签名称字符串
     */
    public String n() {
        return tagName;
    }
}
