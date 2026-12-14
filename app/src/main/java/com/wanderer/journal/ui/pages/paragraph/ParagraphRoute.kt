package com.wanderer.journal.ui.pages.paragraph

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.data.save.store.viewmodels.SearchHistoryViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsSearchHistoryViewModel
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.navigation.SharedElementTransition
import java.time.LocalDate

/**
 * 段落界面的数据装配层。
 *
 * 负责把 [ParagraphViewModel] 与 [SearchHistoryViewModel] 中的数据收集为界面状态，
 * 再交给纯展示的 [ParagraphScreen]；界面本身不直接接触数据库。
 *
 * @param onNavigateBack 返回回调
 * @param onSkipToFullScreenMedia 打开全屏大图的回调（带上共享元素转场）
 * @param enterDate 进入界面时对应的日记日期
 * @param initialMode 初始模式
 * @param viewModel 段落数据来源
 * @param searchHistoryViewModel 搜索历史来源
 */
@Composable
fun ParagraphRoute(
    onNavigateBack: () -> Unit,
    onSkipToFullScreenMedia: (ScreenNavKey.FullScreenMedia, SharedElementTransition) -> Unit,
    enterDate: LocalDate,
    initialMode: ParagraphMode,
    viewModel: ParagraphViewModel = paragraphViewModel(),
    searchHistoryViewModel: SearchHistoryViewModel = dsSearchHistoryViewModel()
) {
    val paragraphs by viewModel.paragraphs.collectAsStateWithLifecycle()
    val filterMatchedParagraphIds by viewModel.filterMatchedParagraphIds.collectAsStateWithLifecycle()
    val emotionTags by viewModel.emotionTags.collectAsStateWithLifecycle()
    val commonRoles by viewModel.commonRoles.collectAsStateWithLifecycle()
    val roleGroups by viewModel.roleGroups.collectAsStateWithLifecycle()
    val roleSearchKeyword by viewModel.roleSearchKeyword.collectAsStateWithLifecycle()
    val roleSearchResult by viewModel.roleSearchResult.collectAsStateWithLifecycle()
    val searchHistory by searchHistoryViewModel.searchHistory.collectAsStateWithLifecycle()

    ParagraphScreen(
        onNavigateBack = onNavigateBack,
        onSkipToFullScreenMedia = onSkipToFullScreenMedia,
        enterDate = enterDate,
        initialMode = initialMode,
        paragraphs = paragraphs.orEmpty(),
        filterMatchedParagraphIds = filterMatchedParagraphIds,
        isLoading = paragraphs == null,
        emotionTags = emotionTags,
        searchHistory = searchHistory.diaryContentList.toList(),
        commonRoles = commonRoles,
        roleGroups = roleGroups,
        roleSearchKeyword = roleSearchKeyword,
        roleSearchResult = roleSearchResult,
        onRoleSearchKeywordChange = viewModel::searchRoles,
        onClearSearchHistory = { searchHistoryViewModel.clearDiaryContentHistory() }
    )
}
