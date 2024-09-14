package com.example.voltage.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Data class to hold time and voltage
data class VoltageDataPoint(val time: String, val voltage: Float)

class HomeViewModel : ViewModel() {

    //val _voltageDataPoints = MutableLiveData<List<VoltageDataPoint>>(emptyList())
    val voltageDataPoints: LiveData<List<VoltageDataPoint>> = liveData

    private val _text = MutableLiveData<String>().apply {
        value = "ERROR!"
    }
    val text: LiveData<String> = _text

    private val _voltage = MutableLiveData<Float>()
    val voltage: LiveData<Float> = _voltage

    suspend fun updateVoltage(newVoltage: Float) {
        withContext(Dispatchers.Main) {
            _voltage.value = newVoltage
        }
    }

    suspend fun updateText(date: String, time: String, temperature: Float) {
        withContext(Dispatchers.Main) {
            _text.value = "$date, $time, $temperature°C"
        }
    }

    fun updateVoltageChart(time: String, voltage: Float) {
        viewModelScope.launch {
            liveData.value =
                liveData.value?.plus(listOf(VoltageDataPoint(time, voltage)))
        }
    }

    companion object {
        val liveData = MutableLiveData<List<VoltageDataPoint>>(emptyList())
    }
}