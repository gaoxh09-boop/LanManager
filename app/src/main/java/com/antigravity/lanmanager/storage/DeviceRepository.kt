package com.antigravity.lanmanager.storage

import android.content.Context
import com.antigravity.lanmanager.model.DeviceType
import com.antigravity.lanmanager.model.LanDevice
import com.antigravity.lanmanager.model.OpenPort
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight local persistence using SharedPreferences + JSON.
 * Preserves user aliases, notes, custom types, open ports, and last-seen history across scans.
 */
class DeviceRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadDevices(): List<LanDevice> {
        val raw = prefs.getString(KEY_DEVICES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val ports = buildList {
                        val pArr = obj.optJSONArray("openPorts")
                        if (pArr != null) {
                            for (j in 0 until pArr.length()) {
                                val pObj = pArr.getJSONObject(j)
                                add(
                                    OpenPort(
                                        port = pObj.getInt("port"),
                                        service = pObj.optString("service", "TCP"),
                                        description = pObj.optString("description", "")
                                    )
                                )
                            }
                        }
                    }
                    val services = buildList {
                        val sArr = obj.optJSONArray("services")
                        if (sArr != null) {
                            for (j in 0 until sArr.length()) {
                                add(sArr.getString(j))
                            }
                        }
                    }
                    val typeName = obj.optString("type", DeviceType.UNKNOWN.name)
                    val type = runCatching { DeviceType.valueOf(typeName) }.getOrDefault(DeviceType.UNKNOWN)
                    add(
                        LanDevice(
                            ip = obj.getString("ip"),
                            mac = obj.optString("mac").ifBlank { null },
                            hostname = obj.optString("hostname").ifBlank { null },
                            mdnsName = obj.optString("mdnsName").ifBlank { null },
                            vendor = obj.optString("vendor").ifBlank { null },
                            alias = obj.optString("alias").ifBlank { null },
                            note = obj.optString("note").ifBlank { null },
                            type = type,
                            isOnline = obj.optBoolean("isOnline", false),
                            isSelf = obj.optBoolean("isSelf", false),
                            isGateway = obj.optBoolean("isGateway", false),
                            latencyMs = if (obj.has("latencyMs") && !obj.isNull("latencyMs")) obj.getInt("latencyMs") else null,
                            openPorts = ports,
                            services = services,
                            firstSeenMs = obj.optLong("firstSeenMs", System.currentTimeMillis()),
                            lastSeenMs = obj.optLong("lastSeenMs", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedBy { it.ipSortKey }
        }.getOrDefault(emptyList())
    }

    fun saveDevices(devices: List<LanDevice>) {
        val array = JSONArray()
        devices.forEach { d ->
            val obj = JSONObject().apply {
                put("ip", d.ip)
                put("mac", d.mac ?: "")
                put("hostname", d.hostname ?: "")
                put("mdnsName", d.mdnsName ?: "")
                put("vendor", d.vendor ?: "")
                put("alias", d.alias ?: "")
                put("note", d.note ?: "")
                put("type", d.type.name)
                put("isOnline", d.isOnline)
                put("isSelf", d.isSelf)
                put("isGateway", d.isGateway)
                if (d.latencyMs != null) put("latencyMs", d.latencyMs)
                put("firstSeenMs", d.firstSeenMs)
                put("lastSeenMs", d.lastSeenMs)
                put("openPorts", JSONArray().apply {
                    d.openPorts.forEach { p ->
                        put(JSONObject().apply {
                            put("port", p.port)
                            put("service", p.service)
                            put("description", p.description)
                        })
                    }
                })
                put("services", JSONArray().apply {
                    d.services.forEach { put(it) }
                })
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_DEVICES, array.toString()).apply()
    }

    fun clearAll() {
        prefs.edit().remove(KEY_DEVICES).apply()
    }

    companion object {
        private const val PREFS_NAME = "lan_manager_prefs"
        private const val KEY_DEVICES = "saved_devices_v1"
    }
}
