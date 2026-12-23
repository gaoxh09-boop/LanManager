package com.antigravity.lanmanager.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antigravity.lanmanager.model.DeviceFilter
import com.antigravity.lanmanager.model.DeviceType
import com.antigravity.lanmanager.model.LanDevice
import com.antigravity.lanmanager.model.NetworkInfo
import com.antigravity.lanmanager.model.PingStats
import com.antigravity.lanmanager.model.ScanProgress
import com.antigravity.lanmanager.network.LanScanner
import com.antigravity.lanmanager.storage.DeviceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LanUiState(
    val networkInfo: NetworkInfo = NetworkInfo(),
    val devices: List<LanDevice> = emptyList(),
    val scanProgress: ScanProgress = ScanProgress(),
    val searchQuery: String = "",
    val selectedFilter: DeviceFilter = DeviceFilter.ALL,
    val selectedDeviceIp: String? = null,
    val isScanningPorts: Boolean = false,
    val portScanProgress: Pair<Int, Int> = 0 to 0,
    val isRunningPing: Boolean = false,
    val pingStats: PingStats? = null,
    val errorMessage: String? = null
) {
    val selectedDevice: LanDevice?
        get() = devices.firstOrNull { it.ip == selectedDeviceIp }

    val onlineCount: Int
        get() = devices.count { it.isOnline }

    val offlineCount: Int
        get() = devices.count { !it.isOnline }

    val filteredDevices: List<LanDevice>
        get() {
            val q = searchQuery.trim().lowercase()
            return devices.filter { d ->
                val matchesFilter = when (selectedFilter) {
                    DeviceFilter.ALL -> true
                    DeviceFilter.ONLINE -> d.isOnline
                    DeviceFilter.OFFLINE -> !d.isOnline
                    DeviceFilter.ROUTER -> d.type == DeviceType.ROUTER || d.isGateway
                    DeviceFilter.COMPUTER -> d.type == DeviceType.COMPUTER || d.type == DeviceType.NAS
                    DeviceFilter.PHONE -> d.type == DeviceType.PHONE || d.isSelf
                    DeviceFilter.OTHER -> d.type in listOf(
                        DeviceType.TV, DeviceType.PRINTER, DeviceType.IOT, DeviceType.UNKNOWN
                    )
                }
                val matchesQuery = q.isEmpty() || listOfNotNull(
                    d.ip, d.mac, d.hostname, d.mdnsName, d.vendor, d.alias, d.note, d.type.label
                ).any { it.lowercase().contains(q) }
                matchesFilter && matchesQuery
            }.sortedWith(
                compareByDescending<LanDevice> { it.isOnline }
                    .thenByDescending { it.isGateway }
                    .thenByDescending { it.isSelf }
                    .thenBy { it.ipSortKey }
            )
        }
}

class LanViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = LanScanner(application.applicationContext)
    private val repository = DeviceRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(
        LanUiState(
            networkInfo = scanner.getCurrentNetworkInfo(),
            devices = repository.loadDevices()
        )
    )
    val uiState: StateFlow<LanUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private var portScanJob: Job? = null
    private var pingJob: Job? = null
    private var preferredInterfaceName: String? = null

    init {
        refreshNetworkInfo()
        if (_uiState.value.networkInfo.isWifiConnected && _uiState.value.networkInfo.subnetPrefix.isNotBlank()) {
            startScan()
        }
    }

    fun refreshNetworkInfo() {
        val info = scanner.getCurrentNetworkInfo(preferredInterfaceName)
        _uiState.update { it.copy(networkInfo = info) }
    }

    fun selectInterface(interfaceName: String) {
        preferredInterfaceName = interfaceName
        val info = scanner.getCurrentNetworkInfo(interfaceName)
        _uiState.update { it.copy(networkInfo = info) }
        startScan()
    }

    fun startScan() {
        val info = scanner.getCurrentNetworkInfo(preferredInterfaceName)
        if (info.subnetPrefix.isBlank()) {
            _uiState.update {
                it.copy(
                    networkInfo = info,
                    errorMessage = "未检测到可用的局域网或热点网段，请先连接 Wi-Fi 或开启手机热点。"
                )
            }
            return
        }

        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            val previousByIp = _uiState.value.devices.associateBy { it.ip }
            val liveFound = mutableMapOf<String, LanDevice>()

            _uiState.update {
                it.copy(
                    networkInfo = info,
                    errorMessage = null,
                    scanProgress = ScanProgress(
                        isScanning = true,
                        scannedCount = 0,
                        totalCount = 254,
                        foundCount = 0,
                        statusMessage = "正在扫描 ${info.subnetPrefix}.0/24 ..."
                    )
                )
            }

            val scannedList = scanner.scanLan(
                networkInfo = info,
                onProgress = { done, total, found ->
                    _uiState.update { state ->
                        state.copy(
                            scanProgress = state.scanProgress.copy(
                                scannedCount = done,
                                totalCount = total,
                                foundCount = found
                            )
                        )
                    }
                },
                onDeviceFound = { device ->
                    val merged = mergeWithExisting(device, previousByIp[device.ip], startTime)
                    synchronized(liveFound) {
                        liveFound[merged.ip] = merged
                        // Keep offline history from same subnet during scan
                        val mergedView = (previousByIp.mapValues { (ip, old) ->
                            liveFound[ip] ?: if (ip.startsWith("${info.subnetPrefix}.")) {
                                old.copy(isOnline = false)
                            } else old
                        } + liveFound).values.sortedBy { it.ipSortKey }

                        _uiState.update { state ->
                            state.copy(devices = mergedView)
                        }
                    }
                }
            )

            val duration = System.currentTimeMillis() - startTime
            val scannedIps = scannedList.map { it.ip }.toSet()
            val finalMerged = buildList {
                scannedList.forEach { d ->
                    add(mergeWithExisting(d, previousByIp[d.ip], startTime))
                }
                previousByIp.values.forEach { old ->
                    if (old.ip !in scannedIps) {
                        add(old.copy(isOnline = false))
                    }
                }
            }.sortedBy { it.ipSortKey }

            repository.saveDevices(finalMerged)

            _uiState.update {
                it.copy(
                    devices = finalMerged,
                    scanProgress = ScanProgress(
                        isScanning = false,
                        scannedCount = 254,
                        totalCount = 254,
                        foundCount = scannedList.size,
                        lastDurationMs = duration,
                        lastScanTimeMs = System.currentTimeMillis(),
                        statusMessage = "扫描完成，发现 ${scannedList.size} 台在线设备"
                    )
                )
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        _uiState.update {
            it.copy(
                scanProgress = it.scanProgress.copy(
                    isScanning = false,
                    statusMessage = "扫描已停止"
                )
            )
        }
    }

    private fun mergeWithExisting(fresh: LanDevice, old: LanDevice?, nowMs: Long): LanDevice {
        if (old == null) {
            return fresh.copy(firstSeenMs = nowMs, lastSeenMs = nowMs, isOnline = true)
        }
        val mergedPorts = (old.openPorts + fresh.openPorts)
            .associateBy { it.port }
            .values
            .sortedBy { it.port }
        val mergedServices = (old.services + fresh.services).distinct()
        return fresh.copy(
            mac = fresh.mac ?: old.mac,
            hostname = fresh.hostname ?: old.hostname,
            mdnsName = fresh.mdnsName ?: old.mdnsName,
            vendor = fresh.vendor ?: old.vendor,
            alias = old.alias,
            note = old.note,
            type = if (!old.alias.isNullOrBlank() || old.type != DeviceType.UNKNOWN) old.type else fresh.type,
            openPorts = mergedPorts,
            services = mergedServices,
            firstSeenMs = old.firstSeenMs,
            lastSeenMs = nowMs,
            isOnline = true
        )
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectFilter(filter: DeviceFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun openDeviceDetail(ip: String) {
        pingJob?.cancel()
        portScanJob?.cancel()
        _uiState.update {
            it.copy(
                selectedDeviceIp = ip,
                pingStats = null,
                isRunningPing = false,
                isScanningPorts = false,
                portScanProgress = 0 to 0
            )
        }
    }

    fun closeDeviceDetail() {
        pingJob?.cancel()
        portScanJob?.cancel()
        _uiState.update {
            it.copy(
                selectedDeviceIp = null,
                pingStats = null,
                isRunningPing = false,
                isScanningPorts = false
            )
        }
    }

    fun updateDeviceAnnotation(ip: String, alias: String, note: String, type: DeviceType) {
        val updated = _uiState.value.devices.map { d ->
            if (d.ip == ip) {
                d.copy(
                    alias = alias.trim().ifBlank { null },
                    note = note.trim().ifBlank { null },
                    type = type
                )
            } else d
        }
        repository.saveDevices(updated)
        _uiState.update { it.copy(devices = updated) }
    }

    fun removeOfflineDevice(ip: String) {
        val updated = _uiState.value.devices.filterNot { it.ip == ip }
        repository.saveDevices(updated)
        _uiState.update {
            it.copy(
                devices = updated,
                selectedDeviceIp = if (it.selectedDeviceIp == ip) null else it.selectedDeviceIp
            )
        }
    }

    fun runPortScan(ip: String) {
        portScanJob?.cancel()
        portScanJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanningPorts = true,
                    portScanProgress = 0 to scanner.commonPorts.size
                )
            }
            val openPorts = scanner.scanPorts(ip) { done, total ->
                _uiState.update { state ->
                    state.copy(portScanProgress = done to total)
                }
            }
            val updated = _uiState.value.devices.map { d ->
                if (d.ip == ip) d.copy(openPorts = openPorts) else d
            }
            repository.saveDevices(updated)
            _uiState.update {
                it.copy(
                    devices = updated,
                    isScanningPorts = false
                )
            }
        }
    }

    fun runPingTest(ip: String) {
        pingJob?.cancel()
        pingJob = viewModelScope.launch {
            _uiState.update { it.copy(isRunningPing = true, pingStats = null) }
            val stats = scanner.runPingTest(ip, count = 4)
            val updated = if (stats.avgMs != null) {
                _uiState.value.devices.map { d ->
                    if (d.ip == ip) d.copy(latencyMs = stats.avgMs.toInt().coerceAtLeast(1), isOnline = true) else d
                }
            } else {
                _uiState.value.devices
            }
            if (stats.avgMs != null) repository.saveDevices(updated)
            _uiState.update {
                it.copy(
                    devices = updated,
                    pingStats = stats,
                    isRunningPing = false
                )
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearOfflineHistory() {
        val onlineOnly = _uiState.value.devices.filter { it.isOnline }
        repository.saveDevices(onlineOnly)
        _uiState.update { it.copy(devices = onlineOnly) }
    }
}
