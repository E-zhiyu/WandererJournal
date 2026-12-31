package com.wanderer.journal.ui.pages.main.home

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.services.DiaryService
import com.wanderer.journal.data.save.db.services.EmotionTagService
import com.wanderer.journal.data.save.db.services.LifeNoteService
import com.wanderer.journal.data.save.db.services.ParagraphService
import com.wanderer.journal.data.save.db.services.RoleService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class HomeUiState(
    val startDate: LocalDate? = null,
    val diaryCount: Int? = null,
    val paragraphCount: Int? = null,
    val emotionTagCount: Int? = null,
    val roleCount: Int? = null,
    val lifeNoteCount: Int? = null,
    val errorMessage: String? = null,
)

class HomeViewModel(context: Context) : ViewModel() {
    private val db = DiaryDb.getInstance(context)
    private val diaryService = DiaryService(context, db)
    private val paragraphService = ParagraphService(context, db)
    private val roleService = RoleService(context)

    // 首页日期与各项计数随数据库变化自动更新
    private val startDateFlow = diaryService.earliestDate()
    private val diaryCountFlow = diaryService.count()
    private val paragraphCountFlow = paragraphService.count()
    private val emotionCountFlow = EmotionTagService(db).count()
    private val roleCountFlow = roleService.count()
    private val lifeNoteCountFlow = LifeNoteService(context).count()

    private data class Counts(
        val diary: Int,
        val paragraph: Int,
        val emotion: Int,
        val role: Int,
        val lifeNote: Int,
    )

    private val countsFlow = combine(
        diaryCountFlow,
        paragraphCountFlow,
        emotionCountFlow,
        roleCountFlow,
        lifeNoteCountFlow
    ) { diary, paragraph, emotion, role, lifeNote ->
        // 这里返回一个自定义的计数数据类，或直接构造中间状态
        Counts(diary, paragraph, emotion, role, lifeNote)
    }

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // 保留原始数据，语言变化时界面可以重新格式化，无需等待数据库更新。
    val uiState: StateFlow<HomeUiState> = combine(
        startDateFlow, countsFlow, _error
    ) { startDate, counts, error ->
        HomeUiState(
            startDate = startDate,
            diaryCount = counts.diary,
            paragraphCount = counts.paragraph,
            emotionTagCount = counts.emotion,
            roleCount = counts.role,
            lifeNoteCount = counts.lifeNote,
            errorMessage = error,
        )
    }
        .catch { e -> _error.value = e.message }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun consumeError() {
        _error.value = null
    }
}

@Composable
fun homeViewModel(): HomeViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel(
        factory = viewModelFactory {
            initializer { HomeViewModel(context) }
        }
    )
}
