package com.parkingfinder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

/**
 * 블루투스 연결 해제 시에만 실행되는 짧은 포그라운드 서비스입니다.
 * - 평소에는 실행되지 않으므로 배터리를 쓰지 않습니다.
 * - 위치는 절전형(BALANCED) 정확도로 한 번만 요청하고 바로 종료합니다.
 * - 마지막으로 알려진 위치가 5분 이내 것이면 그것을 사용합니다.
 */
class ParkingService : Service() {

    companion object {
        const val EXTRA_DEVICE_NAME = "device_name"
        private const val CHANNEL_ID = "parking_channel"
        private const val NOTIFICATION_ID = 1
        private const val TIMEOUT_MS = 15_000L
        private const val LAST_LOCATION_MAX_AGE_MS = 5 * 60 * 1000L
    }

    private lateinit var fused: FusedLocationProviderClient
    private val handler = Handler(Looper.getMainLooper())
    private var finished = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification("주차 위치를 확인하고 있어요…"))
        val deviceName = intent?.getStringExtra(EXTRA_DEVICE_NAME)
        handler.postDelayed({ finish("위치를 찾지 못했어요") }, TIMEOUT_MS)
        fetchAndSave(deviceName)
        return START_NOT_STICKY
    }

    private fun fetchAndSave(deviceName: String?) {
        try {
            fused.lastLocation
                .addOnSuccessListener { location ->
                    if (location != null &&
                        System.currentTimeMillis() - location.time < LAST_LOCATION_MAX_AGE_MS
                    ) {
                        save(location, deviceName)
                    } else {
                        requestFreshLocation(deviceName)
                    }
                }
                .addOnFailureListener { requestFreshLocation(deviceName) }
        } catch (e: SecurityException) {
            finish("위치 권한이 없어요")
        }
    }

    private fun requestFreshLocation(deviceName: String?) {
        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 10_000L)
            .setMaxUpdates(1)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                fused.removeLocationUpdates(this)
                val location = result.lastLocation
                if (location != null) save(location, deviceName)
                else finish("위치를 찾지 못했어요")
            }
        }
        try {
            fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            finish("위치 권한이 없어요")
        }
    }

    private fun save(location: Location, deviceName: String?) {
        if (finished) return
        ParkingStore(this).saveSpot(location.latitude, location.longitude, deviceName)
        finish("주차 위치를 저장했어요")
    }

    private fun finish(message: String) {
        if (finished) return
        finished = true
        handler.removeCallbacksAndMessages(null)
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(message))
        stopSelf()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "주차 위치 저장",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "주차 위치를 저장했을 때 알려줍니다" }
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("주차 위치")
            .setContentText(text)
            .setOngoing(false)
            .build()
    }
}
