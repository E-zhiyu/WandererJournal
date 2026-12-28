package com.wanderer.journal.ui.pages.emotion

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wanderer.journal.auxiliary.enums.types.EmotionType
import com.wanderer.journal.data.save.db.entities.EmotionTagEntity
import com.wanderer.journal.data.save.db.entities.composite.union.UsedEmotionTagUnionModel
import com.wanderer.journal.data.save.db.services.EmotionTagService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class EmotionTagListResult(
    val keyword: String,
    val groups: Map<EmotionType, List<UsedEmotionTagUnionModel>>,
)

internal fun List<UsedEmotionTagUnionModel>.groupByEmotionType() =
    groupBy { EmotionType.fromOrdinal(it.emotionTag.type) }.toSortedMap()

internal class EmotionTagListViewModel(private val service: EmotionTagService) : ViewModel() {
    // null 表示搜索框已收起。只保留当前输入，不记录搜索历史。
    var query by mutableStateOf<TextFieldState?>(null)
    var error by mutableStateOf<String?>(null)
        private set
    var deleted by mutableStateOf(false)
        private set

    @OptIn(ExperimentalCoroutinesApi::class)
    val result = snapshotFlow { query?.text?.toString().orEmpty().trim() }
        .flatMapLatest { keyword ->
            if (keyword.isNotEmpty()) delay(150)
            service.tags(keyword)
                .map { EmotionTagListResult(keyword, it.groupByEmotionType()) }
                .flowOn(Dispatchers.Default)
                .catch {
                    error = it.stackTraceToString()
                    emit(EmotionTagListResult(keyword, emptyMap()))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(tag: EmotionTagEntity) {
        viewModelScope.launch {
            try {
                service.delete(tag)
                deleted = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.stackTraceToString()
            }
        }
    }

    fun onDeletedShown() { deleted = false }

    fun dismissError() { error = null }
}
