package com.example.voltage.ui.sendData

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LocationHistoryDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_VERSION = 1
        private const val DATABASE_NAME = "LocationHistoryDB"
        const val TABLE_LOCATION_HISTORY = "location_history"
        const val KEY_ID = "id"
        private const val KEY_TIME = "time"
        private const val KEY_LATITUDE = "latitude"
        private const val KEY_LONGITUDE = "longitude"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTableQuery =
            "CREATE TABLE $TABLE_LOCATION_HISTORY ($KEY_ID INTEGER PRIMARY KEY, $KEY_TIME TEXT, $KEY_LATITUDE REAL, $KEY_LONGITUDE REAL)"
        db.execSQL(createTableQuery)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_LOCATION_HISTORY")
        onCreate(db)
    }

    fun addLocation(latitude: Double, longitude: Double) {
        val db = this.writableDatabase
        val values = ContentValues()

        // Format time as a readable string
        val currentTime = System.currentTimeMillis()
        val formattedTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(currentTime))

        values.put(KEY_TIME, formattedTime)
        values.put(KEY_LATITUDE, latitude)
        values.put(KEY_LONGITUDE, longitude)

        db.insert(TABLE_LOCATION_HISTORY, null, values)
        db.close()
    }

    fun getAllLocations(): List<Triple<String, Double, Double>> {
        val locations = mutableListOf<Triple<String, Double, Double>>()
        val selectQuery = "SELECT * FROM $TABLE_LOCATION_HISTORY"
        val db = this.readableDatabase
        val cursor = db.rawQuery(selectQuery, null)

        // Ensure indices exist
        val timeIndex = cursor.getColumnIndexOrThrow(KEY_TIME)
        val latitudeIndex = cursor.getColumnIndexOrThrow(KEY_LATITUDE)
        val longitudeIndex = cursor.getColumnIndexOrThrow(KEY_LONGITUDE)

        if (cursor.moveToFirst()) {
            do {
                val time = cursor.getString(timeIndex)
                val latitude = cursor.getDouble(latitudeIndex)
                val longitude = cursor.getDouble(longitudeIndex)
                locations.add(Triple(time, latitude, longitude))
            } while (cursor.moveToNext())
        }

        cursor.close()
        db.close()
        return locations
    }

    fun getLatestLocation(): Pair<Double, Double>? {
        val db = this.readableDatabase
        val selectQuery = "SELECT $KEY_LATITUDE, $KEY_LONGITUDE FROM $TABLE_LOCATION_HISTORY ORDER BY $KEY_ID DESC LIMIT 1"
        val cursor = db.rawQuery(selectQuery, null)

        var latestLocation: Pair<Double, Double>? = null

        if (cursor.moveToFirst()) {
            val latitudeIndex = cursor.getColumnIndexOrThrow(KEY_LATITUDE)
            val longitudeIndex = cursor.getColumnIndexOrThrow(KEY_LONGITUDE)
            val latitude = cursor.getDouble(latitudeIndex)
            val longitude = cursor.getDouble(longitudeIndex)
            latestLocation = Pair(latitude, longitude)
        }

        cursor.close()
        db.close()
        return latestLocation
    }
}