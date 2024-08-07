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
import java.io.IOException

class BluetoothReceiver(private val context: Context, private val deviceAddress: String) {
    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Default)

    interface DataCallback {
        fun onDataReceived(date: String, time: String, temperature: Float, voltage: Float)
    }

    interface ConnectionCallback {
        fun onConnected()
        fun onDisconnected()
        fun onConnectionFailed()
    }

    var dataCallback: DataCallback? = null
    private var connectionCallback: ConnectionCallback? = null

    fun setConnectionCallback(callback: ConnectionCallback) {
        this.connectionCallback = callback
    }

    private fun notifyConnected() {
        connectionCallback?.onConnected()
    }

    private fun notifyDisconnected() {
        connectionCallback?.onDisconnected()
    }

    private fun notifyConnectionFailed() {
        connectionCallback?.onConnectionFailed()
    }

    @SuppressLint("MissingPermission")
    fun connect() {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = bluetoothManager.adapter

        if (adapter == null) {
            Log.e("BluetoothReceiver", "Bluetooth is not supported on this device")
            notifyConnectionFailed()
            return
        }

        val device: BluetoothDevice = adapter.getRemoteDevice(deviceAddress)
        socket = device.createRfcommSocketToServiceRecord(UUID.fromString(Companion.MY_UUID))

        try {
            socket?.connect()
            inputStream = socket?.inputStream
            notifyConnected()
            listenForData()
        } catch (e: IOException) {
            Log.e("BluetoothReceiver", "Connection failed", e)
            notifyConnectionFailed()
            closeSocket()
        }
    }

    private fun listenForData() {
        Thread {
            val buffer = ByteArray(1024)
            var bytes: Int

            while (socket?.isConnected == true) {
                try {
                    bytes = inputStream?.read(buffer) ?: break
                    val receivedData = String(buffer, 0, bytes)
                    parseData(receivedData)
                } catch (e: IOException) {
                    Log.e("BluetoothReceiver", "Error reading data", e)
                    notifyDisconnected()
                    closeSocket()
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
            Log.d("ParsedData", "Date: $date, Time: $time, Temp: $temperature C, Voltage: $voltage V")
        }
    }

    private fun closeSocket() {
        try {
            socket?.close()
        } catch (e: IOException) {
            Log.e("BluetoothReceiver", "Error closing socket", e)
        } finally {
            socket = null
        }
    }

    companion object {
        private const val MY_UUID = "00001101-0000-1000-8000-00805F9B34FB" // Standard UUID for SPP
    }
}