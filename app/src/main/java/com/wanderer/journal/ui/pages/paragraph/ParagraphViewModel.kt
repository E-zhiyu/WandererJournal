package com.wanderer.journal.ui.pages.paragraph

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.sqlite.db.SimpleSQLiteQuery
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.union.ParagraphUnionModel
import com.wanderer.journal.helpers.file.deleteFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
 *
 * @param db 数据库实例
 */
class ParagraphViewModel(private val db: DiaryDb) : ViewModel() {
    private val _paragraphFilter = MutableStateFlow(ParagraphFilter())   // 段落过滤器
    val filter = _paragraphFilter.asStateFlow()

    /**
     * 段落列表。
     *
     * 首次查询完成前为 `null`，界面据此显示加载状态，避免先闪一下空状态。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val paragraphs: StateFlow<List<ParagraphUnionModel>?> = _paragraphFilter
        .flatMapLatest { db.paragraphDao().getAllParagraphFlow(it.showHiddenParagraph) }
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
        .flatMapLatest { getFilterMatchedParagraphIdsFlow(it, db) }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /** 全量情绪标签，供筛选对话框与段落附属数据对话框使用 */
    val emotionTags: StateFlow<List<ParagraphEmotion>> = db.emotionTagDao().getEmotionTagFlow()
        .map { tags -> tags.map { ParagraphEmotion(emotionId = it.emotionId, name = it.name) } }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /** 常用角色（按最近使用时间排序），用于角色选择对话框的顶部快捷区 */
    val commonRoles: StateFlow<List<RoleEntity>> = db.roleDao()
        .getCommonRoleFlow(COMMON_ROLE_COUNT)
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /** 按关系远近分组后的角色，用于角色选择对话框的分页 */
    val roleGroups: StateFlow<List<Pair<String, List<RoleEntity>>>> = db.roleDao()
        .getAllRoleFlow()
        .map { roles -> roles.toRoleGroups() }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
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
                        db.roleDao().searchRoleByName(safeKeyword.escapeForLike())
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

    /**
     * 删除段落
     *
     * @param ids 需要删除的段落的显示模型
     * @param context 上下文
     */
    fun deleteParagraph(ids: Set<Long>, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            // 获取所有需要删除的媒体 Uri
            val mediaUris = db.mediaDao().getMediaUriByParagraphId(ids)

            // 删除数据库记录
            db.paragraphDao().deleteParagraphById(ids)

            // 删除媒体文件
            for (fileUri in mediaUris) {
                deleteFile(uri = fileUri, context = context)
            }
        }
    }

    /**
     * 发送段落
     *
     * @param paragraphId 要修改的段落的编号，为 `null` 时添加段落，否则修改其所指的段落
     * @param content 段落文本内容
     * @param attachment 段落附属数据
     * @param context 上下文
     */
    suspend fun sendParagraph(
        paragraphId: Long?,
        content: String,
        attachment: ParagraphAttachment,
        context: Context
    ): Long = withContext(Dispatchers.IO) {
        if (paragraphId != null) {
            db.paragraphDao().modifyParagraph(
                paragraphId = paragraphId,
                content = content,
                attachment = attachment,
                context = context,
                diaryDao = db.diaryDao(),
                mediaDao = db.mediaDao(),
                emotionTagDao = db.emotionTagDao()
            )
            paragraphId
        } else {
            db.paragraphDao().addParagraph(
                content = content,
                attachment = attachment,
                context = context,
                diaryDao = db.diaryDao(),
                mediaDao = db.mediaDao(),
                emotionTagDao = db.emotionTagDao()
            )
        }
    }

    /**
     * 角色使用后的回调，用于添加角色使用次数并设置最近使用时间
     *
     * @param id 使用的角色的编号
     */
    fun onRoleUsed(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            db.roleDao().updateRoleUseData(id)
        }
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
                ParagraphViewModel(DiaryDb.getInstance(context))
            }
        }
    )
}

/**
 * 按关系远近把角色分组。
 *
 * 查询已经按 `relationship` 降序排列，`groupBy` 会保留首次出现的顺序，
 * 因此分组结果与旧界面一致（关系最紧密的一组在最前）。
 *
 * @return 分组标题与组内角色名称的配对列表
 */
