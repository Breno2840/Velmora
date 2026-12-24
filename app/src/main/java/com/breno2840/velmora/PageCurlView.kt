package com.breno2840.velmora

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/** Interactive mesh-based page curl overlay used by the image reader. */
class PageCurlView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private var currentPage: Bitmap? = null
    private var nextPage: Bitmap? = null
    private var towardLeft = true
    private var lift = 0f

    var progress: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val columns = 40
    private val rows = 18
    private val vertices = FloatArray((columns + 1) * (rows + 1) * 2)

    init {
        setLayerType(View.LAYER_TYPE_HARDWARE, null)
        isClickable = false
        isFocusable = false
    }

    fun startTurn(current: Bitmap, next: Bitmap, forward: Boolean) {
        currentPage = current
        nextPage = next
        towardLeft = forward
        lift = 0f
        progress = 0f
        visibility = VISIBLE
    }

    /** Updates the fold directly from the user's finger position. */
    fun updateDrag(value: Float, verticalLift: Float) {
        progress = value
        lift = verticalLift.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val current = currentPage ?: return
        val next = nextPage ?: return
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(next, null, fittedRect(next), bitmapPaint)
        val rect = fittedRect(current)
        if (rect.isEmpty) return

        val angle = progress * (Math.PI.toFloat() / 2.0f)
        val compression = cos(angle)
        val travel = rect.width() * progress
        val bend = rect.height() * (0.035f + lift * 0.12f) * sin(angle)
        val rowStride = columns + 1

        for (row in 0..rows) {
            val rowFraction = row.toFloat() / rows
            for (column in 0..columns) {
                val fraction = column.toFloat() / columns
                val sourceX = rect.left + rect.width() * fraction
                val relativeX = sourceX - rect.left
                val mappedX = if (towardLeft) {
                    rect.left + (relativeX - travel) * compression
                } else {
                    rect.right - (rect.width() - relativeX - travel) * compression
                }
                val edgeCurve = sin(fraction * Math.PI).toFloat() * bend
                val cornerLift = sin(rowFraction * Math.PI).toFloat() *
                    lift * rect.height() * 0.045f
                val y = rect.top + rect.height() * rowFraction +
                    if (row == 0 || row == rows) edgeCurve else edgeCurve + cornerLift
                val index = (row * rowStride + column) * 2
                vertices[index] = mappedX
                vertices[index + 1] = y
            }
        }
        canvas.drawBitmapMesh(current, columns, rows, vertices, 0, null, 0, bitmapPaint)

        val foldX = if (towardLeft) rect.right - travel else rect.left + travel
        val shadowWidth = (width * (0.045f + lift * 0.055f)).coerceAtLeast(14f)
        shadePaint.shader = LinearGradient(
            foldX - shadowWidth, 0f, foldX + shadowWidth, 0f,
            intArrayOf(0x00000000, 0x88000000.toInt(), 0x33000000, 0x00000000),
            floatArrayOf(0f, 0.42f, 0.66f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(foldX - shadowWidth, rect.top, foldX + shadowWidth, rect.bottom, shadePaint)
        shadePaint.shader = null
    }

    private fun fittedRect(bitmap: Bitmap): RectF {
        if (width <= 0 || height <= 0 || bitmap.width <= 0 || bitmap.height <= 0) return RectF()
        val scale = minOf(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        val left = (width - w) / 2f
        val top = (height - h) / 2f
        return RectF(left, top, left + w, top + h)
    }
}