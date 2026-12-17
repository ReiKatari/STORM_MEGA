package com.stormmega.emulator.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stormmega.emulator.data.MegaBiosEntryStatus
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.vulkandriver.VulkanDriverManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SettingsViewModel : ViewModel() {
    val config: StateFlow<MegaCoreConfig> = MegaPrefs.coreConfigFlow

    private val _biosStatuses = MutableStateFlow<List<MegaBiosEntryStatus>>(emptyList())
    val biosStatuses: StateFlow<List<MegaBiosEntryStatus>> = _biosStatuses.asStateFlow()

    fun syncConfigFromPrefs() {
        // MegaPrefs.coreConfigFlow is updated atomically by MegaPrefs on every config mutation.
    }

    fun updateConfig(transform: (MegaCoreConfig) -> MegaCoreConfig) {
        MegaPrefs.updateCoreConfig(transform)
    }

    fun refreshBiosStatuses(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val statuses = withContext(Dispatchers.IO) {
                MegaPrefs.getBiosStatuses(appContext)
            }
            _biosStatuses.value = statuses
        }
    }

    fun importBios(
        context: Context,
        key: String,
        uri: Uri,
        onResult: (Result<MegaBiosEntryStatus>) -> Unit = {},
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                MegaPrefs.importCustomBios(appContext, key, uri)
            }
            result.onSuccess {
                _biosStatuses.value = withContext(Dispatchers.IO) {
                    MegaPrefs.getBiosStatuses(appContext)
                }
            }
            onResult(result)
        }
    }

    fun resetBios(
        context: Context,
        key: String,
        onDone: (MegaBiosEntryStatus) -> Unit = {},
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val status = withContext(Dispatchers.IO) {
                MegaPrefs.resetBiosToBuiltIn(appContext, key)
            }
            _biosStatuses.value = withContext(Dispatchers.IO) {
                MegaPrefs.getBiosStatuses(appContext)
            }
            onDone(status)
        }
    }

    fun clearShaderCache(context: Context, onDone: (Int) -> Unit) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) {
                var count = VulkanDriverManager.clearShaderCache(appContext)
                val cacheDir = File(appContext.cacheDir, "shader_cache")
                if (cacheDir.exists()) {
                    val files = if (cacheDir.isDirectory) {
                        cacheDir.walkTopDown().count { it.isFile }.coerceAtLeast(1)
                    } else {
                        1
                    }
                    if (cacheDir.deleteRecursively()) {
                        count += files
                    }
                }
                count
            }
            onDone(removed)
        }
    }
}
