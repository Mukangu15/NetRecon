package com.example.network

import com.example.model.DeviceCategory

object OuiVendorLookup {

    private val ouiMap = mapOf(
        // Apple
        "00:03:93" to "Apple", "00:17:F2" to "Apple", "00:1B:63" to "Apple",
        "00:1E:C2" to "Apple", "00:25:00" to "Apple", "00:26:BB" to "Apple",
        "14:10:9F" to "Apple", "20:C9:D0" to "Apple", "28:CF:E9" to "Apple",
        "3C:15:C2" to "Apple", "40:B3:95" to "Apple", "48:E9:F1" to "Apple",
        "58:55:CA" to "Apple", "60:F8:1D" to "Apple", "6C:40:08" to "Apple",
        "70:56:81" to "Apple", "7C:D1:C3" to "Apple", "84:38:35" to "Apple",
        "8C:85:90" to "Apple", "98:01:A7" to "Apple", "A4:5E:60" to "Apple",
        "AC:BC:32" to "Apple", "B8:E8:56" to "Apple", "C8:2A:14" to "Apple",
        "D0:03:4B" to "Apple", "DC:2B:2A" to "Apple", "E0:AC:CB" to "Apple",
        "F0:18:98" to "Apple", "F4:5C:89" to "Apple",
        // Samsung
        "00:12:47" to "Samsung", "00:15:B9" to "Samsung", "00:1D:25" to "Samsung",
        "00:24:54" to "Samsung", "10:1D:C0" to "Samsung", "18:3A:2D" to "Samsung",
        "24:4B:81" to "Samsung", "34:23:BA" to "Samsung", "40:4E:36" to "Samsung",
        "50:CC:F8" to "Samsung", "5C:0A:5B" to "Samsung", "68:EB:AE" to "Samsung",
        "78:47:1D" to "Samsung", "84:25:DB" to "Samsung", "94:35:0A" to "Samsung",
        "A0:CC:2B" to "Samsung", "B4:79:A7" to "Samsung", "C0:BD:D1" to "Samsung",
        "CC:07:AB" to "Samsung", "D0:22:BE" to "Samsung", "E4:7C:F9" to "Samsung",
        "F4:09:D8" to "Samsung",
        // Google
        "3C:5A:B4" to "Google", "54:60:09" to "Google", "94:EB:2C" to "Google",
        "A4:77:33" to "Google", "D8:6C:63" to "Google", "F4:F5:D8" to "Google",
        "F4:F5:E8" to "Google", "1C:F2:9A" to "Google", "48:D6:D5" to "Google",
        // Xiaomi
        "04:CF:8C" to "Xiaomi", "14:F6:5A" to "Xiaomi", "28:6C:07" to "Xiaomi",
        "34:CE:00" to "Xiaomi", "50:64:2B" to "Xiaomi", "64:09:80" to "Xiaomi",
        "78:11:DC" to "Xiaomi", "8C:BE:BE" to "Xiaomi", "98:FA:E3" to "Xiaomi",
        "AC:C1:EE" to "Xiaomi", "D4:97:0B" to "Xiaomi", "F8:A4:5F" to "Xiaomi",
        // Freebox / Sagemcom / Orange / Routers
        "00:07:CB" to "Freebox", "14:0C:76" to "Freebox", "24:95:04" to "Freebox",
        "34:27:92" to "Freebox", "68:A3:78" to "Freebox", "8C:97:EA" to "Freebox",
        "E4:9E:12" to "Freebox",
        "00:1E:74" to "Sagemcom", "18:62:2C" to "Sagemcom", "30:7C:B2" to "Sagemcom",
        "44:D4:54" to "Sagemcom", "5C:DC:96" to "Sagemcom", "7C:B7:33" to "Sagemcom",
        "98:1E:19" to "Sagemcom", "A0:1B:29" to "Sagemcom", "CC:2D:1B" to "Sagemcom",
        "E8:BE:81" to "Sagemcom",
        "00:1D:AA" to "TP-Link", "14:CC:20" to "TP-Link", "1C:3B:F3" to "TP-Link",
        "50:C7:BF" to "TP-Link", "60:E3:27" to "TP-Link", "84:16:F9" to "TP-Link",
        "98:DA:C4" to "TP-Link", "AC:84:C6" to "TP-Link", "B0:BE:76" to "TP-Link",
        "C0:06:C3" to "TP-Link", "D8:0D:17" to "TP-Link", "EC:08:6B" to "TP-Link",
        "00:1E:58" to "D-Link", "1C:7E:E5" to "D-Link", "28:10:7B" to "D-Link",
        "00:1F:33" to "Netgear", "20:E5:2A" to "Netgear", "28:C6:8E" to "Netgear",
        "44:94:FC" to "Netgear", "6C:B0:CE" to "Netgear", "A0:40:A0" to "Netgear",
        "00:1A:92" to "Asus", "04:D4:C4" to "Asus", "1C:87:2C" to "Asus",
        "2C:FD:A1" to "Asus", "38:D5:47" to "Asus", "50:46:5D" to "Asus",
        "B0:6E:BF" to "Asus", "F8:32:E4" to "Asus",
        "04:18:D6" to "Ubiquiti", "18:E8:29" to "Ubiquiti", "24:A4:3C" to "Ubiquiti",
        "44:D9:E7" to "Ubiquiti", "74:83:C2" to "Ubiquiti", "80:2A:A8" to "Ubiquiti",
        "B4:FB:E4" to "Ubiquiti", "DC:9F:DB" to "Ubiquiti", "F0:9F:C2" to "Ubiquiti",
        // Raspberry Pi / Espressif / IoT
        "B8:27:EB" to "Raspberry Pi", "DC:A6:32" to "Raspberry Pi", "E4:5F:01" to "Raspberry Pi",
        "2C:CF:67" to "Raspberry Pi", "D8:3A:DD" to "Raspberry Pi",
        "18:FE:34" to "Espressif IoT", "24:0A:C4" to "Espressif IoT", "30:AE:A4" to "Espressif IoT",
        "3C:71:BF" to "Espressif IoT", "4C:11:AE" to "Espressif IoT", "84:CC:A8" to "Espressif IoT",
        "A4:CF:12" to "Espressif IoT", "BC:DD:C2" to "Espressif IoT", "CC:50:E3" to "Espressif IoT",
        "EC:FA:BC" to "Espressif IoT",
        // Sony / LG / Sonos / Amazon / Synology / Intel
        "00:13:A9" to "Sony", "04:5D:4B" to "Sony", "28:0D:FC" to "Sony",
        "78:C8:81" to "Sony", "AC:9B:0A" to "Sony", "FC:0F:E6" to "Sony",
        "00:E0:91" to "LG", "10:68:3F" to "LG", "34:4D:F7" to "LG",
        "64:99:5D" to "LG", "A8:23:FE" to "LG", "CC:2D:8C" to "LG",
        "00:0E:58" to "Sonos", "5C:AA:FD" to "Sonos", "78:28:CA" to "Sonos",
        "94:9F:3E" to "Sonos", "B8:E9:37" to "Sonos",
        "00:11:32" to "Synology", "90:09:D0" to "Synology",
        "0C:47:C9" to "Amazon", "34:D2:70" to "Amazon", "44:65:0D" to "Amazon",
        "68:54:FD" to "Amazon", "74:C2:46" to "Amazon", "A0:02:DC" to "Amazon",
        "F0:27:2D" to "Amazon",
        "00:1B:21" to "Intel", "3C:A9:F4" to "Intel", "48:51:B7" to "Intel",
        "60:57:18" to "Intel", "8C:EC:4B" to "Intel", "A4:4C:C8" to "Intel",
        "D8:FC:93" to "Intel", "F4:8C:50" to "Intel",
        // Huawei
        "00:1E:10" to "Huawei", "04:F9:38" to "Huawei", "24:09:95" to "Huawei",
        "48:46:FB" to "Huawei", "70:72:3C" to "Huawei", "AC:E2:15" to "Huawei",
        "E0:24:7F" to "Huawei",
        // Virtualization / Emulator
        "02:15:B2" to "Android Virtual", "52:54:00" to "QEMU/KVM",
        "08:00:27" to "VirtualBox", "00:0C:29" to "VMware",
    )

