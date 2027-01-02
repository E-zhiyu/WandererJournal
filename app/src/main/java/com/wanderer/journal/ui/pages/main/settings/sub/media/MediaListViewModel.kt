package com.wanderer.journal.ui.pages.main.settings.sub.media

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil3.imageLoader
import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.daos.MediaReference
import com.wanderer.journal.helpers.file.MediaFileInfo
import com.wanderer.journal.helpers.file.deleteFile
import com.wanderer.journal.helpers.file.readMediaDir
import com.wanderer.journal.helpers.file.replaceMedia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 媒体列表项。
 *
 * @param info 扫描到的媒体文件信息
 * @param reference 在日记中查看时优先定位的媒体引用，未关联时为空
 */
data class MediaListItem(
    val info: MediaFileInfo,
    val reference: MediaReference?,
)

data class ReplacementState(
    val originalName: String,
    val preview: Uri? = null,
    val outputName: String = "",
    val saving: Boolean = false,
)

/**
 * 媒体列表界面状态。
 */
data class MediaListUiState(
    val items: List<MediaListItem> = emptyList(),
    val ordering: Ordering = Ordering.TIME,
    val isAscending: Boolean = true,
    val isLoading: Boolean = true,
    val error: Throwable? = null,
    val replacement: ReplacementState? = null,
    @param:StringRes val message: Int? = null,
)

/**
 * 媒体列表 ViewModel。
 *
 * 这里通过 `StateFlow` + Kotlin 协程实现排序切换：
 * - 扫描媒体目录、查询数据库都在 IO 调度器上执行；
 * - 切换排序时只重排内存中的列表，不再重复读取文件系统和数据库；
 * - 文件系统或数据库发生变化时通过 [refresh] 重新加载。
 */
class MediaListViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(MediaListUiState())
    val uiState: StateFlow<MediaListUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var replaceJob: Job? = null
    private var confirmation: CompletableDeferred<Unit>? = null

    /** 在 ViewModel 中持有临时文件和确认状态，旋转屏幕不会重复复制或提交。 */
    fun prepareReplacement(original: Uri, selected: Uri) {
        if (_uiState.value.replacement != null) return
        val pending = ReplacementState(original.lastPathSegment.orEmpty())
        val decision = CompletableDeferred<Unit>()
        confirmation = decision
        _uiState.update { it.copy(replacement = pending) }
        replaceJob = viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                val removed = replaceMedia(context, original, selected, DiaryDb.getInstance(context)) { uri, name ->
                    val preview = pending.copy(preview = uri, outputName = name)
                    _uiState.update { it.copy(replacement = preview) }
                    decision.await()
                }
                context.imageLoader.memoryCache?.let { cache ->
                    cache.keys.filter { it.key == original.toString() || it.key.startsWith("media-thumbnail:$original:") }
                        .forEach { cache.remove(it) }
                }
                val message = if (removed) R.string.media_replace_success else R.string.media_compress_original_retained
                _uiState.update { it.copy(message = message) }
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(message = R.string.media_replace_failed) }
            } finally {
                confirmation = null
                _uiState.update { it.copy(replacement = null) }
            }
        }
    }

    fun confirmReplacement() {
        val preview = _uiState.value.replacement ?: return
        if (preview.preview == null || preview.saving) return
        _uiState.update { it.copy(replacement = preview.copy(saving = true)) }
        confirmation?.complete(Unit)
    }

    fun cancelReplacement() {
        if (_uiState.value.replacement?.saving == false) replaceJob?.cancel()
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    /**
     * 重新扫描媒体目录，并查询数据库中被引用的媒体文件。
     */
    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            try {
                val context = getApplication<Application>()

                // 读取媒体目录（函数内部已切换到 IO 调度器）
                val mediaFiles = readMediaDir(context)

                // 查询数据库中所有被引用的媒体 Uri。
                // 这里只取文件名进行比较：备份恢复后 fileUri 中的包名/路径可能变化，
                // 但同一个媒体目录中的文件名是唯一的，因此按文件名比较更稳健。
                val references = withContext(Dispatchers.IO) {
                    DiaryDb.getInstance(context)
                        .mediaDao()
                        .getMediaReferences()
                        .associateBy { it.fileUri.lastPathSegment }
                }

                val newItems = mediaFiles.map { info ->
                    MediaListItem(
                        info = info,
                        reference = references[info.name],
                    )
                }

                _uiState.update { state ->
                    state.copy(
                        items = sortItems(newItems, state.ordering, state.isAscending),
                        isLoading = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e) }
            }
        }
    }

    /**
     * 设置排序方式。
     */
    fun setOrdering(ordering: Ordering) {
        _uiState.update { state ->
            state.copy(
                ordering = ordering,
                items = sortItems(state.items, ordering, state.isAscending),
            )
        }
    }

    /**
     * 设置排序方向。
     *
     * @param ascending `true` 表示升序，`false` 表示降序
     */
    fun setAscending(ascending: Boolean) {
        _uiState.update { state ->
            state.copy(
                isAscending = ascending,
                items = sortItems(state.items, state.ordering, ascending),
            )
        }
    }

    /**
     * 清除错误状态。
     */
    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /**
     * 按排序方式和方向排序。
     */
    private fun sortItems(
        items: List<MediaListItem>,
        ordering: Ordering,
        ascending: Boolean,
    ): List<MediaListItem> {
        val comparator: Comparator<MediaListItem> = when (ordering) {
            Ordering.SIZE -> compareBy { it.info.size }
            Ordering.NAME -> compareBy { it.info.name }
            Ordering.TIME -> compareBy { it.info.createdTimeStamp }
        }

        return items.sortedWith(
            if (ascending) comparator else comparator.reversed()
        )
    }

    /**
     * 删除媒体文件及其在数据库中的记录
     *
     * @param item 需要删除的媒体项
     */
    fun onDeleteMedia(item: MediaListItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val uri = item.info.uri
            val context = getApplication<Application>()
            deleteFile(uri = uri, context = context)
            item.reference?.mediaId?.let {
                DiaryDb.getInstance(context).mediaDao().deleteMediaById(it)
            }
        }
    }
}
