package com.antigravity.lanmanager.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.antigravity.lanmanager.model.DeviceFilter
import com.antigravity.lanmanager.model.LanDevice
import com.antigravity.lanmanager.model.NetworkInfo
import com.antigravity.lanmanager.model.ScanProgress
import com.antigravity.lanmanager.ui.LanUiState
import com.antigravity.lanmanager.ui.LanViewModel
import com.antigravity.lanmanager.ui.components.DeviceDetailSheet
import com.antigravity.lanmanager.ui.components.deviceTypeIcon
import com.antigravity.lanmanager.ui.components.formatRelativeTime
import com.antigravity.lanmanager.ui.theme.BrandAmber
import com.antigravity.lanmanager.ui.theme.BrandRed
import com.antigravity.lanmanager.ui.theme.BrandTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: LanUiState,
    viewModel: LanViewModel
) {
    val snackbarHostState = remember { SnackbarHostState() }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshNetworkInfo()
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "局域网管家",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (uiState.scanProgress.statusMessage.isNotBlank()) {
                            Text(
                                text = uiState.scanProgress.statusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.offlineCount > 0 && !uiState.scanProgress.isScanning) {
                        IconButton(onClick = { viewModel.clearOfflineHistory() }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "清除离线记录"
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (uiState.scanProgress.isScanning) viewModel.stopScan()
                            else viewModel.startScan()
                        }
                    ) {
                        Icon(
                            imageVector = if (uiState.scanProgress.isScanning) Icons.Rounded.Stop else Icons.Rounded.Refresh,
                            contentDescription = if (uiState.scanProgress.isScanning) "停止扫描" else "重新扫描"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Network Summary Card
            item {
                NetworkSummaryCard(
                    networkInfo = uiState.networkInfo,
                    scanProgress = uiState.scanProgress,
                    onlineCount = uiState.onlineCount,
                    offlineCount = uiState.offlineCount,
                    onScanClick = {
                        if (uiState.scanProgress.isScanning) viewModel.stopScan()
                        else viewModel.startScan()
                    },
                    onSelectInterface = viewModel::selectInterface,
                    onRequestSsidPermission = {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                )
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::updateSearchQuery,
                    placeholder = { Text("搜索 IP、MAC、主机名、厂商或备注") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "清除")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeviceFilter.entries.forEach { filter ->
                        val label = when (filter) {
                            DeviceFilter.ALL -> "${filter.label} (${uiState.devices.size})"
                            DeviceFilter.ONLINE -> "${filter.label} (${uiState.onlineCount})"
                            DeviceFilter.OFFLINE -> "${filter.label} (${uiState.offlineCount})"
                            else -> filter.label
                        }
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { viewModel.selectFilter(filter) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Device List
            val list = uiState.filteredDevices
            if (list.isEmpty()) {
                item {
                    EmptyDeviceState(
                        isScanning = uiState.scanProgress.isScanning,
                        hasQuery = uiState.searchQuery.isNotBlank() || uiState.selectedFilter != DeviceFilter.ALL,
                        isWifiConnected = uiState.networkInfo.isWifiConnected,
                        onScanClick = { viewModel.startScan() }
                    )
                }
            } else {
                items(items = list, key = { it.ip }) { device ->
                    DeviceCard(
                        device = device,
                        onClick = { viewModel.openDeviceDetail(device.ip) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    uiState.selectedDevice?.let { device ->
        DeviceDetailSheet(
            device = device,
            isScanningPorts = uiState.isScanningPorts,
            portScanProgress = uiState.portScanProgress,
            isRunningPing = uiState.isRunningPing,
            pingStats = uiState.pingStats,
            onDismiss = viewModel::closeDeviceDetail,
            onRunPortScan = { viewModel.runPortScan(device.ip) },
            onRunPingTest = { viewModel.runPingTest(device.ip) },
            onUpdateAnnotation = { alias, note, type ->
                viewModel.updateDeviceAnnotation(device.ip, alias, note, type)
            },
            onRemoveOffline = { viewModel.removeOfflineDevice(device.ip) }
        )
    }
}

@Composable
private fun NetworkSummaryCard(
    networkInfo: NetworkInfo,
    scanProgress: ScanProgress,
    onlineCount: Int,
    offlineCount: Int,
    onScanClick: () -> Unit,
    onSelectInterface: (String) -> Unit,
    onRequestSsidPermission: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (networkInfo.isWifiConnected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (networkInfo.isWifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = if (networkInfo.isWifiConnected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = when {
                                !networkInfo.isWifiConnected -> "未连接局域网 / 热点"
                                !networkInfo.ssid.isNullOrBlank() -> networkInfo.ssid
                                networkInfo.isHotspot -> "手机热点"
                                else -> "已连接 Wi-Fi / 局域网"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (networkInfo.isHotspot) {
                            SmallBadge("热点模式", BrandTeal)
                        }
                    }
                    Text(
                        text = if (networkInfo.localIp.isNotBlank()) {
                            if (networkInfo.isHotspot) {
                                "热点网关 ${networkInfo.localIp}  ·  ${networkInfo.subnetPrefix}.0/${networkInfo.cidr}"
                            } else {
                                "本机 ${networkInfo.localIp}  ·  网关 ${networkInfo.gatewayIp}"
                            }
                        } else {
                            "请连接 Wi-Fi 或开启手机热点后扫描"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (networkInfo.availableInterfaces.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    networkInfo.availableInterfaces.forEach { iface ->
                        FilterChip(
                            selected = iface.name == networkInfo.interfaceName,
                            onClick = { onSelectInterface(iface.name) },
                            label = { Text(iface.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            if (networkInfo.isVpnActive) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BrandAmber.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "提示：检测到 VPN 已开启。如扫不到热点/局域网设备，请在 VPN 中开启「绕过局域网」或临时关闭 VPN 后重试。",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (networkInfo.needsLocationPermissionForSsid) {
                TextButton(
                    onClick = onRequestSsidPermission,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("授权位置权限以显示 Wi-Fi 名称（可选）", style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Metrics strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricPill(
                    label = "在线设备",
                    value = "$onlineCount",
                    color = BrandTeal,
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "离线记录",
                    value = "$offlineCount",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = if (scanProgress.lastDurationMs != null) "上次耗时" else "速率",
                    value = when {
                        scanProgress.lastDurationMs != null -> "%.1fs".format(scanProgress.lastDurationMs / 1000.0)
                        networkInfo.linkSpeedMbps != null -> "${networkInfo.linkSpeedMbps}M"
                        else -> "--"
                    },
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedVisibility(visible = scanProgress.isScanning) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    LinearProgressIndicator(
                        progress = { scanProgress.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "已探测 ${scanProgress.scannedCount} / ${scanProgress.totalCount} IP",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "已发现 ${scanProgress.foundCount} 台",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onScanClick,
                enabled = networkInfo.isWifiConnected || scanProgress.isScanning,
                colors = if (scanProgress.isScanning) {
                    ButtonDefaults.buttonColors(containerColor = BrandRed)
                } else {
                    ButtonDefaults.buttonColors()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (scanProgress.isScanning) Icons.Rounded.Stop else Icons.Rounded.Radar,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (scanProgress.isScanning) "停止扫描" else "扫描当前局域网",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DeviceCard(
    device: LanDevice,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (device.isOnline) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (device.isOnline) 0.5.dp else 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon with online dot
            Box {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (device.isOnline) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = deviceTypeIcon(device.type),
                        contentDescription = device.type.label,
                        tint = if (device.isOnline) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(23.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(1.5.dp)
                        .clip(CircleShape)
                        .background(if (device.isOnline) BrandTeal else MaterialTheme.colorScheme.outline)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = device.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (device.isGateway) {
                        SmallBadge("网关", MaterialTheme.colorScheme.primary)
                    } else if (device.isSelf) {
                        SmallBadge("本机", BrandTeal)
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = device.ip,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val subline = buildList {
                    if (!device.vendor.isNullOrBlank()) add(device.vendor)
                    if (!device.mac.isNullOrBlank()) add(device.mac)
                    if (device.openPorts.isNotEmpty()) {
                        add("端口: ${device.openPorts.take(3).joinToString(",") { it.port.toString() }}${if (device.openPorts.size > 3) "+" else ""}")
                    }
                    if (!device.isOnline) add("离线 · ${formatRelativeTime(device.lastSeenMs)}")
                }.joinToString(" · ")

                if (subline.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subline,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Latency pill
            val latency = device.latencyMs
            if (device.isOnline && latency != null) {
                val latColor = when {
                    latency <= 15 -> BrandTeal
                    latency <= 60 -> BrandAmber
                    else -> BrandRed
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = latColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "${latency}ms",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = latColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            } else if (!device.isOnline) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "离线",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun EmptyDeviceState(
    isScanning: Boolean,
    hasQuery: Boolean,
    isWifiConnected: Boolean,
    onScanClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(28.dp)
        ) {
            Icon(
                imageVector = if (isWifiConnected) Icons.Rounded.Radar else Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = when {
                    isScanning -> "正在探测局域网设备..."
                    hasQuery -> "没有匹配的设备"
                    !isWifiConnected -> "请先连接 Wi-Fi 局域网"
                    else -> "尚未扫描到设备"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when {
                    isScanning -> "稍等片刻，在线设备将实时出现在列表中"
                    hasQuery -> "尝试清空搜索词或切换筛选条件"
                    else -> "点击下方按钮扫描当前子网内的所有活跃设备"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isScanning && !hasQuery && isWifiConnected) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(onClick = onScanClick) {
                    Text("立即扫描")
                }
            }
        }
    }
}
