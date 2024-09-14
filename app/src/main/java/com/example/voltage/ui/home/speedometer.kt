package com.example.voltage.ui.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.github.anastr.speedviewlib.DeluxeSpeedView
import com.github.anastr.speedviewlib.Gauge
import com.github.anastr.speedviewlib.Speedometer
import com.github.anastr.speedviewlib.components.Section
import com.github.anastr.speedviewlib.components.Style
import com.github.anastr.speedviewlib.components.indicators.Indicator

@Composable
fun HomeGauge(homeViewModel: HomeViewModel) {
    val voltage by homeViewModel.voltage.observeAsState(initial = 7.00f)
    AndroidView(
        factory = { context ->
            DeluxeSpeedView(context).apply {
                speedometerMode = Speedometer.Mode.NORMAL
                speedTextPosition = Gauge.Position.BOTTOM_CENTER
                setIndicator(Indicator.Indicators.KiteIndicator)
                indicator.width = 50f
//                    setPointerColor(android.graphics.Color.parseColor("#EEFF41"))
//                    setSpeedometerColor(android.graphics.Color.parseColor("#07C310"))
                indicator.color = android.graphics.Color.parseColor("#291949")
                isWithIndicatorLight = false
                indicatorLightColor = android.graphics.Color.parseColor("#BB0000FF")
                unit = "VOLTS"
                speedTextColor = android.graphics.Color.parseColor("#291949")
                speedBackgroundColor = android.graphics.Color.parseColor("#F9FFFC")
                unitTextColor = android.graphics.Color.parseColor("#291949")
                textColor = android.graphics.Color.parseColor("#291949")
                textSize = 55f
                speedTextSize = 150f
                unitTextSize = 55f
                unitUnderSpeedText = true
                centerCircleRadius = 15f
                centerCircleColor = android.graphics.Color.parseColor("#F3F3F3")
                markColor = android.graphics.Color.parseColor("#291949")
//                    tickNumber = 10
                minSpeed = 7f
                maxSpeed = 16f
                backgroundCircleColor = android.graphics.Color.parseColor("#F9FFFC")
                speedTo(voltage, 100) // Example of setting the speed
                setTrembleData(0.0002f, 1000000)

                clearSections()
                val section1 = Section(
                    0f, // Start position
                    0.52f, // End position
                    android.graphics.Color.parseColor("#FF320F"), // Color of the section
                    this.speedometerWidth, // Speedometer width
                    Style.BUTT
                )
                this.addSections(section1)

                val section2 = Section(
                    0.52f, // Start position
                    0.61f, // End position
                    android.graphics.Color.parseColor("#FFEB0F"), // Color of the section
                    this.speedometerWidth, // Speedometer width
                    Style.BUTT
                )
                this.addSections(section2)

                val section3 = Section(
                    0.61f, // Start position
                    0.825f, // End position
                    android.graphics.Color.parseColor("#64FF0F"), // Color of the section
                    this.speedometerWidth, // Speedometer width
                    Style.BUTT
                )
                this.addSections(section3)

                val section4 = Section(
                    0.825f, // Start position
                    1f, // End position
                    android.graphics.Color.parseColor("#FF320F"), // Color of the section
                    this.speedometerWidth, // Speedometer width
                    Style.BUTT
                )
                this.addSections(section4)
            }
        },
        update = { speedometer ->
            speedometer.speedTo(voltage, 100) // Update the speed when voltage changes
        },
        modifier = Modifier.fillMaxWidth()
    )
}