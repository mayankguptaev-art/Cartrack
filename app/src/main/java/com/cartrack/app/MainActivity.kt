package com.cartrack.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.os.Build
import android.os.Bundle
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val requested = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
        if (Build.VERSION.SDK_INT >= 33) requested.add(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT >= 31) requested.add(Manifest.permission.BLUETOOTH_CONNECT)
        permissions.launch(requested.toTypedArray())
        scheduleReports()
        setContent { CarTrackApp(this) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarTrackApp(activity: MainActivity) {
    val context = activity
    val db = remember { CarDatabase(context) }
    var tab by remember { mutableStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var tracking by remember { mutableStateOf(db.activeTripId() != null) }
    var carName by remember { mutableStateOf(context.getSharedPreferences("settings", 0).getString("car_bluetooth_name", "") ?: "") }
    val totals = remember(refresh) { db.totals() }
    MaterialTheme(colorScheme = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF1769AA), background = androidx.compose.ui.graphics.Color(0xFFF4F6F9))) {
        Scaffold(topBar = { TopAppBar(title = { Text("CarTrack", style = MaterialTheme.typography.titleLarge) }, actions = { IconButton(onClick = { tab = 4 }) { Icon(Icons.Default.Settings, "Settings") } }) },
            floatingActionButton = { if (tab == 2 || tab == 3) FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, "Add expense") } },
            bottomBar = { NavigationBar { listOf("Home", "Trips", "Fuel", "Expenses", "Settings").forEachIndexed { index, label ->
                val icons = listOf(Icons.Default.Dashboard, Icons.Default.Route, Icons.Default.LocalGasStation, Icons.Default.ReceiptLong, Icons.Default.Settings)
                NavigationBarItem(selected = tab == index, onClick = { tab = index }, icon = { Icon(icons[index], label) }, label = { Text(label) })
            } } }) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (tab) {
                    0 -> {
                        Text("Vehicle overview", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Today", "%.1f km".format(totals.todayKm), Modifier.weight(1f))
                            MetricCard("This month", "%.1f km".format(totals.monthKm), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Fuel this month", "₹%.0f".format(totals.monthFuel), Modifier.weight(1f))
                            MetricCard("All expenses", "₹%.0f".format(totals.monthExpenses), Modifier.weight(1f))
                        }
                        Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (tracking) "Trip tracking is active" else "Trip tracking is stopped", style = MaterialTheme.typography.titleMedium)
                            Text("GPS records distance. Bluetooth can trigger tracking when the configured car stereo connects.", style = MaterialTheme.typography.bodySmall)
                            Button(onClick = {
                                val service = Intent(context, TripTrackingService::class.java)
                                if (tracking) context.stopService(service) else {
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                        if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service) else context.startService(service)
                                    }
                                }
                                tracking = !tracking; refresh++
                            }, modifier = Modifier.fillMaxWidth()) { Icon(if (tracking) Icons.Default.Stop else Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(if (tracking) "Stop tracking" else "Start tracking") }
                        } }
                        Text("Recent trips", style = MaterialTheme.typography.titleMedium)
                        db.trips(5).forEach { TripItem(it) }
                    }
                    1 -> { Text("Trip history", style = MaterialTheme.typography.titleLarge); db.trips(100).forEach { TripItem(it) } }
                    2 -> { Text("Fuel records", style = MaterialTheme.typography.titleLarge); Text("Fuel costs are detected from SMS mentioning petrol, diesel, CNG or fuel merchants. Add litres manually when not present in SMS."); db.expenses(100).filter { it.category == "Fuel" }.forEach { ExpenseItem(it) } }
                    3 -> { Text("All expenses", style = MaterialTheme.typography.titleLarge); db.expenses(100).forEach { ExpenseItem(it) } }
                    4 -> {
                        Text("Settings", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(value = carName, onValueChange = { carName = it }, label = { Text("Car Bluetooth device name") }, supportingText = { Text("Enter part of the stereo name shown in Android Bluetooth settings, e.g. Suzuki.") }, modifier = Modifier.fillMaxWidth())
                        Button(onClick = { context.getSharedPreferences("settings", 0).edit().putString("car_bluetooth_name", carName.trim()).apply() }, modifier = Modifier.fillMaxWidth()) { Text("Save Bluetooth setting") }
                        OutlinedButton(onClick = { scanSms(context, db); refresh++ }, modifier = Modifier.fillMaxWidth()) { Text("Import existing expense SMS") }
                        Text("Permissions", style = MaterialTheme.typography.titleMedium)
                        Text("Allow precise location for GPS trips, background location for tracking when the screen is off, notifications for the ongoing trip alert, SMS access for automatic expense detection, and Bluetooth access for car connection detection.")
                        Text("Data stays on this phone. Uninstalling the app or clearing its data can erase records. Export/backup is not included in this first build.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if (showAdd) AddExpenseDialog(onDismiss = { showAdd = false }, onSave = { category, amount, litres, note -> db.addExpense(System.currentTimeMillis(), category, amount, litres, null, note, "MANUAL"); showAdd = false; refresh++ })
}

@Composable fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) { Card(modifier) { Column(Modifier.padding(14.dp)) { Text(label, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(6.dp)); Text(value, style = MaterialTheme.typography.titleLarge) } } }
@Composable fun TripItem(row: TripRow) { Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column(Modifier.weight(1f)) { Text(date(row.start)); Text(if (row.end == null) "In progress" else "Completed", style = MaterialTheme.typography.bodySmall) }; Text("%.2f km".format(row.km), style = MaterialTheme.typography.titleMedium) } } }
@Composable fun ExpenseItem(row: ExpenseRow) { Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column(Modifier.weight(1f)) { Text(row.category); Text("${date(row.date)} · ${row.source}", style = MaterialTheme.typography.bodySmall); if (row.merchant.isNotBlank()) Text(row.merchant, style = MaterialTheme.typography.bodySmall) }; Text("₹%.2f".format(row.amount), style = MaterialTheme.typography.titleMedium) } } }
fun date(time: Long) = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(time))

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AddExpenseDialog(onDismiss: () -> Unit, onSave: (String, Double, Double?, String) -> Unit) {
    var category by remember { mutableStateOf("Fuel") }; var amount by remember { mutableStateOf("") }; var litres by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add expense") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        var expanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(value = category, onValueChange = {}, readOnly = true, label = { Text("Category") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) { listOf("Fuel", "Toll", "Parking", "Maintenance", "Insurance", "Cleaning", "Other").forEach { DropdownMenuItem(text = { Text(it) }, onClick = { category = it; expanded = false }) } }
        }
        OutlinedTextField(amount, { amount = it }, label = { Text("Amount (₹)*") }, modifier = Modifier.fillMaxWidth())
        if (category == "Fuel") OutlinedTextField(litres, { litres = it }, label = { Text("Litres (optional)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(note, { note = it }, label = { Text("Note / station") }, modifier = Modifier.fillMaxWidth())
    } }, confirmButton = { TextButton(onClick = { val a = amount.toDoubleOrNull(); if (a != null && a > 0) onSave(category, a, litres.toDoubleOrNull(), note) }) { Text("Save") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

fun scanSms(context: android.content.Context, db: CarDatabase) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) return
    val cursor: Cursor? = context.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI, arrayOf(Telephony.Sms.DATE, Telephony.Sms.BODY, Telephony.Sms.ADDRESS), null, null, "date DESC")
    cursor?.use { c ->
        val dateCol = c.getColumnIndex(Telephony.Sms.DATE); val bodyCol = c.getColumnIndex(Telephony.Sms.BODY); val addressCol = c.getColumnIndex(Telephony.Sms.ADDRESS)
        while (c.moveToNext()) {
            val body = c.getString(bodyCol) ?: continue; val parsed = SmsExpenseParser.parse(body) ?: continue
            val time = c.getLong(dateCol); val address = if (addressCol >= 0) c.getString(addressCol).orEmpty() else ""
            val hash = java.security.MessageDigest.getInstance("SHA-256").digest((address + body + time).toByteArray()).joinToString("") { "%02x".format(it) }
            db.addExpense(time, parsed.category, parsed.amount, parsed.litres, parsed.merchant, body.take(250), "SMS_IMPORT", hash)
        }
    }
}

fun scheduleReports() {
    val daily = PeriodicWorkRequestBuilder<ReportWorker>(24, TimeUnit.HOURS).addTag("cartrack_daily_report").build()
    val monthly = PeriodicWorkRequestBuilder<ReportWorker>(30, TimeUnit.DAYS).addTag("cartrack_monthly_report").setInitialDelay(30, TimeUnit.DAYS).build()
    WorkManager.getInstance(CarTrackAppContext.app).enqueueUniquePeriodicWork("daily_report", ExistingPeriodicWorkPolicy.KEEP, daily)
    WorkManager.getInstance(CarTrackAppContext.app).enqueueUniquePeriodicWork("monthly_report", ExistingPeriodicWorkPolicy.KEEP, monthly)
}
