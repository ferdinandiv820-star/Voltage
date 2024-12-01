package com.example.voltage.ui.home

import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.LimitLine
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import java.text.DecimalFormat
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
                    granularity = 0.001f // Interval between labels
                    valueFormatter = YAxisValueFormatter() // Set custom formatter for y-axis
//                    axisMinimum = 7.00f // Set the minimum value of the y-axis
//                    axisMaximum = 16.00f // Set the minimum value of the y-axis
                }

                axisRight.isEnabled = false
                legend.isEnabled = true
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
    var minEntry: Float? = null
    var maxEntry: Float? = null
    val reversedDataPoints = voltageDataPoints.asReversed()
//    var midnightFlag = 0

    // Variables to track the day offset and previous time
    var dayOffset = 0L
    var previousTimeInMillis: Long? = null

    for (dataPoint in reversedDataPoints) {
        val timeInMillis = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).parse(dataPoint.time)?.time ?: 0

        if (previousTimeInMillis != null) {
            if (timeInMillis < previousTimeInMillis) {
                 dayOffset = 24 * 60 * 60 * 1000 // Add 24 hours
            }
        }

        val adjustedTimeInMillis = timeInMillis + dayOffset
        entries.add(Entry(adjustedTimeInMillis.toFloat(), dataPoint.voltage))

        // Update min and max entries
        if (minEntry == null || dataPoint.voltage < minEntry) {
            minEntry = dataPoint.voltage
        }
        if (maxEntry == null || dataPoint.voltage > maxEntry) {
            maxEntry = dataPoint.voltage
        }

        previousTimeInMillis = timeInMillis
    }

    val dataSet = LineDataSet(entries, "Voltage (V)").apply {
        this.color = color
        lineWidth = 2f
        setDrawCircles(true)
        setDrawValues(false)
        mode = LineDataSet.Mode.HORIZONTAL_BEZIER
    }

    axisLeft.removeAllLimitLines()
    var threshold = 0.1f
    val diff = maxEntry?.minus(minEntry!!)
    if (diff != null) {
        threshold = if (diff < 0.1) {
            0.1f
        } else {
            (diff * 0.25).toFloat()
        }
    }

    // Create LimitLines for min and max entries
        minEntry?.let {
            val minLimitLine = LimitLine(it, "Min: $it").apply {
                lineColor = android.graphics.Color.argb(50,255,0,128) // Set color for min line
                textColor = android.graphics.Color.rgb(182,32,32) // Set color for text
                textSize = 12f // Set text size
                lineWidth = 2f // Set line width
                labelPosition = LimitLine.LimitLabelPosition.LEFT_BOTTOM
            }
            axisLeft.addLimitLine(minLimitLine)
            axisLeft.axisMinimum = it - threshold
        }

    maxEntry?.let {
        val maxLimitLine = LimitLine(it, "Max: $it").apply {
            lineColor = android.graphics.Color.argb(50,0,255,128) // Set color for max line
            textColor = android.graphics.Color.rgb(43,85,19) // Set color for text
            textSize = 12f // Set text size
            lineWidth = 2f // Set line width
            labelPosition = LimitLine.LimitLabelPosition.RIGHT_TOP
        }
        axisLeft.addLimitLine(maxLimitLine)
        axisLeft.axisMaximum = it + threshold
    }

    val lineData = LineData(dataSet)
    this.data = lineData // Set the new data
    this.invalidate() // Refresh the chart to show changes
}

private class TimeAxisValueFormatter : ValueFormatter() {
    private val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun getFormattedValue(value: Float): String {
        return dateFormat.format(Date(value.toLong()))
    }
}

private class YAxisValueFormatter : ValueFormatter() {
    private val decimalFormat = DecimalFormat("#.##") // Format to one decimal place

    override fun getFormattedValue(value: Float): String {
        return decimalFormat.format(value)
    }
}

@Composable
fun VoltageChart(homeViewModel: HomeViewModel) {
    VoltageChartHome(homeViewModel)
}