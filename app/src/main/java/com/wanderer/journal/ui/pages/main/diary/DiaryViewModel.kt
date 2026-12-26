package com.wanderer.journal.ui.pages.main.diary

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.composite.union.DiaryContentUnionModel
import com.wanderer.journal.data.save.db.services.DiaryDateChange
import com.wanderer.journal.data.save.db.services.DiaryService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface DiaryUiEvent {
    data class Toast(@StringRes val message: Int) : DiaryUiEvent
    data class Error(val throwable: Throwable) : DiaryUiEvent
}

data class DiaryUiState(
    val diaries: List<DiaryContentUnionModel> = emptyList(),
    val isEmpty: Boolean = true,
    val isLoading: Boolean = true,
)

class DiaryViewModel(context: Context) : ViewModel() {

    private val service = DiaryService(context)

    // 1) 日记列表：DB → Flow，自动刷新
    val uiState: StateFlow<DiaryUiState> = service.diaries()
        .map { list -> DiaryUiState(list, list.isEmpty(), isLoading = false) }
        .catch { emit(DiaryUiState(isLoading = false)) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            DiaryUiState(),
        )

    // 2) 一次性事件：Toast / 错误，用 StateFlow 承载，UI 侧消费后清空
    private val _events = MutableStateFlow<DiaryUiEvent?>(null)
    val events: StateFlow<DiaryUiEvent?> = _events.asStateFlow()

    fun consumeEvent() {
        _events.value = null
    }

    internal var dateConflict by mutableStateOf<DiaryDateChange.Conflict?>(null)
        private set

    fun deleteDiary(diary: DiaryEntity) = launchWrite {
        service.delete(diary)
        _events.value = DiaryUiEvent.Toast(R.string.diary_deleted)
    }

    fun updateDiaryDate(diary: DiaryEntity, targetDate: LocalDate) = launchWrite {
        when (val result = service.changeDate(diary, targetDate)) {
            DiaryDateChange.Changed -> _events.value = DiaryUiEvent.Toast(R.string.diary_date_changed)
            DiaryDateChange.Unchanged -> Unit
            DiaryDateChange.Stale -> _events.value = DiaryUiEvent.Toast(R.string.diary_date_stale)
            is DiaryDateChange.Conflict -> dateConflict = result
        }
    }

    fun dismissDateConflict() {
        dateConflict = null
    }

    fun confirmDateMerge() {
        val conflict = dateConflict ?: return
        dateConflict = null
        launchWrite {
            val message = if (service.merge(conflict)) R.string.diary_merged else R.string.diary_date_stale
            _events.value = DiaryUiEvent.Toast(message)
        }
    }

    private fun launchWrite(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.value = DiaryUiEvent.Error(e)
            }
        }
    }

    /** 在界面当前显示的列表中定位，避免每次跳转都新增一个长期订阅。 */
    fun findScrollTargetPosition(targetDate: LocalDate, onResult: (Int, Int, Long) -> Unit) {
        val diaries = uiState.value.diaries
        if (diaries.isEmpty()) return
        val index = diaries.indexOfFirst { !it.diary.diaryDate.isAfter(targetDate) }
        val position = if (index < 0) diaries.lastIndex else index
        val target = diaries[position].diary
        val message = when {
            index < 0 -> R.string.diary_jump_earliest
            index == 0 -> R.string.diary_jump_latest
            target.diaryDate != targetDate -> R.string.diary_jump_nearest
            else -> R.string.diary_jump_target
        }
        _events.value = DiaryUiEvent.Toast(message)
        onResult(position, diaries.size, target.diaryId)
    }
}

@Composable
fun diaryViewModel(): DiaryViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel(
        factory = viewModelFactory {
            initializer { DiaryViewModel(context) }
        }
    )
}
