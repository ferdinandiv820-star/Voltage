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

    private val REQUEST_CODE_BLUETOOTH = 1
    lateinit var bluetoothReceiver: BluetoothReceiver
    private var isConnected = false
    private var job: Job? = null

    fun initializeReceiver() {
        bluetoothReceiver = BluetoothReceiver(activity, "E0:E2:E6:22:46:F2")
    }

    fun checkBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(activity, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.BLUETOOTH_CONNECT), REQUEST_CODE_BLUETOOTH)
                return
            } else {
                checkBluetoothState()
            }
        } else {
            checkBluetoothState()
        }
    }

    fun handlePermissionsResult(requestCode: Int, grantResults: IntArray) {
        if (requestCode == REQUEST_CODE_BLUETOOTH) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                checkBluetoothState()
            } else {
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(
                        activity,
                        "Bluetooth permission is required to proceed.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun checkBluetoothState() {
        val bluetoothManager = activity.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val bluetoothAdapter = bluetoothManager.adapter
        if (bluetoothAdapter == null) {
            CoroutineScope(Dispatchers.Main).launch {
                Toast.makeText(
                    activity,
                    "Bluetooth is not supported on this device.",
                    Toast.LENGTH_LONG
                ).show()
            }
            activity.finishAffinity()
        } else if (!bluetoothAdapter.isEnabled) {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            resultLauncher.launch(enableBtIntent)
        } else {
            connectBluetoothReceiver()
        }
    }

    fun handleActivityResult(resultCode: Int) {
        if (resultCode == Activity.RESULT_OK) {
            connectBluetoothReceiver()
        } else {
            CoroutineScope(Dispatchers.Main).launch {
                Toast.makeText(activity, "Bluetooth must be enabled to proceed.", Toast.LENGTH_LONG)
                    .show()
            }
            checkBluetoothState()
        }
    }

    private fun connectBluetoothReceiver() {
        initializeReceiver()
        bluetoothReceiver.setConnectionCallback(object : BluetoothReceiver.ConnectionCallback {
            override fun onConnected() {
                isConnected = true
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(activity, "Connected to Bluetooth device", Toast.LENGTH_SHORT)
                        .show()
                }
            }

            override fun onDisconnected() {
                isConnected = false
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(
                        activity,
                        "Disconnected from Bluetooth device",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                // Attempt to reconnect
                reconnect()
            }

            override fun onConnectionFailed() {
                isConnected = false
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(
                        activity,
                        "Failed to connect to Bluetooth device",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                // Attempt to reconnect
                reconnect()
            }
        })
        bluetoothReceiver.connect()
    }

    private fun reconnect() {
        if(!isConnected){
            isConnected = true
        }
        // Wait for a short time before attempting to reconnect
        activity.runOnUiThread {
            CoroutineScope(Dispatchers.Main).launch {
                Toast.makeText(activity, "Attempting to reconnect...", Toast.LENGTH_SHORT).show()
            }
        }

        // Use a coroutine for reconnecting
        job = CoroutineScope(Dispatchers.IO).launch {
            delay(500)
            withContext(Dispatchers.Main) {
                bluetoothReceiver.connect()
            }
        }
    }

    fun onResume() {
        isConnected = true
        val bluetoothManager = activity.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val bluetoothAdapter = bluetoothManager.adapter
        if (!bluetoothAdapter.isEnabled) {
            CoroutineScope(Dispatchers.Main).launch {
                Toast.makeText(activity, "Bluetooth has been turned off.", Toast.LENGTH_LONG).show()
            }
            checkBluetoothState()
        } else if (!isConnected) {
            connectBluetoothReceiver()
        }
    }

    fun onDestroy() {
        isConnected = false
        bluetoothReceiver.disconnect() // Make sure to disconnect
        job?.cancel() // Cancel the coroutine job if it's active
    }
}