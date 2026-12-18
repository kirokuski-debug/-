package com.serost.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class MainActivity : AppCompatActivity() {

    private lateinit var rootContainer: FrameLayout
    private lateinit var topBar: LinearLayout
    private lateinit var urlInput: EditText
    private lateinit var btnBack: TextView
    private lateinit var btnForward: TextView
    private lateinit var btnReload: TextView
    private lateinit var btnEngine: TextView
    private lateinit var btnGeo: TextView
    private lateinit var btnTheme: TextView
    private lateinit var btnMute: TextView
    private lateinit var btnWipe: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var webView: WebView

    private lateinit var sheetOverlay: FrameLayout
    private lateinit var sheetCard: LinearLayout
    private lateinit var sheetTitle: TextView
    private lateinit var sheetItemsContainer: LinearLayout

    private data class Engine(val name: String, val homeUrl: String, val searchPrefix: String, val subtitle: String)
    private data class GeoPreset(val name: String, val lat: Double, val lon: Double, val subtitle: String)
    private data class Palette(
        val name: String,
        val bg: Int,
        val bar: Int,
        val surface: Int,
        val surfaceActive: Int,
        val text: Int,
        val textMuted: Int,
        val accent: Int,
        val border: Int
    )

    private val engines = listOf(
        Engine("DuckDuckGo", "https://duckduckgo.com", "https://duckduckgo.com/?q=", "Приватный поиск"),
        Engine("Google", "https://www.google.com", "https://www.google.com/search?q=", "Быстрая выдача"),
        Engine("Яндекс", "https://ya.ru", "https://ya.ru/search/?text=", "Авто-гео: Россия")
    )

    private val geoPresets = listOf(
        GeoPreset("Луганск", 48.5740, 39.3078, "48.57, 39.31"),
        GeoPreset("Крым", 44.9521, 34.1024, "44.95, 34.10"),
        GeoPreset("Москва", 55.7558, 37.6173, "55.76, 37.62"),
        GeoPreset("Брест", 52.0976, 23.7341, "52.10, 23.73"),
        GeoPreset("Краков", 50.0647, 19.9450, "50.06, 19.95")
    )

    private val palettes = listOf(
        Palette(
            name = "Серая",
            bg = Color.parseColor("#18181B"),
            bar = Color.parseColor("#202024"),
            surface = Color.parseColor("#2C2C32"),
            surfaceActive = Color.parseColor("#3E3E46"),
            text = Color.parseColor("#F4F4F5"),
            textMuted = Color.parseColor("#A1A1AA"),
            accent = Color.parseColor("#71717A"),
            border = Color.parseColor("#3F3F46")
        ),
        Palette(
            name = "Чёрная",
            bg = Color.parseColor("#000000"),
            bar = Color.parseColor("#0A0A0A"),
            surface = Color.parseColor("#161616"),
            surfaceActive = Color.parseColor("#262626"),
            text = Color.parseColor("#FFFFFF"),
            textMuted = Color.parseColor("#8A8A8A"),
            accent = Color.parseColor("#E5E5E5"),
            border = Color.parseColor("#262626")
        ),
        Palette(
            name = "Белая",
            bg = Color.parseColor("#F4F4F5"),
            bar = Color.parseColor("#FFFFFF"),
            surface = Color.parseColor("#ECECEF"),
            surfaceActive = Color.parseColor("#DDDDE2"),
            text = Color.parseColor("#111827"),
            textMuted = Color.parseColor("#6B7280"),
            accent = Color.parseColor("#18181B"),
            border = Color.parseColor("#D4D4D8")
        ),
        Palette(
            name = "Красная",
            bg = Color.parseColor("#1A0A0C"),
            bar = Color.parseColor("#240E11"),
            surface = Color.parseColor("#34151A"),
            surfaceActive = Color.parseColor("#4C1F26"),
            text = Color.parseColor("#FEE2E2"),
            textMuted = Color.parseColor("#FCA5A5"),
            accent = Color.parseColor("#EF4444"),
            border = Color.parseColor("#5C222B")
        )
    )

    private var currentEngineIndex = 0
    private var currentGeoIndex = 2
    private var currentThemeIndex = 0
    private var isMuted = false
    private var isSheetOpen = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("serost_prefs", Context.MODE_PRIVATE)
        currentEngineIndex = prefs.getInt("engine", 0).coerceIn(engines.indices)
        currentGeoIndex = prefs.getInt("geo", 2).coerceIn(geoPresets.indices)
        currentThemeIndex = prefs.getInt("theme", 0).coerceIn(palettes.indices)
        isMuted = prefs.getBoolean("muted", false)

        bindViews()
        setupWebView()
        setupActions()
        applyTheme()
        updateChips()

        webView.loadUrl(engines[currentEngineIndex].homeUrl)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    isSheetOpen -> hideSheet()
                    webView.canGoBack() -> webView.goBack()
                    else -> finish()
                }
            }
        })
    }

    private fun bindViews() {
        rootContainer = findViewById(R.id.rootContainer)
        topBar = findViewById(R.id.topBar)
        urlInput = findViewById(R.id.urlInput)
        btnBack = findViewById(R.id.btnBack)
        btnForward = findViewById(R.id.btnForward)
        btnReload = findViewById(R.id.btnReload)
        btnEngine = findViewById(R.id.btnEngine)
        btnGeo = findViewById(R.id.btnGeo)
        btnTheme = findViewById(R.id.btnTheme)
        btnMute = findViewById(R.id.btnMute)
        btnWipe = findViewById(R.id.btnWipe)
        progressBar = findViewById(R.id.progressBar)
        webView = findViewById(R.id.webView)

        sheetOverlay = findViewById(R.id.sheetOverlay)
        sheetCard = findViewById(R.id.sheetCard)
        sheetTitle = findViewById(R.id.sheetTitle)
        sheetItemsContainer = findViewById(R.id.sheetItemsContainer)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.setGeolocationEnabled(true)
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.mediaPlaybackRequiresUserGesture = false
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.safeBrowsingEnabled = false

        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                callback?.invoke(origin, true, false)
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    return false
                }
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                if (url != null) {
                    urlInput.setText(url)
                    injectGeoSpoof(url)
                    if (isMuted) injectMute(true)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (url != null) {
                    urlInput.setText(url)
                    injectGeoSpoof(url)
                    injectMute(isMuted)
                }
            }
        }
    }

    private fun setupActions() {
        btnBack.setOnClickListener {
            animateTap(it)
            if (webView.canGoBack()) webView.goBack()
        }

        btnForward.setOnClickListener {
            animateTap(it)
            if (webView.canGoForward()) webView.goForward()
        }

        btnReload.setOnClickListener {
            animateTap(it)
            webView.reload()
        }

        urlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                navigateInput(urlInput.text.toString())
                true
            } else {
                false
            }
        }

        btnEngine.setOnClickListener {
            animateTap(it)
            showSheet(
                title = "Поисковая система",
                items = engines.map { eng -> eng.name to eng.subtitle },
                selectedIndex = currentEngineIndex
            ) { idx ->
                currentEngineIndex = idx
                savePrefs()
                updateChips()
                webView.loadUrl(engines[idx].homeUrl)
            }
        }

        btnGeo.setOnClickListener {
            animateTap(it)
            showSheet(
                title = "Подмена геолокации",
                items = geoPresets.map { g -> g.name to g.subtitle },
                selectedIndex = currentGeoIndex
            ) { idx ->
                currentGeoIndex = idx
                savePrefs()
                updateChips()
                injectGeoSpoof(webView.url ?: "")
                webView.reload()
            }
        }

        btnTheme.setOnClickListener {
            animateTap(it)
            showSheet(
                title = "Тема оформления",
                items = palettes.map { p -> p.name to "Интерфейс и кнопки" },
                selectedIndex = currentThemeIndex
            ) { idx ->
                currentThemeIndex = idx
                savePrefs()
                applyTheme()
                updateChips()
            }
        }

        btnMute.setOnClickListener {
            animateTap(it)
            isMuted = !isMuted
            savePrefs()
            updateChips()
            injectMute(isMuted)
        }

        btnWipe.setOnClickListener {
            animateTap(it)
            clearBrowserData()
            webView.loadUrl(engines[currentEngineIndex].homeUrl)
        }

        sheetOverlay.setOnClickListener {
            hideSheet()
        }

        sheetCard.setOnClickListener {
            // Prevent tap inside card from closing overlay
        }
    }

    private fun navigateInput(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        hideKeyboard()
        val url = when {
            text.startsWith("http://") || text.startsWith("https://") -> text
            text.contains(".") && !text.contains(" ") -> "https://$text"
            else -> engines[currentEngineIndex].searchPrefix +
                URLEncoder.encode(text, StandardCharsets.UTF_8.name())
        }
        webView.loadUrl(url)
    }

    private fun showSheet(
        title: String,
        items: List<Pair<String, String>>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit
    ) {
        val p = palettes[currentThemeIndex]
        sheetTitle.text = title
        sheetTitle.setTextColor(p.textMuted)
        sheetCard.background = makeRounded(p.bar, dp(20), p.border, dp(1))
        sheetCard.elevation = dp(18).toFloat()

        sheetItemsContainer.removeAllViews()
        items.forEachIndexed { index, (label, subtitle) ->
            val selected = index == selectedIndex
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = makeRounded(
                    if (selected) p.surfaceActive else Color.TRANSPARENT,
                    dp(14),
                    if (selected) p.border else Color.TRANSPARENT,
                    if (selected) dp(1) else 0
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(6)
                }
                setOnClickListener {
                    animateTap(it)
                    hideSheet()
                    onSelect(index)
                }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val titleTv = TextView(this).apply {
                text = label
                textSize = 15f
                setTextColor(p.text)
                paint.isFakeBoldText = true
            }

            val subTv = TextView(this).apply {
                text = subtitle
                textSize = 12f
                setTextColor(p.textMuted)
            }

            textCol.addView(titleTv)
            textCol.addView(subTv)
            row.addView(textCol)

            if (selected) {
                val badge = TextView(this).apply {
                    text = "Выбрано"
                    textSize = 11f
                    setTextColor(p.text)
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                    background = makeRounded(p.surface, dp(10), p.border, dp(1))
                }
                row.addView(badge)
            }

            sheetItemsContainer.addView(row)
        }

        isSheetOpen = true
        sheetOverlay.visibility = View.VISIBLE
        sheetOverlay.alpha = 0f
        sheetCard.alpha = 0f
        sheetCard.translationY = -dp(18).toFloat()
        sheetCard.scaleX = 0.94f
        sheetCard.scaleY = 0.94f

        sheetOverlay.animate()
            .alpha(1f)
            .setDuration(180)
            .setInterpolator(DecelerateInterpolator())
            .start()

        sheetCard.animate()
            .alpha(1f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220)
            .setInterpolator(DecelerateInterpolator(1.6f))
            .start()
    }

    private fun hideSheet() {
        if (!isSheetOpen) return
        isSheetOpen = false
        sheetCard.animate()
            .alpha(0f)
            .translationY(-dp(12).toFloat())
            .scaleX(0.96f)
            .scaleY(0.96f)
            .setDuration(150)
            .start()
        sheetOverlay.animate()
            .alpha(0f)
            .setDuration(160)
            .withEndAction { sheetOverlay.visibility = View.GONE }
            .start()
    }

    private fun applyTheme() {
        val p = palettes[currentThemeIndex]
        rootContainer.setBackgroundColor(p.bg)
        topBar.setBackgroundColor(p.bar)
        window.statusBarColor = p.bar
        window.navigationBarColor = p.bar

        urlInput.background = makeRounded(p.surface, dp(20), p.border, dp(1))
        urlInput.setTextColor(p.text)
        urlInput.setHintTextColor(p.textMuted)

        listOf(btnBack, btnForward, btnReload).forEach {
            it.background = makeRounded(p.surface, dp(12), p.border, dp(1))
            it.setTextColor(p.text)
        }

        updateChips()
    }

    private fun updateChips() {
        val p = palettes[currentThemeIndex]
        btnEngine.text = "${engines[currentEngineIndex].name}  v"
        btnGeo.text = "Гео: ${geoPresets[currentGeoIndex].name}  v"
        btnTheme.text = "Тема: ${palettes[currentThemeIndex].name}  v"
        btnMute.text = if (isMuted) "Звук: ВЫКЛ" else "Звук: ВКЛ"

        listOf(btnEngine, btnGeo, btnTheme, btnWipe).forEach {
            it.background = makeRounded(p.surface, dp(17), p.border, dp(1))
            it.setTextColor(p.text)
        }

        if (isMuted) {
            btnMute.background = makeRounded(Color.parseColor("#991B1B"), dp(17), Color.parseColor("#EF4444"), dp(1))
            btnMute.setTextColor(Color.WHITE)
        } else {
            btnMute.background = makeRounded(p.surface, dp(17), p.border, dp(1))
            btnMute.setTextColor(p.text)
        }
    }

    private fun injectGeoSpoof(url: String) {
        val isYandex = url.contains("yandex.", ignoreCase = true) || url.contains("ya.ru", ignoreCase = true)
        val preset = if (isYandex) geoPresets[2] else geoPresets[currentGeoIndex]
        val js = """
            (function() {
                const coords = {
                    latitude: ${preset.lat},
                    longitude: ${preset.lon},
                    accuracy: 25,
                    altitude: null,
                    altitudeAccuracy: null,
                    heading: null,
                    speed: null
                };
                const fakePos = { coords: coords, timestamp: Date.now() };
                if (navigator.geolocation) {
                    navigator.geolocation.getCurrentPosition = function(ok) {
                        if (typeof ok === 'function') ok(fakePos);
                    };
                    navigator.geolocation.watchPosition = function(ok) {
                        if (typeof ok === 'function') ok(fakePos);
                        return 1;
                    };
                    navigator.geolocation.clearWatch = function() {};
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun injectMute(muted: Boolean) {
        val state = if (muted) "true" else "false"
        val js = """
            (function() {
                window.__serostMuted = $state;
                document.querySelectorAll('audio, video').forEach(function(el) {
                    el.muted = window.__serostMuted;
                    el.volume = window.__serostMuted ? 0 : 1;
                });
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun animateTap(view: View) {
        view.animate().cancel()
        view.scaleX = 0.94f
        view.scaleY = 0.94f
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(140)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun makeRounded(fillColor: Int, radiusPx: Int, strokeColor: Int, strokePx: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx.toFloat()
            setColor(fillColor)
            if (strokePx > 0) setStroke(strokePx, strokeColor)
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(urlInput.windowToken, 0)
    }

    private fun savePrefs() {
        getSharedPreferences("serost_prefs", Context.MODE_PRIVATE).edit()
            .putInt("engine", currentEngineIndex)
            .putInt("geo", currentGeoIndex)
            .putInt("theme", currentThemeIndex)
            .putBoolean("muted", isMuted)
            .apply()
    }

    private fun clearBrowserData() {
        webView.clearCache(true)
        webView.clearHistory()
        webView.clearFormData()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
    }

    override fun onDestroy() {
        clearBrowserData()
        webView.destroy()
        super.onDestroy()
    }
}
