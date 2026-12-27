package com.wanderer.journal.data.save.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object RoomMigrations {
    // 情绪标签添加分类字段
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE emotionTags ADD COLUMN type INTEGER NOT NULL DEFAULT 1")
        }
    }

    // 段落表添加段落 ID 的索引
    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_paragraphs_paragraphId` ON `paragraphs` (`paragraphId`)")
        }
    }

    // 媒体表添加媒体 ID 的索引
    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_medias_mediaId` ON `medias` (`mediaId`)")
        }
    }

    // 添加角色表和角色别名表
    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `roles` (
                    `roleId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT,
                    `identity` TEXT,
                    `impression` TEXT,
                    `relationship` INTEGER NOT NULL DEFAULT 2
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_roleId` ON `roles` (`roleId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_name` ON `roles` (`name`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_relationship` ON `roles` (`relationship`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_identity` ON `roles` (`identity`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_impression` ON `roles` (`impression`)")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `roleAlias` (
                    `aliaId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `roleId` INTEGER NOT NULL,
                    `alia` TEXT,
                    FOREIGN KEY(`roleId`) REFERENCES `roles`(`roleId`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roleAlias_roleId` ON `roleAlias` (`roleId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roleAlias_alia` ON `roleAlias` (`alia`)")
        }
    }

    // 添加角色使用次数字段、显示名称字段
    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE roles ADD COLUMN useCount INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_useCount` ON `roles` (`useCount`)")
            db.execSQL("ALTER TABLE roles ADD COLUMN displayName TEXT DEFAULT ''")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_displayName` ON `roles` (`displayName`)")
        }
    }

    // 添加人生笔记实体及其修改历史表
    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `lifeNotes` (
                    `noteId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `insight` TEXT,
                    `elaboration` TEXT,
                    `dateTime` INTEGER
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNotes_noteId` ON `lifeNotes` (`noteId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNotes_insight` ON `lifeNotes` (`insight`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNotes_elaboration` ON `lifeNotes` (`elaboration`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNotes_dateTime` ON `lifeNotes` (`dateTime`)")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `lifeNoteHistories` (
                    `historyId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `noteId` INTEGER NOT NULL,
                    `insight` TEXT,
                    `elaboration` TEXT,
                    `updateDateTime` INTEGER,
                    FOREIGN KEY(`noteId`) REFERENCES `lifeNotes`(`noteId`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNoteHistories_historyId` ON `lifeNoteHistories` (`historyId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNoteHistories_noteId` ON `lifeNoteHistories` (`noteId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNoteHistories_updateDateTime` ON `lifeNoteHistories` (`updateDateTime`)")
        }
    }

    // 角色添加最后使用时间字段
    val MIGRATION_7_8: Migration = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE roles ADD COLUMN latestUseTime INTEGER DEFAULT 0")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_latestUseTime` ON `roles` (`latestUseTime`)")
        }
    }

    // 添加段落隐私种类字段
    val MIGRATION_8_9: Migration = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE paragraphs ADD COLUMN privacyType INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_paragraphs_privacyType` ON `paragraphs` (`privacyType`)")
        }
    }

    // 添加位置信息表
    val MIGRATION_9_10: Migration = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `locations` (
                    `paragraphId` INTEGER NOT NULL,
                    `latitude` REAL NOT NULL,
                    `longitude` REAL NOT NULL,
                    `altitude` REAL NOT NULL,
                    PRIMARY KEY(`paragraphId`),
                    FOREIGN KEY(`paragraphId`) REFERENCES `paragraphs`(`paragraphId`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
        }
    }

    // 位置表添加 provider 和 isFineLocation 列
    val MIGRATION_10_11: Migration = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE locations ADD COLUMN `isFineLocation` INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE locations ADD COLUMN `provider` TEXT DEFAULT ''")
        }
    }

    // 实体类字段改为非空后重建表，同时把段落的 createTime 改为只保存当日时刻、位置的海拔改为可空
    val MIGRATION_11_12: Migration = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // 先让新父表使用正式表名，再建立指向它的子表。旧父表保留到子表复制完毕，
            // 避免启用外键时 DROP TABLE 级联删除尚未迁移的记录。
            // ---------- 日记：diaryDate 改为非空 ----------
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `diaries_new` (
                    `diaryId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `diaryDate` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            // 日期为空的日记没有意义，直接丢弃（其段落也一并丢弃，避免出现孤儿数据）
            db.execSQL(
                """
                INSERT INTO `diaries_new` (`diaryId`, `diaryDate`)
                SELECT `diaryId`, `diaryDate`
                FROM `diaries`
                WHERE `diaryDate` IS NOT NULL
                """.trimIndent()
            )
            db.execSQL("ALTER TABLE `diaries` RENAME TO `diaries_old`")
            db.execSQL("ALTER TABLE `diaries_new` RENAME TO `diaries`")

            // ---------- 段落：content 改为非空，createTime 改为当日毫秒偏移量 ----------
            // 旧版本的 createTime 是完整时间戳，新版本只保存时刻，
            // 日期部分由所属日记的 diaryDate 提供，因此这里对 86400000 取模。
            // 旧版本中偏移量为 0 表示「时刻未知」，迁移后统一用 NULL 表示。
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `paragraphs_new` (
                    `paragraphId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `parentDiaryId` INTEGER NOT NULL,
                    `content` TEXT NOT NULL,
                    `createTime` INTEGER,
                    `privacyType` INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY(`parentDiaryId`) REFERENCES `diaries`(`diaryId`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO `paragraphs_new` (`paragraphId`, `parentDiaryId`, `content`, `createTime`, `privacyType`)
                SELECT `paragraphId`, `parentDiaryId`, IFNULL(`content`, ''),
                       CASE
                           WHEN `createTime` IS NULL THEN NULL
                           WHEN `createTime` % 86400000 = 0 THEN NULL
                           ELSE ((`createTime` % 86400000) + 86400000) % 86400000
                       END,
                       `privacyType`
                FROM `paragraphs`
                WHERE `parentDiaryId` IN (SELECT `diaryId` FROM `diaries`)
                """.trimIndent()
            )
            db.execSQL("ALTER TABLE `paragraphs` RENAME TO `paragraphs_old`")
            db.execSQL("ALTER TABLE `paragraphs_new` RENAME TO `paragraphs`")

            // ---------- 媒体：fileUri 改为非空 ----------
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `medias_new` (
                    `mediaId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `fileUri` TEXT NOT NULL,
                    `parentParagraphId` INTEGER NOT NULL,
                    FOREIGN KEY(`parentParagraphId`) REFERENCES `paragraphs`(`paragraphId`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            // 没有文件路径的媒体记录无法恢复，直接丢弃
            db.execSQL(
                """
                INSERT INTO `medias_new` (`mediaId`, `fileUri`, `parentParagraphId`)
                SELECT `mediaId`, `fileUri`, `parentParagraphId`
                FROM `medias`
                WHERE `fileUri` IS NOT NULL
                  AND `parentParagraphId` IN (SELECT `paragraphId` FROM `paragraphs`)
                """.trimIndent()
            )

            // ---------- 情绪标签：name、description 改为非空 ----------
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `emotionTags_new` (
                    `emotionId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `type` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO `emotionTags_new` (`emotionId`, `name`, `description`, `type`)
                SELECT `emotionId`, IFNULL(`name`, ''), IFNULL(`description`, ''), `type`
                FROM `emotionTags`
                """.trimIndent()
            )
            db.execSQL("ALTER TABLE `emotionTags` RENAME TO `emotionTags_old`")
            db.execSQL("ALTER TABLE `emotionTags_new` RENAME TO `emotionTags`")

            // ---------- 角色：name、displayName、identity、impression、latestUseTime 改为非空 ----------
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `roles_new` (
                    `roleId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `displayName` TEXT NOT NULL DEFAULT '',
                    `identity` TEXT NOT NULL,
                    `impression` TEXT NOT NULL,
                    `relationship` INTEGER NOT NULL DEFAULT 2,
                    `useCount` INTEGER NOT NULL DEFAULT 0,
                    `latestUseTime` INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO `roles_new` (
                    `roleId`, `name`, `displayName`, `identity`, `impression`,
                    `relationship`, `useCount`, `latestUseTime`
                )
                SELECT `roleId`, IFNULL(`name`, ''), IFNULL(`displayName`, ''),
                       IFNULL(`identity`, ''), IFNULL(`impression`, ''),
                       `relationship`, `useCount`, IFNULL(`latestUseTime`, 0)
                FROM `roles`
                """.trimIndent()
            )
            db.execSQL("ALTER TABLE `roles` RENAME TO `roles_old`")
            db.execSQL("ALTER TABLE `roles_new` RENAME TO `roles`")

            // ---------- 角色别名：alia 改为非空 ----------
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `roleAlias_new` (
                    `aliaId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `roleId` INTEGER NOT NULL,
                    `alia` TEXT NOT NULL,
                    FOREIGN KEY(`roleId`) REFERENCES `roles`(`roleId`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            // 内容为空的别名没有意义，直接丢弃
            db.execSQL(
                """
                INSERT INTO `roleAlias_new` (`aliaId`, `roleId`, `alia`)
                SELECT `aliaId`, `roleId`, `alia`
                FROM `roleAlias`
                WHERE `alia` IS NOT NULL
                  AND `roleId` IN (SELECT `roleId` FROM `roles`)
                """.trimIndent()
            )

            // ---------- 人生笔记：文本和更新时间改为非空 ----------
            // 旧记录缺少时间时优先借用关联版本的时间，均缺失时用 0 表示未知。
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `lifeNotes_new` (
                    `noteId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `insight` TEXT NOT NULL,
                    `elaboration` TEXT NOT NULL,
                    `dateTime` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO `lifeNotes_new` (`noteId`, `insight`, `elaboration`, `dateTime`)
                SELECT `noteId`, IFNULL(`insight`, ''), IFNULL(`elaboration`, ''),
                       COALESCE(
                           `dateTime`,
                           (SELECT MAX(`updateDateTime`) FROM `lifeNoteHistories` WHERE `noteId` = n.`noteId`),
                           0
                       )
                FROM `lifeNotes` AS n
                """.trimIndent()
            )
            db.execSQL("ALTER TABLE `lifeNotes` RENAME TO `lifeNotes_old`")
            db.execSQL("ALTER TABLE `lifeNotes_new` RENAME TO `lifeNotes`")

            // ---------- 人生笔记修改历史：文本和更新时间改为非空 ----------
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `lifeNoteHistories_new` (
                    `historyId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `noteId` INTEGER NOT NULL,
                    `insight` TEXT NOT NULL,
                    `elaboration` TEXT NOT NULL,
                    `updateDateTime` INTEGER NOT NULL,
                    FOREIGN KEY(`noteId`) REFERENCES `lifeNotes`(`noteId`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO `lifeNoteHistories_new` (`historyId`, `noteId`, `insight`, `elaboration`, `updateDateTime`)
                SELECT `historyId`, `noteId`, IFNULL(`insight`, ''), IFNULL(`elaboration`, ''),
                       COALESCE(
                           `updateDateTime`,
                           (SELECT `dateTime` FROM `lifeNotes` WHERE `noteId` = h.`noteId`)
                       )
                FROM `lifeNoteHistories` AS h
                WHERE `noteId` IN (SELECT `noteId` FROM `lifeNotes`)
                """.trimIndent()
            )

            // ---------- 位置：altitude 改为可空 ----------
            // 旧版本用 0 表示「没有海拔」，无法与真实海拔 0 区分，迁移后统一用 NULL 表示。
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `locations_new` (
                    `paragraphId` INTEGER NOT NULL,
                    `latitude` REAL NOT NULL,
                    `longitude` REAL NOT NULL,
                    `altitude` REAL,
                    `isFineLocation` INTEGER NOT NULL DEFAULT 1,
                    `provider` TEXT DEFAULT '',
                    PRIMARY KEY(`paragraphId`),
                    FOREIGN KEY(`paragraphId`) REFERENCES `paragraphs`(`paragraphId`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO `locations_new` (
                    `paragraphId`, `latitude`, `longitude`, `altitude`, `isFineLocation`, `provider`
                )
                SELECT `paragraphId`, `latitude`, `longitude`,
                       CASE WHEN `altitude` = 0 THEN NULL ELSE `altitude` END,
                       `isFineLocation`, `provider`
                FROM `locations`
                WHERE `paragraphId` IN (SELECT `paragraphId` FROM `paragraphs`)
                """.trimIndent()
            )

            // 重新绑定段落和情绪标签的外键，仅保留仍有关联的记录。
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `emotionParagraphCrossRef_new` (
                    `paragraphId` INTEGER NOT NULL,
                    `emotionId` INTEGER NOT NULL,
                    `degree` INTEGER NOT NULL,
                    PRIMARY KEY(`paragraphId`, `emotionId`),
                    FOREIGN KEY(`paragraphId`) REFERENCES `paragraphs`(`paragraphId`)
                        ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`emotionId`) REFERENCES `emotionTags`(`emotionId`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO `emotionParagraphCrossRef_new` (`paragraphId`, `emotionId`, `degree`)
                SELECT `paragraphId`, `emotionId`, `degree`
                FROM `emotionParagraphCrossRef`
                WHERE `paragraphId` IN (SELECT `paragraphId` FROM `paragraphs`)
                  AND `emotionId` IN (SELECT `emotionId` FROM `emotionTags`)
                """.trimIndent()
            )

            // ---------- 先清理旧子表，再移除旧父表 ----------
            db.execSQL("DROP TABLE IF EXISTS `medias`")
            db.execSQL("DROP TABLE IF EXISTS `locations`")
            db.execSQL("DROP TABLE IF EXISTS `emotionParagraphCrossRef`")
            db.execSQL("DROP TABLE IF EXISTS `paragraphs_old`")
            db.execSQL("DROP TABLE IF EXISTS `diaries_old`")
            db.execSQL("DROP TABLE IF EXISTS `emotionTags_old`")
            db.execSQL("DROP TABLE IF EXISTS `roleAlias`")
            db.execSQL("DROP TABLE IF EXISTS `roles_old`")
            db.execSQL("DROP TABLE IF EXISTS `lifeNoteHistories`")
            db.execSQL("DROP TABLE IF EXISTS `lifeNotes_old`")

            db.execSQL("ALTER TABLE `medias_new` RENAME TO `medias`")
            db.execSQL("ALTER TABLE `locations_new` RENAME TO `locations`")
            db.execSQL("ALTER TABLE `emotionParagraphCrossRef_new` RENAME TO `emotionParagraphCrossRef`")
            db.execSQL("ALTER TABLE `roleAlias_new` RENAME TO `roleAlias`")
            db.execSQL("ALTER TABLE `lifeNoteHistories_new` RENAME TO `lifeNoteHistories`")

            // ---------- 重建索引 ----------
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_diaries_diaryDate` ON `diaries` (`diaryDate`)")

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_paragraphs_parentDiaryId` ON `paragraphs` (`parentDiaryId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_paragraphs_createTime` ON `paragraphs` (`createTime`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_paragraphs_paragraphId` ON `paragraphs` (`paragraphId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_paragraphs_privacyType` ON `paragraphs` (`privacyType`)")

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_medias_parentParagraphId` ON `medias` (`parentParagraphId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_medias_mediaId` ON `medias` (`mediaId`)")

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_emotionTags_emotionId` ON `emotionTags` (`emotionId`)")

            db.execSQL(
                """
                CREATE INDEX IF NOT EXISTS `index_emotionParagraphCrossRef_paragraphId`
                ON `emotionParagraphCrossRef` (`paragraphId`)
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE INDEX IF NOT EXISTS `index_emotionParagraphCrossRef_emotionId`
                ON `emotionParagraphCrossRef` (`emotionId`)
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE INDEX IF NOT EXISTS `index_emotionParagraphCrossRef_degree`
                ON `emotionParagraphCrossRef` (`degree`)
                """.trimIndent()
            )

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_roleId` ON `roles` (`roleId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_name` ON `roles` (`name`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_displayName` ON `roles` (`displayName`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_relationship` ON `roles` (`relationship`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_identity` ON `roles` (`identity`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_impression` ON `roles` (`impression`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_useCount` ON `roles` (`useCount`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roles_latestUseTime` ON `roles` (`latestUseTime`)")

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roleAlias_roleId` ON `roleAlias` (`roleId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roleAlias_alia` ON `roleAlias` (`alia`)")

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNotes_noteId` ON `lifeNotes` (`noteId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNotes_insight` ON `lifeNotes` (`insight`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNotes_elaboration` ON `lifeNotes` (`elaboration`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNotes_dateTime` ON `lifeNotes` (`dateTime`)")

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNoteHistories_historyId` ON `lifeNoteHistories` (`historyId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_lifeNoteHistories_noteId` ON `lifeNoteHistories` (`noteId`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_lifeNoteHistories_updateDateTime` ON `lifeNoteHistories` (`updateDateTime`)"
            )
        }
    }
}
