# 局域网管家 (LanManager)

一款基于 **Kotlin + Jetpack Compose + Material 3** 的原生 Android 局域网设备发现与状态监控应用。

## 核心功能

- **当前网络概览**：显示 Wi-Fi 名称（可选授权位置权限）、本机 IPv4、默认网关、在线/离线设备数、上次扫描耗时与实时扫描进度。
- **多维度局域网扫描**：
  - 并发 ICMP Ping 探测 + 常见端口 TCP 探测（防止设备屏蔽 ICMP 导致漏扫）。
  - 反向 DNS 与 mDNS (`NsdManager`) 被动服务发现（识别主机名、投屏、打印机、NAS 等服务）。
  - 读取 `/proc/net/arp`（在允许的系统版本上获取 MAC）并内置常见厂商 OUI 查询表（Apple、Xiaomi、Huawei、TP-Link、ASUS、Samsung、Synology、QNAP、Raspberry Pi、ESP 等）。
  - 自动标记「本机」与「网关」，并智能推断设备类型。
- **设备详情与主动诊断**：
  - **Ping 延迟测试**：一键执行 4 次 Ping，展示丢包率、最小/平均/最大 RTT。
  - **常见端口扫描**：一键探测 25 个常用局域网端口（SSH、HTTP/HTTPS、SMB、RDP、RTSP、IPP、VNC、MQTT、数据库等）并标注用途。
  - **快捷打开 Web 管理页**：检测到 HTTP/HTTPS 端口或网关时可直接用浏览器打开。
  - **本地备注与分组**：支持自定义设备别名、备注和类型图标，数据保存在本地，下次扫描自动关联并保留离线历史记录。
- **搜索与筛选**：按 IP、MAC、主机名、厂商、备注搜索，并按「全部 / 在线 / 离线 / 路由器 / 电脑 / 手机 / 其他」筛选。

## 项目结构

```text
LanManager/
├── app/src/main/java/com/antigravity/lanmanager/
│   ├── MainActivity.kt
│   ├── model/Models.kt
│   ├── network/
│   │   ├── LanScanner.kt
│   │   └── OuiVendorLookup.kt
│   ├── storage/DeviceRepository.kt
│   └── ui/
│       ├── LanViewModel.kt
│       ├── components/
│       │   ├── DeviceDetailSheet.kt
│       │   └── Formatters.kt
│       ├── screens/MainScreen.kt
│       └── theme/Theme.kt
└── app/build/outputs/apk/debug/app-debug.apk
```

## 构建与安装

```bash
# 重新编译 Debug APK
gradle assembleDebug

# 使用 adb 安装到已连接的手机
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Android 系统权限与限制说明

- **位置权限（可选）**：Android 10+ 读取当前 Wi-Fi 的 SSID 需要授予位置权限；不授权也不影响局域网扫描、Ping 和端口探测功能。
- **MAC 地址读取**：Android 10+ 受 SELinux 安全策略限制，普通应用无法直接读取 `/proc/net/arp`，此时 MAC 会显示为「系统限制不可读」。
