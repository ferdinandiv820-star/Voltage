package com.example.voltage.ui.home

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.example.voltage.R

class BatteryView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var percent: Int = 0
    private var voltage: Float = 0f
    private var isCharging: Boolean = false
    private var isOverVoltage: Boolean = false

    // Battery border paint
    private val borderPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 8f
    }

    // Battery fill paint
    private val fillPaint = Paint().apply {
        style = Paint.Style.FILL_AND_STROKE
    }

    // Battery head paint
    private val headPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }

    private val batteryRect = RectF()
    private val headRect = RectF()
    private var borderStroke: Float = 2f
    private var radius: Float = 2f

    // Charging icon
    private var chargingBitmap: Bitmap? = null
    private val chargingRect = RectF()

    init {
        context.theme.obtainStyledAttributes(
            attrs,
            R.styleable.BatteryView,
            0, 0
        ).apply {
            try {
                percent = getInt(R.styleable.BatteryView_bv_percent, 0)
                voltage = getFloat(R.styleable.BatteryView_bv_voltage, 0f)
                isCharging = getBoolean(R.styleable.BatteryView_bv_charging, false)
            } finally {
                recycle()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Draw battery head
        canvas.drawRoundRect(headRect, radius, radius, headPaint)

        // Draw battery body
        canvas.drawRoundRect(batteryRect, radius, radius, borderPaint)

        // Draw battery level
        val levelHeight = batteryRect.height() * percent / 100
        fillPaint.color = getBatteryColor(percent)
        canvas.drawRect(
            batteryRect.left + borderStroke,
            batteryRect.bottom - levelHeight - borderStroke,
            batteryRect.right - borderStroke,
            batteryRect.bottom - borderStroke,
            fillPaint
        )

        // Draw charging icon if charging
        if (isCharging) {
            chargingBitmap?.let {
                canvas.drawBitmap(it, null, chargingRect, null)
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)

        val measureWidth = View.getDefaultSize(suggestedMinimumWidth, widthMeasureSpec)
        val measureHeight = (measureWidth * 2.5).toInt()
        setMeasuredDimension(measureWidth, measureHeight)

        radius = measureWidth * 0.05f
        borderStroke = measureWidth * 0.05f

        // Calculate battery body dimensions
        val left = borderStroke
        val top = measureHeight * 0.1f
        val right = measureWidth - borderStroke
        val bottom = measureHeight - borderStroke
        batteryRect.set(left, top, right, bottom)

        // Calculate battery head dimensions
        val headWidth = measureWidth * 0.3f
        val headHeight = measureHeight * 0.1f
        val headLeft = (measureWidth - headWidth) / 2
        val headTop = 0f
        headRect.set(headLeft, headTop, headLeft + headWidth, headTop + headHeight)

        // Calculate charging icon dimensions
        val iconSize = measureWidth * 0.5f
        chargingRect.set(
            (measureWidth - iconSize) / 2,
            (measureHeight - iconSize) / 2,
            (measureWidth + iconSize) / 2,
            (measureHeight + iconSize) / 2
        )
    }

    private fun getBatteryColor(percent: Int): Int {
        return when {
            isOverVoltage -> Color.MAGENTA
            isCharging -> Color.parseColor("#38B9F5")//Blue
            percent > 75 -> Color.GREEN
            percent in 0..75 -> Color.parseColor("#FFEB0F")//yellow
            else -> Color.parseColor("#FF320F")//red
        }
    }

    fun setBatteryLevel(voltage: Float) {
        this.voltage = voltage
        this.percent = calculateBatteryPercentage(voltage)
        this.isCharging = voltage in 12.7f..14.4f
        this.isOverVoltage = voltage > 14.4f
        invalidate()
    }

    private fun calculateBatteryPercentage(voltage: Float): Int {
        return when {
            voltage <= 11.5f -> 0
            voltage < 12.5f -> {
                // Linear interpolation between 0% (11.5V) and 75% (12.5V)
                ((voltage - 11.5f) / (12.5f - 11.5f) * 75).toInt()
            }
            voltage < 12.7f -> {
                // Linear interpolation between 75% (12.5V) and 100% (12.7V)
                (75 + (voltage - 12.5f) / (12.7f - 12.5f) * 25).toInt()
            }
            else -> 100
        }.coerceIn(0, 100) // Ensure the percentage is between 0 and 100
    }
}