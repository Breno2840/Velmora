package com.breno2840.velmora

import android.app.Activity
import android.graphics.Bitmap
import android.app.AlertDialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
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
import com.breno2840.velmora.data.MangaItem
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.data.ReaderSettings
import com.breno2840.velmora.data.ReadingTracker
import com.irurueta.android.gl.curl.CurlTextureView

class ReaderActivity : Activity() {
    private lateinit var manga: MangaItem
    private lateinit var image: ImageView
    private lateinit var curlView: CurlTextureView
    private lateinit var readerRoot: FrameLayout
    private lateinit var pageProvider: VelmoraPageProvider
    private var currentBitmap: Bitmap? = null
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var lastTapX = 0f
    private var touchMoved = false
    private var programmaticTurnInProgress = false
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
    private var pageAnimation = true
    private var fitMode = FIT_SCREEN

    private val preferences by lazy {
        getSharedPreferences("velmora_reader_${manga.id}", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        pageAnimation = preferences.getBoolean(
            "page_animation",
            globalPreferences.getBoolean(ReaderSettings.PAGE_ANIMATION, true)
        )
        fitMode = preferences.getInt(KEY_FIT, FIT_SCREEN).coerceIn(FIT_SCREEN, ORIGINAL_SIZE)
        if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        sessionStartedWithProgress = manga.hasProgress
        val savedPage = manga.lastPage
        page = if (manga.hasProgress) savedPage.coerceIn(0, manga.pageFiles.lastIndex)
            else if (rtl) manga.pageFiles.lastIndex else 0

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        readerRoot = root
        image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            isClickable = false
        }
        root.addView(image, FrameLayout.LayoutParams(-1, -1))

        // OpenGL ES page mesh: the library owns the finger-tracking curl,
        // front/back textures, paper curvature and dynamic shadows.
        curlView = CurlTextureView(this).apply {
            maxCurlSplitsInMesh = 64
            drawShadowInMesh = true
            shadowInnerColorInMesh = floatArrayOf(0f, 0f, 0f, 0.34f)
            shadowOuterColorInMesh = floatArrayOf(0f, 0f, 0f, 0f)
            colorFactorOffsetInMesh = 0.24f
            animationDurationTime = 720
            pageJumpDurationTime = 720L
            allowLastPageCurl = false
            setBackgroundColor(Color.TRANSPARENT)
        }
        root.addView(curlView, FrameLayout.LayoutParams(1, 1, Gravity.CENTER))

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xC9161918.toInt())
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), 0x263B403B)
            }
            elevation = dp(10).toFloat()
        }
        val back = TextView(this).apply {
            text = "‹"; textSize = 30f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            contentDescription = "Voltar à biblioteca"
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = manga.title; textSize = 14f; setTextColor(0xFFF2F0EA.toInt())
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(12), 0, dp(6), 0)
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        pageCounter = TextView(this).apply {
            setTextColor(0xFFE2D8CA.toInt()); textSize = 11f
            setPadding(dp(9), dp(6), dp(9), dp(6))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0x80303430.toInt()); cornerRadius = dp(10).toFloat()
            }
            isClickable = true
            contentDescription = "Ir para uma página específica"
            setOnClickListener { showGoToPageDialog() }
        }
        val settings = TextView(this).apply {
            text = "⚙"; textSize = 19f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF303430.toInt()); cornerRadius = dp(14).toFloat()
            }
            contentDescription = "Configurações do leitor"
            setOnClickListener { showReaderSettings() }
        }
        top.addView(back, LinearLayout.LayoutParams(dp(36), dp(38)))
        top.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(pageCounter)
        top.addView(settings, LinearLayout.LayoutParams(dp(42), dp(44)))
        topBar = top
        root.addView(topBar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply {
            setMargins(dp(12), dp(10), dp(12), 0)
        })

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(3), dp(12), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xC9161918.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), 0x263B403B)
            }
            elevation = dp(8).toFloat()
        }
        pageSeekBar = SeekBar(this).apply {
            max = (manga.pageFiles.size - 1).coerceAtLeast(0)
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(0xFFD8BFA5.toInt())
            thumbTintList = android.content.res.ColorStateList.valueOf(0xFFF7F3EE.toInt())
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
                    if (curlView.pageProvider != null) {
                        curlView.setSmoothCurrentIndex(seekBar.progress)
                    } else {
                        page = if (rtl) manga.pageFiles.lastIndex - seekBar.progress else seekBar.progress
                        renderPage()
                    }
                }
            })
        }
        bottom.addView(pageSeekBar, LinearLayout.LayoutParams(-1, dp(22)))
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        actions.addView(control("‹") { previousPage() }, LinearLayout.LayoutParams(dp(42), dp(32)))
        actions.addView(TextView(this).apply {
            text = "TOQUE PARA OCULTAR"
            textSize = 8f
            letterSpacing = 0.1f
            gravity = Gravity.CENTER
            setTextColor(0xFF9B9B94.toInt())
        }, LinearLayout.LayoutParams(0, dp(32), 1f))
        actions.addView(control("›") { nextPage() }, LinearLayout.LayoutParams(dp(42), dp(32)))
        bottom.addView(actions, LinearLayout.LayoutParams(-1, dp(32)))
        bottomBar = bottom
        root.addView(bottomBar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            setMargins(dp(12), 0, dp(12), dp(12))
        })
        setContentView(root)
        root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateCurlBounds() }
        applyReaderAppearance()

        pageProvider = VelmoraPageProvider(this, manga, rtl) {
            fitMode == ORIGINAL_SIZE
        }
        curlView.currentIndexChangedListener = object : CurlTextureView.CurrentIndexChangedListener {
            override fun onCurrentIndexChanged(view: CurlTextureView, currentIndex: Int) {
                if (currentIndex !in 0 until manga.pageFiles.size) return
                val newPage = pageProvider.sourceIndexForDisplay(currentIndex)
                if (newPage != page) {
                    page = newPage
                    navigatedThisSession = true
                    ReadingTracker.recordPageTurn(this@ReaderActivity, manga.id)
                }
                MangaLibraryStore.updateProgress(this@ReaderActivity, manga.id, page)
                updatePageCounter()
                if (::pageSeekBar.isInitialized) pageSeekBar.progress = currentIndex
                pageProvider.preloadAround(currentIndex)
            }
        }
        curlView.pageClickListener = object : CurlTextureView.PageClickListener {
            override fun onPageClick(view: CurlTextureView, currentIndex: Int): Boolean {
                // CurlTextureView owns drag gestures. Only handle a genuine tap here,
                // and ignore taps while a curl/settling animation is already active.
                if (touchMoved || view.curlState != CurlTextureView.CURL_NONE) return true
                handlePageTap(lastTapX)
                return true
            }
        }
        curlView.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touchDownX = event.x
                    touchDownY = event.y
                    lastTapX = event.x
                    touchMoved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    lastTapX = event.x
                    if (kotlin.math.abs(event.x - touchDownX) > dp(12) ||
                        kotlin.math.abs(event.y - touchDownY) > dp(12)) {
                        touchMoved = true
                    }
                }
                MotionEvent.ACTION_UP -> {
                    lastTapX = event.x
                    if (!swipeNavigation && !programmaticTurnInProgress) {
                        if (!touchMoved) handlePageTap(event.x)
                        return@setOnTouchListener true
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (!swipeNavigation) return@setOnTouchListener true
                }
            }
            !swipeNavigation && !programmaticTurnInProgress
        }

        renderPage()
        val initialDisplayIndex = pageProvider.displayIndexForSource(page)
        pageProvider.preloadAround(initialDisplayIndex) {
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    // The ImageView is only a startup fallback. Leaving it visible
                    // beneath the TextureView lets its stale bitmap flash through
                    // while OpenGL replaces page textures after every turn.
                    image.setImageDrawable(null)
                    image.visibility = View.GONE
                    curlView.pageProvider = pageProvider
                    curlView.setCurrentIndex(pageProvider.displayIndexForSource(page))
                }
            }
        }
    }

    private fun renderPage() {
        currentBitmap = MangaLibraryStore.loadPageBitmap(this, manga, page, 1800)
        image.setImageBitmap(currentBitmap)
        updateCurlBounds()
        updatePageCounter()
        val displayIndex = if (::pageProvider.isInitialized) {
            pageProvider.displayIndexForSource(page)
        } else if (rtl) manga.pageFiles.lastIndex - page else page
        pageSeekBar.progress = displayIndex
        pageCounter.visibility = if (showPageIndicator) View.VISIBLE else View.GONE
        MangaLibraryStore.updateProgress(this, manga.id, page)
        if (::curlView.isInitialized && curlView.pageProvider != null) {
            curlView.setCurrentIndex(displayIndex)
        }
    }


    /**
     * Keep the OpenGL surface exactly inside the displayed page rectangle.
     * A full-screen CurlTextureView makes the curl mesh use the entire device
     * viewport, allowing the folded sheet to spill over the page and reader bars.
     */
    private fun updateCurlBounds() {
        if (!::readerRoot.isInitialized || !::curlView.isInitialized) return
        val rootWidth = readerRoot.width
        val rootHeight = readerRoot.height
        val bitmap = currentBitmap
        if (rootWidth <= 0 || rootHeight <= 0 || bitmap == null ||
            bitmap.width <= 0 || bitmap.height <= 0) return

        val scale = if (fitMode == ORIGINAL_SIZE) {
            1f
        } else {
            minOf(
                rootWidth.toFloat() / bitmap.width,
                rootHeight.toFloat() / bitmap.height
            )
        }
        val pageWidth = (bitmap.width * scale).toInt().coerceIn(1, rootWidth)
        val pageHeight = (bitmap.height * scale).toInt().coerceIn(1, rootHeight)
        val params = curlView.layoutParams as FrameLayout.LayoutParams
        if (params.width != pageWidth || params.height != pageHeight ||
            params.gravity != Gravity.CENTER) {
            params.width = pageWidth
            params.height = pageHeight
            params.gravity = Gravity.CENTER
            curlView.layoutParams = params
        }
    }

    private fun updatePageCounter() {
        val readingPosition = if (rtl) manga.pageFiles.size - page else page + 1
        pageCounter.text = "$readingPosition / ${manga.pageFiles.size}"
    }

    private fun goToFirstPage() = navigateToDisplayIndex(0)

    private fun goToLastPage() = navigateToDisplayIndex(manga.pageFiles.lastIndex)

    private fun navigateToDisplayIndex(displayIndex: Int) {
        if (displayIndex !in manga.pageFiles.indices) return
        navigatedThisSession = true
        if (curlView.pageProvider != null && pageAnimation) {
            curlView.setSmoothCurrentIndex(displayIndex)
        } else {
            page = pageProvider.sourceIndexForDisplay(displayIndex)
            renderPage()
        }
    }

    private fun handlePageTap(x: Float) {
        toggleBars()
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
        if (curlView.currentIndex < manga.pageFiles.lastIndex) simulateButtonTurn(true)
    }

    private fun previousPage() {
        if (curlView.currentIndex > 0) simulateButtonTurn(false)
    }

    // Use the renderer's ordinary drag path for single-page button turns.
    // setSmoothCurrentIndex() rebuilds every mesh/texture at the end of each
    // jump, which can expose a blank frame during the swap.
    private fun simulateButtonTurn(forward: Boolean) {
        if (programmaticTurnInProgress || curlView.curlState != CurlTextureView.CURL_NONE) return
        val width = curlView.width.toFloat()
        val height = curlView.height.toFloat()
        if (width <= 1f || height <= 1f) return

        programmaticTurnInProgress = true
        val downTime = SystemClock.uptimeMillis()
        val y = height * 0.5f
        val startX = if (forward) width * 0.94f else width * 0.06f
        val endX = if (forward) width * 0.06f else width * 0.94f
        dispatchCurlTouch(MotionEvent.ACTION_DOWN, startX, y, downTime)
        animateButtonTurnStep(downTime, startX, endX, y, 1)
    }

    private fun animateButtonTurnStep(
        downTime: Long, startX: Float, endX: Float, y: Float, step: Int
    ) {
        val totalSteps = 16
        curlView.postDelayed({
            if (isFinishing || isDestroyed) {
                programmaticTurnInProgress = false
                return@postDelayed
            }
            val t = step.toFloat() / totalSteps
            val eased = t * t * (3f - 2f * t)
            val x = startX + (endX - startX) * eased
            dispatchCurlTouch(MotionEvent.ACTION_MOVE, x, y, downTime)
            if (step < totalSteps) {
                animateButtonTurnStep(downTime, startX, endX, y, step + 1)
            } else {
                curlView.postDelayed({
                    dispatchCurlTouch(MotionEvent.ACTION_UP, endX, y, downTime)
                    programmaticTurnInProgress = false
                }, 24L)
            }
        }, 16L)
    }

    private fun dispatchCurlTouch(action: Int, x: Float, y: Float, downTime: Long) {
        val event = MotionEvent.obtain(
            downTime, SystemClock.uptimeMillis(), action, x, y, 0
        )
        try {
            curlView.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    private fun turnToPage(target: Int) {
        if (target !in manga.pageFiles.indices) return
        navigateToDisplayIndex(pageProvider.displayIndexForSource(target))
    }

    private fun applyReaderAppearance() {
        image.scaleType = if (fitMode == ORIGINAL_SIZE) ImageView.ScaleType.CENTER else ImageView.ScaleType.FIT_CENTER
        pageCounter.visibility = if (showPageIndicator) View.VISIBLE else View.GONE
        if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (::pageSeekBar.isInitialized) {
            pageSeekBar.progress = if (::pageProvider.isInitialized) {
                pageProvider.displayIndexForSource(page)
            } else if (rtl) manga.pageFiles.lastIndex - page else page
        }
        val actions = (bottomBar as? LinearLayout)?.getChildAt(1) as? LinearLayout
        (actions?.getChildAt(1) as? TextView)?.text = if (rtl) "›" else "‹"
        (actions?.getChildAt(2) as? TextView)?.text = if (rtl) "‹" else "›"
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
        val animationSwitch = settingSwitch("Animação de virar página", pageAnimation)
        val swipeSwitch = settingSwitch("Virar páginas ao arrastar", swipeNavigation)
        val counterSwitch = settingSwitch("Exibir posição da leitura", showPageIndicator)
        val screenSwitch = settingSwitch("Manter tela ligada", keepScreenOn)
        val behavior = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(4))
            background = readerPanel()
            addView(animationSwitch)
            addView(dividerLine())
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
                if (::pageProvider.isInitialized) pageProvider.setDirectionRightToLeft(rtl)
                applyReaderAppearance()
                renderPage()
                if (::pageProvider.isInitialized && curlView.pageProvider != null) {
                    pageProvider.preloadAround(pageProvider.displayIndexForSource(page)) {
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed) {
                                curlView.setCurrentIndex(pageProvider.displayIndexForSource(page))
                            }
                        }
                    }
                }
            }
        }
        fit.setOnCheckedChangeListener { _, checkedId ->
            fitMode = if (checkedId == original.id) ORIGINAL_SIZE else FIT_SCREEN
            preferences.edit().putInt(KEY_FIT, fitMode).apply()
            applyReaderAppearance()
            if (curlView.pageProvider != null) curlView.setCurrentIndex(curlView.currentIndex)
        }
        animationSwitch.setOnCheckedChangeListener { _, checked ->
            pageAnimation = checked
            preferences.edit().putBoolean("page_animation", checked).apply()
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
        if (::curlView.isInitialized) curlView.onResume()
    }

    override fun onPause() {
        if (::manga.isInitialized) ReadingTracker.stop(this)
        if (::curlView.isInitialized) curlView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        if (::manga.isInitialized) ReadingTracker.stop(this)
        if (::pageProvider.isInitialized) pageProvider.close()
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
