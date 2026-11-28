package com.proxyflow.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.proxyflow.app.data.ProxyConfig
import com.proxyflow.app.data.VpnUiState
import com.proxyflow.app.network.NetworkProbe
import com.proxyflow.app.ui.theme.Background
import com.proxyflow.app.ui.theme.Danger
import com.proxyflow.app.ui.theme.Primary
import com.proxyflow.app.ui.theme.Secondary
import com.proxyflow.app.ui.theme.Surface
import com.proxyflow.app.ui.theme.SurfaceVariant
import com.proxyflow.app.ui.theme.Success
import com.proxyflow.app.ui.theme.TextPrimary
import com.proxyflow.app.ui.theme.TextSecondary
import com.proxyflow.app.ui.theme.Warning
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
    else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
}

private fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

private fun routeName(mode: String): String = when (mode) {
    ProxyConfig.ROUTE_GLOBAL -> "全局代理"
    ProxyConfig.ROUTE_INCLUDE -> "仅选中应用"
    ProxyConfig.ROUTE_EXCLUDE -> "排除选中应用"
    else -> mode
}

private fun drawableToBitmap(drawable: Drawable): Bitmap? = runCatching {
    val w = drawable.intrinsicWidth.coerceAtLeast(1)
    val h = drawable.intrinsicHeight.coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, w, h)
    drawable.draw(canvas)
    bitmap
}.getOrNull()

