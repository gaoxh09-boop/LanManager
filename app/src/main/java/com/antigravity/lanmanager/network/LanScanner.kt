package com.antigravity.lanmanager.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.antigravity.lanmanager.model.LanDevice
import com.antigravity.lanmanager.model.NetworkInfo
import com.antigravity.lanmanager.model.OpenPort
import com.antigravity.lanmanager.model.PingStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class PortSpec(val port: Int, val service: String, val description: String)

class LanScanner(private val context: Context) {

    private val quickProbePorts = listOf(80, 443, 22, 445, 139, 554, 8080, 8443, 5000, 62078, 9100, 53)

    val commonPorts: List<PortSpec> = listOf(
        PortSpec(21, "FTP", "文件传输协议"),
        PortSpec(22, "SSH", "安全远程终端"),
        PortSpec(23, "Telnet", "明文远程管理"),
        PortSpec(53, "DNS", "域名解析服务"),
        PortSpec(80, "HTTP", "Web 管理界面"),
        PortSpec(139, "NetBIOS", "Windows 文件共享"),
        PortSpec(443, "HTTPS", "加密 Web 界面"),
        PortSpec(445, "SMB", "局域网文件共享"),
        PortSpec(554, "RTSP", "摄像头/视频流"),
        PortSpec(631, "IPP", "网络打印服务"),
        PortSpec(1883, "MQTT", "物联网消息服务"),
        PortSpec(3306, "MySQL", "数据库服务"),
        PortSpec(3389, "RDP", "Windows 远程桌面"),
        PortSpec(5000, "HTTP/UPnP", "NAS/群晖/控制接口"),
        PortSpec(5432, "PostgreSQL", "数据库服务"),
        PortSpec(5900, "VNC", "远程桌面控制"),
        PortSpec(6379, "Redis", "缓存数据库"),
        PortSpec(8000, "HTTP-Alt", "Web 服务"),
        PortSpec(8080, "HTTP-Proxy", "备用 Web 管理"),
        PortSpec(8443, "HTTPS-Alt", "备用加密 Web"),
        PortSpec(8888, "HTTP-Dev", "开发/面板服务"),
        PortSpec(9000, "Panel", "管理面板/服务"),
        PortSpec(9100, "RAW Print", "打印机直连端口"),
        PortSpec(32400, "Plex", "媒体服务器"),
        PortSpec(62078, "iDevice", "iOS 同步服务")
    )

    private val mdnsServiceTypes = listOf(
        "_http._tcp.",
        "_ssh._tcp.",
        "_smb._tcp.",
        "_airplay._tcp.",
        "_googlecast._tcp.",
        "_ipp._tcp.",
        "_workstation._tcp."
    )

