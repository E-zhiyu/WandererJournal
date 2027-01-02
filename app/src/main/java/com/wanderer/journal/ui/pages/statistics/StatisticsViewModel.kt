package com.wanderer.journal.ui.pages.statistics

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wanderer.journal.auxiliary.classes.statistics.RoleStatistics
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.services.StatisticsService
import com.wanderer.journal.data.save.db.services.YearStatistics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.time.Duration.Companion.milliseconds

internal data class StatisticsUiState(
    val report: YearStatistics? = null,
    val includePrivate: Boolean = false,
    val failed: Boolean = false,
    val yearRemoved: Boolean = false,
)

internal data class RolesState(val data: RoleStatistics? = null, val failed: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModel(context: Context) : ViewModel() {
    private val service = StatisticsService(DiaryDb.getInstance(context))
    private val requestedYear = MutableStateFlow<Int?>(null)
    private val today = MutableStateFlow(LocalDate.now())
    private val retryCount = MutableStateFlow(0)
    private val roleRetry = MutableStateFlow(0)
    private val access = MutableStateFlow(false)
    internal val includePrivate = access.asStateFlow()

    // 最近一次发布的统计快照。界面停止收集后再次回到前台时，只要可见范围未变就沿用，
    // 避免整页先退回占位再重新组合，导致图表动画重复播放。撤销隐私访问时立即清除。
    @Volatile
    private var snapshot: StatisticsUiState? = null

    // 不持久化验证结果。界面停止收集时立即丢弃含隐私信息的统计快照。
    private val subscription = SharingStarted.WhileSubscribed(0, 0)
    internal val uiState =
        combine(today, access, retryCount) { date, allowed, _ -> date to allowed }
            .flatMapLatest { scope ->
                val allowed = scope.second
                val retained = snapshot?.takeIf { it.includePrivate == allowed && it.report != null }
                combine(
                    service.history(scope.first, allowed),
                    requestedYear
                ) { history, requested ->
                    val report = history.select(requested)
                    StatisticsUiState(
                        report,
                        allowed,
                        yearRemoved = requested != null && requested != report.year
                    )
                }.onStart { emit(retained ?: StatisticsUiState(includePrivate = allowed)) }
                    .catch { emit(StatisticsUiState(includePrivate = allowed, failed = true)) }
            }
            .onEach { snapshot = it }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, subscription, StatisticsUiState())

    internal val roles = roleRetry.flatMapLatest {
        service.roleStatistics().map { RolesState(it) }
            .catch { emit(RolesState(failed = true)) }
    }.stateIn(viewModelScope, subscription, RolesState())

    fun selectYear(year: Int) {
        requestedYear.value = year
    }

    fun retry() {
        retryCount.value++
    }

    fun retryRoles() {
        roleRetry.value++
    }

    fun refreshDate() {
        today.value = LocalDate.now()
    }

    private var expiry: Job? = null

    fun setPrivateAccess(allowed: Boolean) {
        if (access.value == allowed) return
        expiry?.cancel()
        access.value = allowed
        if (allowed) {
            expiry = viewModelScope.launch {
                delay(300_000.milliseconds)
                setPrivateAccess(false)
            }
        } else {
            requestedYear.value = null
            snapshot = null
        }
    }

    internal suspend fun canRead(date: LocalDate): Boolean {
        val allowed = access.value
        return date <= LocalDate.now() && service.hasEntry(date, allowed) && allowed == access.value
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
