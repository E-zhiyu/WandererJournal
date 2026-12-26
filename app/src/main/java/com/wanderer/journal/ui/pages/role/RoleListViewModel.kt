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
import kotlin.time.Duration.Companion.milliseconds

internal data class RoleListResult(
    val keyword: String,
    val groups: Map<RoleRelationship, List<RoleWithAliaUnionModel>>,
)

internal class RoleListViewModel(context: Context) : ViewModel() {
    private val appContext = context.applicationContext
    private val service = RoleService(appContext)
    private val keyword = MutableStateFlow("")

    var history by mutableStateOf<List<String>>(emptyList())
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var deleted by mutableStateOf(false)
        private set

    @OptIn(ExperimentalCoroutinesApi::class)
    val result = keyword.flatMapLatest { query ->
        if (query.isNotEmpty()) delay(150.milliseconds)
        service.roles(query)
            .map { roles -> RoleListResult(query, roles.groupByRelationship { it.role.relationship }) }
            .catch {
                error = it.stackTraceToString()
                emit(RoleListResult(query, emptyMap()))
            }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun search(text: String) {
        keyword.value = text.trim()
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
