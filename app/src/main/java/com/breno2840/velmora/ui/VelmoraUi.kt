package com.breno2840.velmora.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.TextView

object VelmoraUi {
    // Deep charcoal & gold palette inspired by the Velmora redesign
    val Background = Color.rgb(14, 14, 14)       // #0E0E0E
    val Surface = Color.rgb(22, 22, 22)          // #161616
    val NavBar = Color.rgb(20, 20, 20)           // #141414
    val Raised = Color.rgb(34, 34, 34)           // #222222
    val Primary = Color.rgb(242, 201, 76)        // #F2C94C (warm gold)
    val PrimaryDark = Color.rgb(212, 168, 42)    // #D4A82A
    val OnPrimary = Color.rgb(20, 20, 20)        // #141414
    val Text = Color.rgb(245, 243, 238)          // #F5F3EE
    val Muted = Color.rgb(154, 150, 143)         // #9A968F
    val Border = Color.rgb(38, 38, 38)           // #262626
    val Track = Color.rgb(52, 52, 52)            // #343434
    val Paper = Color.rgb(250, 245, 232)         // #FAF5E8 (warm cream)
    val PaperText = Color.rgb(29, 26, 21)        // #1D1A15
    val PaperMuted = Color.rgb(110, 102, 88)     // #6E6658
    val Highlight = Color.rgb(252, 233, 159)     // #FCE99F

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun text(
        context: Context,
        value: String,
        size: Int,
        color: Int = Text,
        bold: Boolean = false,
        serif: Boolean = false
    ) = TextView(context).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        typeface = Typeface.create(
            if (serif) "serif" else "sans-serif",
            if (bold) Typeface.BOLD else Typeface.NORMAL
        )
        includeFontPadding = false
    }

    fun card(
        context: Context,
        color: Int = Surface,
        radiusDp: Int = 18,
        stroke: Boolean = false
    ) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(context, radiusDp).toFloat()
        if (stroke) setStroke(dp(context, 1), Border)
    }

    fun section(context: Context, value: String) = text(
        context, value, 10, Primary, true
    ).apply { letterSpacing = 0.14f }

    fun divider(context: Context, horizontalMarginDp: Int = 0) = View(context).apply {
        setBackgroundColor(Border)
        layoutParams = android.widget.LinearLayout.LayoutParams(-1, dp(context, 1)).apply {
            leftMargin = dp(context, horizontalMarginDp)
            rightMargin = dp(context, horizontalMarginDp)
        }
    }

    fun animatePress(view: View) {
        view.animate().cancel()
        view.scaleX = 0.96f
        view.scaleY = 0.96f
        view.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
    }
}
