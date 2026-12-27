package com.wanderer.journal.ui.pages.life_note

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wanderer.journal.data.save.db.entities.LifeNoteHistoryEntity
import com.wanderer.journal.data.save.db.services.LifeNoteService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable

internal data class LifeNoteForm(
    val insight: String = "",
    val elaboration: String = "",
) : Serializable

internal class LifeNoteInputViewModel(
    private val noteId: Long?,
    private val service: LifeNoteService,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    var form by mutableStateOf(savedState.get<LifeNoteForm>("form"))
        private set
    var missing by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
        private set
    var historyDeleted by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    // 历史版本单独订阅，删除记录时不覆盖正在编辑的表单。
    val history = (noteId?.let(service::history) ?: flowOf(emptyList()))
        .catch { error = it.stackTraceToString() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (form == null) {
            if (noteId == null) {
                updateForm(LifeNoteForm())
            } else {
                launchOperation {
                    val note = service.load(noteId)
                    if (note == null) missing = true
                    else updateForm(LifeNoteForm(note.insight, note.elaboration))
                }
            }
        }
    }

    fun updateForm(value: LifeNoteForm) {
        if (saving || saved) return
        form = value
        savedState["form"] = value
    }

    fun save() {
        val current = form ?: return
        if (saving || saved || current.insight.isBlank()) return
        saving = true
        launchOperation {
            try {
                saved = service.save(noteId, current.insight, current.elaboration)
                missing = !saved
            } finally {
                saving = false
            }
        }
    }

    fun deleteHistory(record: LifeNoteHistoryEntity) {
        launchOperation {
            service.deleteHistory(record)
            historyDeleted = true
        }
    }

    fun onHistoryDeletedShown() { historyDeleted = false }

    fun dismissError() { error = null }

    private fun launchOperation(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.stackTraceToString()
            }
        }
    }
}
