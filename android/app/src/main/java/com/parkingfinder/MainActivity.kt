package com.parkingfinder

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/**
 * 설정 화면: 차량 블루투스 선택, 자동 저장 켜기/끄기,
 * 배터리 최적화 예외 설정, 마지막 주차 위치 확인.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var store: ParkingStore
    private lateinit var deviceText: TextView
    private lateinit var lastSpotText: TextView
    private lateinit var autoSaveSwitch: Switch

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { updateUi() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = ParkingStore(this)

        deviceText = findViewById(R.id.deviceText)
        lastSpotText = findViewById(R.id.lastSpotText)
        autoSaveSwitch = findViewById(R.id.autoSaveSwitch)

        findViewById<Button>(R.id.selectDeviceButton).setOnClickListener { showDevicePicker() }
        findViewById<Button>(R.id.clearDeviceButton).setOnClickListener {
            store.clearDevice()
            updateUi()
            Toast.makeText(this, "선택한 기기를 해제했어요", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.batteryButton).setOnClickListener { requestBatteryExemption() }
        findViewById<Button>(R.id.openMapButton).setOnClickListener { openMap() }
        findViewById<Button>(R.id.saveNowButton).setOnClickListener {
            // 수동 저장: 현재 위치로 즉시 저장 (서비스 재사용)
            val intent = Intent(this, ParkingService::class.java)
            ContextCompat.startForegroundService(this, intent)
            Toast.makeText(this, "현재 위치를 저장하고 있어요", Toast.LENGTH_SHORT).show()
        }

        autoSaveSwitch.setOnCheckedChangeListener { _, isChecked ->
            store.setAutoSaveEnabled(isChecked)
            setReceiverEnabled(isChecked)
        }

        requestPermissionsIfNeeded()
        updateUi()
    }

    override fun onResume() {
        super.onResume()
        updateUi()
    }

    private fun requestPermissionsIfNeeded() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }

    private fun showDevicePicker() {
        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = bluetoothManager.adapter
        if (adapter == null || !adapter.isEnabled) {
            Toast.makeText(this, "블루투스를 먼저 켜 주세요", Toast.LENGTH_SHORT).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, "블루투스 권한이 필요해요", Toast.LENGTH_SHORT).show()
            requestPermissionsIfNeeded()
            return
        }
        val devices = adapter.bondedDevices.toList()
        if (devices.isEmpty()) {
            Toast.makeText(this, "페어링된 블루투스 기기가 없어요. 차량과 먼저 페어링해 주세요", Toast.LENGTH_LONG).show()
            return
        }
        val names = devices.map { it.name ?: it.address }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("차량 블루투스 선택")
            .setItems(names) { _, which ->
                val device = devices[which]
                store.saveDevice(device.address, device.name)
                updateUi()
                Toast.makeText(this, "${device.name ?: device.address} 기기를 선택했어요", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    /**
     * 배터리 최적화 예외: 시스템이 백그라운드 작업을 종료하지 않도록 요청합니다.
     * 사용자가 직접 허용해야 하며, 거부해도 앱은 동작하지만 시스템이 종료할 수 있습니다.
     */
    private fun requestBatteryExemption() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (powerManager.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "이미 배터리 최적화 예외가 설정돼 있어요", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } catch (e: Exception) {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun setReceiverEnabled(enabled: Boolean) {
        val component = ComponentName(this, BluetoothReceiver::class.java)
        packageManager.setComponentEnabledSetting(
            component,
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }

    private fun openMap() {
        val spot = store.loadSpot()
        if (spot == null) {
            Toast.makeText(this, "저장된 주차 위치가 없어요", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = Uri.parse("geo:${spot.lat},${spot.lng}?q=${spot.lat},${spot.lng}")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        if (intent.resolveActivity(packageManager) != null) startActivity(intent)
    }

    private fun updateUi() {
        val address = store.loadDeviceAddress()
        val name = store.loadDeviceName()
        deviceText.text = if (address != null) {
            "선택된 기기: ${name ?: address}"
        } else {
            "선택된 기기: 없음"
        }
        autoSaveSwitch.isChecked = store.isAutoSaveEnabled()

        val spot = store.loadSpot()
        lastSpotText.text = if (spot != null) {
            val time = java.text.SimpleDateFormat(
                "yyyy년 M월 d일 a h시 m분", java.util.Locale.KOREAN
            ).format(java.util.Date(spot.timeMillis))
            "마지막 주차: ${spot.lat}, ${spot.lng}\n$time"
        } else {
            "아직 저장된 주차 위치가 없어요"
        }
    }
}
