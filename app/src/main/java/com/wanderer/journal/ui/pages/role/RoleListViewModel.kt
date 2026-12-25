package com.wanderer.journal.ui.pages.role

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.auxiliary.enums.text.groupByRelationship
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.union.RoleWithAliaUnionModel
import com.wanderer.journal.data.save.db.services.RoleService
import com.wanderer.journal.data.save.preference.SearchHistoryPreference
import com.wanderer.journal.data.save.preference.SearchHistoryPreference.KEY_ROLE_INFO
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class RoleListResult(
    val keyword: String,
    val groups: Map<RoleRelationship, List<RoleWithAliaUnionModel>>,
)

internal class RoleListViewModel(context: Context) : ViewModel() {
    private val appContext = context.applicationContext
    private val service = RoleService(appContext)
    private val keyword = MutableStateFlow("")
    private val historyLock = Mutex()

    var history by mutableStateOf<List<String>>(emptyList())
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var deleted by mutableStateOf(false)
        private set

    @OptIn(ExperimentalCoroutinesApi::class)
    val result = keyword.flatMapLatest { query ->
        if (query.isNotEmpty()) delay(150)
        service.roles(query)
            .map { roles -> RoleListResult(query, roles.groupByRelationship { it.role.relationship }) }
            .catch {
                error = it.stackTraceToString()
                emit(RoleListResult(query, emptyMap()))
            }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        updateHistory { SearchHistoryPreference.getHistory(KEY_ROLE_INFO, appContext) }
    }

    fun search(text: String) {
        keyword.value = text.trim()
    }

    fun rememberSearch(text: String) {
        if (text.isBlank()) return
        updateHistory { SearchHistoryPreference.addKeyword(text.trim(), KEY_ROLE_INFO, appContext) }
    }

    fun removeSearch(text: String) {
        updateHistory { SearchHistoryPreference.removeKeyword(text, KEY_ROLE_INFO, appContext) }
    }

    fun clearHistory() {
        updateHistory {
            SearchHistoryPreference.clearHistory(KEY_ROLE_INFO, appContext)
            emptyList()
        }
    }

    // 沿用原有搜索记录，串行读写以免快速点击时旧结果覆盖新记录。
    private fun updateHistory(action: () -> List<String>) {
        viewModelScope.launch {
            historyLock.withLock {
                history = withContext(Dispatchers.IO) { action() }
            }
        }
    }

    fun delete(role: RoleEntity) {
        viewModelScope.launch {
            try {
                service.delete(role)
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
