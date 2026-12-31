package com.wanderer.journal.data.save.store.viewmodels

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wanderer.journal.DiaryShare
import com.wanderer.journal.auxiliary.classes.DisplayDateTimeFormats
import com.wanderer.journal.data.save.db.entities.composite.ParagraphUnionModel
import com.wanderer.journal.data.save.store.diaryShareStore
import com.wanderer.journal.helpers.LocationHelper
import com.wanderer.journal.helpers.text.emotionTagLabel
import com.wanderer.journal.helpers.text.rich.RoleRichText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

class DiaryShareViewModel(
    private val dataStore: DataStore<DiaryShare>
) : ViewModel() {
    val diaryShare: StateFlow<DiaryShare> = dataStore.data
        .catch { if (it is IOException) emit(DiaryShare.getDefaultInstance()) else throw it }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            DiaryShare.getDefaultInstance()
        )

    fun setMedia(shouldShare: Boolean) = viewModelScope.launch(
        Dispatchers.IO
    ) {
        dataStore.updateData { it.toBuilder().setMedia(shouldShare).build() }
    }

    fun setEmotion(shouldShare: Boolean) = viewModelScope.launch(
        Dispatchers.IO
    ) {
        dataStore.updateData { it.toBuilder().setEmotion(shouldShare).build() }
    }

    fun setTime(shouldShare: Boolean) = viewModelScope.launch(
        Dispatchers.IO
    ) {
        dataStore.updateData { it.toBuilder().setTime(shouldShare).build() }
    }

    fun setLocation(shouldShare: Boolean) = viewModelScope.launch(
        Dispatchers.IO
    ) {
        dataStore.updateData { it.toBuilder().setLocation(shouldShare).build() }
    }

    fun setBottomText(bottomText: String) = viewModelScope.launch(
        Dispatchers.IO
    ) {
        dataStore.updateData { it.toBuilder().setBottomText(bottomText).build() }
    }
}

/**
 * 获取日记分享设置项 DataStore ViewModel
 */
@Composable
fun dsDiaryShareViewModel(): DiaryShareViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel(
        factory = viewModelFactory {
            initializer {
                DiaryShareViewModel(context.diaryShareStore)
            }
        }
    )
}

/**
 * 将列表中的内容格式化为 JSON，供 WebView 加载内容
 *
 * 每个元素都是一个只包含一项的 JSON 数组，按「日期分隔符 → 段落」的顺序排列，
 * 日期发生变化时会在对应段落前插入新的日期分隔符；最后一项为底部文本。
 * 元素格式为：
 * - 日期分隔符：`[{"type":"date","content":"本地化日期及星期"}]`
 * - 段落：`[{"type":"paragraph","content":"……","imageUris":["……"],"emotionTags":["……"],"location":"……","time":"本地化时间"}]`，
 *   其中 `imageUris`、`emotionTags`、`location`、`time` 按 [shareSettings] 的开关与数据是否存在决定是否输出
 * - 底部文本：`[{"type":"bottomText","data":"……"}]`，没有底部文本时为 `[]`
 *
 * @param shareSettings 日记分享设置项
 * @return 转换得到的分段 JSON 字符串列表
 */
fun List<ParagraphUnionModel>.toJson(
    shareSettings: DiaryShare,
    resources: Resources,
    formats: DisplayDateTimeFormats,
): List<String> {
    val jsonList = mutableListOf<String>()
    var previousDate: LocalDate? = null

    for (model in this) {
        // 日期变化时插入日期分隔符（第一段前也会插入）
        if (model.date != previousDate) {
            previousDate = model.date
            val dateJson = JSONObject()
                .put("type", "date")
                .put("content", model.date.format(formats.dateWithWeek))
            jsonList.add(JSONArray().put(dateJson).toString())
        }

        // 将段落中的角色引用还原为界面显示文本
        val content = RoleRichText.regex.replace(model.paragraph.content) { match ->
            RoleRichText.displayText(match)
        }

        val paragraphJson = JSONObject()
            .put("type", "paragraph")
            .put("content", content)

        // 图片字段
        if (model.mediaList.isNotEmpty() && shareSettings.media) {
            paragraphJson.put(
                "imageUris",
                JSONArray(model.mediaList.map { it.fileUri.toString() })
            )
        }

        // 情绪标签字段
        if (model.emotionModelList.isNotEmpty() && shareSettings.emotion) {
            paragraphJson.put(
                "emotionTags",
                JSONArray(model.emotionModelList.map {
                    resources.emotionTagLabel(it.emotionTag.name, it.ref.degree)
                })
            )
        }

        // 位置字段
        val location = model.location
        if (shareSettings.location && location != null) {
            paragraphJson.put(
                "location",
                LocationHelper.locationToString(
                    resources,
                    location.latitude,
                    location.longitude,
                    location.altitude,
                    location.isFineLocation
                )
            )
        }

        // 时间字段
        if (shareSettings.time) {
            paragraphJson.put(
                "time",
                model.dateTime.format(formats.time)
            )
        }

        jsonList.add(JSONArray().put(paragraphJson).toString())
    }

    // 加上底部文本
    val bottomTextJson = JSONArray()
    if (shareSettings.bottomText.isNotEmpty()) {
        bottomTextJson.put(
            JSONObject()
                .put("type", "bottomText")
                .put("data", shareSettings.bottomText)
        )
    }
    jsonList.add(bottomTextJson.toString())

    return jsonList
}

