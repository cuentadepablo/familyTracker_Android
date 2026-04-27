package com.familytrack

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.familytrack.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private var isTracking = false

    private val locationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_LOCATION_UPDATE) return

            val lat = intent.getDoubleExtra(EXTRA_LATITUDE, 0.0)
            val lon = intent.getDoubleExtra(EXTRA_LONGITUDE, 0.0)
            val success = intent.getBooleanExtra(EXTRA_SUCCESS, false)

            binding.tvLocation.text = "Lat: %.6f, Lon: %.6f".format(lat, lon)
            binding.tvStatus.text = if (success) {
                "Enviado OK"
            } else {
                "En cola (sin conexión)"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnToggle.setOnClickListener {
            if (isTracking) {
                stopTracking()
            } else if (hasLocationPermissions()) {
                startTracking()
            } else {
                ActivityCompat.requestPermissions(
                    this,
                    REQUIRED_PERMISSIONS,
                    REQUEST_LOCATION_PERMISSIONS
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ContextCompat.registerReceiver(
            this,
            locationReceiver,
            IntentFilter(ACTION_LOCATION_UPDATE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onPause() {
        unregisterReceiver(locationReceiver)
        super.onPause()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (
            requestCode == REQUEST_LOCATION_PERMISSIONS &&
            grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        ) {
            startTracking()
        }
    }

    private fun hasLocationPermissions(): Boolean =
        REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

    private fun startTracking() {
        LocationService.start(this)
        isTracking = true
        binding.btnToggle.text = "Detener seguimiento"
    }

    private fun stopTracking() {
        LocationService.stop(this)
        isTracking = false
        binding.btnToggle.text = "Iniciar seguimiento"
        binding.tvStatus.text = "Detenido"
    }

    companion object {
        private const val REQUEST_LOCATION_PERMISSIONS = 100
        private const val ACTION_LOCATION_UPDATE = "com.familytrack.LOCATION_UPDATE"
        private const val EXTRA_LATITUDE = "latitude"
        private const val EXTRA_LONGITUDE = "longitude"
        private const val EXTRA_SUCCESS = "success"

        private val REQUIRED_PERMISSIONS = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }.toTypedArray()
    }
}
