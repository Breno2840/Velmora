package com.breno2840.velmora

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.core.view.WindowCompat
import com.breno2840.velmora.ui.VelmoraUi

class SplashActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val openHomeRunnable = Runnable { openHome() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        VelmoraUi.configure(this)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = VelmoraUi.Background
        window.navigationBarColor = VelmoraUi.Background

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(VelmoraUi.Background)
            setPadding(dp(28), dp(28), dp(28), dp(28))
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_velmora)
            contentDescription = "Velmora"
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(22), dp(22), dp(22), dp(22))
            background = VelmoraUi.card(this@SplashActivity, VelmoraUi.Raised, 28, true)
            clipToOutline = true
            alpha = 0f
            scaleX = 0.82f
            scaleY = 0.82f
        }
        root.addView(logo, LinearLayout.LayoutParams(dp(112), dp(112)))
        root.addView(VelmoraUi.text(this, "V E L M O R A", 27, VelmoraUi.Text, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.18f
            alpha = 0f
            translationY = dp(14).toFloat()
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(26) })
        root.addView(VelmoraUi.text(this, "Suas histórias, no seu ritmo.", 14, VelmoraUi.Muted).apply {
            gravity = Gravity.CENTER
            alpha = 0f
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })
        root.addView(ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(VelmoraUi.Primary)
            alpha = 0f
        }, LinearLayout.LayoutParams(dp(28), dp(28)).apply { topMargin = dp(38) })
        setContentView(root)

        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650).start()
        root.getChildAt(1).animate().alpha(1f).translationY(0f).setDuration(550).setStartDelay(180).start()
        root.getChildAt(2).animate().alpha(1f).setDuration(500).setStartDelay(350).start()
        root.getChildAt(3).animate().alpha(0.8f).setDuration(400).setStartDelay(500).start()
        handler.postDelayed(openHomeRunnable, 1500L)
    }

    private fun openHome() {
        if (isFinishing || isDestroyed) return
        startActivity(Intent(this, MainActivity::class.java))
        finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    override fun onDestroy() {
        handler.removeCallbacks(openHomeRunnable)
        super.onDestroy()
    }

    private fun dp(value: Int) = VelmoraUi.dp(this, value)
}