@Composable
fun ProxyFlowApp(
    viewModel: MainViewModel,
    onConnect: (ProxyConfig) -> Unit,
    onDisconnect: () -> Unit,
) {
    val navController = rememberNavController()
    val navItems = listOf(
        NavItem("home", "首页", Icons.Default.Home),
        NavItem("configs", "配置", Icons.Default.Settings),
        NavItem("apps", "分流", Icons.Default.Apps),
        NavItem("tools", "工具", Icons.Default.Build),
    )
    Scaffold(
        containerColor = Background,
        bottomBar = {
            NavigationBar(containerColor = Surface) {
                val backStack by navController.currentBackStackEntryAsState()
                val current = backStack?.destination?.route
                navItems.forEach { item ->
                    NavigationBarItem(
                        selected = current == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController, "home", Modifier.padding(padding)) {
            composable("home") {
                val state by viewModel.vpnState.collectAsState()
                val configs by viewModel.configs.collectAsState()
                val activeId by viewModel.activeId.collectAsState()
                HomeScreen(state, configs.find { it.id == activeId }, onConnect, onDisconnect, navController)
            }
            composable("configs") { ConfigsScreen(viewModel, navController) }
            composable("edit/{id}") { entry ->
                ConfigEditScreen(viewModel, navController, entry.arguments?.getString("id") ?: "new")
            }
            composable("apps") { AppsScreen(viewModel) }
            composable("tools") {
                val state by viewModel.vpnState.collectAsState()
                ToolsScreen(state)
            }
        }
    }
}

@Composable
private fun HomeScreen(
    state: VpnUiState,
    activeConfig: ProxyConfig?,
    onConnect: (ProxyConfig) -> Unit,
    onDisconnect: () -> Unit,
    navController: NavController,
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "pulse",
    )
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.isRunning) {
        while (state.isRunning) {
            delay(1000)
            tick++
        }
    }
    val elapsed = if (state.isRunning && state.startedAt > 0) {
        (System.currentTimeMillis() - state.startedAt) / 1000
    } else 0L

    Column(
        Modifier.fillMaxSize().background(Background).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Primary),
                Alignment.Center,
            ) {
                Icon(Icons.Default.Share, null, tint = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("ProxyFlow", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Secure Proxy Tunnel · v2.0", fontSize = 12.sp, color = TextSecondary)
            }
        }

        Box(Modifier.fillMaxWidth(), Alignment.Center) {
            Box(contentAlignment = Alignment.Center) {
                if (state.isRunning) {
                    Box(
                        Modifier.size(172.dp).scale(pulse).clip(CircleShape)
                            .background(Success.copy(alpha = 0.12f)),
                    )
                }
                Button(
                    onClick = {
                        if (state.isRunning) onDisconnect()
                        else if (activeConfig != null) onConnect(activeConfig)
                    },
                    modifier = Modifier.size(132.dp).clip(CircleShape),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isRunning) Danger else Primary,
                    ),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            if (state.isRunning) Icons.Default.PowerOff else Icons.Default.Power,
                            null,
                            Modifier.size(38.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(if (state.isRunning) "断开" else "连接", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (state.isRunning) "已连接" else "未连接",
                color = if (state.isRunning) Success else TextSecondary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
            Text(
                activeConfig?.name ?: "请先在「配置」页新建配置",
                color = TextSecondary,
                fontSize = 13.sp,
            )
            if (state.error.isNotBlank()) {
                Text(state.error, color = Danger, fontSize = 12.sp)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("上传", formatBytes(state.txBytes), Icons.Default.ArrowUpward, Modifier.weight(1f), Secondary)
            StatCard("下载", formatBytes(state.rxBytes), Icons.Default.ArrowDownward, Modifier.weight(1f), Success)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("连接数", state.connections.toString(), Icons.Default.Link, Modifier.weight(1f), Primary)
            StatCard("时长", formatDuration(elapsed), Icons.Default.Schedule, Modifier.weight(1f), Warning)
        }

        activeConfig?.let { cfg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("当前配置", color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(cfg.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("${cfg.host}:${cfg.port} · ${routeName(cfg.routeMode)}", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { navController.navigate("tools") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceVariant, contentColor = Primary),
            ) {
                Icon(Icons.Default.Speed, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("测速 / IP")
            }
            Button(
                onClick = { navController.navigate("apps") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceVariant, contentColor = Primary),
            ) {
                Icon(Icons.Default.Apps, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("应用分流")
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = Primary,
) {
    Card(
        modifier = modifier.border(1.dp, Color(0xFFE8ECF4), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = Surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(8.dp))
            Text(value, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(label, color = TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ConfigsScreen(viewModel: MainViewModel, navController: NavController) {
    val configs by viewModel.configs.collectAsState()
    val activeId by viewModel.activeId.collectAsState()
    var showImport by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Background).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("代理配置", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.weight(1f))
            OutlinedButton(
                onClick = { showImport = true },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary),
            ) {
                Icon(Icons.Default.ContentPaste, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("导入")
            }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { navController.navigate("edit/new") }, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("新建")
            }
        }
        Text(
            "导入支持 socks5:// 与 http(s):// 链接，一行一条",
            fontSize = 11.sp, color = TextSecondary,
        )
        Spacer(Modifier.height(14.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(configs, key = { it.id }) { cfg ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    modifier = Modifier.fillMaxWidth().clickable { viewModel.setActive(cfg.id) },
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (cfg.id == activeId) Primary else SurfaceVariant),
                            Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                null,
                                tint = if (cfg.id == activeId) Color.White else TextSecondary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cfg.name, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text(
                                "${cfg.host}:${cfg.port} · ${routeName(cfg.routeMode)}",
                                color = TextSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        if (cfg.id == activeId) {
                            Badge(containerColor = Primary) { Text("使用中", color = Color.White) }
                        }
                        IconButton(onClick = { navController.navigate("edit/${cfg.id}") }) {
                            Icon(Icons.Default.Edit, null, tint = TextSecondary)
                        }
                        IconButton(onClick = { viewModel.deleteConfig(cfg.id) }) {
                            Icon(Icons.Default.Delete, null, tint = Danger)
                        }
                    }
                }
            }
            if (configs.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) {
                        Text("还没有配置，点击「新建」或「导入」添加", color = TextSecondary)
                    }
                }
            }
        }
    }

    if (showImport) {
        ImportDialog(
            viewModel = viewModel,
            onDismiss = { showImport = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportDialog(viewModel: MainViewModel, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<Pair<List<ProxyConfig>, List<String>>?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = Surface,
        title = { Text("导入配置链接", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "每行一条，支持 socks5://user:pass@host:port 或 http(s)://host:port",
                    fontSize = 12.sp, color = TextSecondary,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; preview = null },
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    label = { Text("粘贴链接") },
                    maxLines = 8,
                )
                preview?.let { (ok, errs) ->
                    if (ok.isNotEmpty()) {
                        Text("可导入 ${ok.size} 条：", color = Success, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        ok.take(6).forEach {
                            Text("· ${it.name}", color = TextSecondary, fontSize = 11.sp)
                        }
                        if (ok.size > 6) Text("…… 另有 ${ok.size - 6} 条", color = TextSecondary, fontSize = 11.sp)
                    }
                    errs.forEach { Text(it, color = Warning, fontSize = 11.sp) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = preview ?: viewModel.parseLinks(text).also { preview = it }
                    if (result.first.isNotEmpty()) {
                        viewModel.saveConfigs(result.first)
                        onDismiss()
                    }
                },
            ) { Text("确认导入") }
        },
        dismissButton = {
            TextButton(onClick = {
                if (text.isBlank() || preview == null) onDismiss()
                else preview = viewModel.parseLinks(text)
            }) { Text("解析预览") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigEditScreen(
    viewModel: MainViewModel,
    navController: NavController,
    id: String,
) {
    val configs by viewModel.configs.collectAsState()
    val existing = configs.find { it.id == id }
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("8080") }
    var protocol by remember { mutableStateOf(ProxyConfig.PROTOCOL_HTTP_CONNECT) }
    var routeMode by remember { mutableStateOf(ProxyConfig.ROUTE_INCLUDE) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var pasteLink by remember { mutableStateOf("") }
    var pasteHint by remember { mutableStateOf("") }

    LaunchedEffect(existing?.id) {
        existing?.let {
            name = it.name
            host = it.host
            port = it.port.toString()
            protocol = it.protocol
            routeMode = it.routeMode
            username = it.username
            password = it.password
        }
    }

    val save: () -> Unit = {
        val cfg = (existing ?: ProxyConfig()).copy(
            id = if (id == "new") java.util.UUID.randomUUID().toString() else id,
            name = name.ifBlank { "未命名配置" },
            host = host.trim(),
            port = port.toIntOrNull() ?: 8080,
            protocol = protocol,
            routeMode = routeMode,
            username = username,
            password = password,
            selectedApps = existing?.selectedApps ?: emptyList(),
        )
        viewModel.saveConfig(cfg)
        navController.popBackStack()
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text(if (id == "new") "新建配置" else "编辑配置") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, null)
                    }
                },
                actions = {
                    Button(
                        onClick = save,
                        modifier = Modifier.padding(end = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("保存")
                    }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(20.dp).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ContentPaste, null, Modifier.size(18.dp), tint = Primary)
                        Spacer(Modifier.width(6.dp))
                        Text("从链接填充", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                    OutlinedTextField(
                        value = pasteLink, onValueChange = { pasteLink = it; pasteHint = "" },
                        label = { Text("socks5:// 或 http(s):// 链接") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                val result = com.proxyflow.app.data.ConfigLinkParser.parse(pasteLink)
                                val cfg = result.config
                                if (cfg != null) {
                                    name = cfg.name
                                    host = cfg.host
                                    port = cfg.port.toString()
                                    protocol = cfg.protocol
                                    username = cfg.username
                                    password = cfg.password
                                    pasteHint = "已填充，请检查后保存"
                                } else {
                                    pasteHint = result.error ?: "解析失败"
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("解析并填充") }
                        Spacer(Modifier.width(10.dp))
                        if (pasteHint.isNotBlank()) {
                            Text(pasteHint, fontSize = 11.sp,
                                color = if (pasteHint.startsWith("已填充")) Success else Warning)
                        }
                    }
                }
            }
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("配置名称") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = host, onValueChange = { host = it },
                label = { Text("服务器地址") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = port, onValueChange = { port = it },
                label = { Text("端口") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Text("协议", color = TextSecondary, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = protocol == ProxyConfig.PROTOCOL_HTTP_CONNECT,
                    onClick = { protocol = ProxyConfig.PROTOCOL_HTTP_CONNECT },
                    label = { Text("HTTPS CONNECT") },
                )
                FilterChip(
                    selected = protocol == ProxyConfig.PROTOCOL_SOCKS5,
                    onClick = { protocol = ProxyConfig.PROTOCOL_SOCKS5 },
                    label = { Text("SOCKS5") },
                )
            }
            Text("分流模式", color = TextSecondary, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = routeMode == ProxyConfig.ROUTE_GLOBAL,
                    onClick = { routeMode = ProxyConfig.ROUTE_GLOBAL },
                    label = { Text("全局") },
                )
                FilterChip(
                    selected = routeMode == ProxyConfig.ROUTE_INCLUDE,
                    onClick = { routeMode = ProxyConfig.ROUTE_INCLUDE },
                    label = { Text("仅选中应用") },
                )
                FilterChip(
                    selected = routeMode == ProxyConfig.ROUTE_EXCLUDE,
                    onClick = { routeMode = ProxyConfig.ROUTE_EXCLUDE },
                    label = { Text("排除应用") },
                )
            }
            OutlinedTextField(
                value = username, onValueChange = { username = it },
                label = { Text("用户名（可选）") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password, onValueChange = { password = it },
                label = { Text("密码（可选）") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = save,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("保存配置")
            }
        }
    }
}

@Composable
private fun AppsScreen(viewModel: MainViewModel) {
    val apps by viewModel.apps.collectAsState()
    val configs by viewModel.configs.collectAsState()
    val activeId by viewModel.activeId.collectAsState()
    val active = configs.find { it.id == activeId }
    var query by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }
    val visible = apps.filter { (showSystem || !it.isSystem) && it.label.contains(query, true) }

    Column(Modifier.fillMaxSize().background(Background).padding(20.dp)) {
        Text("应用分流", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            "勾选的应用走代理 · 当前模式：${routeName(active?.routeMode ?: "")}",
            fontSize = 12.sp, color = TextSecondary,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("搜索应用") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showSystem, onClick = { showSystem = false }, label = { Text("用户应用") })
            FilterChip(selected = showSystem, onClick = { showSystem = true }, label = { Text("系统应用") })
        }
        Spacer(Modifier.height(10.dp))
        if (active == null) {
            Text("请先在「配置」页新建并激活一个配置", color = Warning, fontSize = 13.sp)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(visible, key = { it.packageName }) { app ->
                val checked = active?.selectedApps?.contains(app.packageName) == true
                Row(
                    Modifier.fillMaxWidth().clickable {
                        if (active != null) {
                            val updated = if (checked) {
                                active.selectedApps - app.packageName
                            } else {
                                active.selectedApps + app.packageName
                            }
                            viewModel.saveConfig(active.copy(selectedApps = updated))
                        }
                    }.padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    Spacer(Modifier.width(8.dp))
                    val bitmap = remember(app.packageName) { app.icon?.let { drawableToBitmap(it) } }
                    if (bitmap != null) {
                        Image(
                            bitmap.asImageBitmap(), null,
                            Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(SurfaceVariant))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = TextPrimary, fontSize = 14.sp)
                        Text(app.packageName, color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolsScreen(state: VpnUiState) {
    var ip by remember { mutableStateOf<NetworkProbe.IpInfo?>(null) }
    var speed by remember { mutableStateOf<NetworkProbe.SpeedResult?>(null) }
    var ipBusy by remember { mutableStateOf(false) }
    var speedBusy by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var error by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().background(Background).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("网络工具", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        Text(
            if (state.isRunning) "当前流量经由代理出口" else "未连接代理时，检测结果为本地网络出口",
            color = if (state.isRunning) Success else TextSecondary, fontSize = 12.sp,
        )

        Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("出口 IP 检测", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        scope.launch {
                            ipBusy = true
                            error = ""
                            try {
                                ip = NetworkProbe.checkIp()
                            } catch (e: Exception) {
                                error = "IP 检测失败：${e.message ?: "网络错误"}"
                            }
                            ipBusy = false
                        }
                    },
                    enabled = !ipBusy,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (ipBusy) "检测中..." else "检查 IP")
                }
                ip?.let {
                    Spacer(Modifier.height(14.dp))
                    Text("IP：${it.ip}", color = Secondary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("地区：${it.country} ${it.city}", color = TextPrimary, fontSize = 13.sp)
                    Text("运营商：${it.org}", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("代理测速", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        scope.launch {
                            speedBusy = true
                            progress = 0f
                            error = ""
                            try {
                                speed = NetworkProbe.measureSpeed { progress = it }
                            } catch (e: Exception) {
                                error = "测速失败：${e.message ?: "网络错误"}"
                            }
                            speedBusy = false
                        }
                    },
                    enabled = !speedBusy,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (speedBusy) "测速中..." else "开始测速")
                }
                if (speedBusy) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
                speed?.let {
                    Spacer(Modifier.height(14.dp))
                    Text("延迟：${it.latencyMs} ms", color = TextPrimary, fontSize = 14.sp)
                    Text(
                        "下载：${String.format(Locale.US, "%.2f", it.downloadMbps)} Mbps",
                        color = Success, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    )
                    Text("已下载：${formatBytes(it.bytes)}", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }

        if (error.isNotBlank()) Text(error, color = Danger, fontSize = 13.sp)
    }
}
