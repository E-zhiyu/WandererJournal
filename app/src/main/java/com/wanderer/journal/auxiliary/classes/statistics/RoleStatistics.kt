package com.wanderer.journal.auxiliary.classes.statistics

import com.wanderer.journal.auxiliary.enums.text.RoleRelationship

/**
 * 常用角色的使用次数。
 *
 * @param name 角色名称
 * @param displayName 用户设置的显示名称
 * @param useCount 使用次数
 */
data class RoleUsage(
    val name: String,
    val useCount: Int,
    val displayName: String = "",
)

/**
 * 某一种角色关系下的角色数量。
 *
 * @param relationship 角色关系
 * @param count 角色数量
 */
data class RelationshipCount(
    val relationship: RoleRelationship,
    val count: Long,
)

/**
 * 角色统计卡片的数据。
 *
 * @param commonRoles 常用角色（按使用次数降序，最多 5 个）
 * @param relationshipCounts 各角色关系的角色数量
 */
data class RoleStatistics(
    val commonRoles: List<RoleUsage>,
    val relationshipCounts: List<RelationshipCount>,
)

/**
 * 常用情绪标签的使用次数。
 *
 * @param name 标签名称
 * @param useCount 使用次数
 */
data class EmotionTagUsage(
    val name: String,
    val useCount: Int,
)
