package com.proxyflow.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.proxyflow.app.data.AppInfo
import com.proxyflow.app.data.AppRepository
import com.proxyflow.app.data.ConfigLinkParser
import com.proxyflow.app.data.ConfigRepository
import com.proxyflow.app.data.ProxyConfig
import com.proxyflow.app.data.VpnStateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val configRepo = ConfigRepository(application)
    private val appRepo = AppRepository(application)

    val configs: StateFlow<List<ProxyConfig>> = configRepo.configs.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList(),
    )
    val activeId: StateFlow<String> = configRepo.activeId.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), "",
    )
    val vpnState = VpnStateManager.state

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps

    init {
        viewModelScope.launch { _apps.value = appRepo.loadApps() }
    }

    fun saveConfig(config: ProxyConfig) = viewModelScope.launch { configRepo.saveConfig(config) }
    fun saveConfigs(configs: List<ProxyConfig>) = viewModelScope.launch { configRepo.saveConfigs(configs) }
    fun deleteConfig(id: String) = viewModelScope.launch { configRepo.deleteConfig(id) }
    fun setActive(id: String) = viewModelScope.launch { configRepo.setActive(id) }

    /** 解析用户粘贴的多行链接，成功项与错误项分别返回，供 UI 预览确认。 */
    fun parseLinks(text: String): Pair<List<ProxyConfig>, List<String>> {
        val configs = mutableListOf<ProxyConfig>()
        val errors = mutableListOf<String>()
        text.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEachIndexed { index, line ->
                when (val result = ConfigLinkParser.parse(line)) {
                    is ConfigLinkParser.ParseResult -> {
                        if (result.config != null) configs.add(result.config)
                        else errors.add("第 ${index + 1} 行：${result.error ?: "未知错误"}")
                    }
                }
            }
        return configs to errors
    }
}
