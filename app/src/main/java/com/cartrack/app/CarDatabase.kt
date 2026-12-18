package com.cartrack.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class CarDatabase(context: Context) : SQLiteOpenHelper(context, "cartrack.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE trips(id INTEGER PRIMARY KEY AUTOINCREMENT, start_time INTEGER NOT NULL, end_time INTEGER, distance_km REAL NOT NULL DEFAULT 0, start_lat REAL, start_lon REAL, end_lat REAL, end_lon REAL, source TEXT NOT NULL DEFAULT 'GPS')")
        db.execSQL("CREATE TABLE expenses(id INTEGER PRIMARY KEY AUTOINCREMENT, date_time INTEGER NOT NULL, category TEXT NOT NULL, amount REAL NOT NULL, litres REAL, merchant TEXT, note TEXT, source TEXT NOT NULL DEFAULT 'MANUAL', sms_hash TEXT UNIQUE)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    @Synchronized fun startTrip(lat: Double?, lon: Double?): Long {
        val v = ContentValues().apply { put("start_time", System.currentTimeMillis()); put("start_lat", lat); put("start_lon", lon) }
        return writableDatabase.insert("trips", null, v)
    }
    @Synchronized fun addDistance(id: Long, km: Double, lat: Double, lon: Double) {
        writableDatabase.execSQL("UPDATE trips SET distance_km=distance_km+?, end_lat=?, end_lon=? WHERE id=? AND end_time IS NULL", arrayOf(km, lat, lon, id))
    }
    @Synchronized fun finishTrip(id: Long) {
        writableDatabase.execSQL("UPDATE trips SET end_time=? WHERE id=? AND end_time IS NULL", arrayOf(System.currentTimeMillis(), id))
    }
    @Synchronized fun addExpense(date: Long, category: String, amount: Double, litres: Double?, merchant: String?, note: String?, source: String, hash: String? = null): Boolean {
        val v = ContentValues().apply {
            put("date_time", date); put("category", category); put("amount", amount); if (litres != null) put("litres", litres)
            put("merchant", merchant); put("note", note); put("source", source); if (hash != null) put("sms_hash", hash)
        }
        return writableDatabase.insertWithOnConflict("expenses", null, v, SQLiteDatabase.CONFLICT_IGNORE) != -1L
    }
    fun totals(): DashboardTotals {
        val todayStart = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val monthStart = java.time.LocalDate.now().withDayOfMonth(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        fun scalar(sql: String, args: Array<String>): Double = readableDatabase.rawQuery(sql, args).use { if (it.moveToFirst()) it.getDouble(0) else 0.0 }
        val todayKm = scalar("SELECT COALESCE(SUM(distance_km),0) FROM trips WHERE start_time>=?", arrayOf(todayStart.toString()))
        val monthKm = scalar("SELECT COALESCE(SUM(distance_km),0) FROM trips WHERE start_time>=?", arrayOf(monthStart.toString()))
        val monthFuel = scalar("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE category='Fuel' AND date_time>=?", arrayOf(monthStart.toString()))
        val monthExpenses = scalar("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE date_time>=?", arrayOf(monthStart.toString()))
        return DashboardTotals(todayKm, monthKm, monthFuel, monthExpenses)
    }
    fun trips(limit: Int = 30): List<TripRow> {
        val out = mutableListOf<TripRow>()
        readableDatabase.rawQuery("SELECT start_time,end_time,distance_km FROM trips ORDER BY start_time DESC LIMIT ?", arrayOf(limit.toString())).use { c ->
            while (c.moveToNext()) out.add(TripRow(c.getLong(0), if (c.isNull(1)) null else c.getLong(1), c.getDouble(2)))
        }; return out
    }
    fun expenses(limit: Int = 50): List<ExpenseRow> {
        val out = mutableListOf<ExpenseRow>()
        readableDatabase.rawQuery("SELECT date_time,category,amount,source,merchant FROM expenses ORDER BY date_time DESC LIMIT ?", arrayOf(limit.toString())).use { c ->
            while (c.moveToNext()) out.add(ExpenseRow(c.getLong(0), c.getString(1), c.getDouble(2), c.getString(3), c.getString(4) ?: ""))
        }; return out
    }
    fun activeTripId(): Long? = readableDatabase.rawQuery("SELECT id FROM trips WHERE end_time IS NULL ORDER BY id DESC LIMIT 1", null).use { if (it.moveToFirst()) it.getLong(0) else null }
}
data class DashboardTotals(val todayKm: Double, val monthKm: Double, val monthFuel: Double, val monthExpenses: Double)
data class TripRow(val start: Long, val end: Long?, val km: Double)
data class ExpenseRow(val date: Long, val category: String, val amount: Double, val source: String, val merchant: String)
