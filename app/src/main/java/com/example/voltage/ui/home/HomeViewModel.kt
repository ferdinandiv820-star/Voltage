package com.example.voltage.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class HomeViewModel : ViewModel() {

    private val _text = MutableLiveData<String>().apply {
        value = "This is home Fragment"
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
}