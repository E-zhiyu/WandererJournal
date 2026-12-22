package com.wanderer.journal.auxiliary.enums.unique;

public enum TagStrings {
    BACKUP_WORKER("backup_worker");                             //自动备份的 Worker
    private final String tag;

    TagStrings(String tag) {
        this.tag = tag;
    }

    public String t() {
        return tag;
    }
}
