package com.antigravity.lanmanager.network

import com.antigravity.lanmanager.model.DeviceType

/**
 * Lightweight built-in MAC OUI prefix lookup table covering major consumer brands
 * plus heuristic device type inference from vendor, hostname, and open ports.
 */
object OuiVendorLookup {

    private val ouiMap: Map<String, String> = mapOf(
        // Apple
        "00:03:93" to "Apple", "00:17:F2" to "Apple", "00:1B:63" to "Apple", "00:1E:C2" to "Apple",
        "00:25:00" to "Apple", "00:26:BB" to "Apple", "04:0C:CE" to "Apple", "0C:4D:E9" to "Apple",
        "10:DD:B1" to "Apple", "14:10:9F" to "Apple", "18:AF:61" to "Apple", "1C:36:BB" to "Apple",
        "20:AB:37" to "Apple", "24:A0:74" to "Apple", "28:CF:E9" to "Apple", "2C:BE:08" to "Apple",
        "34:36:3B" to "Apple", "38:C9:86" to "Apple", "3C:15:C2" to "Apple", "40:6C:8F" to "Apple",
        "44:D8:84" to "Apple", "48:60:BC" to "Apple", "4C:57:CA" to "Apple", "50:ED:3C" to "Apple",
        "54:26:96" to "Apple", "58:55:CA" to "Apple", "5C:F9:38" to "Apple", "60:03:08" to "Apple",
        "64:B0:A6" to "Apple", "68:5B:35" to "Apple", "6C:40:08" to "Apple", "70:48:0F" to "Apple",
        "78:4F:43" to "Apple", "7C:D1:C3" to "Apple", "80:E6:50" to "Apple", "84:38:35" to "Apple",
        "88:66:5A" to "Apple", "8C:85:90" to "Apple", "90:8D:6C" to "Apple", "98:01:A7" to "Apple",
        "9C:20:7B" to "Apple", "A4:5E:60" to "Apple", "A8:20:66" to "Apple", "AC:BC:32" to "Apple",
        "B0:34:95" to "Apple", "B8:09:8A" to "Apple", "BC:52:B7" to "Apple", "C0:63:94" to "Apple",
        "C4:2C:03" to "Apple", "C8:2A:14" to "Apple", "CC:29:F5" to "Apple", "D0:25:98" to "Apple",
        "D4:61:9D" to "Apple", "DC:A9:04" to "Apple", "E0:AC:CB" to "Apple", "E4:CE:8F" to "Apple",
        "E8:80:2E" to "Apple", "EC:35:86" to "Apple", "F0:18:98" to "Apple", "F4:5C:89" to "Apple",
        "F8:1E:DF" to "Apple", "FC:25:3F" to "Apple",

        // Xiaomi / Redmi / Mijia
        "00:9E:C8" to "Xiaomi", "04:CF:8C" to "Xiaomi", "0C:1D:AF" to "Xiaomi", "10:2A:B3" to "Xiaomi",
        "14:F6:5A" to "Xiaomi", "18:59:36" to "Xiaomi", "20:82:C0" to "Xiaomi", "28:6C:07" to "Xiaomi",
        "34:80:B3" to "Xiaomi", "34:CE:00" to "Xiaomi", "38:A4:ED" to "Xiaomi", "4C:49:E3" to "Xiaomi",
        "50:64:2B" to "Xiaomi", "58:44:98" to "Xiaomi", "64:09:80" to "Xiaomi", "64:B4:73" to "Xiaomi",
        "68:DF:DD" to "Xiaomi", "74:23:44" to "Xiaomi", "74:51:BA" to "Xiaomi", "78:02:F8" to "Xiaomi",
        "78:11:DC" to "Xiaomi", "7C:1D:D9" to "Xiaomi", "8C:BE:BE" to "Xiaomi", "98:FA:E3" to "Xiaomi",
        "9C:99:A0" to "Xiaomi", "A4:50:46" to "Xiaomi", "AC:F7:F3" to "Xiaomi", "B0:E2:35" to "Xiaomi",
        "C4:0B:CB" to "Xiaomi", "C8:58:C0" to "Xiaomi", "D4:97:0B" to "Xiaomi", "E4:AA:EC" to "Xiaomi",
        "F0:B4:29" to "Xiaomi", "F4:8B:32" to "Xiaomi", "F8:A4:5F" to "Xiaomi", "FC:64:BA" to "Xiaomi",

        // Huawei / Honor
        "00:18:82" to "Huawei", "00:1E:10" to "Huawei", "00:25:9E" to "Huawei", "00:46:4B" to "Huawei",
        "00:E0:FC" to "Huawei", "04:02:1F" to "Huawei", "04:BD:70" to "Huawei", "08:7A:4C" to "Huawei",
        "0C:37:DC" to "Huawei", "10:1B:54" to "Huawei", "14:B9:68" to "Huawei", "18:C5:8A" to "Huawei",
        "20:0B:C7" to "Huawei", "24:09:95" to "Huawei", "28:31:52" to "Huawei", "34:6B:D3" to "Huawei",
        "40:4D:8E" to "Huawei", "48:46:FB" to "Huawei", "4C:54:99" to "Huawei", "54:89:98" to "Huawei",
        "5C:B3:95" to "Huawei", "60:DE:44" to "Huawei", "64:A6:51" to "Huawei", "70:72:3C" to "Huawei",
        "78:D7:52" to "Huawei", "80:B6:86" to "Huawei", "88:53:D4" to "Huawei", "8C:34:FD" to "Huawei",
        "9C:28:EF" to "Huawei", "A4:99:47" to "Huawei", "AC:E2:15" to "Huawei", "B4:15:13" to "Huawei",
        "C8:1F:66" to "Huawei", "D0:7A:B5" to "Huawei", "E0:24:7F" to "Huawei", "EC:23:3D" to "Huawei",
        "F4:55:9C" to "Huawei", "F8:01:13" to "Huawei",

        // TP-Link
        "00:27:19" to "TP-Link", "10:FE:ED" to "TP-Link", "14:CC:20" to "TP-Link", "18:A6:F7" to "TP-Link",
        "1C:3B:F3" to "TP-Link", "20:DC:E6" to "TP-Link", "30:B5:C2" to "TP-Link", "34:96:72" to "TP-Link",
        "48:22:54" to "TP-Link", "50:C7:BF" to "TP-Link", "54:C8:0F" to "TP-Link", "5C:E9:31" to "TP-Link",
        "60:E3:27" to "TP-Link", "64:70:02" to "TP-Link", "6C:5A:B0" to "TP-Link", "74:DA:88" to "TP-Link",
        "78:44:76" to "TP-Link", "84:16:F9" to "TP-Link", "90:F6:52" to "TP-Link", "98:DA:C4" to "TP-Link",
        "A0:F3:C1" to "TP-Link", "AC:84:C6" to "TP-Link", "B0:4E:26" to "TP-Link", "B4:B0:24" to "TP-Link",
        "C0:25:E9" to "TP-Link", "C4:E9:84" to "TP-Link", "CC:32:E5" to "TP-Link", "D4:6E:0E" to "TP-Link",
        "DC:FE:18" to "TP-Link", "E4:D3:32" to "TP-Link", "E8:94:F6" to "TP-Link", "EC:08:6B" to "TP-Link",
        "F4:EC:38" to "TP-Link", "F8:1A:67" to "TP-Link",

        // ASUS / Netgear / Tenda / D-Link
        "00:11:D8" to "ASUS", "04:D4:C4" to "ASUS", "10:BF:48" to "ASUS", "14:DD:A9" to "ASUS",
        "1C:87:2C" to "ASUS", "2C:56:DC" to "ASUS", "30:5A:3A" to "ASUS", "38:2C:4A" to "ASUS",
        "40:16:7E" to "ASUS", "50:46:5D" to "ASUS", "60:45:CB" to "ASUS", "70:8B:CD" to "ASUS",
        "AC:9E:17" to "ASUS", "B0:6E:BF" to "ASUS", "D4:5D:64" to "ASUS", "F8:32:E4" to "ASUS",
        "00:09:5B" to "Netgear", "00:14:6C" to "Netgear", "00:1B:2F" to "Netgear", "00:26:F2" to "Netgear",
        "10:DA:43" to "Netgear", "20:4E:7F" to "Netgear", "2C:B0:5D" to "Netgear", "44:94:FC" to "Netgear",
        "6C:B0:CE" to "Netgear", "84:1B:5E" to "Netgear", "9C:3D:CF" to "Netgear", "A0:40:A0" to "Netgear",
        "C0:3F:0E" to "Netgear", "E0:46:9A" to "Netgear",
        "04:95:E6" to "Tenda", "50:0F:F5" to "Tenda", "C8:3A:35" to "Tenda", "CC:2D:21" to "Tenda",
        "00:05:5D" to "D-Link", "00:17:9A" to "D-Link", "14:D6:4D" to "D-Link", "1C:7E:E5" to "D-Link",
        "28:10:7B" to "D-Link", "B8:A3:86" to "D-Link", "F0:7D:68" to "D-Link",

        // Samsung
        "00:12:47" to "Samsung", "00:15:99" to "Samsung", "00:1D:25" to "Samsung", "00:23:39" to "Samsung",
        "08:08:C2" to "Samsung", "10:1D:C0" to "Samsung", "14:49:E0" to "Samsung", "18:3A:2D" to "Samsung",
        "24:4B:81" to "Samsung", "28:98:7B" to "Samsung", "34:23:BA" to "Samsung", "38:01:97" to "Samsung",
        "40:0E:85" to "Samsung", "50:01:BB" to "Samsung", "5C:0A:5B" to "Samsung", "64:77:91" to "Samsung",
        "78:47:1D" to "Samsung", "84:25:DB" to "Samsung", "8C:77:12" to "Samsung", "90:18:7C" to "Samsung",
        "A0:82:1F" to "Samsung", "AC:5F:3E" to "Samsung", "B4:79:A7" to "Samsung", "C0:BD:D1" to "Samsung",
        "CC:07:AB" to "Samsung", "D0:22:BE" to "Samsung", "E4:7C:F9" to "Samsung", "F0:25:B7" to "Samsung",

        // Google / Amazon / Sony / Nintendo
        "00:1A:11" to "Google", "3C:5A:B4" to "Google", "54:60:09" to "Google", "94:EB:2C" to "Google",
        "A4:77:33" to "Google", "D8:6C:63" to "Google", "F4:F5:D8" to "Google",
        "00:FC:8B" to "Amazon", "0C:47:C9" to "Amazon", "18:74:2E" to "Amazon", "34:D2:70" to "Amazon",
        "40:B4:CD" to "Amazon", "44:65:0D" to "Amazon", "68:37:E9" to "Amazon", "74:C2:46" to "Amazon",
        "A0:02:DC" to "Amazon", "B4:7C:9C" to "Amazon", "F0:27:2D" to "Amazon",
        "00:04:1F" to "Sony", "00:13:A9" to "Sony", "00:1D:0D" to "Sony", "04:5D:4B" to "Sony",
        "10:4F:A8" to "Sony", "28:0D:FC" to "Sony", "70:9E:29" to "Sony", "F8:D0:AC" to "Sony",
        "00:09:BF" to "Nintendo", "00:17:AB" to "Nintendo", "00:1F:32" to "Nintendo", "34:AF:2C" to "Nintendo",
        "40:F4:07" to "Nintendo", "7C:BB:8A" to "Nintendo", "98:B6:E9" to "Nintendo", "E0:0C:7F" to "Nintendo",

        // PC / Chipsets / NAS / IoT
        "00:0C:29" to "VMware", "00:50:56" to "VMware", "08:00:27" to "VirtualBox",
        "00:15:5D" to "Microsoft", "28:18:78" to "Microsoft", "7C:1E:52" to "Microsoft",
        "00:1B:21" to "Intel", "00:1E:64" to "Intel", "0C:54:A5" to "Intel", "18:3D:A2" to "Intel",
        "34:13:E8" to "Intel", "48:51:B7" to "Intel", "5C:51:4F" to "Intel", "64:80:99" to "Intel",
        "7C:B2:7D" to "Intel", "80:86:F2" to "Intel", "8C:8D:28" to "Intel", "94:65:9C" to "Intel",
        "A0:36:9F" to "Intel", "AC:7B:A1" to "Intel", "B4:B6:76" to "Intel", "D4:3D:7E" to "Intel",
        "00:E0:4C" to "Realtek", "00:E0:4D" to "Realtek", "52:54:00" to "QEMU/KVM",
        "00:11:32" to "Synology", "00:11:32" to "Synology", "90:09:D0" to "Synology",
        "00:08:9B" to "QNAP", "24:5E:BE" to "QNAP",
        "B8:27:EB" to "Raspberry Pi", "DC:A6:32" to "Raspberry Pi", "E4:5F:01" to "Raspberry Pi",
        "2C:CF:67" to "Raspberry Pi",
        "18:FE:34" to "Espressif (ESP)", "24:0A:C4" to "Espressif (ESP)", "24:6F:28" to "Espressif (ESP)",
        "30:AE:A4" to "Espressif (ESP)", "3C:71:BF" to "Espressif (ESP)", "84:0D:8E" to "Espressif (ESP)",
        "A4:CF:12" to "Espressif (ESP)", "CC:50:E3" to "Espressif (ESP)", "EC:FA:BC" to "Espressif (ESP)",

        // Printers / PC OEMs
        "00:10:83" to "HP", "00:14:38" to "HP", "00:1B:78" to "HP", "18:A9:05" to "HP",
        "3C:D9:2B" to "HP", "70:5A:0F" to "HP", "A4:5D:36" to "HP", "FC:15:B4" to "HP",
        "00:1E:8F" to "Canon", "18:0C:AC" to "Canon", "F4:81:39" to "Canon",
        "00:00:48" to "Epson", "00:26:AB" to "Epson", "44:D2:44" to "Epson", "AC:18:26" to "Epson",
        "00:14:22" to "Dell", "18:03:73" to "Dell", "18:FB:7B" to "Dell", "F8:B1:56" to "Dell",
        "00:1A:6B" to "Lenovo", "00:21:CC" to "Lenovo", "28:D2:44" to "Lenovo", "54:EE:75" to "Lenovo",
        "00:1C:BF" to "Broadcom"
    )

