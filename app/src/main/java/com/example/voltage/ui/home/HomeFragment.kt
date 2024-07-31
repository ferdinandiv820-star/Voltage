package com.example.voltage.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.voltage.MainActivity
import com.example.voltage.bluetooth.BluetoothReceiver
import com.example.voltage.databinding.FragmentHomeBinding
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class HomeFragment : Fragment(), BluetoothReceiver.DataCallback {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val homeViewModel: HomeViewModel by viewModels()
    private lateinit var bluetoothReceiver: BluetoothReceiver

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        val root: View = binding.root

        // Get the BluetoothReceiver from MainActivity
        val bluetoothReceiver = (activity as MainActivity).bluetoothReceiver
        bluetoothReceiver.dataCallback = this

        // Set up the TextView
        val textView: TextView = binding.textHome
        homeViewModel.text.observe(viewLifecycleOwner) {
            textView.text = it
        }

        // Set up the Gauge ComposeView
        val composeViewGauge = binding.composeViewGauge
        composeViewGauge.setContent {
            HomeGauge(homeViewModel)
        }
        // Set up the Chart ComposeView
        val composeViewChart = binding.composeViewChart
        composeViewChart.setContent {
            VoltageChart()
        }

        return root
    }

    override fun onDataReceived(date: String, time: String, temperature: Float, voltage: Float) {
        viewLifecycleOwner.lifecycleScope.launch {
            homeViewModel.updateVoltage(voltage)
            homeViewModel.updateText(date, time, temperature)
            binding.batteryView.setBatteryLevel(voltage) // Assuming you have a batteryView in your layout
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}