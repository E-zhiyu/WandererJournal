package com.wanderer.journal.data.save.store.viewmodels

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wanderer.journal.AppSettings
import com.wanderer.journal.auxiliary.enums.settings.ThemeMode
import com.wanderer.journal.data.save.store.AppSettingSerializer
import com.wanderer.journal.data.save.store.appSettingStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppSettingsViewModel(
    private val dataStore: DataStore<AppSettings>
) : ViewModel() {
    // 首次读完前保持 null，避免先显示默认主题再跳到已保存的配色。
    val appSettings: StateFlow<AppSettings?> = dataStore.data
        .catch { if (it is IOException) emit(AppSettingSerializer.defaultValue) else throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setThemeMode(themeMode: ThemeMode) = viewModelScope.launch {
        dataStore.updateData { it.toBuilder().setThemeMode(themeMode.ordinal).build() }
    }

    fun setDynamicColor(dynamicColor: Boolean) = viewModelScope.launch {
        dataStore.updateData { it.toBuilder().setDynamicColor(dynamicColor).build() }
    }

    fun setAdaptiveIcon(adaptiveIcon: Boolean) = viewModelScope.launch {
        dataStore.updateData { it.toBuilder().setAdaptiveIcon(adaptiveIcon).build() }
    }

    fun setFirstScreen(firstScreen: Int) = viewModelScope.launch(
        Dispatchers.IO
    ) {
        dataStore.updateData { it.toBuilder().setFirstScreen(firstScreen).build() }
    }

    fun setHdrDisplay(showHdr: Boolean) = viewModelScope.launch(
        Dispatchers.IO
    ) {
        dataStore.updateData { it.toBuilder().setShowHdr(showHdr).build() }
    }
}

/**
 * 获取应用设置项 DataStore ViewModel
 */
@Composable
fun dsAppSettingsViewModel(): AppSettingsViewModel {
    val context = LocalContext.current.applicationContext
    // Navigation 3 的不同页面共享 Activity 上的同一份设置。
    val owner = LocalActivity.current as? ViewModelStoreOwner
        ?: checkNotNull(LocalViewModelStoreOwner.current)
    return viewModel(
        viewModelStoreOwner = owner,
        factory = viewModelFactory {
            initializer {
                AppSettingsViewModel(context.appSettingStore)
            }
        }
    )
}
