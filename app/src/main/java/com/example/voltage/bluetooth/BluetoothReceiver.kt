package com.example.voltage.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import android.widget.Toast
import java.io.InputStream
import java.io.OutputStream
import java.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

class BluetoothReceiver(private val context: Context, private val deviceAddress: String) {
    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Default)
    private var outputStream: OutputStream? = null
    private val message = "...Hello ESP...\n"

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
        CoroutineScope(Dispatchers.Main).launch {
            Toast.makeText(context, "Connected to the device", Toast.LENGTH_SHORT).show()
        }
        isConnected = true
    }

    private fun notifyDisconnected() {
        CoroutineScope(Dispatchers.Main).launch {
            Toast.makeText(context, "Disconnected from device", Toast.LENGTH_SHORT).show()
        }
        isConnected = false
    }

    private fun notifyConnectionFailed() {
        CoroutineScope(Dispatchers.Main).launch {
            Toast.makeText(context, "Connection failed", Toast.LENGTH_SHORT).show()
        }
        isConnected = false
    }

    @SuppressLint("MissingPermission")
    fun connect() {
        Log.d("BluetoothReceiver", "Attempting to connect...")
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = bluetoothManager.adapter

        if (adapter == null) {
            Log.e("BluetoothReceiver", "Bluetooth is not supported on this device")
            notifyConnectionFailed()
            return
        }

        val device: BluetoothDevice = adapter.getRemoteDevice(deviceAddress)
        try {
            socket = device.createRfcommSocketToServiceRecord(UUID.fromString(MY_UUID))
            socket?.connect()
            inputStream = socket?.inputStream
            outputStream = socket?.outputStream
            outputStream?.write("The App is Starting\n".toByteArray())
            outputStream?.flush()
            Log.d("BluetoothReceiver", "Connected: Socket: $socket, InputStream: $inputStream, OutputStream: $outputStream")
            if (outputStream != null) {
                notifyConnected()
                coroutineScope.launch {
                    listenForData()
                }
            } else {
                Log.e("BluetoothReceiver", "OutputStream is not initialized after connection")
                notifyConnectionFailed()
                closeSocket()
            }
        } catch (e: IOException) {
            Log.e("BluetoothReceiver", "Connection failed", e)
            notifyConnectionFailed()
            closeSocket()
        }
    }

    private suspend fun listenForData() {
        coroutineScope.launch {
            val buffer = ByteArray(256)
            var bytes: Int

            while (socket?.isConnected == true) {
                try {
                    bytes = inputStream?.read(buffer) ?: break
                    val receivedData = String(buffer, 0, bytes)
                    Log.d("BluetoothReceiver", "Received data: $receivedData")
                    parseData(receivedData)
                } catch (e: IOException) {
                    Log.e("BluetoothReceiver", "Error reading data", e)
                    notifyDisconnected()
                    closeSocket()
                    // Attempt to reconnect
                    try {
                        Log.d("BluetoothReceiver", "Attempting to reconnect...")
                        connect()
                        Log.d("BluetoothReceiver", "Reconnected successfully!")
                    } catch (e: IOException) {
                        Log.e("BluetoothReceiver", "Failed to reconnect", e)
                        // Delay before attempting to reconnect again
                        delay(20000) // 20 seconds delay
                    }
                }
            }
        }
    }

    private fun parseData(data: String) {
        val regex = """(\d{4}/\d{2}/\d{2}) (\d{2}:\d{2}:\d{2}) Temperature: ([\d.]+) C Voltage: ([\d.]+) V""".toRegex()
        val matchResult = regex.find(data)

        matchResult?.let {
            val (date, time, temperature, voltage) = it.destructured
            coroutineScope.launch {
                dataCallback?.onDataReceived(date, time, temperature.toFloat(), voltage.toFloat())
                sendData(message)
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
            isConnected = false
        }
    }

    // Function to send data
    private fun sendData(data: String) {
        Log.d("BluetoothReceiver", "Attempting to send data...")
        try {
            if (outputStream != null) {
                outputStream?.write(data.toByteArray())
                outputStream?.flush()
                Log.d("BluetoothReceiver", "Data sent successfully: $data")
            } else {
                Log.e("BluetoothReceiver", "Output stream is null, attempting to reconnect...")
                // Optionally, reconnect here
            }
        } catch (e: IOException) {
            Log.e("BluetoothReceiver", "Failed to send data", e)
        }
    }

    fun disconnect() {
        closeSocket() // Use the existing method to close the socket
    }

    companion object {
        private const val MY_UUID = "00001101-0000-1000-8000-00805F9B34FB" // Standard UUID for SPP
        var isConnected: Boolean = false
    }
}