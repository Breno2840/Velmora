package com.breno2840.velmora

import android.app.Activity
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.breno2840.velmora.data.MangaItem
import com.breno2840.velmora.data.MangaLibraryStore
import kotlin.math.abs

class ReaderActivity : Activity() {
    private lateinit var manga: MangaItem
    private lateinit var image: ImageView
    private lateinit var topBar: View
    private lateinit var bottomBar: View
    private var page = 0
    private var downX = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        val id = intent.getStringExtra(EXTRA_ID) ?: run { finish(); return }
        manga = MangaLibraryStore.find(this, id) ?: run { finish(); return }
        if (manga.pageFiles.isEmpty()) { finish(); return }
        page = manga.lastPage.coerceIn(0, manga.pageFiles.lastIndex)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { downX = event.x; true }
                    MotionEvent.ACTION_UP -> {
                        val delta = event.x - downX
                        if (abs(delta) > dp(48)) {
                            if (delta < 0) nextPage() else previousPage()
                        } else if (event.x < width * 0.32f) previousPage()
                        else if (event.x > width * 0.68f) nextPage()
                        else toggleBars()
                        true
                    }
                    else -> true
                }
            }
        }
        root.addView(image, FrameLayout.LayoutParams(-1, -1))
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14)); setBackgroundColor(0x99000000.toInt())
        }
        val back = TextView(this).apply {
            text = "‹"; textSize = 32f; setTextColor(Color.WHITE)
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = manga.title; textSize = 14f; setTextColor(Color.WHITE); maxLines = 1
        }
        top.addView(back, LinearLayout.LayoutParams(dp(42), -2))
        top.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        val count = TextView(this).apply { setTextColor(Color.WHITE); textSize = 12f; tag = "page_counter" }
        top.addView(count)
        topBar = top
        root.addView(topBar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        val bottom = LinearLayout(this).apply {
            gravity = Gravity.CENTER; setPadding(dp(18), dp(12), dp(18), dp(18))
            setBackgroundColor(0x99000000.toInt())
        }
        bottom.addView(control("‹") { previousPage() }, LinearLayout.LayoutParams(dp(64), dp(44)))
        bottom.addView(control("›") { nextPage() }, LinearLayout.LayoutParams(dp(64), dp(44)))
        bottomBar = bottom
        root.addView(bottomBar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
        renderPage()
    }

    private fun renderPage() {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(manga.pageFiles[page], bounds)
        var sample = 1
        while (bounds.outWidth / sample > 1800 || bounds.outHeight / sample > 1800) sample *= 2
        image.setImageBitmap(BitmapFactory.decodeFile(manga.pageFiles[page],
            BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }))
        (topBar as LinearLayout).findViewWithTag<TextView>("page_counter").text =
            "${page + 1} / ${manga.pageFiles.size}"
        MangaLibraryStore.updateProgress(this, manga.id, page)
    }

    private fun nextPage() { if (page < manga.pageFiles.lastIndex) { page++; renderPage() } }
    private fun previousPage() { if (page > 0) { page--; renderPage() } }
    private fun toggleBars() {
        val show = topBar.visibility != View.VISIBLE
        topBar.visibility = if (show) View.VISIBLE else View.GONE
        bottomBar.visibility = if (show) View.VISIBLE else View.GONE
    }
    private fun control(symbol: String, action: () -> Unit) = TextView(this).apply {
        text = symbol; textSize = 30f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        setOnClickListener { action() }
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object { const val EXTRA_ID = "manga_id" }
}
