package com.example.voltage.ui.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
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

var randomColor = android.graphics.Color.rgb(100,100,100)

//@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VoltageChartHome(homeViewModel: HomeViewModel) {
    val voltageDataPoints by homeViewModel.voltageDataPoints.observeAsState(emptyList())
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
                    axisLineWidth = 2.5f
                    valueFormatter = TimeAxisValueFormatter()
                    labelRotationAngle = -45f
                }

                axisLeft.apply {
                    axisLineWidth = 2.5f
                    axisLineColor = android.graphics.Color.BLACK
                    labelCount = 6
                    setDrawGridLines(true)
                    isGranularityEnabled = false // Allow automatic granularity adjustment
                }

                axisRight.isEnabled = false
                legend.isEnabled = true

//                randomColor = android.graphics.Color.rgb(
//                    (0..255).random(),
//                    (0..255).random(),
//                    (0..255).random()
//                )
//                randomColor = android.graphics.Color.rgb(14, 122, 13) //XBOX green
//                randomColor = android.graphics.Color.rgb(255, 27, 45) //Opera Red
                randomColor = android.graphics.Color.rgb(90, 79, 207) //Iris Blue
            }
        },
        update = { chart ->
            chart.data?.clearValues()
            if (voltageDataPoints.isNotEmpty()) {
                chart.setData(voltageDataPoints, randomColor) // Pass the LiveData to setData
                chart.invalidate() // Refresh the chart
            }
        }
    )
}

private fun LineChart.setData(voltageDataPoints: List<VoltageDataPoint>, color: Int) {

    this.data?.clearValues()

    val entries = ArrayList<Entry>()
    val reversedDataPoints = voltageDataPoints.asReversed()

    for (dataPoint in reversedDataPoints) {
        // Assuming time is in a format that can be converted to milliseconds
        val timeInMillis = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).parse(dataPoint.time)?.time ?: 0
        entries.add(Entry(timeInMillis.toFloat(), dataPoint.voltage))
//        Log.d("timeMillis", timeInMillis.toString())
    }

    val dataSet = LineDataSet(entries, "Voltage (V)").apply {
        this.color = color
        lineWidth = 2f
        setDrawCircles(true)
        setDrawValues(false)
        mode = LineDataSet.Mode.HORIZONTAL_BEZIER
    }

    // Reset the chart's data
    val lineData = LineData(dataSet)
    this.data = lineData // Set the new data
}

private class TimeAxisValueFormatter : ValueFormatter() {
    private val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun getFormattedValue(value: Float): String {
        return dateFormat.format(Date(value.toLong()))
    }
}

@Composable
fun VoltageChart(homeViewModel: HomeViewModel) {
    VoltageChartHome(homeViewModel)
}