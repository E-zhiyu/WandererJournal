package com.wanderer.journal.auxiliary.classes

import androidx.annotation.StringRes
import com.wanderer.journal.R

/**
 * 导入结果
 */
sealed class ImportResult {
    /** 显示标题 */
    @get:StringRes
    abstract val titleRes: Int

    /** 全部导入成功 */
    data object Success : ImportResult() {
        override val titleRes: Int = R.string.restore_import_result_success
    }

    /** 数据全部缺失 */
    data object Missed : ImportResult() {
        override val titleRes: Int = R.string.restore_import_result_missed
    }

    /** 部分成功 */
    data class PartlySuccess(
        val exceptionList: List<Throwable>,
    ) : ImportResult() {
        override val titleRes: Int = R.string.restore_import_result_partly_success
    }

    /** 失败 */
    data class Failure(
        val exception: Throwable,
    ) : ImportResult() {
        override val titleRes: Int = R.string.restore_import_result_failure
    }

    companion object {
        fun success(): Success = Success

        fun missed(): Missed = Missed

        fun partlySuccess(exceptionList: List<Throwable>): PartlySuccess =
            PartlySuccess(exceptionList)

        fun failure(e: Throwable): Failure = Failure(e)
    }
}