package com.cartrack.app

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

class BluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val configured = prefs.getString("car_bluetooth_name", "").orEmpty().trim()
        if (configured.isNotEmpty() && !device.name.orEmpty().contains(configured, ignoreCase = true)) return
        val action = intent.action
        try {
            if (action == BluetoothDevice.ACTION_ACL_CONNECTED) {
                val service = Intent(context, TripTrackingService::class.java)
                if (android.os.Build.VERSION.SDK_INT >= 26) context.startForegroundService(service) else context.startService(service)
            } else if (action == BluetoothDevice.ACTION_ACL_DISCONNECTED) {
                context.stopService(Intent(context, TripTrackingService::class.java))
            }
        } catch (_: Exception) { /* User can start/stop tracking from the app if Android restricts background launch. */ }
    }
}
