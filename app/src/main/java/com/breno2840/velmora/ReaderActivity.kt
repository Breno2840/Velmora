package com.breno2840.velmora

import android.app.Activity
import android.graphics.Bitmap
import android.app.AlertDialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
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
import com.irurueta.android.gl.curl.CurlTextureView

class ReaderActivity : Activity() {
    private lateinit var manga: MangaItem
    private lateinit var image: ImageView
    private lateinit var curlView: CurlTextureView
    private lateinit var pageProvider: VelmoraPageProvider
    private var currentBitmap: Bitmap? = null
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var lastTapX = 0f
    private var touchMoved = false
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
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        val id = intent.getStringExtra(EXTRA_ID) ?: run { finish(); return }
        manga = MangaLibraryStore.find(this, id) ?: run { finish(); return }
        if (manga.pageFiles.isEmpty()) { finish(); return }

        rtl = preferences.getBoolean(KEY_RTL, false)
        tapNavigation = preferences.getBoolean(KEY_TAP, true)
        swipeNavigation = preferences.getBoolean(KEY_SWIPE, true)
        showPageIndicator = preferences.getBoolean(KEY_COUNTER, true)
        keepScreenOn = preferences.getBoolean(KEY_KEEP_SCREEN_ON, false)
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

        // OpenGL ES page mesh: the library owns the finger-tracking curl,
        // front/back textures, paper curvature and dynamic shadows.
        curlView = CurlTextureView(this).apply {
            maxCurlSplitsInMesh = 20
            drawShadowInMesh = true
            shadowInnerColorInMesh = floatArrayOf(0f, 0f, 0f, 0.62f)
            shadowOuterColorInMesh = floatArrayOf(0f, 0f, 0f, 0f)
            colorFactorOffsetInMesh = 0.28f
            animationDurationTime = 420
            pageJumpDurationTime = 520L
            allowLastPageCurl = false
            setBackgroundColor(Color.TRANSPARENT)
        }
        root.addView(curlView, FrameLayout.LayoutParams(-1, -1))

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(12), dp(14), dp(12))
            setBackgroundColor(0x99000000.toInt())
        }
        val back = TextView(this).apply {
            text = "‹"; textSize = 32f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = manga.title; textSize = 14f; setTextColor(Color.WHITE); maxLines = 1
        }
        pageCounter = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 12f
            setPadding(dp(8), 0, dp(12), 0)
            isClickable = true
            contentDescription = "Ir para uma página específica"
            setOnClickListener { showGoToPageDialog() }
        }
        val settings = TextView(this).apply {
            text = "⚙"; textSize = 22f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            contentDescription = "Configurações do leitor"
            setOnClickListener { showReaderSettings() }
        }
        top.addView(back, LinearLayout.LayoutParams(dp(42), dp(44)))
        top.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(pageCounter)
        top.addView(settings, LinearLayout.LayoutParams(dp(42), dp(44)))
        topBar = top
        root.addView(topBar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(12))
            setBackgroundColor(0x99000000.toInt())
        }
        pageSeekBar = SeekBar(this).apply {
            max = (manga.pageFiles.size - 1).coerceAtLeast(0)
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(0xFFBFA58C.toInt())
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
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
        bottom.addView(pageSeekBar, LinearLayout.LayoutParams(-1, dp(34)))
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        actions.addView(control("Início") { goToFirstPage() },
            LinearLayout.LayoutParams(0, dp(44), 1f))
        actions.addView(control("‹") { previousPage() },
            LinearLayout.LayoutParams(0, dp(44), 1f))
        actions.addView(control("›") { nextPage() },
            LinearLayout.LayoutParams(0, dp(44), 1f))
        actions.addView(control("Fim") { goToLastPage() },
            LinearLayout.LayoutParams(0, dp(44), 1f))
        bottom.addView(actions, LinearLayout.LayoutParams(-1, dp(44)))
        bottomBar = bottom
        root.addView(bottomBar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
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
                }
                MangaLibraryStore.updateProgress(this@ReaderActivity, manga.id, page)
                updatePageCounter()
                if (::pageSeekBar.isInitialized) pageSeekBar.progress = currentIndex
                pageProvider.preloadAround(currentIndex)
            }
        }
        curlView.pageClickListener = object : CurlTextureView.PageClickListener {
            override fun onPageClick(view: CurlTextureView, currentIndex: Int): Boolean {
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
                    if (kotlin.math.abs(event.x - touchDownX) > dp(22) ||
                        kotlin.math.abs(event.y - touchDownY) > dp(22)) {
                        touchMoved = true
                    }
                }
                MotionEvent.ACTION_UP -> {
                    lastTapX = event.x
                    if (!swipeNavigation) {
                        if (!touchMoved) handlePageTap(event.x)
                        return@setOnTouchListener true
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (!swipeNavigation) return@setOnTouchListener true
                }
            }
            !swipeNavigation
        }

        renderPage()
        val initialDisplayIndex = pageProvider.displayIndexForSource(page)
        pageProvider.preloadAround(initialDisplayIndex) {
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    curlView.pageProvider = pageProvider
                    curlView.setCurrentIndex(initialDisplayIndex)
                }
            }
        }
    }

    private fun renderPage() {
        currentBitmap = MangaLibraryStore.loadPageBitmap(this, manga, page, 1800)
        image.setImageBitmap(currentBitmap)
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

    private fun updatePageCounter() {
        val readingPosition = if (rtl) manga.pageFiles.size - page else page + 1
        pageCounter.text = "$readingPosition / ${manga.pageFiles.size}"
    }

    private fun goToFirstPage() = navigateToDisplayIndex(0)

    private fun goToLastPage() = navigateToDisplayIndex(manga.pageFiles.lastIndex)

    private fun navigateToDisplayIndex(displayIndex: Int) {
        if (displayIndex !in manga.pageFiles.indices) return
        navigatedThisSession = true
        if (curlView.pageProvider != null) {
            curlView.setSmoothCurrentIndex(displayIndex)
        } else {
            page = pageProvider.sourceIndexForDisplay(displayIndex)
            renderPage()
        }
    }

    private fun handlePageTap(x: Float) {
        if (tapNavigation) {
            when {
                x < width * 0.32f -> if (rtl) nextPage() else previousPage()
                x > width * 0.68f -> if (rtl) previousPage() else nextPage()
                else -> toggleBars()
            }
        } else {
            toggleBars()
        }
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
        navigateToDisplayIndex(curlView.currentIndex + 1)
    }

    private fun previousPage() {
        navigateToDisplayIndex(curlView.currentIndex - 1)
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
        val nearHorizontalEdge = x <= dp(76) || x >= image.width - dp(76)
        val nearVerticalEdge = y <= dp(104) || y >= image.height - dp(104)
        if (!nearHorizontalEdge || !nearVerticalEdge || pageTurnAnimator?.isRunning == true || loadingTurnPage) {
            return false
        }

        val startsOnRight = x > image.width / 2f
        cornerForward = if (rtl) !startsOnRight else startsOnRight
        val target = if (cornerForward) {
            if (rtl) page - 1 else page + 1
        } else {
            if (rtl) page + 1 else page - 1
        }
        if (target !in manga.pageFiles.indices) return false

        cornerGestureActive = true
        cornerReady = false
        cornerTarget = target
        cornerStartX = x
        cornerStartY = y
        cornerLastX = x
        cornerLastY = y
        cornerProgress = 0f
        cornerLift = 0f
        val from = currentBitmap ?: return false

        Thread {
            val nextBitmap = MangaLibraryStore.loadPageBitmap(this, manga, target, 1800)
            runOnUiThread {
                if (!cornerGestureActive || isFinishing || isDestroyed || nextBitmap == null) return@runOnUiThread
                curlView.startTurn(from, nextBitmap, target > page)
                cornerReady = true
                updateCornerDrag(cornerLastX, cornerLastY)
            }
        }.start()
        return true
    }

    private fun updateCornerDrag(x: Float, y: Float) {
        val horizontalDistance = if (cornerStartX > image.width / 2f) {
            cornerStartX - x
        } else {
            x - cornerStartX
        }
        cornerProgress = (horizontalDistance / (image.width * 0.78f)).coerceIn(0f, 0.96f)

        val verticalDistance = if (cornerStartY < image.height / 2f) {
            y - cornerStartY
        } else {
            cornerStartY - y
        }
        cornerLift = (verticalDistance / (image.height * 0.22f)).coerceIn(0f, 1f)
        if (cornerReady) curlView.updateDrag(cornerProgress, cornerLift)
    }

    private fun finishCornerGesture(commit: Boolean) {
        if (!cornerGestureActive) return
        if (!cornerReady) {
            cornerGestureActive = false
            return
        }

        val start = cornerProgress
        val end = if (commit) 1f else 0f
        val distance = abs(end - start)
        val duration = (if (commit) 720L else 420L)
            .let { (it * distance).toLong().coerceAtLeast(160L) }

        pageTurnAnimator?.cancel()
        pageTurnAnimator = ValueAnimator.ofFloat(start, end).apply {
            this.duration = duration
            interpolator = DecelerateInterpolator(if (commit) 1.1f else 1.7f)
            addUpdateListener {
                curlView.updateDrag(it.animatedValue as Float, cornerLift)
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (commit) {
                        page = cornerTarget
                        navigatedThisSession = true
                    }
                    cornerGestureActive = false
                    cornerReady = false
                    curlView.visibility = View.GONE
                    pageTurnAnimator = null
                    if (commit) renderPage()
                }

                override fun onAnimationCancel(animation: android.animation.Animator) {
                    cornerGestureActive = false
                    cornerReady = false
                    curlView.visibility = View.GONE
                    pageTurnAnimator = null
                }
            })
            start()
        }
    }

    private fun nextPage() {
        val target = if (rtl) page - 1 else page + 1
        turnToPage(target)
    }

    private fun previousPage() {
        val target = if (rtl) page + 1 else page - 1
        turnToPage(target)
    }

    private fun turnToPage(target: Int) {
        if (target !in manga.pageFiles.indices || pageTurnAnimator?.isRunning == true || loadingTurnPage) return
        val from = currentBitmap ?: return
        loadingTurnPage = true
        Thread {
            val nextBitmap = MangaLibraryStore.loadPageBitmap(this, manga, target, 1800)
            runOnUiThread {
                loadingTurnPage = false
                if (isFinishing || isDestroyed || nextBitmap == null || target !in manga.pageFiles.indices) return@runOnUiThread
                navigatedThisSession = true
                curlView.startTurn(from, nextBitmap, target > page)
                pageTurnAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 680L
                    interpolator = DecelerateInterpolator(1.4f)
                    addUpdateListener { curlView.updateDrag(it.animatedValue as Float, 0.28f) }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            page = target
                            renderPage()
                            pageTurnAnimator = null
                        }
                        override fun onAnimationCancel(animation: android.animation.Animator) {
                            curlView.visibility = View.GONE
                            pageTurnAnimator = null
                        }
                    })
                    start()
                }
            }
        }.start()
    }

    private fun applyReaderAppearance() {
        image.scaleType = if (fitMode == ORIGINAL_SIZE) ImageView.ScaleType.CENTER else ImageView.ScaleType.FIT_CENTER
        pageCounter.visibility = if (showPageIndicator) View.VISIBLE else View.GONE
        if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (::pageSeekBar.isInitialized) {
            pageSeekBar.progress = if (rtl) manga.pageFiles.lastIndex - page else page
        }
        val actions = (bottomBar as? LinearLayout)?.getChildAt(1) as? LinearLayout
        (actions?.getChildAt(1) as? TextView)?.text = if (rtl) "›" else "‹"
        (actions?.getChildAt(2) as? TextView)?.text = if (rtl) "‹" else "›"
        updatePageCounter()
    }

    private fun showReaderSettings() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), dp(12))
        }
        val scroll = ScrollView(this).apply { isFillViewport = false; addView(content) }

        content.addView(sectionTitle("DIREÇÃO DE LEITURA"))
        val direction = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val ltrOption = radio("Esquerda para direita", !rtl)
        val rtlOption = radio("Direita para esquerda", rtl)
        direction.addView(ltrOption); direction.addView(rtlOption)
        content.addView(direction)

        content.addView(sectionTitle("APARÊNCIA DA PÁGINA"))
        val fit = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val fitScreen = radio("Ajustar à tela", fitMode == FIT_SCREEN)
        val original = radio("Tamanho original", fitMode == ORIGINAL_SIZE)
        fit.addView(fitScreen); fit.addView(original)
        content.addView(fit)

        content.addView(sectionTitle("CONTROLES"))
        val tapSwitch = settingSwitch("Toque nas laterais para navegar", tapNavigation)
        val swipeSwitch = settingSwitch("Deslizar para avançar ou voltar", swipeNavigation)
        val counterSwitch = settingSwitch("Mostrar número da página", showPageIndicator)
        val screenSwitch = settingSwitch("Manter a tela ligada durante a leitura", keepScreenOn)
        content.addView(tapSwitch); content.addView(swipeSwitch)
        content.addView(counterSwitch); content.addView(screenSwitch)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Configurações do leitor")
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
        tapSwitch.setOnCheckedChangeListener { _, checked ->
            tapNavigation = checked
            preferences.edit().putBoolean(KEY_TAP, checked).apply()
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
        textSize = if (symbol.length > 1) 13f else 30f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        if (symbol.length > 1) setTypeface(typeface, android.graphics.Typeface.BOLD)
        setOnClickListener { action() }
    }

    override fun onResume() {
        super.onResume()
        if (::curlView.isInitialized) curlView.onResume()
    }

    override fun onPause() {
        if (::curlView.isInitialized) curlView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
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
        private const val KEY_FIT = "fit_mode"
    }
}
