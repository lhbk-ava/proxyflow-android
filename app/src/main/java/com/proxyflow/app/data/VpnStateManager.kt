package com.proxyflow.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VpnUiState(
    val isRunning: Boolean = false,
    val configName: String = "未选择配置",
    val activeConfigId: String = "",
    val txBytes: Long = 0L,
    val rxBytes: Long = 0L,
    val connections: Int = 0,
    val startedAt: Long = 0L,
    val error: String = "",
)

/** 服务与 Compose UI 之间共享的轻量状态容器。 */
object VpnStateManager {
    private val _state = MutableStateFlow(VpnUiState())
    val state: StateFlow<VpnUiState> = _state.asStateFlow()

    fun update(block: (VpnUiState) -> VpnUiState) {
        _state.update(block)
    }

    fun reset() {
        _state.value = VpnUiState()
    }
}
