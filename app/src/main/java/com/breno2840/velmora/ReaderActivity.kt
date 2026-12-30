package com.breno2840.velmora

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.app.AlertDialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.EditText
import android.widget.SeekBar
import android.widget.ImageView
import android.text.InputType
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.breno2840.velmora.data.MangaItem
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.data.ReaderSettings
import com.breno2840.velmora.data.ReadingTracker

class ReaderActivity : Activity() {
    private lateinit var manga: MangaItem
    private lateinit var image: ImageView
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var touchMoved = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var currentScale = 1f
    private lateinit var scaleDetector: ScaleGestureDetector
    private lateinit var topBar: View
    private lateinit var bottomBar: View
    private lateinit var pageCounter: TextView
    private lateinit var pageSeekBar: SeekBar
    private var page = 0
    private var sessionStartedWithProgress = false
    private var navigatedThisSession = false
    private var rtl = false
    private var tapNavigation = true
    private var swipeNavigation = true
    private var showPageIndicator = true
    private var keepScreenOn = false
    private var fitMode = FIT_SCREEN

    private val preferences by lazy {
        getSharedPreferences("velmora_reader_${manga.id}", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        val id = intent.getStringExtra(EXTRA_ID) ?: run { finish(); return }
        manga = MangaLibraryStore.find(this, id) ?: run { finish(); return }
        if (manga.pageFiles.isEmpty()) { finish(); return }

        rtl = preferences.getBoolean(KEY_RTL, false)
        tapNavigation = false
        swipeNavigation = preferences.getBoolean(KEY_SWIPE, true)
        showPageIndicator = preferences.getBoolean(KEY_COUNTER, true)
        val globalPreferences = getSharedPreferences(ReaderSettings.PREFS, MODE_PRIVATE)
        keepScreenOn = preferences.getBoolean(
            KEY_KEEP_SCREEN_ON,
            globalPreferences.getBoolean(ReaderSettings.KEEP_SCREEN_ON, false)
        )
        fitMode = preferences.getInt(KEY_FIT, FIT_SCREEN).coerceIn(FIT_SCREEN, ORIGINAL_SIZE)
        if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        sessionStartedWithProgress = manga.hasProgress
        val savedPage = manga.lastPage
        page = if (manga.hasProgress) savedPage.coerceIn(0, manga.pageFiles.lastIndex)
            else if (rtl) manga.pageFiles.lastIndex else 0

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            isClickable = false
        }
        root.addView(image, FrameLayout.LayoutParams(-1, -1))

        scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val nextScale = (currentScale * detector.scaleFactor).coerceIn(1f, 3f)
                val factor = nextScale / currentScale
                if (factor != 1f) {
                    val matrix = Matrix(image.imageMatrix)
                    matrix.postScale(factor, factor, detector.focusX, detector.focusY)
                    image.imageMatrix = matrix
                    currentScale = nextScale
                    clampImageMatrix()
                    touchMoved = true
                }
                return true
            }
        })
        image.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touchDownX = event.x
                    touchDownY = event.y
                    lastTouchX = event.x
                    lastTouchY = event.y
                    touchMoved = false
                    true
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    touchMoved = true
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (scaleDetector.isInProgress) {
                        touchMoved = true
                    } else if (currentScale > 1.01f && event.pointerCount == 1) {
                        val matrix = Matrix(image.imageMatrix)
                        matrix.postTranslate(event.x - lastTouchX, event.y - lastTouchY)
                        image.imageMatrix = matrix
                        clampImageMatrix()
                        touchMoved = true
                    } else if (kotlin.math.abs(event.x - touchDownX) > dp(12) ||
                        kotlin.math.abs(event.y - touchDownY) > dp(12)) {
                        touchMoved = true
                    }
                    lastTouchX = event.x
                    lastTouchY = event.y
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = event.x - touchDownX
                    val dy = event.y - touchDownY
                    val threshold = dp(48)
                    if (currentScale <= 1.01f && swipeNavigation &&
                        kotlin.math.abs(dx) >= threshold &&
                        kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.25f) {
                        if (dx < 0) nextPage() else previousPage()
                    } else if (!touchMoved) {
                        toggleBars()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> true
            }
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(5), dp(12), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xD91D201E.toInt())
                cornerRadius = dp(32).toFloat()
                setStroke(dp(1), 0x44343936)
            }
            elevation = dp(8).toFloat()
        }
        val title = TextView(this).apply {
            text = manga.title
            textSize = 14f
            setTextColor(0xFFF2F0EA.toInt())
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
            contentDescription = "Título da publicação. Toque para abrir as configurações."
            setOnClickListener { showReaderSettings() }
        }
        top.addView(title, LinearLayout.LayoutParams(-1, dp(36)))
        topBar = top
        val readerPillWidth = minOf(
            (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt() - 36,
            360
        ).coerceAtLeast(240)
        root.addView(topBar, FrameLayout.LayoutParams(dp(readerPillWidth), dp(62), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = dp(16)
        })

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(5), dp(18), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xC91D201E.toInt())
                cornerRadius = dp(32).toFloat()
                setStroke(dp(1), 0x33343936)
            }
            elevation = dp(6).toFloat()
        }
        pageSeekBar = SeekBar(this).apply {
            max = (manga.pageFiles.size - 1).coerceAtLeast(0)
            progress = 0
            minHeight = dp(18)
            progressTintList = android.content.res.ColorStateList.valueOf(0xFFD8BFA5.toInt())
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0x557A7A72)
            thumbTintList = android.content.res.ColorStateList.valueOf(0xFFE8D8C7.toInt())
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        page = if (rtl) manga.pageFiles.lastIndex - progress else progress
                        updatePageCounter()
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) {
                    navigatedThisSession = true
                    page = sourceIndexForDisplay(seekBar.progress)
                    renderPage()
                }
            })
        }
        bottom.addView(pageSeekBar, LinearLayout.LayoutParams(-1, dp(20)))
        pageCounter = TextView(this).apply {
            setTextColor(0xFFE2D8CA.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(0, dp(1), 0, dp(3))
            isClickable = true
            contentDescription = "Ir para uma página específica"
            setOnClickListener { showGoToPageDialog() }
        }
        bottom.addView(pageCounter, LinearLayout.LayoutParams(-1, dp(18)))
        bottomBar = bottom
        root.addView(bottomBar, FrameLayout.LayoutParams(dp(readerPillWidth), -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = dp(18)
        })
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val topParams = topBar.layoutParams as FrameLayout.LayoutParams
            topParams.setMargins(dp(12) + bars.left, maxOf(dp(16), bars.top + dp(10)), dp(12) + bars.right, 0)
            topBar.layoutParams = topParams
            val bottomParams = bottomBar.layoutParams as FrameLayout.LayoutParams
            bottomParams.setMargins(dp(12) + bars.left, 0, dp(12) + bars.right, maxOf(dp(18), bars.bottom + dp(18)))
            bottomBar.layoutParams = bottomParams
            insets
        }
        ViewCompat.requestApplyInsets(root)
        applyReaderAppearance()

        renderPage()
    }

    private fun renderPage() {
        val bitmap = MangaLibraryStore.loadPageBitmap(this, manga, page, 1800)
        image.setImageBitmap(bitmap)
        image.post { resetZoom() }
        updatePageCounter()
        pageSeekBar.progress = displayIndexForSource(page)
        pageCounter.visibility = if (showPageIndicator) View.VISIBLE else View.GONE
        MangaLibraryStore.updateProgress(this, manga.id, page)
    }

    private fun updatePageCounter() {
        val readingPosition = if (rtl) manga.pageFiles.size - page else page + 1
        val percent = if (manga.pageFiles.size <= 1) 100 else
            ((readingPosition - 1) * 100f / (manga.pageFiles.size - 1)).toInt().coerceIn(0, 100)
        pageCounter.text = "$readingPosition de ${manga.pageFiles.size}  •  $percent%"
    }

    private fun goToFirstPage() = navigateToDisplayIndex(0)

    private fun goToLastPage() = navigateToDisplayIndex(manga.pageFiles.lastIndex)

    private fun sourceIndexForDisplay(displayIndex: Int): Int =
        if (rtl) manga.pageFiles.lastIndex - displayIndex else displayIndex

    private fun displayIndexForSource(sourceIndex: Int): Int =
        if (rtl) manga.pageFiles.lastIndex - sourceIndex else sourceIndex

    private fun navigateToDisplayIndex(displayIndex: Int) {
        if (displayIndex !in manga.pageFiles.indices) return
        navigatedThisSession = true
        page = sourceIndexForDisplay(displayIndex)
        renderPage()
    }

    private fun showGoToPageDialog() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            hint = "1 a ${manga.pageFiles.size}"
            setText((if (rtl) manga.pageFiles.size - page else page + 1).toString())
            setSelection(text.length)
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
            addView(input, LinearLayout.LayoutParams(-1, dp(52)))
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Ir para página")
            .setMessage("Digite um número entre 1 e ${manga.pageFiles.size}.")
            .setView(container)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Ir", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val requested = input.text.toString().toIntOrNull()
                if (requested == null || requested !in 1..manga.pageFiles.size) {
                    input.error = "Escolha uma página válida"
                    return@setOnClickListener
                }
                page = if (rtl) manga.pageFiles.size - requested else requested - 1
                navigatedThisSession = true
                renderPage()
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun nextPage() {
        val next = displayIndexForSource(page) + 1
        if (next < manga.pageFiles.size) navigateToDisplayIndex(next)
    }

    private fun previousPage() {
        val previous = displayIndexForSource(page) - 1
        if (previous >= 0) navigateToDisplayIndex(previous)
    }

    private fun turnToPage(target: Int) {
        if (target !in manga.pageFiles.indices) return
        page = target
        navigatedThisSession = true
        renderPage()
    }

    private fun applyReaderAppearance() {
        if (::image.isInitialized) image.post { resetZoom() }
        pageCounter.visibility = if (showPageIndicator) View.VISIBLE else View.GONE
        if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (::pageSeekBar.isInitialized) {
            pageSeekBar.progress = displayIndexForSource(page)
        }
        updatePageCounter()
    }

    private fun showReaderSettings() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(6), dp(20), dp(12))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(content)
        }

        content.addView(sectionTitle("SENTIDO DA LEITURA"))
        val direction = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val ltrOption = radio("Esquerda para direita", !rtl)
        val rtlOption = radio("Direita para esquerda", rtl)
        direction.addView(ltrOption)
        direction.addView(rtlOption)
        content.addView(settingGroup(direction))

        content.addView(sectionTitle("TAMANHO DA PÁGINA"))
        val fit = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val fitScreen = radio("Ajustar à tela", fitMode == FIT_SCREEN)
        val original = radio("Tamanho original", fitMode == ORIGINAL_SIZE)
        fit.addView(fitScreen)
        fit.addView(original)
        content.addView(settingGroup(fit))

        content.addView(sectionTitle("COMPORTAMENTO"))
        val swipeSwitch = settingSwitch("Virar páginas ao arrastar", swipeNavigation)
        val counterSwitch = settingSwitch("Exibir posição da leitura", showPageIndicator)
        val screenSwitch = settingSwitch("Manter tela ligada", keepScreenOn)
        val behavior = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(4))
            background = readerPanel()
            addView(swipeSwitch)
            addView(dividerLine())
            addView(counterSwitch)
            addView(dividerLine())
            addView(screenSwitch)
        }
        content.addView(behavior)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Leitura")
            .setView(scroll)
            .setPositiveButton("Concluir", null)
            .create()

        direction.setOnCheckedChangeListener { _, checkedId ->
            val newRtl = checkedId == rtlOption.id
            if (newRtl != rtl) {
                rtl = newRtl
                preferences.edit().putBoolean(KEY_RTL, rtl).apply()
                if (!sessionStartedWithProgress && !navigatedThisSession) {
                    page = if (rtl) manga.pageFiles.lastIndex else 0
                }
                applyReaderAppearance()
                renderPage()
            }
        }
        fit.setOnCheckedChangeListener { _, checkedId ->
            fitMode = if (checkedId == original.id) ORIGINAL_SIZE else FIT_SCREEN
            preferences.edit().putInt(KEY_FIT, fitMode).apply()
            applyReaderAppearance()
            renderPage()
        }
        swipeSwitch.setOnCheckedChangeListener { _, checked ->
            swipeNavigation = checked
            preferences.edit().putBoolean(KEY_SWIPE, checked).apply()
        }
        counterSwitch.setOnCheckedChangeListener { _, checked ->
            showPageIndicator = checked
            preferences.edit().putBoolean(KEY_COUNTER, checked).apply()
            pageCounter.visibility = if (checked) View.VISIBLE else View.GONE
        }
        screenSwitch.setOnCheckedChangeListener { _, checked ->
            keepScreenOn = checked
            preferences.edit().putBoolean(KEY_KEEP_SCREEN_ON, checked).apply()
            applyReaderAppearance()
        }
        dialog.show()
        dialog.window?.setBackgroundDrawable(readerPanel())
        dialog.window?.setDimAmount(0.72f)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(0xFFD8BFA5.toInt())
        dialog.window?.setLayout(
            minOf(resources.displayMetrics.widthPixels - dp(36), dp(440)),
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun settingGroup(child: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(5), dp(12), dp(5))
        background = readerPanel()
        addView(child)
    }

    private fun dividerLine() = View(this).apply {
        setBackgroundColor(0x263B403B)
        layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply {
            leftMargin = dp(4)
            rightMargin = dp(4)
        }
    }

    private fun readerPanel() = android.graphics.drawable.GradientDrawable().apply {
        setColor(0xFF202321.toInt())
        cornerRadius = dp(17).toFloat()
        setStroke(dp(1), 0xFF343936.toInt())
    }

    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value
        textSize = 11f
        letterSpacing = 0.08f
        setTextColor(0xFFBFA58C.toInt())
        setPadding(0, dp(18), 0, dp(8))
    }

    private fun radio(value: String, checked: Boolean) = RadioButton(this).apply {
        id = View.generateViewId()
        text = value
        textSize = 14f
        setTextColor(Color.WHITE)
        isChecked = checked
        setPadding(0, dp(5), 0, dp(5))
    }

    @Suppress("DEPRECATION")
    private fun settingSwitch(value: String, checked: Boolean) = Switch(this).apply {
        text = value
        textSize = 14f
        setTextColor(Color.WHITE)
        isChecked = checked
        setPadding(0, dp(7), 0, dp(7))
    }

    private fun toggleBars() {
        val show = topBar.visibility != View.VISIBLE
        topBar.visibility = if (show) View.VISIBLE else View.GONE
        bottomBar.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun resetZoom() {
        if (!::image.isInitialized || image.width <= 0 || image.height <= 0 || image.drawable == null) return
        val drawable = image.drawable
        val source = RectF(0f, 0f, drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat())
        val target = RectF(0f, 0f, image.width.toFloat(), image.height.toFloat())
        val base = Matrix()
        if (fitMode == ORIGINAL_SIZE) {
            base.setTranslate((target.width() - source.width()) / 2f, (target.height() - source.height()) / 2f)
        } else {
            base.setRectToRect(source, target, Matrix.ScaleToFit.CENTER)
        }
        image.scaleType = ImageView.ScaleType.MATRIX
        image.imageMatrix = base
        currentScale = 1f
    }

    private fun clampImageMatrix() {
        val drawable = image.drawable ?: return
        val bounds = RectF(0f, 0f, drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat())
        image.imageMatrix.mapRect(bounds)
        val dx = when {
            bounds.width() <= image.width -> image.width / 2f - bounds.centerX()
            bounds.left > 0f -> -bounds.left
            bounds.right < image.width -> image.width - bounds.right
            else -> 0f
        }
        val dy = when {
            bounds.height() <= image.height -> image.height / 2f - bounds.centerY()
            bounds.top > 0f -> -bounds.top
            bounds.bottom < image.height -> image.height - bounds.bottom
            else -> 0f
        }
        val matrix = Matrix(image.imageMatrix)
        matrix.postTranslate(dx, dy)
        image.imageMatrix = matrix
    }

    private fun control(symbol: String, action: () -> Unit) = TextView(this).apply {
        text = symbol
        textSize = 27f
        gravity = Gravity.CENTER
        includeFontPadding = false
        setTextColor(0xFFF2F0EA.toInt())
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(0xFF303431.toInt())
            cornerRadius = dp(13).toFloat()
            setStroke(dp(1), 0x263B403B)
        }
        contentDescription = when (symbol) {
            "|‹" -> "Primeira página"
            "‹" -> "Página anterior"
            "›" -> "Próxima página"
            else -> "Última página"
        }
        isFocusable = true
        isClickable = true
        setOnClickListener { action() }
    }

    override fun onResume() {
        super.onResume()
        if (::manga.isInitialized) ReadingTracker.start(this, manga.id)
    }

    override fun onPause() {
        if (::manga.isInitialized) ReadingTracker.stop(this)
        super.onPause()
    }

    override fun onDestroy() {
        if (::manga.isInitialized) ReadingTracker.stop(this)
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_ID = "manga_id"
        private const val FIT_SCREEN = 0
        private const val ORIGINAL_SIZE = 1
        private const val KEY_RTL = "direction_rtl"
        private const val KEY_TAP = "tap_navigation"
        private const val KEY_SWIPE = "swipe_navigation"
        private const val KEY_COUNTER = "show_page_counter"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_FIT = "fit_mode_v2"
    }
}
