package com.example.voltage.bluetooth

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.core.app.ActivityCompat
import com.example.voltage.MainActivity
import kotlinx.coroutines.*

class BluetoothHandler(private val activity: MainActivity, private val resultLauncher: ActivityResultLauncher<Intent>) {

    private val requestCodeBluetooth = 1
    lateinit var bluetoothReceiver: BluetoothReceiver
    var isConnected = false
    private val coroutineScope = CoroutineScope(Dispatchers.Main)
    private var isBluetoothReady = false
    private val onBluetoothReadyCallbacks = mutableListOf<() -> Unit>()

    fun checkBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(activity, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.BLUETOOTH_CONNECT), requestCodeBluetooth)
                return
            }
        }
        checkBluetoothState()
    }
    private fun addOnBluetoothReadyCallback(callback: () -> Unit) {
        if (isBluetoothReady) {
            callback()
        } else {
            onBluetoothReadyCallbacks.add(callback)
        }
    }

    private fun notifyBluetoothReady() {
        isBluetoothReady = true
        onBluetoothReadyCallbacks.forEach { it() }
        onBluetoothReadyCallbacks.clear()
    }

    fun handlePermissionsResult(requestCode: Int, grantResults: IntArray) {
        if (requestCode == requestCodeBluetooth) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                checkBluetoothState()
            } else {
                coroutineScope.launch {
                    Toast.makeText(activity, "Bluetooth permission is required to proceed.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun checkBluetoothState() {
        val bluetoothManager = activity.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val bluetoothAdapter = bluetoothManager.adapter
        if (bluetoothAdapter == null) {
            coroutineScope.launch {
                Toast.makeText(activity, "Bluetooth is not supported on this device.", Toast.LENGTH_LONG).show()
            }
        } else if (!bluetoothAdapter.isEnabled) {
            coroutineScope.launch {
                Toast.makeText(activity, "Please turn on Bluetooth to continue.", Toast.LENGTH_LONG).show()
            }
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            resultLauncher.launch(enableBtIntent)
        } else {
            notifyBluetoothReady()
            connectBluetoothReceiver()
        }
    }

    fun handleActivityResult(resultCode: Int) {
        if (activity.isFinishing) return // Avoid executing logic if the activity is finishing
        if (resultCode == Activity.RESULT_OK) {
            connectBluetoothReceiver()
        } else {
            coroutineScope.launch {
                Toast.makeText(activity, "Bluetooth must be enabled to proceed.", Toast.LENGTH_LONG).show()
            }
            checkBluetoothState()
        }
    }

    fun connectBluetoothReceiver() {
        addOnBluetoothReadyCallback {
            if (!::bluetoothReceiver.isInitialized) {
                bluetoothReceiver = BluetoothReceiver(activity, "E0:E2:E6:22:54:32")
            }
            bluetoothReceiver.setConnectionCallback(object : BluetoothReceiver.ConnectionCallback {
                override fun onConnected() {
                    isConnected = true
//                    coroutineScope.launch {
//                        Toast.makeText(
//                            activity,
//                            "Connected to Bluetooth device",
//                            Toast.LENGTH_SHORT
//                        ).show()
//                    }
                }

                override fun onDisconnected() {
                    isConnected = false
//                    coroutineScope.launch {
//                        Toast.makeText(
//                            activity,
//                            "Disconnected from Bluetooth device",
//                            Toast.LENGTH_SHORT
//                        ).show()
//                    }
                    // Start reconnecting
                    bluetoothReceiver.startReconnection()
                }

                override fun onConnectionFailed() {
                    isConnected = false
//                    coroutineScope.launch {
//                        Toast.makeText(
//                            activity,
//                            "Failed to connect to Bluetooth device",
//                            Toast.LENGTH_SHORT
//                        ).show()
//                    }
                    // Start reconnecting
                    bluetoothReceiver.startReconnection()
                }
            })
            bluetoothReceiver.connect()
        }
    }

    fun onResume() {
        val bluetoothManager = activity.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val bluetoothAdapter = bluetoothManager.adapter
        if (!bluetoothAdapter.isEnabled) {
            coroutineScope.launch {
                Toast.makeText(activity, "Bluetooth has been turned off.", Toast.LENGTH_LONG).show()
            }
            checkBluetoothState()
        } else if (!isConnected) {
            connectBluetoothReceiver()
        }
    }

    fun onDestroy() {
        bluetoothReceiver.disconnect() // Clean disconnect
    }
}