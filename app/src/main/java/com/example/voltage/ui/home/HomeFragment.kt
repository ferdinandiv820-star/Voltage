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
import com.example.voltage.R
import com.example.voltage.bluetooth.BluetoothHandler
import com.example.voltage.bluetooth.BluetoothReceiver
import com.example.voltage.databinding.FragmentHomeBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class HomeFragment : Fragment(), BluetoothReceiver.DataCallback {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var bluetoothReceiver: BluetoothReceiver

    private val homeViewModel: HomeViewModel by viewModels()
    private lateinit var bluetoothHandler: BluetoothHandler

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?):
            View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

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
            VoltageChart()
        }

        // Initialize BluetoothHandler after the view is created
        initializeBluetoothHandler()
        bluetoothReceiver = BluetoothReceiver(requireContext(), "E0:E2:E6:22:46:F2")
        setupFAB()
    }

    private fun initializeBluetoothHandler() {
        val mainActivity = activity as? MainActivity
        mainActivity?.let {
            bluetoothHandler = it.bluetoothHandler
            bluetoothHandler.bluetoothReceiver.dataCallback = this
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

    private fun setupFAB() {
        binding.fab.setOnClickListener { view ->
            val text = "Are you seeking Help for no reason... !"
            Snackbar.make(view, text, Snackbar.LENGTH_SHORT).setAnchorView(R.id.fab).show()
//            if (BluetoothReceiver.isConnected) {
//                if (bluetoothReceiver.outputStream != null) {
//                    viewLifecycleOwner.lifecycleScope.launch {
//                        bluetoothReceiver.sendData(bluetoothReceiver.message)
//                        Log.e("HomeFragment", "the sendData is called")
//                        Toast.makeText(
//                            requireContext(),
//                            "the sendData is called",
//                            Toast.LENGTH_SHORT
//                        ).show()
//                    }
//                } else {
//                    Log.e("HomeFragment", "the outputStream is null")
//                    Toast.makeText(requireContext(), "the outputStream is null", Toast.LENGTH_SHORT)
//                        .show()
//                }
//            } else {
//                Log.e("HomeFragment", "Not connected to Bluetooth device")
//                Toast.makeText(
//                    requireContext(),
//                    "Not connected to Bluetooth device",
//                    Toast.LENGTH_SHORT
//                ).show()
//            }
        }
    }
    override fun onResume() {
        super.onResume()
        bluetoothHandler.onResume() // Ensure Bluetooth is checked and connected
    }

    override fun onPause() {
        super.onPause()
        bluetoothHandler.onDestroy() // Clean up when fragment is paused
    }
}