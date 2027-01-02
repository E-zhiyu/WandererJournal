package com.wanderer.journal.ui.pages.statistics

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wanderer.journal.auxiliary.classes.statistics.EmotionStatistics
import com.wanderer.journal.auxiliary.classes.statistics.MemoryPixels
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphStatistics
import com.wanderer.journal.auxiliary.classes.statistics.RoleStatistics
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.services.DiaryOverview
import com.wanderer.journal.data.save.db.services.StatisticsService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

/**
 * 数据统计界面状态。
 *
 * @param currentContinuousDays 当前连续记日记天数
 * @param maxContinuousDays 最大连续记日记天数
 * @param maxDiaryLength 最大日记长度，null 表示尚未加载
 * @param averageDiaryLength 平均日记长度，null 表示尚未加载
 * @param memoryPixels 可选年份和当前年份的记忆像素，null 表示尚未加载
 * @param roleStatistics 角色统计数据，null 表示不显示角色统计卡片
 * @param emotionStatistics 情绪标签统计数据，null 表示不显示情绪标签统计卡片
 * @param paragraphStatistics 段落统计数据，null 表示尚未加载
 * @param errorMessage 读取数据时发生的错误信息
 */
data class StatisticsUiState(
    val currentContinuousDays: Int = 0,
    val maxContinuousDays: Int = 0,
    val maxDiaryLength: Int? = null,
    val averageDiaryLength: Int? = null,
    val memoryPixels: MemoryPixels? = null,
    val roleStatistics: RoleStatistics? = null,
    val emotionStatistics: EmotionStatistics? = null,
    val paragraphStatistics: ParagraphStatistics? = null,
    val errorMessage: String? = null,
)

/** 组合统计数据流并管理界面状态。 */
class StatisticsViewModel(context: Context) : ViewModel() {
    private val service = StatisticsService(DiaryDb.getInstance(context))
    private val selectedPixelYear = MutableStateFlow<Int?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)

    /**
     * 捕获数据流中的异常，把错误信息交给界面展示并回退到默认数据，
     * 避免某一路查询失败导致整个界面状态流终止。
     */
    private fun <T> Flow<T>.catchError(fallback: T): Flow<T> = catch { e ->
        _errorMessage.value = e.message ?: e.toString()
        emit(fallback)
    }

    private val overviewFlow = combine(
        service.diaryOverview(LocalDate.now()).catchError(DiaryOverview()),
        selectedPixelYear,
    ) { diary, year ->
        StatisticsUiState(
            currentContinuousDays = diary.currentContinuousDays,
            maxContinuousDays = diary.maxContinuousDays,
            maxDiaryLength = diary.maxLength,
            averageDiaryLength = diary.averageLength,
            memoryPixels = diary.calendar?.select(year),
        )
    }.flowOn(Dispatchers.Default)

    fun selectPixelYear(year: Int) {
        selectedPixelYear.value = year
    }

    val uiState: StateFlow<StatisticsUiState> = combine(
        overviewFlow,
        service.roleStatistics().catchError(null),
        service.emotionStatistics().catchError(null),
        service.paragraphStatistics().catchError(null),
        _errorMessage,
    ) { overview, roleStatistics, emotionStatistics, paragraphStatistics, errorMessage ->
        overview.copy(
            roleStatistics = roleStatistics,
            emotionStatistics = emotionStatistics,
            paragraphStatistics = paragraphStatistics,
            errorMessage = errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatisticsUiState(),
    )

    /**
     * 消费并清除已展示过的错误信息。
     */
    fun consumeError() {
        _errorMessage.value = null
    }
}

/**
 * 获取数据统计界面的 [StatisticsViewModel]。
 */
@Composable
fun statisticsViewModel(): StatisticsViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel(
        factory = viewModelFactory {
            initializer { StatisticsViewModel(context) }
        }
    )
}
