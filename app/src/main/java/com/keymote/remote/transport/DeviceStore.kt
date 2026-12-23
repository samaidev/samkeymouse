package com.keymote.remote.transport

import android.content.Context
import com.keymote.remote.model.AppSettings
import com.keymote.remote.model.DeviceTarget
import com.keymote.remote.model.DeviceType
import com.keymote.remote.model.TransportKind
import org.json.JSONArray
import org.json.JSONObject

/** 本地持久化：设置 + 已配对设备列表。 */
class DeviceStore(context: Context) {

    private val prefs = context.getSharedPreferences("keymote", Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        return AppSettings(
            deviceType = if (prefs.getString(KEY_DEVICE_TYPE, "WIN") == "MAC") DeviceType.MAC else DeviceType.WINDOWS_LINUX,
            layout = prefs.getString(KEY_LAYOUT, "U.S") ?: "U.S.",
            pointerSpeed = prefs.getFloat(KEY_POINTER_SPEED, 1.6f),
            scrollSpeed = prefs.getFloat(KEY_SCROLL_SPEED, 1.0f),
            invertScroll = prefs.getBoolean(KEY_INVERT_SCROLL, false),
            airMouseSpeed = prefs.getFloat(KEY_AIR_SPEED, 1.0f),
            airMouseEnabled = prefs.getBoolean(KEY_AIR_ENABLED, false),
            volumeButtonsMapToDevice = prefs.getBoolean(KEY_VOL_BTN, true)
        )
    }

    fun saveSettings(s: AppSettings) {
        prefs.edit()
            .putString(KEY_DEVICE_TYPE, if (s.deviceType == DeviceType.MAC) "MAC" else "WIN")
            .putString(KEY_LAYOUT, s.layout)
            .putFloat(KEY_POINTER_SPEED, s.pointerSpeed)
            .putFloat(KEY_SCROLL_SPEED, s.scrollSpeed)
            .putBoolean(KEY_INVERT_SCROLL, s.invertScroll)
            .putFloat(KEY_AIR_SPEED, s.airMouseSpeed)
            .putBoolean(KEY_AIR_ENABLED, s.airMouseEnabled)
            .putBoolean(KEY_VOL_BTN, s.volumeButtonsMapToDevice)
            .apply()
    }

    fun loadPaired(): List<DeviceTarget> {
        val raw = prefs.getString(KEY_PAIRED, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DeviceTarget(
                    name = o.getString("name"),
                    address = o.getString("address"),
                    kind = if (o.getString("kind") == "BT") TransportKind.BT else TransportKind.WIFI,
                    lastUsed = o.optLong("lastUsed", 0L)
                )
            }.sortedByDescending { it.lastUsed }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun upsertPaired(target: DeviceTarget) {
        val list = loadPaired().filterNot { it.address == target.address }.toMutableList()
        list.add(target)
        savePaired(list)
    }

    fun removePaired(address: String) {
        savePaired(loadPaired().filterNot { it.address == address })
    }

    private fun savePaired(list: List<DeviceTarget>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("name", t.name)
                put("address", t.address)
                put("kind", if (t.kind == TransportKind.BT) "BT" else "WIFI")
                put("lastUsed", t.lastUsed)
            })
        }
        prefs.edit().putString(KEY_PAIRED, arr.toString()).apply()
    }

    companion object {
        private const val KEY_DEVICE_TYPE = "device_type"
        private const val KEY_LAYOUT = "layout"
        private const val KEY_POINTER_SPEED = "pointer_speed"
        private const val KEY_SCROLL_SPEED = "scroll_speed"
        private const val KEY_INVERT_SCROLL = "invert_scroll"
        private const val KEY_AIR_SPEED = "air_speed"
        private const val KEY_AIR_ENABLED = "air_enabled"
        private const val KEY_VOL_BTN = "vol_btn"
        private const val KEY_PAIRED = "paired"
    }
}
