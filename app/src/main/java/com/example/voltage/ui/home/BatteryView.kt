package com.example.voltage.ui.home

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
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
    private val poleRect1 = RectF()
    private val poleRect2 = RectF()
    private var borderStroke: Float = 2f
    private var radius: Float = 2f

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

    private fun getRotatedBitmap(bitmap: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply {
            postRotate(degrees)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun getBitmapFromVectorDrawable(context: Context, drawableId: Int): Bitmap {
        val drawable = ContextCompat.getDrawable(context, drawableId)
        val bitmap = Bitmap.createBitmap(
            drawable!!.intrinsicWidth,
            drawable.intrinsicHeight,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Draw battery body
        canvas.drawRoundRect(batteryRect, radius, radius, borderPaint)

        // Draw battery level
        // Calculate the maximum fill height, clamping to battery height
        val maxLevelHeight = batteryRect.height() - 2 * borderStroke
        val levelHeight = maxLevelHeight * (percent.coerceAtMost(100) / 100f)
        fillPaint.color = getBatteryColor(percent)
        canvas.drawRect(
            batteryRect.left + borderStroke,
            batteryRect.bottom - levelHeight - borderStroke,
            batteryRect.right - borderStroke,
            batteryRect.bottom - borderStroke,
            fillPaint
        )

        // Draw poles
        canvas.drawRect(poleRect1, headPaint)
        canvas.drawRect(poleRect2, headPaint)

        // Draw charging icon if charging
        if (isCharging) {
            val chargingBitmap = getBitmapFromVectorDrawable(context, R.drawable.charging)
            val rotatedBitmap = getRotatedBitmap(chargingBitmap, 0f)
            canvas.drawBitmap(rotatedBitmap, null, chargingRect, null)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)

        val measureHeight = getDefaultSize(suggestedMinimumHeight, heightMeasureSpec) * 3 // Double height
        val measureWidth = (measureHeight * 1.5).toInt() // Adjust size for car battery
        setMeasuredDimension(measureWidth, measureHeight)

        radius = measureHeight * 0.05f
        borderStroke = measureHeight * 0.1f

        // Calculate battery body dimensions
        val left = borderStroke
        val top = borderStroke
        val right = measureWidth - borderStroke
        val bottom = measureHeight * 0.9f
        batteryRect.set(left, top, right, bottom)

        // Calculate pole dimensions
        val poleWidth = measureWidth * 0.15f
        val poleHeight = measureHeight * 0.35f
        val poleLeft1 = measureWidth * 0.3f - poleWidth
        val poleLeft2 = measureWidth * 0.7f
        val poleTop = borderStroke
        poleRect1.set(poleLeft1, poleTop - poleHeight * 2f, poleLeft1 + poleWidth, poleTop)
        poleRect2.set(poleLeft2, poleTop - poleHeight * 2f, poleLeft2 + poleWidth, poleTop)

        // Calculate charging icon dimensions
        val iconSize = measureHeight * 0.5f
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