package com.proxyflow.app

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.gson.Gson
import com.proxyflow.app.data.ProxyConfig
import com.proxyflow.app.ui.ProxyFlowApp
import com.proxyflow.app.ui.MainViewModel
import com.proxyflow.app.ui.theme.ProxyFlowTheme
import com.proxyflow.app.vpn.ProxyVpnService

class MainActivity : ComponentActivity() {
    private var pendingConfig: ProxyConfig? = null
    private lateinit var vpnPermission: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) pendingConfig?.let { startProxy(it) }
            pendingConfig = null
        }

        setContent {
            ProxyFlowTheme {
                val viewModel: MainViewModel = viewModel()
                ProxyFlowApp(
                    viewModel = viewModel,
                    onConnect = { connect(it) },
                    onDisconnect = {
                        stopService(
                            Intent(this@MainActivity, ProxyVpnService::class.java).apply {
                                action = ProxyVpnService.ACTION_STOP
                            },
                        )
                    },
                )
            }
        }
    }

    private fun connect(config: ProxyConfig) {
        val prepare = VpnService.prepare(this)
        if (prepare != null) {
            pendingConfig = config
            vpnPermission.launch(prepare)
        } else {
            startProxy(config)
        }
    }

    private fun startProxy(config: ProxyConfig) {
        val intent = Intent(this, ProxyVpnService::class.java).apply {
            action = ProxyVpnService.ACTION_START
            putExtra(ProxyVpnService.EXTRA_CONFIG, Gson().toJson(config))
        }
        startService(intent)
    }
}
