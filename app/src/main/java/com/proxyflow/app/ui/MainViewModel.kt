package com.proxyflow.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.proxyflow.app.data.AppInfo
import com.proxyflow.app.data.AppRepository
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
    fun deleteConfig(id: String) = viewModelScope.launch { configRepo.deleteConfig(id) }
    fun setActive(id: String) = viewModelScope.launch { configRepo.setActive(id) }
}
