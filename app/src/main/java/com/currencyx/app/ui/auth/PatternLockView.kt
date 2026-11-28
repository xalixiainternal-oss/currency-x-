package com.currencyx.app.ui.auth

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.google.android.material.color.MaterialColors
import kotlin.math.hypot

/**
 * Minimal 3x3 pattern lock. Dots are numbered 0..8 row by row. Calls [onPatternComplete]
 * once the finger lifts with at least [minDots] dots; shorter patterns are rejected silently.
 * The owner must call [reset] or [showErrorAndReset] to accept new input afterwards.
 */
class PatternLockView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var onPatternComplete: ((List<Int>) -> Unit)? = null
    var minDots = 4

    private val selected = ArrayList<Int>()
    private var touchX = 0f
    private var touchY = 0f
    private var drawing = false
    private var error = false
    private var inputEnabled = true

    private val normalColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant)
    private val activeColor = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary)
    private val errorColor = Color.parseColor("#B3261E")

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }

    private fun cx(i: Int) = (i % 3 + 0.5f) * width / 3f
    private fun cy(i: Int) = (i / 3 + 0.5f) * height / 3f

    override fun onDraw(canvas: Canvas) {
        val color = if (error) errorColor else activeColor
        linePaint.color = color
        for (k in 0 until selected.size - 1) {
            canvas.drawLine(cx(selected[k]), cy(selected[k]), cx(selected[k + 1]), cy(selected[k + 1]), linePaint)
        }
        if (drawing && selected.isNotEmpty()) {
            val last = selected.last()
            canvas.drawLine(cx(last), cy(last), touchX, touchY, linePaint)
        }
        val base = width / 3f * 0.09f
        for (i in 0..8) {
            val on = i in selected
            dotPaint.color = if (on) color else normalColor
            canvas.drawCircle(cx(i), cy(i), if (on) base * 1.4f else base, dotPaint)
            if (on) {
                ringPaint.color = color
                canvas.drawCircle(cx(i), cy(i), base * 2.6f, ringPaint)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!inputEnabled) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                selected.clear()
                drawing = true
                touchX = e.x; touchY = e.y
                hit(e.x, e.y)?.let { add(it) }
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                touchX = e.x; touchY = e.y
                hit(e.x, e.y)?.let { if (it !in selected) add(it) }
            }
            MotionEvent.ACTION_UP -> {
                drawing = false
                performClick()
                finish()
            }
            MotionEvent.ACTION_CANCEL -> { drawing = false; reset() }
        }
        invalidate()
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private fun finish() {
        when {
            selected.isEmpty() -> reset()
            selected.size < minDots -> showErrorAndReset()
            else -> {
                inputEnabled = false
                onPatternComplete?.invoke(selected.toList())
            }
        }
    }

    private fun hit(x: Float, y: Float): Int? {
        val radius = width / 3f * 0.35f
        for (i in 0..8) if (hypot(x - cx(i), y - cy(i)) <= radius) return i
        return null
    }

    private fun add(i: Int) {
        if (selected.isNotEmpty()) {
            // Moving across a dot (e.g. 0 -> 2) also selects the one in between.
            val last = selected.last()
            val r1 = last / 3; val c1 = last % 3
            val r2 = i / 3; val c2 = i % 3
            if ((r1 + r2) % 2 == 0 && (c1 + c2) % 2 == 0) {
                val mid = ((r1 + r2) / 2) * 3 + (c1 + c2) / 2
                if (mid != i && mid !in selected) selected.add(mid)
            }
        }
        selected.add(i)
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    fun reset() {
        selected.clear()
        drawing = false
        error = false
        inputEnabled = true
        invalidate()
    }

    fun showErrorAndReset() {
        error = true
        inputEnabled = false
        invalidate()
        postDelayed({ reset() }, 600)
    }
}
