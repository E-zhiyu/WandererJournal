package com.wanderer.journal.ui.pages.paragraph

import android.content.Context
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
import com.wanderer.journal.auxiliary.classes.ParagraphAttachment
import com.wanderer.journal.auxiliary.classes.ParagraphFilter
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.auxiliary.enums.text.groupByRelationship
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.union.ParagraphUnionModel
import com.wanderer.journal.data.save.db.services.EmotionTagService
import com.wanderer.journal.data.save.db.services.ParagraphService
import com.wanderer.journal.data.save.db.services.RoleService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * 段落列表使用的常用角色数量。
 */
private const val COMMON_ROLE_COUNT = 10

/**
 * 角色搜索的防抖时长（毫秒）。
 *
 * 输入过程中每敲一个字都会改关键词，稍等一下再查库，避免无谓的查询。
 */
private const val ROLE_SEARCH_DEBOUNCE_MILLIS = 180L

/**
 * 角色搜索的结果。
 *
 * @param keyword 这批结果对应的搜索关键词
 * @param roles 命中的角色（按关系由近到远排序）
 */
data class RoleSearchResult(
    val keyword: String = "",
    val roles: List<RoleEntity> = emptyList(),
)

/**
 * 段落界面的数据来源。
 *
 * 把数据库中的段落（含情绪标签、媒体、位置）、情绪标签表、角色表映射为界面模型，
 * 并通过 [StateFlow] 暴露给 Compose。数据表发生变化时 Room 会重新发射，
 * 因此新增、修改、删除段落之后列表会自动刷新。
 */
class ParagraphViewModel(context: Context) : ViewModel() {
    private val service = ParagraphService(context)
    private val roleService = RoleService(context)
    private val _paragraphFilter = MutableStateFlow(ParagraphFilter())   // 段落过滤器
    val filter = _paragraphFilter.asStateFlow()

    /**
     * 段落列表。
     *
     * 首次查询完成前为 `null`，界面据此显示加载状态，避免先闪一下空状态。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val paragraphs: StateFlow<List<ParagraphUnionModel>?> = _paragraphFilter
        .map { it.showHiddenParagraph }
        .distinctUntilChanged()
        .flatMapLatest { service.paragraphs(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    /**
     * 符合过滤条件的段落编号列表
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val filterMatchedParagraphIds: StateFlow<List<Long>> = _paragraphFilter
        .flatMapLatest { service.matchedIds(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /** 全量情绪标签，供筛选对话框与段落附属数据对话框使用 */
    val emotionTags: StateFlow<List<ParagraphEmotion>> = EmotionTagService(context).allTags()
        .map { tags -> tags.map { ParagraphEmotion(emotionId = it.emotionId, name = it.name) } }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /** 常用角色（按最近使用时间排序），用于角色选择对话框的顶部快捷区 */
    val commonRoles: StateFlow<List<RoleEntity>> = roleService.commonRoles(COMMON_ROLE_COUNT)
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /** 按关系远近分组后的角色，用于角色选择对话框的分页 */
    val roleGroups: StateFlow<Map<RoleRelationship, List<RoleEntity>>> = roleService.allRoles()
        .map { roles -> roles.groupByRelationship { it.relationship } }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    /** 角色选择对话框的搜索关键词 */
    private val _roleSearchKeyword = MutableStateFlow("")
    val roleSearchKeyword: StateFlow<String> = _roleSearchKeyword.asStateFlow()

    /**
     * 角色搜索的命中结果。
     *
     * 关键词为空时不查询，直接给出空结果；关键词变化后先等 [ROLE_SEARCH_DEBOUNCE_MILLIS]，
     * 期间又来新关键词就取消上一次查询（[flatMapLatest] 会取消旧流程）。
     * 结果里带着它对应的关键词，界面据此区分「还在等查询」与「确实没有命中」。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val roleSearchResult: StateFlow<RoleSearchResult> = _roleSearchKeyword
        .flatMapLatest { keyword ->
            flow {
                if (keyword.isNotBlank()) delay(ROLE_SEARCH_DEBOUNCE_MILLIS.milliseconds)
                val safeKeyword = keyword.trim()
                if (safeKeyword.isEmpty()) {
                    emit(RoleSearchResult())
                } else {
                    emitAll(
                        roleService.searchByName(safeKeyword)
                            .map { roles -> RoleSearchResult(keyword = safeKeyword, roles = roles) }
                    )
                }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RoleSearchResult()
        )

    /**
     * 设置段落过滤器
     *
     * @param filter 段落过滤器
     */
    fun setFilter(filter: ParagraphFilter) {
        _paragraphFilter.value = filter
    }

    /**
     * 设置角色搜索关键词。
     *
     * 关闭角色选择对话框时传空字符串，回到「常用角色 + 分组」的默认内容。
     *
     * @param keyword 搜索关键词
     */
    fun searchRoles(keyword: String) {
        _roleSearchKeyword.value = keyword
    }

    var error by mutableStateOf<String?>(null)
        private set

    fun dismissError() {
        error = null
    }

    suspend fun deleteParagraph(ids: Set<Long>): Boolean =
        write { service.delete(ids) } != null

    /** 新增或修改成功后返回段落编号，失败时保留界面上的草稿。 */
    suspend fun sendParagraph(
        paragraphId: Long?,
        content: String,
        attachment: ParagraphAttachment,
    ): Long? = write { service.save(paragraphId, content, attachment) }

    private suspend fun <T : Any> write(action: suspend () -> T): T? = try {
        action()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        error = e.stackTraceToString()
        null
    }

    /** 插入角色引用时更新使用次数和最近使用时间。 */
    fun onRoleUsed(id: Long) {
        viewModelScope.launch { write { roleService.markUsed(id) } }
    }
}

/**
 * 获取段落界面的 [ParagraphViewModel]。
 */
@Composable
fun paragraphViewModel(): ParagraphViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel(
        factory = viewModelFactory {
            initializer {
                ParagraphViewModel(context)
            }
        }
    )
}
