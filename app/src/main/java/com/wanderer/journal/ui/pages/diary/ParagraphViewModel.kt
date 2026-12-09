package com.wanderer.journal.ui.pages.diary

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.union.ParagraphUnionModel
import com.wanderer.journal.data.save.db.services.ParagraphService
import com.wanderer.journal.helpers.LocationHelper
import com.wanderer.journal.helpers.file.deleteFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 段落列表使用的常用角色数量。
 */
private const val COMMON_ROLE_COUNT = 10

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
    val paragraphs: StateFlow<List<ParagraphDisplay>?> = _paragraphFilter
        .flatMapLatest { db.paragraphDao().getAllParagraphFlow(it.showHiddenParagraph) }
        .map { models -> models.map { it.toDisplay() } }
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
        .flatMapLatest { ParagraphService.getFilterMatchedParagraphIdsFlow(it, db) }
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
    val commonRoles: StateFlow<List<String>> = db.roleDao()
        .getCommonRoleFlow(COMMON_ROLE_COUNT)
        .map { roles -> roles.map { it.name } }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /** 按关系远近分组后的角色，用于角色选择对话框的分页 */
    val roleGroups: StateFlow<List<Pair<String, List<String>>>> = db.roleDao()
        .getAllRoleFlow()
        .map { roles -> roles.toRoleGroups() }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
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
     * 删除段落
     *
     * @param paragraph 需要删除的段落的显示模型
     * @param context 上下文
     */
    fun deleteParagraph(paragraph: ParagraphDisplay, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            // 删除数据库记录
            db.paragraphDao().deleteParagraphById(paragraph.paragraphId)

            // 删除媒体文件
            for (uri in paragraph.mediaUris) {
                deleteFile(uri = uri.toUri(), context = context)
            }
        }
    }

    /**
     * 添加段落
     *
     * @param content 段落文本内容
     * @param attachment 段落附属数据
     * @param context 上下文
     */
    fun addParagraph(content: String, attachment: ParagraphAttachment, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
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
 * 把段落联合模型映射为界面模型。
 *
 * 段落的日期来自所属日记的 `diaryDate`，时刻来自 `createTime`（为空时表示未记录时刻）。
 */
internal fun ParagraphUnionModel.toDisplay(): ParagraphDisplay = ParagraphDisplay(
    paragraphId = paragraph.paragraphId,
    date = date,
    time = paragraph.createTime,
    content = paragraph.content,
    emotions = emotionModelList.map { union ->
        ParagraphEmotion(
            emotionId = union.ref.emotionId,
            name = union.emotionTag.name,
            degree = union.ref.degree
        )
    },
    mediaUris = mediaList.map { it.fileUri.toString() },
    privacyType = toPrivacyType(paragraph.privacyType),
    location = location?.let { location ->
        LocationHelper.locationToString(
            location.latitude,
            location.longitude,
            location.altitude,
            location.isFineLocation
        ).trim().ifEmpty { null }
    }
)

/**
 * 把数据库中保存的隐私类别整数转换为枚举。
 *
 * @param raw 数据库中保存的隐私类别
 * @return 对应的隐私类别，越界时按公开处理
 */
private fun toPrivacyType(raw: Int): ParagraphPrivacyType =
    ParagraphPrivacyType.entries.toTypedArray().getOrElse(raw) { ParagraphPrivacyType.PUBLIC }

/**
 * 按关系远近把角色分组。
 *
 * 查询已经按 `relationship` 降序排列，`groupBy` 会保留首次出现的顺序，
 * 因此分组结果与旧界面一致（关系最紧密的一组在最前）。
 *
 * @return 分组标题与组内角色名称的配对列表
 */
private fun List<RoleEntity>.toRoleGroups(): List<Pair<String, List<String>>> {
    val relationships = RoleRelationship.entries.toTypedArray()
    return groupBy { it.relationship }.map { [relationship, roles] ->
        val title = relationships.getOrNull(relationship)?.title.orEmpty()
        title to roles.map { it.name }
    }
}
