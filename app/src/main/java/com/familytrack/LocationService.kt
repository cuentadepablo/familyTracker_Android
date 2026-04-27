package com.familytrack

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class LocationService : Service() {
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private val timestampFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var offlineQueue: OfflineQueue
    private var locationJob: Job? = null

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        offlineQueue = OfflineQueue(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (locationJob?.isActive != true) {
            locationJob = serviceScope.launch {
                val sender = LocationSender()

                while (isActive) {
                    runCatching {
                        val location = fusedLocationClient.lastLocation.await()
                        if (location != null) {
                            val payload = LocationPayload(
                                user_id = Config.USER_ID,
                                email = Config.USER_EMAIL,
                                latitude = location.latitude,
                                longitude = location.longitude,
                                accuracy_m = location.accuracy.toInt(),
                                timestamp = timestampFormat.format(Date())
                            )
                            val success = sender.send(payload, offlineQueue)

                            sendLocationUpdateBroadcast(
                                latitude = location.latitude,
                                longitude = location.longitude,
                                success = success
                            )
                        }
                    }

                    delay(Config.INTERVAL_MS)
                }
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        locationJob?.cancel()
        serviceJob.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        )
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentText(getString(R.string.notification_text))
            .setOngoing(true)
            .build()

    private fun sendLocationUpdateBroadcast(
        latitude: Double,
        longitude: Double,
        success: Boolean
    ) {
        val intent = Intent(ACTION_LOCATION_UPDATE)
            .setPackage(packageName)
            .putExtra(EXTRA_LATITUDE, latitude)
            .putExtra(EXTRA_LONGITUDE, longitude)
            .putExtra(EXTRA_SUCCESS, success)

        sendBroadcast(intent)
    }

    companion object {
        private const val CHANNEL_ID = "location_channel"
        private const val CHANNEL_NAME = "Location"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_LOCATION_UPDATE = "com.familytrack.LOCATION_UPDATE"
        private const val EXTRA_LATITUDE = "latitude"
        private const val EXTRA_LONGITUDE = "longitude"
        private const val EXTRA_SUCCESS = "success"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, LocationService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LocationService::class.java))
        }
    }
}
