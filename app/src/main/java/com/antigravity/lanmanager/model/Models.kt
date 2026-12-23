package com.antigravity.lanmanager.model

enum class DeviceType(val label: String) {
    ROUTER("路由器"),
    PHONE("手机/平板"),
    COMPUTER("电脑"),
    TV("电视/盒子"),
    PRINTER("打印机"),
    NAS("NAS/存储"),
    IOT("智能设备"),
    UNKNOWN("其他设备")
}

enum class DeviceFilter(val label: String) {
    ALL("全部"),
    ONLINE("在线"),
    OFFLINE("离线"),
    ROUTER("路由器"),
    COMPUTER("电脑"),
    PHONE("手机"),
    OTHER("其他")
}

data class LanInterface(
    val name: String,
    val ip: String,
    val subnetPrefix: String,
    val cidr: Int,
    val isHotspot: Boolean = false,
    val isWifiClient: Boolean = false,
    val label: String = name
)

data class NetworkInfo(
    val ssid: String? = null,
    val localIp: String = "",
    val subnetPrefix: String = "",
    val cidr: Int = 24,
    val gatewayIp: String = "",
    val interfaceName: String = "",
    val isWifiConnected: Boolean = false,
    val isHotspot: Boolean = false,
    val isVpnActive: Boolean = false,
    val availableInterfaces: List<LanInterface> = emptyList(),
    val linkSpeedMbps: Int? = null,
    val frequencyMhz: Int? = null,
    val rssiDbm: Int? = null,
    val needsLocationPermissionForSsid: Boolean = false
)

data class OpenPort(
    val port: Int,
    val service: String,
    val description: String = ""
)

data class PingStats(
    val host: String,
    val transmitted: Int,
    val received: Int,
    val lossPercent: Int,
    val minMs: Double?,
    val avgMs: Double?,
    val maxMs: Double?,
    val samples: List<Double>,
    val error: String? = null
)

data class LanDevice(
    val ip: String,
    val mac: String? = null,
    val hostname: String? = null,
    val mdnsName: String? = null,
    val vendor: String? = null,
    val alias: String? = null,
    val note: String? = null,
    val type: DeviceType = DeviceType.UNKNOWN,
    val isOnline: Boolean = true,
    val isSelf: Boolean = false,
    val isGateway: Boolean = false,
    val latencyMs: Int? = null,
    val openPorts: List<OpenPort> = emptyList(),
    val services: List<String> = emptyList(),
    val firstSeenMs: Long = System.currentTimeMillis(),
    val lastSeenMs: Long = System.currentTimeMillis()
) {
    val displayName: String
        get() = when {
            !alias.isNullOrBlank() -> alias
            !mdnsName.isNullOrBlank() -> mdnsName
            !hostname.isNullOrBlank() && hostname != ip -> hostname
            isGateway -> "默认网关 / 路由器"
            isSelf -> "本机设备"
            !vendor.isNullOrBlank() -> "$vendor 设备"
            else -> "未知设备"
        }

    val ipSortKey: Long
        get() {
            val parts = ip.split(".")
            if (parts.size != 4) return Long.MAX_VALUE
            return parts.fold(0L) { acc, part ->
                (acc shl 8) + (part.toLongOrNull() ?: 0L)
            }
        }
}

data class ScanProgress(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 254,
    val foundCount: Int = 0,
    val lastDurationMs: Long? = null,
    val lastScanTimeMs: Long? = null,
    val statusMessage: String = ""
) {
    val fraction: Float
        get() = if (totalCount <= 0) 0f else (scannedCount.toFloat() / totalCount).coerceIn(0f, 1f)
}