    @Suppress("DEPRECATION")
    fun getCurrentNetworkInfo(preferredInterfaceName: String? = null): NetworkInfo {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

        // Detect VPN and Wi-Fi client networks across ALL networks (not just activeNetwork)
        var isVpnActive = false
        var wifiClientInterface = ""
        var wifiClientIp = ""
        var wifiClientGateway = ""

        runCatching {
            cm.allNetworks.forEach { network ->
                val caps = cm.getNetworkCapabilities(network) ?: return@forEach
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    isVpnActive = true
                }
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    val lp = cm.getLinkProperties(network)
                    if (lp != null) {
                        val v4 = lp.linkAddresses.firstOrNull {
                            it.address is Inet4Address && !it.address.isLoopbackAddress
                        }
                        if (v4 != null) {
                            wifiClientInterface = lp.interfaceName ?: ""
                            wifiClientIp = v4.address.hostAddress ?: ""
                            wifiClientGateway = lp.routes.firstOrNull {
                                it.isDefaultRoute && it.gateway is Inet4Address
                            }?.gateway?.hostAddress ?: ""
                        }
                    }
                }
            }
        }

        val isWifiApEnabled = isHotspotEnabled(wm)
        val lanInterfaces = discoverLanInterfaces(
            wifiClientInterface = wifiClientInterface,
            wifiClientIp = wifiClientIp,
            isWifiApEnabled = isWifiApEnabled
        )

        val selected = when {
            !preferredInterfaceName.isNullOrBlank() ->
                lanInterfaces.firstOrNull { it.name == preferredInterfaceName }
            else -> null
        } ?: lanInterfaces.firstOrNull { it.isWifiClient }
            ?: lanInterfaces.firstOrNull { it.isHotspot }
            ?: lanInterfaces.firstOrNull()

        val localIp = selected?.ip ?: ""
        val cidr = selected?.cidr ?: 24
        val interfaceName = selected?.name ?: ""
        val prefix = selected?.subnetPrefix ?: ""
        val isHotspot = selected?.isHotspot == true
        val isWifiClient = selected?.isWifiClient == true

        var gatewayIp = ""
        if (isHotspot) {
            // In hotspot mode, this phone itself acts as the gateway/router
            gatewayIp = localIp
        } else if (isWifiClient) {
            gatewayIp = wifiClientGateway
            if (gatewayIp.isBlank()) {
                val gwInt = wm.dhcpInfo?.gateway ?: 0
                if (gwInt != 0) gatewayIp = intToIp(gwInt)
            }
        }
        if (gatewayIp.isBlank() && prefix.isNotBlank()) {
            gatewayIp = "$prefix.1"
        }

        val hasLocationPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        var ssid: String? = null
        var linkSpeed: Int? = null
        var frequency: Int? = null
        var rssi: Int? = null

        if (isWifiClient) {
            val wifiInfo = wm.connectionInfo
            if (wifiInfo != null) {
                val rawSsid = wifiInfo.ssid?.removeSurrounding("\"")
                if (!rawSsid.isNullOrBlank() && rawSsid != "<unknown ssid>" && rawSsid != "0x") {
                    ssid = rawSsid
                }
                if (wifiInfo.linkSpeed > 0) linkSpeed = wifiInfo.linkSpeed
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && wifiInfo.frequency > 0) {
                    frequency = wifiInfo.frequency
                }
                if (wifiInfo.rssi in -120..-1) rssi = wifiInfo.rssi
            }
        } else if (isHotspot) {
            ssid = "手机热点 ($interfaceName)"
        }

        val needsPermForSsid = isWifiClient && ssid == null && !hasLocationPermission

        return NetworkInfo(
            ssid = ssid,
            localIp = localIp,
            subnetPrefix = prefix,
            cidr = cidr,
            gatewayIp = gatewayIp,
            interfaceName = interfaceName,
            isWifiConnected = selected != null && localIp.isNotBlank(),
            isHotspot = isHotspot,
            isVpnActive = isVpnActive,
            availableInterfaces = lanInterfaces,
            linkSpeedMbps = linkSpeed,
            frequencyMhz = frequency,
            rssiDbm = rssi,
            needsLocationPermissionForSsid = needsPermForSsid
        )
    }

    private fun isHotspotEnabled(wm: WifiManager): Boolean {
        return runCatching {
            val method = wm.javaClass.getDeclaredMethod("isWifiApEnabled")
            method.isAccessible = true
            method.invoke(wm) as? Boolean == true
        }.getOrDefault(false)
    }

    private fun discoverLanInterfaces(
        wifiClientInterface: String,
        wifiClientIp: String,
        isWifiApEnabled: Boolean
    ): List<com.antigravity.lanmanager.model.LanInterface> {
        val result = mutableListOf<com.antigravity.lanmanager.model.LanInterface>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val name = nif.name.lowercase()

                // Skip cellular, VPN, tunnel, dummy interfaces
                val isExcluded = listOf(
                    "rmnet", "ccmni", "pdp", "wwan", "clat", "v4-rmnet",
                    "tun", "tap", "ppp", "ipsec", "wg", "dummy", "lo", "seth"
                ).any { name.startsWith(it) }
                if (isExcluded) continue

                val addr = nif.interfaceAddresses.firstOrNull {
                    it.address is Inet4Address && !it.address.isLoopbackAddress
                } ?: continue

                val ip = addr.address.hostAddress ?: continue
                if (!isPrivateIpv4(ip)) continue

                val cidr = addr.networkPrefixLength.toInt().coerceIn(16, 30)
                val prefix = ip.substringBeforeLast(".")

                val matchesWifiClient = (wifiClientInterface.isNotBlank() && nif.name == wifiClientInterface) ||
                    (wifiClientIp.isNotBlank() && ip == wifiClientIp)

                val matchesHotspotName = listOf(
                    "ap", "swlan", "softap", "tether", "rndis", "bt-pan"
                ).any { name.startsWith(it) } ||
                    name == "wlan1" || name == "wlan2" ||
                    ip.startsWith("192.168.43.") || ip.startsWith("192.168.42.") || ip.startsWith("192.168.44.")

                val isHotspot = !matchesWifiClient && (matchesHotspotName || (name.startsWith("wlan") && isWifiApEnabled) || name.startsWith("wlan"))

                val label = when {
                    matchesWifiClient -> "Wi-Fi ($prefix.0)"
                    name.startsWith("rndis") || name.startsWith("usb") -> "USB 共享 ($prefix.0)"
                    name.startsWith("bt-pan") -> "蓝牙共享 ($prefix.0)"
                    isHotspot -> "热点 ($prefix.0)"
                    name.startsWith("eth") -> "以太网 ($prefix.0)"
                    else -> "${nif.name} ($prefix.0)"
                }

                result.add(
                    com.antigravity.lanmanager.model.LanInterface(
                        name = nif.name,
                        ip = ip,
                        subnetPrefix = prefix,
                        cidr = cidr,
                        isHotspot = isHotspot,
                        isWifiClient = matchesWifiClient,
                        label = label
                    )
                )
            }
        }
        return result.sortedWith(
            compareByDescending<com.antigravity.lanmanager.model.LanInterface> { it.isWifiClient }
                .thenByDescending { it.isHotspot }
                .thenBy { it.name }
        )
    }

    private fun isPrivateIpv4(ip: String): Boolean {
        val parts = ip.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return false
        return when {
            parts[0] == 192 && parts[1] == 168 -> true
            parts[0] == 10 -> true
            parts[0] == 172 && parts[1] in 16..31 -> true
            else -> false
        }
    }

    /**
     * Scans the current /24 LAN subnet using parallel ICMP ping, TCP probes, ARP table,
     * reverse DNS, and passive mDNS service discovery.
     */
    suspend fun scanLan(
        networkInfo: NetworkInfo,
        onProgress: (scanned: Int, total: Int, found: Int) -> Unit,
        onDeviceFound: (LanDevice) -> Unit
    ): List<LanDevice> = withContext(Dispatchers.IO) {
        val prefix = networkInfo.subnetPrefix
        if (prefix.isBlank()) return@withContext emptyList()

        val targets = (1..254).map { "$prefix.$it" }
        val total = targets.size
        val scanned = AtomicInteger(0)
        val foundCount = AtomicInteger(0)
        val foundMap = ConcurrentHashMap<String, LanDevice>()

        val mdnsNames = ConcurrentHashMap<String, String>()
        val mdnsServices = ConcurrentHashMap<String, MutableSet<String>>()

        // Start passive mDNS discovery while scanning
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        val activeListeners = mutableListOf<NsdManager.DiscoveryListener>()
        val multicastLock = runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wm.createMulticastLock("lan_manager_mdns").apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()

        if (nsdManager != null) {
            mdnsServiceTypes.forEach { serviceType ->
                val listener = object : NsdManager.DiscoveryListener {
                    override fun onDiscoveryStarted(regType: String?) {}
                    override fun onServiceFound(service: NsdServiceInfo) {
                        runCatching {
                            nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                                override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {}
                                override fun onServiceResolved(resolved: NsdServiceInfo) {
                                    val ip = resolved.host?.hostAddress ?: return
                                    val cleanName = resolved.serviceName?.trim().orEmpty()
                                    if (cleanName.isNotBlank()) {
                                        mdnsNames.putIfAbsent(ip, cleanName)
                                    }
                                    val svc = resolved.serviceType?.trim().orEmpty()
                                    if (svc.isNotBlank()) {
                                        mdnsServices.computeIfAbsent(ip) { ConcurrentHashMap.newKeySet() }.add(svc)
                                    }
                                }
                            })
                        }
                    }

                    override fun onServiceLost(service: NsdServiceInfo?) {}
                    override fun onDiscoveryStopped(serviceType: String?) {}
                    override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                    override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                }
                runCatching {
                    nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
                    activeListeners.add(listener)
                }
            }
        }

        // Initial ARP snapshot (if readable on this Android version)
        val arpCache = readArpTable().toMutableMap()

        try {
            val semaphore = Semaphore(48)
            coroutineScope {
                targets.map { ip ->
                    async {
                        semaphore.withPermit {
                            val isSelf = ip == networkInfo.localIp
                            val isGateway = ip == networkInfo.gatewayIp

                            val device = if (isSelf) {
                                val selfMac = getLocalMacAddress(networkInfo.interfaceName)
                                val vendor = OuiVendorLookup.lookupVendor(selfMac)
                                LanDevice(
                                    ip = ip,
                                    mac = selfMac,
                                    hostname = Build.MODEL,
                                    vendor = vendor ?: Build.MANUFACTURER,
                                    type = OuiVendorLookup.inferDeviceType(
                                        isGateway = false,
                                        vendor = vendor ?: Build.MANUFACTURER,
                                        hostname = Build.MODEL,
                                        mdnsName = null,
                                        openPorts = emptyList(),
                                        services = emptyList()
                                    ),
                                    isOnline = true,
                                    isSelf = true,
                                    isGateway = networkInfo.isHotspot,
                                    latencyMs = 0
                                )
                            } else {
                                probeHost(
                                    ip = ip,
                                    isGateway = isGateway,
                                    interfaceName = networkInfo.interfaceName,
                                    preferInterfaceBind = networkInfo.isHotspot || networkInfo.isVpnActive,
                                    arpHint = arpCache[ip],
                                    mdnsName = mdnsNames[ip],
                                    mdnsServices = mdnsServices[ip]?.toList().orEmpty()
                                )
                            }

                            if (device != null) {
                                foundMap[ip] = device
                                val count = foundCount.incrementAndGet()
                                onDeviceFound(device)
                                onProgress(scanned.incrementAndGet(), total, count)
                            } else {
                                onProgress(scanned.incrementAndGet(), total, foundCount.get())
                            }
                        }
                    }
                }.awaitAll()
            }

            // Refresh ARP/neighbor table & include any active hotspot client visible there
            // (even if it blocks ICMP and closes all common TCP ports)
            val finalArp = readArpTable()
            finalArp.forEach { (ip, mac) ->
                if (ip.startsWith("$prefix.") && !foundMap.containsKey(ip) && ip != "$prefix.255") {
                    val vendor = OuiVendorLookup.lookupVendor(mac)
                    val mdns = mdnsNames[ip]
                    val svcs = mdnsServices[ip]?.toList().orEmpty()
                    val hostname = runCatching {
                        val canon = InetAddress.getByName(ip).canonicalHostName
                        if (canon != ip) canon else null
                    }.getOrNull()
                    foundMap[ip] = LanDevice(
                        ip = ip,
                        mac = mac,
                        hostname = hostname,
                        mdnsName = mdns,
                        vendor = vendor,
                        type = OuiVendorLookup.inferDeviceType(
                            isGateway = false,
                            vendor = vendor,
                            hostname = hostname,
                            mdnsName = mdns,
                            openPorts = emptyList(),
                            services = svcs
                        ),
                        isOnline = true,
                        isSelf = ip == networkInfo.localIp,
                        isGateway = false,
                        latencyMs = null,
                        services = svcs
                    )
                }
            }

            val enriched = foundMap.values.map { d ->
                val mac = d.mac ?: finalArp[d.ip]
                val vendor = d.vendor ?: OuiVendorLookup.lookupVendor(mac)
                val mdns = d.mdnsName ?: mdnsNames[d.ip]
                val svcs = (d.services + mdnsServices[d.ip].orEmpty()).distinct()
                val inferredType = OuiVendorLookup.inferDeviceType(
                    isGateway = d.isGateway,
                    vendor = vendor,
                    hostname = d.hostname,
                    mdnsName = mdns,
                    openPorts = d.openPorts.map { it.port },
                    services = svcs
                )
                d.copy(
                    mac = mac,
                    vendor = vendor,
                    mdnsName = mdns,
                    services = svcs,
                    type = if (d.type == com.antigravity.lanmanager.model.DeviceType.UNKNOWN) inferredType else d.type
                )
            }.sortedBy { it.ipSortKey }

            enriched
        } finally {
            activeListeners.forEach { listener ->
                runCatching { nsdManager?.stopServiceDiscovery(listener) }
            }
            runCatching { multicastLock?.release() }
        }
    }

    private fun probeHost(
        ip: String,
        isGateway: Boolean,
        interfaceName: String,
        preferInterfaceBind: Boolean,
        arpHint: String?,
        mdnsName: String?,
        mdnsServices: List<String>
    ): LanDevice? {
        val pingLatency = pingOnce(ip, timeoutSec = 1, interfaceName = if (preferInterfaceBind) interfaceName else null)
            ?: if (preferInterfaceBind) pingOnce(ip, timeoutSec = 1, interfaceName = null) else null
        var reachable = pingLatency != null
        val detectedPorts = mutableListOf<OpenPort>()
        var fallbackLatency: Int? = null

        // Check quick ports for devices that block ICMP or to enrich device typing
        if (!reachable || isGateway) {
            val portsToCheck = if (isGateway) listOf(80, 443, 53, 8080, 22) else quickProbePorts
            for (port in portsToCheck) {
                val rtt = checkTcpPort(ip, port, timeoutMs = if (reachable) 180 else 160)
                if (rtt != null) {
                    reachable = true
                    if (fallbackLatency == null) fallbackLatency = rtt
                    val spec = commonPorts.firstOrNull { it.port == port }
                    detectedPorts.add(OpenPort(port, spec?.service ?: "TCP", spec?.description ?: ""))
                    // Stop early for non-gateway during discovery to keep total scan fast
                    if (!isGateway && detectedPorts.size >= 2) break
                }
            }
        }

        if (!reachable) {
            val addrReach = runCatching {
                val start = System.currentTimeMillis()
                if (InetAddress.getByName(ip).isReachable(280)) {
                    (System.currentTimeMillis() - start).toInt().coerceAtLeast(1)
                } else null
            }.getOrNull()
            if (addrReach != null) {
                reachable = true
                fallbackLatency = addrReach
            }
        }

        // Also treat entries in ARP with a real MAC as online if ping/ports responded
        if (!reachable) return null

        val hostname = runCatching {
            val addr = InetAddress.getByName(ip)
            val canon = addr.canonicalHostName
            if (canon != ip) canon else null
        }.getOrNull()

        val mac = arpHint
        val vendor = OuiVendorLookup.lookupVendor(mac)
        val type = OuiVendorLookup.inferDeviceType(
            isGateway = isGateway,
            vendor = vendor,
            hostname = hostname,
            mdnsName = mdnsName,
            openPorts = detectedPorts.map { it.port },
            services = mdnsServices
        )

        return LanDevice(
            ip = ip,
            mac = mac,
            hostname = hostname,
            mdnsName = mdnsName,
            vendor = vendor,
            type = type,
            isOnline = true,
            isSelf = false,
            isGateway = isGateway,
            latencyMs = pingLatency ?: fallbackLatency,
            openPorts = detectedPorts.sortedBy { it.port },
            services = mdnsServices
        )
    }

    suspend fun scanPorts(
        ip: String,
        onProgress: (scanned: Int, total: Int) -> Unit
    ): List<OpenPort> = withContext(Dispatchers.IO) {
        val total = commonPorts.size
        val scanned = AtomicInteger(0)
        val semaphore = Semaphore(12)

        coroutineScope {
            commonPorts.map { spec ->
                async {
                    semaphore.withPermit {
                        val open = checkTcpPort(ip, spec.port, timeoutMs = 450) != null
                        onProgress(scanned.incrementAndGet(), total)
                        if (open) OpenPort(spec.port, spec.service, spec.description) else null
                    }
                }
            }.awaitAll().filterNotNull().sortedBy { it.port }
        }
    }

    suspend fun runPingTest(ip: String, count: Int = 4): PingStats = withContext(Dispatchers.IO) {
        val samples = mutableListOf<Double>()
        runCatching {
            val process = ProcessBuilder("/system/bin/ping", "-c", count.toString(), "-W", "1", ip)
                .redirectErrorStream(true)
                .start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val timeRegex = Regex("time=([0-9.]+)\\s*ms")
            val output = StringBuilder()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                output.appendLine(line)
                line?.let { l ->
                    timeRegex.find(l)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let { rtt ->
                        samples.add(rtt)
                    }
                }
            }
            process.waitFor()
            val received = samples.size
            val loss = (((count - received).toFloat() / count) * 100).toInt().coerceIn(0, 100)
            PingStats(
                host = ip,
                transmitted = count,
                received = received,
                lossPercent = loss,
                minMs = samples.minOrNull(),
                avgMs = if (samples.isNotEmpty()) samples.average() else null,
                maxMs = samples.maxOrNull(),
                samples = samples
            )
        }.getOrElse { e ->
            // Fallback to TCP RTT if ping binary is restricted
            val fallbackRtt = checkTcpPort(ip, 80, 700)?.toDouble()
                ?: checkTcpPort(ip, 443, 700)?.toDouble()
            if (fallbackRtt != null) {
                PingStats(
                    host = ip,
                    transmitted = 1,
                    received = 1,
                    lossPercent = 0,
                    minMs = fallbackRtt,
                    avgMs = fallbackRtt,
                    maxMs = fallbackRtt,
                    samples = listOf(fallbackRtt)
                )
            } else {
                PingStats(
                    host = ip,
                    transmitted = count,
                    received = 0,
                    lossPercent = 100,
                    minMs = null,
                    avgMs = null,
                    maxMs = null,
                    samples = emptyList(),
                    error = e.message ?: "Ping 执行失败"
                )
            }
        }
    }

    private fun pingOnce(ip: String, timeoutSec: Int, interfaceName: String? = null): Int? {
        return runCatching {
            val cmd = buildList {
                add("/system/bin/ping")
                if (!interfaceName.isNullOrBlank()) {
                    add("-I")
                    add(interfaceName)
                }
                add("-c")
                add("1")
                add("-W")
                add(timeoutSec.toString())
                add(ip)
            }
            val process = ProcessBuilder(cmd)
                .redirectErrorStream(true)
                .start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val timeRegex = Regex("time=([0-9.]+)\\s*ms")
            var latency: Double? = null
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                if (latency == null) {
                    latency = line?.let { timeRegex.find(it)?.groupValues?.getOrNull(1)?.toDoubleOrNull() }
                }
            }
            val exit = process.waitFor()
            if (exit == 0) (latency?.toInt() ?: 1).coerceAtLeast(1) else null
        }.getOrNull()
    }

    private fun checkTcpPort(ip: String, port: Int, timeoutMs: Int): Int? {
        val socket = Socket()
        return try {
            val start = System.currentTimeMillis()
            socket.connect(InetSocketAddress(ip, port), timeoutMs)
            (System.currentTimeMillis() - start).toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun readArpTable(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val macRegex = Regex("([0-9A-F]{2}:){5}[0-9A-F]{2}")

        // 1. Classic /proc/net/arp (works on Android 9 and older)
        runCatching {
            val file = File("/proc/net/arp")
            if (file.exists() && file.canRead()) {
                file.forEachLine { line ->
                    val parts = line.trim().split(Regex("\\s+"))
                    if (parts.size >= 4 && parts[0] != "IP") {
                        val ip = parts[0]
                        val mac = parts[3].uppercase()
                        if (mac != "00:00:00:00:00:00" && mac.matches(macRegex)) {
                            map[ip] = mac
                        }
                    }
                }
            }
        }

        // 2. Fallback: ip neigh show (works on some Android 10+ devices where /proc/net/arp is hidden)
        runCatching {
            val process = ProcessBuilder("/system/bin/ip", "neigh", "show")
                .redirectErrorStream(true)
                .start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val text = line?.trim().orEmpty()
                if (text.isEmpty() || text.contains("FAILED") || text.contains("INCOMPLETE")) continue
                val parts = text.split(Regex("\\s+"))
                val ip = parts.firstOrNull() ?: continue
                if (!ip.contains(".")) continue
                val lladdrIdx = parts.indexOf("lladdr")
                if (lladdrIdx != -1 && lladdrIdx + 1 < parts.size) {
                    val mac = parts[lladdrIdx + 1].uppercase()
                    if (mac != "00:00:00:00:00:00" && mac.matches(macRegex)) {
                        map.putIfAbsent(ip, mac)
                    }
                }
            }
            process.waitFor()
        }

        return map
    }

    private fun getLocalMacAddress(interfaceName: String): String? {
        return runCatching {
            val nif = if (interfaceName.isNotBlank()) NetworkInterface.getByName(interfaceName) else null
            val bytes = nif?.hardwareAddress ?: return null
            val mac = bytes.joinToString(":") { "%02X".format(it) }
            if (mac == "02:00:00:00:00:00" || mac == "00:00:00:00:00:00") null else mac
        }.getOrNull()
    }

    private fun intToIp(ip: Int): String {
        return "${ip and 0xff}.${ip shr 8 and 0xff}.${ip shr 16 and 0xff}.${ip shr 24 and 0xff}"
    }
}
