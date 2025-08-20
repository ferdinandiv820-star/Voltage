package com.example.voltage.ui.setting

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.voltage.MainActivity
import com.example.voltage.R
import com.example.voltage.bluetooth.BluetoothReceiver
import com.example.voltage.bluetooth.BluetoothHandler
import com.example.voltage.bluetooth.BluetoothReceiver.Companion.isButtonPressed
import com.example.voltage.databinding.FragmentSettingBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.*

class SettingFragment : Fragment() {

    private var _binding: FragmentSettingBinding? = null
    private lateinit var bluetoothReceiver: BluetoothReceiver
    private lateinit var bluetoothHandler: BluetoothHandler
    private val coroutineScope = CoroutineScope(Dispatchers.Default)
    private var timeUpdateJob: Job? = null

    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val settingViewModel = ViewModelProvider(this)[SettingViewModel::class.java]

        _binding = FragmentSettingBinding.inflate(inflater, container, false)
        val root: View = binding.root

        val textView: TextView = binding.textSetting
        settingViewModel.text.observe(viewLifecycleOwner) {
            textView.text = it
        }
        isButtonPressed = false
        return root
    }

    @SuppressLint("SetTextI18n")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initializeBluetoothHandler()
        bluetoothReceiver = bluetoothHandler.bluetoothReceiver

        val chartPointsInput = view.findViewById<EditText>(R.id.Chart_point_input)
        val sdIntervalsInput = view.findViewById<EditText>(R.id.SD_interval)
        val sampleRateInput = view.findViewById<EditText>(R.id.sample_rate)
        val baseFrequencyInput = view.findViewById<EditText>(R.id.base_frequency)
        val baseSensitivityInput = view.findViewById<EditText>(R.id.base_sensitivity)
        val dateInput = view.findViewById<EditText>(R.id.editTextDate)
        var timeInput = view.findViewById<EditText>(R.id.editTextTime)
        val settingButton = view.findViewById<Button>(R.id.settingButton)
        val resetButton = view.findViewById<Button>(R.id.resetButton)
        val restartButton = view.findViewById<Button>(R.id.restartButton)
        val textDeviceButton = view.findViewById<TextView>(R.id.textViewDeviceButton)
        val textValueButton = view.findViewById<TextView>(R.id.textViewValueButton)
        val savedValues = loadValues()

        setCurrentDateTime(dateInput, timeInput)

        chartPointsInput.setText(savedValues["chart_points"])
        sdIntervalsInput.setText(savedValues["sd_intervals"])
        sampleRateInput.setText(savedValues["sample_rate"])
        baseFrequencyInput.setText(savedValues["base_frequency"])
        baseSensitivityInput.setText(savedValues["base_sensitivity"])

        addTextChangedListener(chartPointsInput, "chart_points")
        addTextChangedListener(sdIntervalsInput, "sd_intervals")
        addTextChangedListener(sampleRateInput, "sample_rate")
        addTextChangedListener(baseFrequencyInput, "base_frequency")
        addTextChangedListener(baseSensitivityInput, "base_sensitivity")

        startTimeUpdates()

        settingButton.setOnClickListener {
            timeInput = view.findViewById(R.id.editTextTime)
            val chartPointsText = chartPointsInput.text?.toString() ?: ""
            val sdIntervalsText = sdIntervalsInput.text?.toString() ?: ""
            val sampleRateText = sampleRateInput.text?.toString() ?: ""
            val baseFrequencyText = baseFrequencyInput.text?.toString() ?: ""
            val baseSensitivityText = baseSensitivityInput.text?.toString() ?: ""
            val dateText = dateInput.text?.toString()
            val timeText = timeInput.text?.toString()

            saveValues(chartPointsText, sdIntervalsText, sampleRateText, baseFrequencyText, baseSensitivityText)

            chartPointsText.let { text ->
                val chartPoints = text.toIntOrNull()
                val sdIntervals = sdIntervalsText.toIntOrNull()
                val sampleRate = sampleRateText.toIntOrNull()
                val baseFrequency = baseFrequencyText.toIntOrNull()
                var baseSensitivity = baseSensitivityText.toFloatOrNull()
                val formattedDateTime = formatDateTime(dateText, timeText)
                if (baseSensitivity != null) {
                    baseSensitivity *= 1000000
                }
//                settingButton.text = "Send!"
                bluetoothReceiver.sendData(
                    "get new data $chartPoints $sdIntervals $sampleRate $baseFrequency $baseSensitivity $formattedDateTime 100\n"
                )
                textValueButton.text = "New data is sent over"
            }
        }
        resetButton.setOnClickListener{
            chartPointsInput.setText("30")
            sdIntervalsInput.setText("30")
            sampleRateInput.setText("23256")
            baseFrequencyInput.setText("100")
            baseSensitivityInput.setText("0.005")
        }
        restartButton.setOnClickListener{
//            restartButton.text = "YES!"
            textDeviceButton.text = "Device is restarting..."
            val dateText = dateInput.text?.toString()
            val timeText = timeInput.text?.toString()
            val formattedDateTime = formatDateTime(dateText, timeText)
            bluetoothReceiver.sendData(
                "get new data 30 30 23256 100 50000 $formattedDateTime 1367\n"
            )
            coroutineScope.launch {
                delay(5000)
                chartPointsInput.setText("30")
                sdIntervalsInput.setText("30")
                sampleRateInput.setText("23256")
                baseFrequencyInput.setText("100")
                baseSensitivityInput.setText("0.005")
            }
        }
    }

    private fun initializeBluetoothHandler() {
        val mainActivity = activity as? MainActivity
        mainActivity?.let {
            bluetoothHandler = it.bluetoothHandler
        }
    }

    private fun startTimeUpdates() {
        timeUpdateJob = coroutineScope.launch(Dispatchers.Main) {
            while (isActive) {
                updateTime()
                delay(1000) // Update every second
            }
        }
    }

    private fun updateTime() {
        val calendar = Calendar.getInstance()
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val currentTime = timeFormat.format(calendar.time)
        binding.editTextTime.setText(currentTime) // Assuming editTextTime is your EditText for time input
    }

    private fun addTextChangedListener(editText: EditText, key: String) {
        editText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val sharedPref = activity?.getPreferences(Context.MODE_PRIVATE) ?: return
                sharedPref.edit().putString(key, s.toString()).apply()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun formatDateTime(dateText: String?, timeText: String?): String {
        val date = dateText?.replace("/", "")
        val time = timeText?.replace(":", "")
        return "${date ?: "00000000"}${time ?: "000000"}"
    }

    private fun saveValues(
        points: String, intervals: String, rate: String, frequency: String, sensitivity: String
    ) {
        val sharedPref = activity?.getPreferences(Context.MODE_PRIVATE) ?: return
        with(sharedPref.edit()) {
            putString("chart_points", points)
            putString("sd_intervals", intervals)
            putString("sample_rate", rate)
            putString("base_frequency", frequency)
            putString("base_sensitivity", sensitivity)
            apply()
        }
    }

    private fun loadValues(): Map<String, String> {
        val sharedPref = activity?.getPreferences(Context.MODE_PRIVATE) ?: return emptyMap()
        return mapOf(
            "chart_points" to (sharedPref.getString("chart_points", "30") ?: "30"),
            "sd_intervals" to (sharedPref.getString("sd_intervals", "30") ?: "30"),
            "sample_rate" to (sharedPref.getString("sample_rate", "23256") ?: "23256"),
            "base_frequency" to (sharedPref.getString("base_frequency", "100") ?: "100"),
            "base_sensitivity" to (sharedPref.getString("base_sensitivity", "0.005") ?: "0.005")
        )
    }

    private fun setCurrentDateTime(dateInput: EditText, timeInput: EditText) {
        val calendar = Calendar.getInstance()

        val dateFormat = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

        dateInput.setText(dateFormat.format(calendar.time))
        timeInput.setText(timeFormat.format(calendar.time))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        timeUpdateJob?.cancel()
        _binding = null
    }
}