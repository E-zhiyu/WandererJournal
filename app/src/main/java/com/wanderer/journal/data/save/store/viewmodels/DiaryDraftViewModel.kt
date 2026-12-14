package com.wanderer.journal.data.save.store.viewmodels

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wanderer.journal.DiaryDraft
import com.wanderer.journal.data.save.store.diaryDraftStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DiaryDraftViewModel(
    private val dataStore: DataStore<DiaryDraft>
) : ViewModel() {
    val diaryDraft: StateFlow<DiaryDraft> = dataStore.data
        .catch { if (it is IOException) emit(DiaryDraft.getDefaultInstance()) else throw it }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            DiaryDraft.getDefaultInstance()
        )

    /**
     * 读取已保存的草稿内容。
     *
     * 不能改用 [diaryDraft] 的 `first()`：直接调用可能会导致读取到默认值
     *
     * @return 已保存的草稿内容
     */
    suspend fun loadDiaryDraft(): String = dataStore.data
        .catch { if (it is IOException) emit(DiaryDraft.getDefaultInstance()) else throw it }
        .first()
        .draft

    fun setDiaryDraft(draft: String) = viewModelScope.launch(
        Dispatchers.IO
    ) {
        dataStore.updateData { it.toBuilder().setDraft(draft).build() }
    }
}

/**
 * 获取日记草稿 DataStore ViewModel
 */
@Composable
fun dsDiaryDraftViewModel(): DiaryDraftViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel(
        factory = viewModelFactory {
            initializer {
                DiaryDraftViewModel(context.diaryDraftStore)
            }
        }
    )
}