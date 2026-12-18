package com.cartrack.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlin.math.max

class TripTrackingService : Service(), LocationListener {
    private lateinit var locationManager: LocationManager
    private lateinit var db: CarDatabase
    private var tripId: Long? = null
    private var previous: Location? = null
    override fun onCreate() {
        super.onCreate(); db = CarDatabase(this); locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        tripId = db.activeTripId() ?: db.startTrip(null, null)
        createChannel()
        startForeground(41, notification("Recording vehicle trip"))
        try { locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 3000L, 5f, this) } catch (_: SecurityException) { stopSelf() }
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onLocationChanged(location: Location) {
        val old = previous
        if (old != null) {
            val delta = old.distanceTo(location).toDouble() / 1000.0
            val elapsed = (location.time - old.time).coerceAtLeast(1L) / 1000.0
            // Reject GPS jumps and stationary drift; retain realistic road distance only.
            if (delta in 0.008..1.0 && elapsed <= 120 && location.accuracy <= 35f) tripId?.let { db.addDistance(it, delta, location.latitude, location.longitude) }
        }
        previous = location
    }
    override fun onDestroy() {
        try { locationManager.removeUpdates(this) } catch (_: Exception) {}
        tripId?.let { db.finishTrip(it) }; super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
    @Deprecated("Deprecated in Android") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("trip_tracking", "Trip tracking", NotificationManager.IMPORTANCE_LOW))
    }
    private fun notification(text: String): Notification = NotificationCompat.Builder(this, "trip_tracking").setContentTitle("CarTrack").setContentText(text).setSmallIcon(android.R.drawable.ic_menu_mylocation).setOngoing(true).build()
}