    fun lookupVendor(macAddress: String?): String? {
        if (macAddress.isNullOrBlank()) return null
        val normalized = macAddress.uppercase().trim()
        if (normalized.length < 8) return null
        val prefix = normalized.substring(0, 8)
        ouiMap[prefix]?.let { return it }

        // Check locally administered bit (bit 1 of first octet) -> Randomized MAC (modern phones)
        val firstByte = normalized.substring(0, 2).toIntOrNull(16)
        if (firstByte != null && (firstByte and 0x02) != 0) {
            return "MAC aléatoire (Privée)"
        }
        return null
    }

    fun inferCategory(
        isGateway: Boolean,
        name: String?,
        vendor: String?,
        openPorts: List<Int>,
        mdnsServices: Set<String>,
    ): DeviceCategory {
        if (isGateway) return DeviceCategory.ROUTER

        val combined = listOfNotNull(name, vendor, mdnsServices.joinToString(" "))
            .joinToString(" ")
            .lowercase()

        return when {
            combined.contains("printer") || combined.contains("laserjet") ||
                combined.contains("epson") || combined.contains("canon") ||
                combined.contains("brother") || combined.contains("_ipp") ||
                openPorts.contains(9100) || openPorts.contains(631) -> DeviceCategory.PRINTER

            combined.contains("chromecast") || combined.contains("googlecast") ||
                combined.contains("bravia") || combined.contains("tv") ||
                combined.contains("appletv") || combined.contains("sonos") ||
                combined.contains("playstation") || combined.contains("xbox") ||
                combined.contains("shield") || combined.contains("_airplay") ||
                openPorts.contains(8008) || openPorts.contains(8009) -> DeviceCategory.TV_MEDIA

            combined.contains("iphone") || combined.contains("ipad") ||
                combined.contains("android") || combined.contains("galaxy") ||
                combined.contains("pixel") || combined.contains("xiaomi") ||
                combined.contains("redmi") || combined.contains("oneplus") ||
                openPorts.contains(62078) || openPorts.contains(5555) -> DeviceCategory.PHONE

            combined.contains("macbook") || combined.contains("imac") ||
                combined.contains("desktop") || combined.contains("laptop") ||
                combined.contains("pc") || combined.contains("ubuntu") ||
                combined.contains("synology") || combined.contains("nas") ||
                combined.contains("server") || combined.contains("workstation") ||
                openPorts.contains(22) || openPorts.contains(445) ||
                openPorts.contains(3389) || openPorts.contains(548) -> DeviceCategory.COMPUTER

            combined.contains("espressif") || combined.contains("esp") ||
                combined.contains("hue") || combined.contains("shelly") ||
                combined.contains("tuya") || combined.contains("echo") ||
                combined.contains("alexa") || combined.contains("nest") ||
                combined.contains("raspberry") || combined.contains("_hap") ||
                openPorts.contains(1883) -> DeviceCategory.IOT

            combined.contains("freebox") || combined.contains("livebox") ||
                combined.contains("bbox") || combined.contains("router") ||
                combined.contains("sagemcom") || combined.contains("ubiquiti") -> DeviceCategory.ROUTER

            else -> DeviceCategory.UNKNOWN
        }
    }
}
