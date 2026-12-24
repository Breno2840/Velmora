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

/** Lightweight mesh-based page curl overlay used by the image reader. */
class PageCurlView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private var currentPage: Bitmap? = null
    private var nextPage: Bitmap? = null
    private var towardLeft = true

    var progress: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val columns = 32
    private val rows = 1
    private val vertices = FloatArray((columns + 1) * (rows + 1) * 2 * 2)

    init {
        setLayerType(View.LAYER_TYPE_HARDWARE, null)
        isClickable = false
        isFocusable = false
    }

    fun startTurn(current: Bitmap, next: Bitmap, forward: Boolean) {
        currentPage = current
        nextPage = next
        towardLeft = forward
        progress = 0f
        visibility = VISIBLE
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val current = currentPage ?: return
        val next = nextPage ?: return
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(next, null, fittedRect(next), bitmapPaint)
        val rect = fittedRect(current)
        val angle = progress * (Math.PI.toFloat() / 2f)
        val compression = kotlin.math.cos(angle)
        val travel = rect.width() * progress
        val bend = kotlin.math.sin(angle) * rect.height() * 0.055f
        for (column in 0..columns) {
            val fraction = column.toFloat() / columns
            val sourceX = rect.left + rect.width() * fraction
            val relativeX = sourceX - rect.left
            val mappedX = if (towardLeft) rect.left + (relativeX - travel) * compression
                else rect.right - (rect.width() - relativeX - travel) * compression
            val curve = kotlin.math.sin(fraction * Math.PI).toFloat() * bend
            val topIndex = column * 2
            vertices[topIndex] = mappedX
            vertices[topIndex + 1] = rect.top + curve
            vertices[(columns + 1) * 2 + topIndex] = mappedX
            vertices[(columns + 1) * 2 + topIndex + 1] = rect.bottom - curve
        }
        canvas.drawBitmapMesh(current, columns, rows, vertices, 0, null, 0, bitmapPaint)
        val foldX = if (towardLeft) rect.right - travel else rect.left + travel
        val shadowWidth = (width * 0.075f).coerceAtLeast(18f)
        shadePaint.shader = LinearGradient(foldX - shadowWidth, 0f, foldX + shadowWidth, 0f,
            intArrayOf(0x00000000, 0x66000000, 0x22000000, 0x00000000),
            floatArrayOf(0f, 0.42f, 0.62f, 1f), Shader.TileMode.CLAMP)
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