private fun List<RoleEntity>.toRoleGroups(): List<Pair<String, List<RoleEntity>>> {
    val relationships = RoleRelationship.entries.toTypedArray()
    return groupBy { it.relationship }.map { [relationship, roles] ->
        val title = relationships.getOrNull(relationship)?.title.orEmpty()
        title to roles.map { it }
    }
}

/**
 * 将搜索文本中的特殊字符用 `/` 进行转义
 *
 * @return 可直接拼进 `LIKE` 的关键词
 */
private fun String.escapeForLike(): String = replace("/", "//")
    .replace("%", "/%")
    .replace("_", "/_")

/**
 * 获取匹配搜索的段落的编号
 *
 * @param filter 段落过滤条件
 * @param db     数据库实例
 * @return 包含所有匹配搜索的段落编号列表的 [Flow]
 */
private suspend fun getFilterMatchedParagraphIdsFlow(
    filter: ParagraphFilter,
    db: DiaryDb,
): Flow<List<Long>> = withContext(Dispatchers.IO) {
    if (!filter.hasFilter) return@withContext emptyFlow()

    val paragraphDao = db.paragraphDao()
    val sql = StringBuilder("SELECT p.paragraphId FROM paragraphs p WHERE 1=1 ")

    if (!filter.showHiddenParagraph) {
        sql.append(" AND p.privacyType != 2 ")
    }

    /**
     * 获取搜索参数
     *
     * @param keywordList      搜索关键词列表
     * @param emotionWhiteList 情绪标签白名单（k：标签编号；v：要求的等级范围，闭区间 `first..last`）
     * @param sql              SQL 语句构建器
     * @param isAndMode        多词搜索模式是否为“与”模式
     * @return 匹配 SQL 中参数通配符的参数列表
     */
    fun getSearchArgs(
        keywordList: List<String>,
        emotionWhiteList: Map<Long, IntRange>?,
        sql: StringBuilder,
        isAndMode: Boolean,
    ): List<Any> {
        val args = mutableListOf<Any>()

        // 动态拼接多词内容过滤 (LIKE 方案)
        if (keywordList.isNotEmpty()) {
            sql.append(" AND (")
            val joiner = if (isAndMode) " AND " else " OR "

            keywordList.forEachIndexed { index, keyword ->
                // 转义处理，防止用户输入 % 或 _ 导致逻辑崩溃
                val safeKeyword = keyword
                    .replace("/", "//")
                    .replace("%", "/%")
                    .replace("_", "/_")

                sql.append(" content LIKE ? ESCAPE '/'")
                args.add("%$safeKeyword%")

                if (index < keywordList.size - 1) {
                    sql.append(joiner)
                }
            }

            sql.append(")")
        }

        // 动态拼接情绪标签过滤：等级落在闭区间 [下限, 上限] 内才算命中
        val useEmotionFilter = !emotionWhiteList.isNullOrEmpty()
        if (useEmotionFilter) {
            sql.append(" AND EXISTS (SELECT 1 FROM emotionParagraphCrossRef ref WHERE ref.paragraphId = p.paragraphId AND (")
            emotionWhiteList.entries.forEachIndexed { index, entry ->
                sql.append("(ref.emotionId = ? AND ref.degree BETWEEN ? AND ?)")
                args.add(entry.key)                  // emotionId
                args.add(entry.value.first)          // 等级下限
                args.add(entry.value.last)           // 等级上限
                if (index < emotionWhiteList.size - 1) sql.append(" OR ")
            }
            sql.append("))")
        }

        return args
    }

    val args = getSearchArgs(filter.keywords, filter.emotionWhiteList, sql, filter.andMode)

    // 媒体
    if (filter.mediaRequired) {
        sql.append(" AND p.paragraphId IN (SELECT parentParagraphId FROM medias)")
    }

    // 位置
    if (filter.locationRequired) {
        sql.append(" AND p.paragraphId IN (SELECT paragraphId FROM locations)")
    }

    val rawQuery = SimpleSQLiteQuery(sql.toString(), args.toTypedArray())
    return@withContext paragraphDao.getSearchMatchedParagraphIdsRawFlow(rawQuery)
}