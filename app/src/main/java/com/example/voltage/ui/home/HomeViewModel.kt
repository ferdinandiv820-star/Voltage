package com.example.voltage.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Data class to hold time and voltage
data class VoltageDataPoint(val time: String, val current: Float, val voltage1: Float, val voltage2: Float, val voltage3: Float, val voltage4: Float, val voltage5: Float)

class HomeViewModel : ViewModel() {

    //val _voltageDataPoints = MutableLiveData<List<VoltageDataPoint>>(emptyList())
    val voltageDataPoints: LiveData<List<VoltageDataPoint>> = liveData

    private val _text = MutableLiveData<String>().apply {
        value = "ERROR!"
    }
    val text: LiveData<String> = _text

    private val _voltage1 = MutableLiveData<Float>()
    private val _voltage2 = MutableLiveData<Float>()
    private val _voltage3 = MutableLiveData<Float>()
    private val _voltage4 = MutableLiveData<Float>()
    private val _voltage5 = MutableLiveData<Float>()
    val voltage1: LiveData<Float> = _voltage1
    val voltage2: LiveData<Float> = _voltage2
    val voltage3: LiveData<Float> = _voltage3
    val voltage4: LiveData<Float> = _voltage4
    val voltage5: LiveData<Float> = _voltage5

    suspend fun updateVoltage(newVoltage1: Float, newVoltage2: Float, newVoltage3: Float, newVoltage4: Float, newVoltage5: Float) {
        withContext(Dispatchers.Main) {
            _voltage1.value = newVoltage1
            _voltage2.value = newVoltage2
            _voltage3.value = newVoltage3
            _voltage4.value = newVoltage4
            _voltage5.value = newVoltage5
        }
    }

    suspend fun updateText(date: String, time: String, temperature: Float) {
        withContext(Dispatchers.Main) {
            _text.value = "$date, $time, $temperature°C"
        }
    }

    fun updateVoltageChart(time: String, current: Float, voltage1: Float, voltage2: Float, voltage3: Float, voltage4: Float, voltage5: Float) {
        viewModelScope.launch {
            liveData.value =
                liveData.value?.plus(listOf(VoltageDataPoint(time, current, voltage1, voltage2, voltage3, voltage4, voltage5)))
        }
    }

    companion object {
        val liveData = MutableLiveData<List<VoltageDataPoint>>(emptyList())
    }
}