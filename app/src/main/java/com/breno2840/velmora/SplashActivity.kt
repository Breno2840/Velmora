package com.breno2840.velmora

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.breno2840.velmora.ui.ExpressiveSplashScreen
import com.breno2840.velmora.ui.VelmoraExpressiveTheme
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

class SplashActivity : ComponentActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private val openHomeRunnable = Runnable { openHome() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        VelmoraUi.configure(this)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = VelmoraUi.Background
        window.navigationBarColor = VelmoraUi.Background

        setContent {
            VelmoraExpressiveTheme { ExpressiveSplashScreen() }
        }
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