    fun lookupVendor(mac: String?): String? {
        if (mac.isNullOrBlank()) return null
        val normalized = mac.uppercase().replace("-", ":")
        if (normalized == "00:00:00:00:00:00" || normalized.length < 8) return null
        val prefix = normalized.substring(0, 8)
        ouiMap[prefix]?.let { return it }

        // Check locally administered bit (common for Android/iOS randomized Wi-Fi MACs)
        val firstByte = prefix.substring(0, 2).toIntOrNull(16)
        if (firstByte != null && (firstByte and 0x02) != 0) {
            return "随机 MAC (隐私模式)"
        }
        return null
    }

    fun inferDeviceType(
        isGateway: Boolean,
        vendor: String?,
        hostname: String?,
        mdnsName: String?,
        openPorts: List<Int>,
        services: List<String>
    ): DeviceType {
        if (isGateway) return DeviceType.ROUTER

        val text = listOfNotNull(vendor, hostname, mdnsName, services.joinToString(" "))
            .joinToString(" ")
            .lowercase()

        return when {
            listOf("router", "gateway", "openwrt", "asus", "tp-link", "netgear", "tenda", "d-link", "miwifi", "ubnt")
                .any { it in text } -> DeviceType.ROUTER
            listOf("synology", "qnap", "nas", "diskstation", "truenas", "fnos")
                .any { it in text } || 5000 in openPorts && 445 in openPorts -> DeviceType.NAS
            listOf("printer", "epson", "canon", "brother", "laserjet", "deskjet", "_ipp")
                .any { it in text } || 9100 in openPorts || 631 in openPorts -> DeviceType.PRINTER
            listOf("appletv", "tv", "bravia", "chromecast", "googlecast", "roku", "firetv", "mitv", "_airplay")
                .any { it in text } -> DeviceType.TV
            listOf("iphone", "ipad", "android", "pixel", "galaxy", "xiaomi", "redmi", "huawei", "honor", "oppo", "vivo", "oneplus", "随机 mac")
                .any { it in text } || 62078 in openPorts -> DeviceType.PHONE
            listOf("macbook", "imac", "desktop", "laptop", "windows", "pc", "ubuntu", "linux", "intel", "dell", "lenovo", "vmware", "virtualbox", "qemu")
                .any { it in text } || 3389 in openPorts || 445 in openPorts || 5900 in openPorts || 22 in openPorts -> DeviceType.COMPUTER
            listOf("espressif", "esp", "tuya", "aqara", "mijia", "yeelight", "sonoff", "camera", "rtsp", "raspberry")
                .any { it in text } || 554 in openPorts -> DeviceType.IOT
            else -> DeviceType.UNKNOWN
        }
    }
}
