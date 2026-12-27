package com.wanderer.journal.ui.pages.emotion

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.types.EmotionType
import com.wanderer.journal.data.save.db.entities.EmotionTagEntity
import com.wanderer.journal.data.save.db.services.EmotionTagService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.Serializable

internal data class EmotionTagForm(
    val name: String = "",
    val description: String = "",
    val type: EmotionType = EmotionType.NEUTRAL,
) : Serializable {
    constructor(tag: EmotionTagEntity) : this(
        name = tag.name,
        description = tag.description,
        type = EmotionType.fromOrdinal(tag.type),
    )

    @get:StringRes
    val nameError: Int?
        get() = when {
            name.isBlank() -> R.string.emotion_tag_name_required
            name.trim().length > 10 -> R.string.emotion_tag_name_too_long
            else -> null
        }

    fun toEntity(emotionId: Long?) = EmotionTagEntity(
        emotionId = emotionId ?: 0L,
        name = name.trim(),
        description = description.trim(),
        type = type.ordinal,
    )
}

internal class EmotionTagInputViewModel(
    private val emotionId: Long?,
    private val service: EmotionTagService,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    var form by mutableStateOf(savedState.get<EmotionTagForm>("form"))
        private set
    var saving by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
        private set
    var missing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        if (form == null) {
            if (emotionId == null) {
                updateForm(EmotionTagForm())
            } else {
                viewModelScope.launch {
                    try {
                        val tag = service.load(emotionId)
                        if (tag == null) missing = true else updateForm(EmotionTagForm(tag))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.stackTraceToString()
                    }
                }
            }
        }
    }

    fun updateForm(value: EmotionTagForm) {
        if (saving || saved) return
        form = value
        savedState["form"] = value
    }

    fun save() {
        val current = form ?: return
        if (saving || saved || missing || current.nameError != null) return
        saving = true
        viewModelScope.launch {
            try {
                saved = service.save(current.toEntity(emotionId))
                missing = !saved
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.stackTraceToString()
            } finally {
                saving = false
            }
        }
    }

    fun dismissError() { error = null }
}
