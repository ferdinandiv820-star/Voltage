package com.example.voltage.ui.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random

@Composable
fun VoltageChartHome() {
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        factory = { context ->
            LineChart(context).apply {
                description.isEnabled = false
                setTouchEnabled(true)
                isDragEnabled = true
                setScaleEnabled(true)
                setPinchZoom(true)

                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    valueFormatter = TimeAxisValueFormatter()
                    labelRotationAngle = 45f
                }

                axisLeft.apply {
                    axisMinimum = 0f
                    axisMaximum = 5f
                    axisLineWidth = 2f
                    axisLineColor = android.graphics.Color.BLACK
                    labelCount = 6
                }

                axisRight.isEnabled = false
                legend.isEnabled = true

                setData()
            }
        },
        update = { chart ->
            chart.invalidate()
        }
    )
}

private fun LineChart.setData() {
    val entries = ArrayList<Entry>()
    val calendar = Calendar.getInstance()
    calendar.add(Calendar.HOUR, -3) // Start from 3 hours ago

    for (i in 0 until 180) { // 180 minutes = 3 hours
        val voltage = Random.nextDouble(3.0, 4.5).toFloat() // Random voltage between 3.0V and 4.5V
        entries.add(Entry(calendar.timeInMillis.toFloat(), voltage))
        calendar.add(Calendar.MINUTE, 1)
    }

    val dataSet = LineDataSet(entries, "Voltage (V)").apply {
        color = android.graphics.Color.BLUE
        lineWidth = 2f
        setDrawCircles(false)
        setDrawValues(false)
        mode = LineDataSet.Mode.CUBIC_BEZIER
    }

    val lineData = LineData(dataSet)
    data = lineData
}

private class TimeAxisValueFormatter : ValueFormatter() {
    private val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun getFormattedValue(value: Float): String {
        return dateFormat.format(Date(value.toLong()))
    }
}

@Composable
fun VoltageChart() {
    VoltageChartHome()
}