package com.wanderer.journal.auxiliary.enums.unique

enum class TagStrings(private val tag: String) {
    BACKUP_WORKER("backup_worker"); // 自动备份的 Worker

    fun t(): String = tag
}
