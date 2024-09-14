package com.example.voltage.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.voltage.MainActivity
import com.example.voltage.bluetooth.BluetoothHandler
import com.example.voltage.bluetooth.BluetoothReceiver
import com.example.voltage.databinding.FragmentHomeBinding
import kotlinx.coroutines.launch

class HomeFragment : Fragment(), BluetoothReceiver.DataCallback, BluetoothReceiver.NewDataCallback {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var bluetoothReceiver: BluetoothReceiver
    private val homeViewModel: HomeViewModel by viewModels()
    private lateinit var bluetoothHandler: BluetoothHandler

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialize BluetoothHandler after the view is created
        initializeBluetoothHandler()

        // Set up the TextView
        val textView: TextView = binding.textHome
        homeViewModel.text.observe(viewLifecycleOwner) {
            textView.text = it
        }

        // Set up the Gauge ComposeView
        binding.composeViewGauge.setContent {
            HomeGauge(homeViewModel)
        }

        // Set up the Chart ComposeView
        binding.composeViewChart.setContent {
            VoltageChart(homeViewModel)
        }

        // Setup BluetoothReceiver and its button
        bluetoothReceiver = bluetoothHandler.bluetoothReceiver
        bluetoothReceiver.setDataCallback(this)
        bluetoothReceiver.setNewDataCallback(this)
        bluetoothReceiver.setConnectionCallback(object : BluetoothReceiver.ConnectionCallback {
            override fun onConnected() {
                // Handle connected state
            }

            override fun onDisconnected() {
                // Handle disconnected state
            }

            override fun onConnectionFailed() {
                // Handle connection failure
            }
        })
        bluetoothReceiver.setupButton(binding.chartButton) // Pass the button

        // Ensure Bluetooth is connected
        bluetoothHandler.connectBluetoothReceiver()
    }

    private fun initializeBluetoothHandler() {
        val mainActivity = activity as? MainActivity
        mainActivity?.let {
            bluetoothHandler = it.bluetoothHandler
        }
    }

    override fun onDataReceived(date: String, time: String, temperature: Float, voltage: Float) {
        if (isAdded && view != null) {
            viewLifecycleOwner.lifecycleScope.launch {
                homeViewModel.updateVoltage(voltage)
                homeViewModel.updateText(date, time, temperature)
                binding.batteryView.setBatteryLevel(voltage) // Assuming you have a batteryView in your layout
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onResume() {
        super.onResume()
        bluetoothHandler.onResume()
    }

    override fun onPause() {
        super.onPause()
//        bluetoothHandler.onDestroy()
    }

    // Implement the callback method
    override fun updateVoltageChart(time: String, voltage: Float) {
        if (isAdded && view != null) {
            viewLifecycleOwner.lifecycleScope.launch {
                homeViewModel.updateVoltageChart(time, voltage)
            }
        }
    }
}