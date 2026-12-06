package com.wanderer.journal.auxiliary.classes

/**
 * 导入结果
 */
sealed class ImportResult {
    /** 显示标题 */
    abstract val title: String

    /** 全部导入成功 */
    data object Success : ImportResult() {
        override val title: String = "导入成功"
    }

    /** 数据全部缺失 */
    data object Missed : ImportResult() {
        override val title: String = "已缺失"
    }

    /** 部分成功 */
    data class PartlySuccess(
        val exceptionList: List<Throwable>,
    ) : ImportResult() {
        override val title: String = "不完全导入成功"
    }

    /** 失败 */
    data class Failure(
        val exception: Throwable,
    ) : ImportResult() {
        override val title: String = "导入失败"
    }

    companion object {
        fun success(): Success = Success

        fun missed(): Missed = Missed

        fun partlySuccess(exceptionList: List<Throwable>): PartlySuccess =
            PartlySuccess(exceptionList)

        fun failure(e: Throwable): Failure = Failure(e)
    }
}