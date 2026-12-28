package com.wanderer.journal.ui.pages.life

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wanderer.journal.data.save.db.entities.LifeNoteEntity
import com.wanderer.journal.data.save.db.services.LifeNoteService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class LifeNoteListViewModel(private val service: LifeNoteService) : ViewModel() {
    // 只保留当前页面正在输入的内容。退出搜索时置空，不读写搜索历史。
    var query by mutableStateOf<TextFieldState?>(null)
    var error by mutableStateOf<String?>(null)
        private set
    var deleted by mutableStateOf(false)
        private set

    @OptIn(ExperimentalCoroutinesApi::class)
    val notes = snapshotFlow { query?.text?.toString().orEmpty().trim() }
        .flatMapLatest { keyword ->
            if (keyword.isNotEmpty()) delay(150)
            service.notes(keyword).catch {
                error = it.stackTraceToString()
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(note: LifeNoteEntity) {
        viewModelScope.launch {
            try {
                service.delete(note)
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
