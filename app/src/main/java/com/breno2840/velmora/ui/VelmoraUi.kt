package com.breno2840.velmora.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.TextView

object VelmoraUi {
    val Background = Color.rgb(15, 16, 19)
    val Surface = Color.rgb(27, 29, 33)
    val Raised = Color.rgb(39, 41, 46)
    val Primary = Color.rgb(211, 181, 143)
    val OnPrimary = Color.rgb(28, 25, 22)
    val Text = Color.rgb(244, 240, 234)
    val Muted = Color.rgb(169, 165, 158)
    val Border = Color.rgb(52, 53, 58)

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun text(
        context: Context,
        value: String,
        size: Int,
        color: Int = Text,
        bold: Boolean = false
    ) = TextView(context).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        includeFontPadding = false
    }

    fun card(
        context: Context,
        color: Int = Surface,
        radiusDp: Int = 20,
        stroke: Boolean = false
    ) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(context, radiusDp).toFloat()
        if (stroke) setStroke(dp(context, 1), Border)
    }

    fun section(context: Context, value: String) = text(
        context, value, 10, Primary, true
    ).apply { letterSpacing = 0.15f }

    fun divider(context: Context) = View(context).apply {
        setBackgroundColor(Border)
        layoutParams = android.widget.LinearLayout.LayoutParams(-1, dp(context, 1)).apply {
            leftMargin = dp(context, 4)
            rightMargin = dp(context, 4)
        }
    }
}
