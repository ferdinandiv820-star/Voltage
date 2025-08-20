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
import com.example.voltage.ui.home.HomeViewModel
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.*
import java.util.zip.CRC32

class BluetoothReceiver(private val context: Context, private val deviceAddress: String) {

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Default)
    private var isConnected = false
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0
    private val maxReconnectAttempts = 5
    private val reconnectDelay = 500L // 0.5 seconds
    private var fileTransferCallback: FileTransferCallback? = null
//    private var currentFileName: String? = null
//    private var currentFileBuffer: ByteArrayOutputStream? = null
//    private var receivedChecksum: Int? = null

    interface DataCallback {
        fun onDataReceived(date: String, time: String, temperature: Float, current: Float, voltage1: Float, voltage2: Float, voltage3: Float, voltage4: Float, voltage5: Float)
    }

    interface NewDataCallback {
        fun updateVoltageChart(time: String, current: Float, voltage1: Float, voltage2: Float, voltage3: Float, voltage4: Float, voltage5: Float)
    }

    interface ConnectionCallback {
        fun onConnected()
        fun onDisconnected()
        fun onConnectionFailed()
    }

    interface FileTransferCallback {
        fun onMarkerReceived(marker: String, data: String?)
        fun onFileReceived(fileName: String, fileContent: ByteArray)
    }

    private var dataCallback: DataCallback? = null
    private var newDataCallback: NewDataCallback? = null
    private var connectionCallback: ConnectionCallback? = null

    fun setDataCallback(callback: DataCallback) {
        this.dataCallback = callback
    }

    fun setNewDataCallback(callback: NewDataCallback) {
        this.newDataCallback = callback
    }

    fun setConnectionCallback(callback: ConnectionCallback) {
        this.connectionCallback = callback
    }

    fun setFileTransferCallback(callback: FileTransferCallback) {
        this.fileTransferCallback = callback
    }

    private fun notifyConnected() {
        isConnected = true
        connectionCallback?.onConnected()
        showQuickToast("Device is connected")
    }

    private fun notifyDisconnected() {
        isConnected = false
        connectionCallback?.onDisconnected()
        showQuickToast("Device is disconnected")
    }

    private fun notifyConnectionFailed() {
        isConnected = false
        connectionCallback?.onConnectionFailed()
        showQuickToast("Failed to connect")
    }

    private fun showQuickToast(message: String, durationMillis: Long = 800) {
        CoroutineScope(Dispatchers.Main).launch {
            val toast = Toast.makeText(context, message, Toast.LENGTH_SHORT)
            toast.show()
            delay(durationMillis)
            toast.cancel()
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

    fun listenForData() {
        val buffer = ByteArray(524288) // Adjusted for larger chunk sizes if needed
        while (isConnected) {
            try {
                val bytes = inputStream?.read(buffer) ?: break
                val receivedChunk = String(buffer, 0, bytes)
                // Process data using parseData
                parseData(receivedChunk)
            } catch (e: IOException) {
                Log.e("BluetoothReceiver", "Error reading data", e)
                notifyDisconnected()
                closeSocket()
                break
            }
        }
    }

    private fun parseData(data: String) {
        while (isConnected) {
            try {
                // Prioritize "Chunk:" marker detection
//                if (data.startsWith("Chunk:")) {
//                    val chunkData = data.substringAfter("Chunk:").trim()
//                    if (currentFileName != null) {
//                        currentFileBuffer?.write(chunkData.toByteArray())
//                        Log.d("BluetoothReceiver", "Appended chunk data for: $currentFileName")
//                        // Validate checksum (example logic, adjust as needed)
////                        val calculatedChecksum = chunkData.toByteArray(Charsets.ISO_8859_1).sumOf { it.toInt() and 0xFF }
//                        val chunkByte = chunkData.toByteArray()
//                        val calculatedChecksum = calculateCRC32(chunkByte)
//                        Log.d("BluetoothReceiver", "calculated Checksum: $calculatedChecksum.")
//                        Log.d("BluetoothReceiver", "received Checksum: $receivedChecksum.")
//                        if (calculatedChecksum.toInt() == receivedChecksum) {
//                            sendData("Accomplished\n") // Send acknowledgment for successful data transfer
//                            Log.d("BluetoothReceiver", "Checksum matched. Acknowledgment sent.")
//                        } else {
//                            Log.e("BluetoothReceiver", "Checksum mismatch. Data transfer error.")
//                        }
//                    } else {
//                        Log.w("BluetoothReceiver", "Received chunk data without active file transfer")
//                    }
//                    return
//                }

                // Combined parseData logic
                val regexRoutine = """(\d{4}/\d{2}/\d{2}) (\d{2}:\d{2}:\d{2}) Temperature: (-?[\d.]+)C Current: ([\d.]+) Amps Voltage_1: ([\d.]+) Voltage_2: ([\d.]+) Voltage_3: ([\d.]+) Voltage_4: ([\d.]+) Voltage_5: ([\d.]+) Voltage_6: ([\d.]+)""".toRegex()

                val regexNewFormat = """(\d{2}:\d{2}:\d{2}) (-?\d+\.\d+) (-?\d+\.\d+) (-?\d+\.\d+) (-?\d+\.\d+) (-?\d+\.\d+) (-?\d+\.\d+) (-?\d+\.\d+)""".toRegex()

                // Match regexRoutine only if it doesn't start with "Chunk:"
                val routineMatch = regexRoutine.find(data)
                if (routineMatch != null) {
                    val (date, time, temperature, current, voltage1, voltage2, voltage3, voltage4, voltage5) = routineMatch.destructured
                    coroutineScope.launch {
                        dataCallback?.onDataReceived(date, time, temperature.toFloat(), current.toFloat(), voltage1.toFloat(), voltage2.toFloat(), voltage3.toFloat(), voltage4.toFloat(), voltage5.toFloat())
                        Log.d("BluetoothReceiver", "Data received: $date, $time, Temperature:$temperature °C, Current: $current amps, Voltage_1:$voltage1, Voltage_2:$voltage2, Voltage_3:$voltage3, Voltage_4:$voltage4, Voltage_5:$voltage5 V")
                    }
                    return
                }

                // Match regexNewFormat
                val newFormatMatch = regexNewFormat.find(data)
                if (newFormatMatch != null) {
                    val (time, current, voltage1, voltage2, voltage3, voltage4, voltage5) = newFormatMatch.destructured
                    coroutineScope.launch {
                        newDataCallback?.updateVoltageChart(time, current.toFloat(), voltage1.toFloat(), voltage2.toFloat(), voltage3.toFloat(), voltage4.toFloat(), voltage5.toFloat())
                        Log.d("BluetoothReceiver", "Data received: Time: $time, Current: $current amps, Voltage_1: $voltage1, Voltage_2: $voltage2, Voltage_3: $voltage3, Voltage_4: $voltage4, Voltage_5: $voltage5 V")
                    }
                    return
                }

                // Handle other markers and data
//                when {
//                    data.startsWith("STARTED") -> {
//                        Log.d("BluetoothReceiver", "File transfer started")
//                        fileTransferCallback?.onMarkerReceived("STARTED", null)
//                        return
//                    }
//                    data.startsWith("FileStart:") -> {
//                        currentFileName = data.substringAfter("FileStart:").trim()
//                        currentFileBuffer = ByteArrayOutputStream()
//                        Log.d("BluetoothReceiver", "File transfer started for: $currentFileName")
//                        fileTransferCallback?.onMarkerReceived("FileStart", currentFileName)
//                        return
//                    }
//                    data.startsWith("Start: ") -> {
//                        val currentFileName = data.substringAfter("Start: ").trim()
//                        Log.d("BluetoothReceiver", "Chunk transfer started for: $currentFileName")
//                        fileTransferCallback?.onMarkerReceived("Start", currentFileName)
//                        return
//                    }
//                    data.startsWith("packetID: ") -> {
//                        val packetId = data.substringAfter("packetID: ").trim().toInt()
//                        Log.d("BluetoothReceiver", "Received packet ID: $packetId")
//                        fileTransferCallback?.onMarkerReceived("packetID", packetId.toString())
//                        return
//                    }
//                    data.startsWith("checkSum: ") -> {
//                        val checksumString = data.substringAfter("checkSum: ").trim()
//                        receivedChecksum = checksumString.toIntOrNull() ?: 0
//                        Log.d("BluetoothReceiver", "Received checksum: $receivedChecksum")
//                        fileTransferCallback?.onMarkerReceived("checkSum", receivedChecksum.toString())
//                        return
//                    }
//                    data.startsWith("End: ") -> {
//                        Log.d("BluetoothReceiver", "Chunk transfer completed for: $currentFileName")
//                        fileTransferCallback?.onMarkerReceived("End", null)
//                        return
//                    }
//                    data.startsWith("FileEnd: ") -> {
//                        currentFileName?.let {
//                            currentFileBuffer?.let { it1 -> fileTransferCallback?.onFileReceived(it, it1.toByteArray()) }
//                            Log.d("BluetoothReceiver", "File received: $it")
//                        }
//                        currentFileName = null
//                        currentFileBuffer = null
//                        return
//                    }
//                    data.startsWith("FINISHED") -> {
//                        Log.d("BluetoothReceiver", "All file transfers completed")
//                        fileTransferCallback?.onMarkerReceived("FINISHED", null)
//                        return
//                    }
//                    else -> {
//                        Log.w("BluetoothReceiver", "No valid marker found for data: $data")
//                        return
//                    }
//                }
            } catch (e: IOException) {
                Log.e("BluetoothReceiver", "Error reading data", e)
                notifyDisconnected()
                closeSocket()
                break
            }
        }
    }

    fun disconnect() {
        closeSocket()
        reconnectJob?.cancel()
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

    fun sendData(data: String) {
        if (!isConnected) {
            showQuickToast("The device is not connected")
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                outputStream?.write(data.toByteArray())
                outputStream?.flush()
                Log.d("BluetoothReceiver", "Data sent successfully: $data")
//                showQuickToast("Request is successfully sent to the device")
            } catch (e: IOException) {
                Log.e("BluetoothReceiver", "Data send failed", e)
                showQuickToast("Failed to send data")
                startReconnection() // Attempt to reconnect if sending fails
            }
        }
    }

    fun setupButton(button: Button, message: String) {
        button.setOnClickListener {
            if(!isButtonPressed){
                coroutineScope.launch {
                    HomeViewModel.liveData.postValue(emptyList())
                    sendData(message)
                    delay(10)
                    isButtonPressed = true
                }
                Log.d("BluetoothReceiver", "The sendData is called")
            }else{
                showQuickToast( "please wait...")
                sendData("Cancel Chart\n")
                isButtonPressed = false
            }
        }
    }

    private fun calculateCRC32(data: ByteArray): Long {
        val crc32 = CRC32()
        crc32.update(data)
        return crc32.value
    }

    private fun closeSocket() {
        try {
            socket?.close()
        } catch (e: IOException) {
            Log.e("BluetoothReceiver", "Error closing socket", e)
        } finally {
            isConnected = false
            socket = null
            inputStream = null
            outputStream = null
        }
    }

    companion object {
        private const val MY_UUID = "00001101-0000-1000-8000-00805F9B34FB"
        var isButtonPressed = false
    }
}