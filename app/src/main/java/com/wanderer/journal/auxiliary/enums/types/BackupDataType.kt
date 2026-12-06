package com.wanderer.journal.auxiliary.enums.types

import android.content.Context
import com.wanderer.journal.data.backup.helpers.BackupHelperBase
import com.wanderer.journal.data.backup.helpers.DiaryBackupHelper
import com.wanderer.journal.data.backup.helpers.LifeNoteBackupHelper
import com.wanderer.journal.data.backup.helpers.RoleBackupHelper

/**
 * 备份的数据类型
 */
enum class BackupDataType(
    val title: String,
    private val helperFactory: (Context) -> BackupHelperBase<*, *>,
    val fileName: String,
) {
    DIARY(
        title = "日记数据",
        helperFactory = ::DiaryBackupHelper,
        fileName = "diary.json",
    ),
    ROLE(
        title = "角色数据",
        helperFactory = ::RoleBackupHelper,
        fileName = "role.json",
    ),
    LIFE_NOTE(
        title = "人生笔记数据",
        helperFactory = ::LifeNoteBackupHelper,
        fileName = "life_note.json",
    );

    /**
     * 创建备份帮助器
     *
     * @param context 上下文
     * @return 备份帮助器实例
     */
    fun createBackupHelper(context: Context): BackupHelperBase<*, *> = helperFactory(context)

    companion object {
        /**
         * 根据文件名称判断数据种类
         *
         * @param fileName 文件名称
         * @return 数据类型，若无法匹配类型则返回 null
         */
        fun fromFileName(fileName: String): BackupDataType? =
            entries.firstOrNull { it.fileName == fileName }
    }
}