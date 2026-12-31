package com.wanderer.journal.auxiliary.enums.text

import androidx.annotation.StringRes
import com.wanderer.journal.R

/** 数据库保存的是枚举序号，顺序固定为由远到近。 */
enum class RoleRelationship(@StringRes val titleRes: Int) {
    POOR(R.string.stats_role_relationship_poor),
    NOT_GET_ALONG(R.string.stats_role_relationship_not_get_along),
    NORMAL(R.string.stats_role_relationship_normal),
    NOT_BAD(R.string.stats_role_relationship_not_bad),
    CLOSE(R.string.stats_role_relationship_close);

    companion object {
        fun fromOrdinal(value: Int): RoleRelationship = entries.getOrElse(value) { NORMAL }
    }
}

/** 角色列表和写日记的选择面板按同一顺序显示非空分组，组内保留查询顺序。 */
internal fun <T> List<T>.groupByRelationship(relationship: (T) -> Int): Map<RoleRelationship, List<T>> =
    groupBy { RoleRelationship.fromOrdinal(relationship(it)) }.toSortedMap(reverseOrder())
