package com.example.voltage.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import java.io.InputStream
import java.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BluetoothReceiver(private val context: Context, private val deviceAddress: String) {
    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Default)

    // Define a callback interface
    interface DataCallback {
        fun onDataReceived(date: String, time: String, temperature: Float, voltage: Float)
    }

    // Property to hold the callback
    var dataCallback: DataCallback? = null

    @SuppressLint("MissingPermission")
    fun connect() {

        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = bluetoothManager.adapter

        if (adapter == null) {
            Log.e("BluetoothReceiver", "Bluetooth is not supported on this device")
            return
        }
        val device: BluetoothDevice = adapter.getRemoteDevice(deviceAddress)

        socket = device.createRfcommSocketToServiceRecord(UUID.fromString(MY_UUID))
        socket?.connect()
        inputStream = socket?.inputStream

        listenForData()
    }

    private fun listenForData() {
        Thread {
            val buffer = ByteArray(1024)
            var bytes: Int

            while (true) {
                try {
                    bytes = inputStream?.read(buffer) ?: break
                    val receivedData = String(buffer, 0, bytes)
                    parseData(receivedData)
                } catch (e: Exception) {
                    Log.e("BluetoothReceiver", "Error reading data", e)
                    break
                }
            }
        }.start()
    }

    private fun parseData(data: String) {
        val regex = """(\d{4}/\d{2}/\d{2}) (\d{2}:\d{2}:\d{2}) Temperature: ([\d.]+) C Voltage: ([\d.]+) V""".toRegex()
        val matchResult = regex.find(data)

        matchResult?.let {
            val (date, time, temperature, voltage) = it.destructured
            coroutineScope.launch {
                dataCallback?.onDataReceived(date, time, temperature.toFloat(), voltage.toFloat())
            }
            // Store or use the variables as needed
            Log.d("ParsedData", "Date: $date, Time: $time, Temp: $temperature C, Voltage: $voltage V")
        }
    }

    companion object {
        private const val MY_UUID = "00001101-0000-1000-8000-00805F9B34FB" // Standard UUID for SPP
    }
}