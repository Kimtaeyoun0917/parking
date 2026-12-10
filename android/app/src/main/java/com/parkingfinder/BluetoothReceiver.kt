package com.parkingfinder

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * 차량 블루투스 연결 해제를 감지합니다.
 * 앱이 닫혀 있거나 화면이 꺼져 있어도 시스템이 이 리시버를 깨웁니다.
 * 선택한 차량 기기가 아니면 무시합니다.
 */
class BluetoothReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothDevice.ACTION_ACL_DISCONNECTED) return

        val store = ParkingStore(context)
        if (!store.isAutoSaveEnabled()) return

        val selectedAddress = store.loadDeviceAddress() ?: return
        val device = extractDevice(intent) ?: return
        if (device.address != selectedAddress) return

        val serviceIntent = Intent(context, ParkingService::class.java)
            .putExtra(ParkingService.EXTRA_DEVICE_NAME, store.loadDeviceName())
        ContextCompat.startForegroundService(context, serviceIntent)
    }

    private fun extractDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }
}
