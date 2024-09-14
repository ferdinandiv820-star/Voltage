package com.example.voltage.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import android.widget.Button
import android.widget.Toast
import com.example.voltage.ui.home.HomeFragment
import kotlinx.coroutines.*
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.*
import com.example.voltage.ui.home.HomeViewModel

class BluetoothReceiver(private val context: Context, private val deviceAddress: String) {

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Default)
    private var isConnected = false
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0
    private val maxReconnectAttempts = 5
    private val reconnectDelay = 2000L // 2 seconds
    private val message = "Send Chart\n"
    private val parsedDataList = mutableListOf<String>()
    private val maxDataSize = 5

    interface DataCallback {
        fun onDataReceived(date: String, time: String, temperature: Float, voltage: Float)
    }
    interface NewDataCallback {
        fun updateVoltageChart(time: String, voltage: Float)
    }

    interface ConnectionCallback {
        fun onConnected()
        fun onDisconnected()
        fun onConnectionFailed()
    }

    private var dataCallback: DataCallback? = null
    private var newDataCallback: NewDataCallback? = null
    private var connectionCallback: ConnectionCallback? = null

    fun setDataCallback(callback: DataCallback) {
        this.dataCallback = callback
    }

    fun setNewDataCallback(callback: HomeFragment){
        this.newDataCallback = callback
    }

    fun setConnectionCallback(callback: ConnectionCallback) {
        this.connectionCallback = callback
    }

    private fun notifyConnected() {
        isConnected = true
        connectionCallback?.onConnected()
        showToast("Connected to the device")
    }

    private fun notifyDisconnected() {
        isConnected = false
        connectionCallback?.onDisconnected()
        showToast("Disconnected from device")
    }

    private fun notifyConnectionFailed() {
        isConnected = false
        connectionCallback?.onConnectionFailed()
        showToast("Connection failed")
    }

    private fun showToast(message: String) {
        CoroutineScope(Dispatchers.Main).launch {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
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

    private fun listenForData() {
        val buffer = ByteArray(256)
        var bytes: Int

        while (isConnected) {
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
    }

    fun startReconnection() {
        if (reconnectJob?.isActive == true || reconnectAttempts >= maxReconnectAttempts) return

        reconnectJob = CoroutineScope(Dispatchers.IO).launch {
            while (reconnectAttempts < maxReconnectAttempts) {
                delay(reconnectDelay)
                Log.d("BluetoothReceiver", "Attempting to reconnect... Attempt #${reconnectAttempts + 1}")
                connect()
                if (isConnected) {
                    reconnectAttempts = 0 // Reset attempts on successful connection
                    break
                }
                reconnectAttempts++
            }
        }
    }

//    private fun parseData(data: String) {
//        val regex = """(\d{4}/\d{2}/\d{2}) (\d{2}:\d{2}:\d{2}) Temperature: ([\d.]+) C Voltage: ([\d.]+) V""".toRegex()
//        val matchResult = regex.find(data)
//
//        matchResult?.let {
//            val (date, time, temperature, voltage) = it.destructured
//            coroutineScope.launch {
//                dataCallback?.onDataReceived(date, time, temperature.toFloat(), voltage.toFloat())
//            }
//            Log.d("ParsedData", "Date: $date, Time: $time, Temp: $temperature C, Voltage: $voltage V")
//        }
//    }

    private fun parseData(data: String) {
        val regexRoutine = """(\d{4}/\d{2}/\d{2}) (\d{2}:\d{2}:\d{2}) Temperature: ([\d.]+) C Voltage: ([\d.]+) V""".toRegex()
        val regexNewFormat = """(\d{2}:\d{2}:\d{2}) ([\d.]+) V""".toRegex()

        // Initialize variables to hold parsed data
        var date: String?
        var time: String?
        var temperature: Float?
        var voltage: Float?

        // Determine which regex to use based on button press
        val matchResult = if (isButtonPressed) {
            regexNewFormat.find(data)
        } else {
            regexRoutine.find(data)
        }

        matchResult?.let {
            if (isButtonPressed) {
                // Parse new format data
                val (parsedTime, parsedVoltage) = it.destructured
                time = parsedTime
                voltage = parsedVoltage.toFloat()
                val parsedString = "Time: $time, Voltage: $voltage V"

                // Add parsed data to the list and maintain the size limit
                if (parsedDataList.size >= maxDataSize) {
                    parsedDataList.removeAt(0)
                }
                parsedDataList.add(parsedString)
//                Log.d("BluetoothReceiver", "ParsedDataList ${parsedDataList}")

                // Call the data callback for new data
                coroutineScope.launch {
                    newDataCallback?.updateVoltageChart(time!!, voltage!!)
                }

            } else {
                // Parse routine data
                val (parsedDate, parsedTime, parsedTemperature, parsedVoltage) = it.destructured
                date = parsedDate
                time = parsedTime
                temperature = parsedTemperature.toFloat()
                voltage = parsedVoltage.toFloat()
                val parsedString = "Date: $date, Time: $time, Temp: $temperature C, Voltage: $voltage V"

                // Call the data callback for routine data
                coroutineScope.launch {
                    dataCallback?.onDataReceived(date!!, time!!, temperature!!, voltage!!)
                }
            }

            Log.d("ParsedData", "Parsed String: ${it.value}")
        }

        // Reset the button press flag
        if (isButtonPressed && matchResult == null) {
            isButtonPressed = false
        }
    }

    private fun closeSocket() {
        try {
            socket?.close()
        } catch (e: IOException) {
            Log.e("BluetoothReceiver", "Error closing socket", e)
        } finally {
            isConnected = false
            socket = null
        }
    }

    fun disconnect() {
        closeSocket() // Use the existing method to close the socket
        reconnectJob?.cancel() // Cancel any ongoing reconnection attempts
    }

    // Function to send data
    private fun sendData(data: String) {
        if (!isConnected) {
            showToast("The device is not connected")
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                outputStream?.write(data.toByteArray())
                outputStream?.flush()
                Log.d("BluetoothReceiver", "Data sent successfully: $data")
                showToast("Data sent successfully")
            } catch (e: IOException) {
                Log.e("BluetoothReceiver", "Data send failed", e)
                showToast("Failed to send data")
                startReconnection() // Attempt to reconnect if sending fails
            }
        }
    }

    fun setupButton(button: Button) {
        button.setOnClickListener {
            if(!isButtonPressed){
                coroutineScope.launch {
                    HomeViewModel.liveData.postValue(emptyList())
                    sendData(message)
                    delay(400)
                    isButtonPressed = true
                }
            Log.d("BluetoothReceiver", "The sendData is called")
            }else{
                showToast("please wait...")
            }
        }

    }

    companion object {
        var isButtonPressed = false
        private const val MY_UUID = "00001101-0000-1000-8000-00805F9B34FB" // Standard UUID for SPP
    }
}