package com.antigravity.lanmanager.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import com.antigravity.lanmanager.model.DeviceType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun deviceTypeIcon(type: DeviceType): ImageVector = when (type) {
    DeviceType.ROUTER -> Icons.Rounded.Router
    DeviceType.PHONE -> Icons.Rounded.Smartphone
    DeviceType.COMPUTER -> Icons.Rounded.Computer
    DeviceType.TV -> Icons.Rounded.Tv
    DeviceType.PRINTER -> Icons.Rounded.Print
    DeviceType.NAS -> Icons.Rounded.Storage
    DeviceType.IOT -> Icons.Rounded.Sensors
    DeviceType.UNKNOWN -> Icons.Rounded.DevicesOther
}

fun formatTimestamp(timeMs: Long): String {
    val sdf = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(timeMs))
}

fun formatRelativeTime(timeMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - timeMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 10 -> "刚刚"
        diffSec < 60 -> "${diffSec}秒前"
        diffSec < 3600 -> "${diffSec / 60}分钟前"
        diffSec < 86400 -> "${diffSec / 3600}小时前"
        else -> "${diffSec / 86400}天前"
    }
}
