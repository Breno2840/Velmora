package com.breno2840.velmora.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.widget.TextView

object VelmoraUi {
    // Material 3 Expressive palette. Android 12+ follows the device wallpaper;
    // older devices use a calm violet/blue fallback palette.
    var Background = Color.rgb((14), 14, 20)
        private set
    var Surface = Color.rgb(24, 24, 34)
        private set
    var NavBar = Color.rgb(18, 18, 26)
        private set
    var Raised = Color.rgb(36, 35, 50)
        private set
    var Primary = Color.rgb(205, 190, 255)
        private set
    var PrimaryDark = Color.rgb(178, 160, 242)
        private set
    var OnPrimary = Color.rgb(35, 28, 58)
        private set
    var Secondary = Color.rgb(190, 196, 235)
        private set
    var Tertiary = Color.rgb(240, 181, 210)
        private set
    var Text = Color.rgb(245, 242, 255)
        private set
    var Muted = Color.rgb(190, 185, 204)
        private set
    var Border = Color.rgb(68, 65, 86)
        private set
    var Track = Color.rgb(76, 72, 94)
        private set

    // Reader paper colors intentionally remain independent from app chrome.
    val Paper = Color.rgb(250, 245, 232)
    val PaperText = Color.rgb(29, 26, 21)
    val PaperMuted = Color.rgb(110, 102, 88)
    val Highlight = Color.rgb(252, 233, 159)

    var paletteChanged = false
    private var configured = false

    fun configure(context: Context) {
        val preferences = context.getSharedPreferences("velmora_ui", Context.MODE_PRIVATE)
        val dynamic = preferences.getBoolean("dynamic_colors", true) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        if (dynamic) {
            Background = systemColor(context, "system_neutral1_900", Color.rgb(18, 18, 24))
            Surface = systemColor(context, "system_neutral1_800", Color.rgb(27, 26, 34))
            NavBar = systemColor(context, "system_neutral1_900", Background)
            Raised = systemColor(context, "system_neutral1_700", Color.rgb(40, 38, 50))
            Primary = systemColor(context, "system_accent1_200", Color.rgb(205, 190, 255))
            PrimaryDark = systemColor(context, "system_accent1_300", Color.rgb(178, 160, 242))
            OnPrimary = systemColor(context, "system_accent1_900", Color.rgb(35, 28, 58))
            Secondary = systemColor(context, "system_accent2_200", Color.rgb(190, 196, 235))
            Tertiary = systemColor(context, "system_accent3_200", Color.rgb(240, 181, 210))
            Text = systemColor(context, "system_neutral1_50", Color.rgb(245, 242, 255))
            Muted = systemColor(context, "system_neutral2_300", Color.rgb(190, 185, 204))
            Border = systemColor(context, "system_neutral2_700", Color.rgb(68, 65, 86))
            Track = systemColor(context, "system_neutral2_600", Color.rgb(76, 72, 94))
        } else {
            Background = Color.rgb(18, 18, 24)
            Surface = Color.rgb(27, 26, 34)
            NavBar = Color.rgb(18, 18, 24)
            Raised = Color.rgb(40, 38, 50)
            Primary = Color.rgb(205, 190, 255)
            PrimaryDark = Color.rgb(178, 160, 242)
            OnPrimary = Color.rgb(35, 28, 58)
            Secondary = Color.rgb(190, 196, 235)
            Tertiary = Color.rgb(240, 181, 210)
            Text = Color.rgb(245, 242, 255)
            Muted = Color.rgb(190, 185, 204)
            Border = Color.rgb(68, 65, 86)
            Track = Color.rgb(76, 72, 94)
        }
        configured = true
    }

    private fun systemColor(context: Context, name: String, fallback: Int): Int {
        val id = context.resources.getIdentifier(name, "color", "android")
        return if (id != 0) runCatching { context.getColor(id) }.getOrDefault(fallback) else fallback
    }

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
        letterSpacing = if (size >= 24) -0.025f else 0f
    }

    fun card(
        context: Context,
        color: Int = Surface,
        radiusDp: Int = 24,
        stroke: Boolean = false
    ) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(context, radiusDp).toFloat()
        if (stroke) setStroke(dp(context, 1), Border)
    }

    fun pill(context: Context, color: Int = Raised) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(context, 100).toFloat()
        }

    fun section(context: Context, value: String) = text(
        context, value, 11, Secondary, true
    ).apply { letterSpacing = 0.10f }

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
        view.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
    }
}
