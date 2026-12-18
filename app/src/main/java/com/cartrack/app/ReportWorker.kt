package com.cartrack.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Worker
import androidx.work.WorkerParameters

object CarTrackAppContext { lateinit var app: Context }

class ReportWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel("reports", "CarTrack reports", NotificationManager.IMPORTANCE_DEFAULT))
        val totals = CarDatabase(applicationContext).totals()
        val monthly = tags.contains("cartrack_monthly_report")
        val title = if (monthly) "CarTrack monthly summary" else "CarTrack daily reminder"
        val body = if (monthly) "Month-to-date: %.1f km · Fuel ₹%.0f · Expenses ₹%.0f".format(totals.monthKm, totals.monthFuel, totals.monthExpenses) else "Today: %.1f km · Month: %.1f km · Fuel this month ₹%.0f".format(totals.todayKm, totals.monthKm, totals.monthFuel)
        manager.notify(if (monthly) 502 else 501, NotificationCompat.Builder(applicationContext, "reports").setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle(title).setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(body)).setAutoCancel(true).build())
        return Result.success()
    }
}
