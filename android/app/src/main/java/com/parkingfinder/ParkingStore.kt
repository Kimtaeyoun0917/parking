package com.parkingfinder

import android.content.Context

/**
 * 주차 위치와 차량 블루투스 선택을 저장합니다.
 * 위치는 기기 안에만 저장되며 서버로 전송되지 않습니다.
 */
class ParkingStore(context: Context) {

    private val prefs = context.getSharedPreferences("parking", Context.MODE_PRIVATE)

    data class Spot(
        val lat: Double,
        val lng: Double,
        val timeMillis: Long,
        val deviceName: String?
    )

    fun saveSpot(lat: Double, lng: Double, deviceName: String?) {
        prefs.edit()
            .putString(KEY_LAT, lat.toString())
            .putString(KEY_LNG, lng.toString())
            .putLong(KEY_TIME, System.currentTimeMillis())
            .putString(KEY_SPOT_DEVICE, deviceName)
            .apply()
    }

    fun loadSpot(): Spot? {
        val lat = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
        val lng = prefs.getString(KEY_LNG, null)?.toDoubleOrNull() ?: return null
        val time = prefs.getLong(KEY_TIME, 0L)
        if (time == 0L) return null
        return Spot(lat, lng, time, prefs.getString(KEY_SPOT_DEVICE, null))
    }

    fun saveDevice(address: String, name: String?) {
        prefs.edit()
            .putString(KEY_DEVICE_ADDRESS, address)
            .putString(KEY_DEVICE_NAME, name)
            .apply()
    }

    fun clearDevice() {
        prefs.edit()
            .remove(KEY_DEVICE_ADDRESS)
            .remove(KEY_DEVICE_NAME)
            .apply()
    }

    fun loadDeviceAddress(): String? = prefs.getString(KEY_DEVICE_ADDRESS, null)

    fun loadDeviceName(): String? = prefs.getString(KEY_DEVICE_NAME, null)

    fun setAutoSaveEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SAVE, enabled).apply()
    }

    fun isAutoSaveEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_SAVE, true)

    companion object {
        private const val KEY_LAT = "lat"
        private const val KEY_LNG = "lng"
        private const val KEY_TIME = "time"
        private const val KEY_SPOT_DEVICE = "spot_device"
        private const val KEY_DEVICE_ADDRESS = "device_address"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_AUTO_SAVE = "auto_save"
    }
}
