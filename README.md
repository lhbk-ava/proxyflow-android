# ProxyFlow 分流代理

一个基于 Android `VpnService` 的代理分流 App。支持 HTTPS CONNECT / SOCKS5 协议，可按应用分流、保存多份配置，并提供出口 IP 与网速检测。

## 功能

- **代理协议**：内置 HTTPS CONNECT 隧道与 SOCKS5；通过 `ProxyProtocol` 接口 + `ProtocolFactory` 可扩展新协议
- **应用分流**：全局代理 / 仅选中应用走代理 / 排除指定应用三种模式
- **多配置**：服务器、端口、协议、账号密码、分流模式、选中应用均可保存与切换（DataStore 持久化）
- **网络工具**：出口 IP 与归属地查询（ipinfo.io）、下载速度与延迟测试（Cloudflare）
- **界面**：Material 3 Compose，深色主题，首页 / 配置 / 分流 / 工具四页导航

## 安装

下载 [Releases](../../releases) 中的 `ProxyFlow-v1.0.apk` 安装到 Android 7.0（API 24）及以上设备。首次连接时系统会弹出 VPN 授权，需允许。

> 当前 APK 为 debug 签名，可直接安装使用，但不能上架应用商店。

## 使用

1. 进入「配置」页新建配置，填写服务器地址、端口、协议，选择分流模式后保存并激活
2. 若选择「仅选中应用」，到「分流」页勾选需要走代理的应用
3. 返回首页点击圆形按钮连接；「工具」页可检测出口 IP 与测速

## 技术说明

`VpnService` 建立 TUN 接口后，由自研的用户态 TCP/IP 栈（`vpn/TcpStack.kt`、`vpn/Packets.kt`）完成 TCP 握手与数据转发，再通过可扩展的协议层连接到代理服务器。DNS 查询通过 `protect()` 直连物理网络，避免被卷入隧道。

该协议栈为简化实现，未完整处理 TCP 重传、乱序等边界情况；生产环境建议替换为成熟的 tun2socks 内核。

## 构建

```bash
# 需 Android SDK platform 35 + build-tools 35.0.0
./gradlew assembleDebug
# 产物: app/build/outputs/apk/debug/app-debug.apk
```

## License

MIT
