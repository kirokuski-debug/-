package com.serost.browser

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var rootContainer: FrameLayout
    private lateinit var topBar: LinearLayout
    private lateinit var topCatLogo: ImageView
    private lateinit var urlInput: EditText
    private lateinit var btnBack: TextView
    private lateinit var btnForward: TextView
    private lateinit var btnLinkCheck: TextView
    private lateinit var btnReload: TextView
    private lateinit var btnEngine: TextView
    private lateinit var btnProxy: TextView
    private lateinit var btnAvatar: TextView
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
    private data class CatAvatar(val name: String, val drawableRes: Int, val aliasName: String)
    private data class Palette(
        val name: String,
        val bg: Int,
        val bar: Int,
        val surface: Int,
        val surfaceActive: Int,
        val text: Int,
        val textMuted: Int,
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

    private val avatars = listOf(
        CatAvatar("Серый", R.drawable.cat_gray, "com.serost.browser.IconGray"),
        CatAvatar("Чёрно-белый", R.drawable.cat_tuxedo, "com.serost.browser.IconTuxedo"),
        CatAvatar("Белый", R.drawable.cat_white, "com.serost.browser.IconWhite"),
        CatAvatar("Полосатый", R.drawable.cat_tabby, "com.serost.browser.IconTabby"),
        CatAvatar("Рыжий", R.drawable.cat_ginger, "com.serost.browser.IconGinger"),
        CatAvatar("Голубоглазый", R.drawable.cat_blue_eyes, "com.serost.browser.IconBlueEyes"),
        CatAvatar("Зелёный", R.drawable.cat_green, "com.serost.browser.IconGreen"),
        CatAvatar("Трёхцветный", R.drawable.cat_calico, "com.serost.browser.IconCalico"),
        CatAvatar("Сиамский", R.drawable.cat_siamese, "com.serost.browser.IconSiamese"),
        CatAvatar("Пятнистый", R.drawable.cat_spotted, "com.serost.browser.IconSpotted")
    )

    private val palettes = listOf(
        Palette("Серая", Color.parseColor("#18181B"), Color.parseColor("#202024"), Color.parseColor("#2C2C32"), Color.parseColor("#3E3E46"), Color.parseColor("#F4F4F5"), Color.parseColor("#A1A1AA"), Color.parseColor("#3F3F46")),
        Palette("Чёрная", Color.parseColor("#000000"), Color.parseColor("#0A0A0A"), Color.parseColor("#161616"), Color.parseColor("#262626"), Color.parseColor("#FFFFFF"), Color.parseColor("#8A8A8A"), Color.parseColor("#262626")),
        Palette("Белая", Color.parseColor("#F4F4F5"), Color.parseColor("#FFFFFF"), Color.parseColor("#ECECEF"), Color.parseColor("#DDDDE2"), Color.parseColor("#111827"), Color.parseColor("#6B7280"), Color.parseColor("#D4D4D8")),
        Palette("Красная", Color.parseColor("#1A0A0C"), Color.parseColor("#240E11"), Color.parseColor("#34151A"), Color.parseColor("#4C1F26"), Color.parseColor("#FEE2E2"), Color.parseColor("#FCA5A5"), Color.parseColor("#5C222B"))
    )

    private val proxySchemes = listOf("off", "socks5", "http", "https")
    private val proxyLabels = listOf("Выключен", "SOCKS5", "HTTP", "HTTPS")

    private var currentEngineIndex = 0
    private var currentGeoIndex = 2
    private var currentThemeIndex = 0
    private var currentAvatarIndex = 0
    private var currentProxyType = 0
    private var currentProxyAddress = ""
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
        currentAvatarIndex = prefs.getInt("avatar", 0).coerceIn(avatars.indices)
        currentProxyType = prefs.getInt("proxy_type", 0).coerceIn(proxySchemes.indices)
        currentProxyAddress = prefs.getString("proxy_addr", "") ?: ""
        isMuted = prefs.getBoolean("muted", false)

        bindViews()
        setupLogoShape()
        setupWebView()
        setupActions()
        applyTheme()
        applyAvatarVisual()
        applyProxyIfNeeded(showToast = false)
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
        topCatLogo = findViewById(R.id.topCatLogo)
        urlInput = findViewById(R.id.urlInput)
        btnBack = findViewById(R.id.btnBack)
        btnForward = findViewById(R.id.btnForward)
        btnLinkCheck = findViewById(R.id.btnLinkCheck)
        btnReload = findViewById(R.id.btnReload)
        btnEngine = findViewById(R.id.btnEngine)
        btnProxy = findViewById(R.id.btnProxy)
        btnAvatar = findViewById(R.id.btnAvatar)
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

    private fun setupLogoShape() {
        topCatLogo.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        topCatLogo.clipToOutline = true
        topCatLogo.setOnClickListener {
            animateTap(it)
            showAvatarSheet()
        }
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
                return !(url.startsWith("http://") || url.startsWith("https://"))
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                if (url != null) {
                    urlInput.setText(url)
                    updateLinkBadge(url)
                    injectGeoSpoof(url)
                    if (isMuted) injectMute(true)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (url != null) {
                    urlInput.setText(url)
                    updateLinkBadge(url)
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

        btnLinkCheck.setOnClickListener {
            animateTap(it)
            showLinkCheckSheet(webView.url ?: urlInput.text.toString())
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

        btnProxy.setOnClickListener {
            animateTap(it)
            showProxySheet()
        }

        btnAvatar.setOnClickListener {
            animateTap(it)
            showAvatarSheet()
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

        sheetOverlay.setOnClickListener { hideSheet() }
        sheetCard.setOnClickListener { }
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
        updateLinkBadge(url)
        webView.loadUrl(url)
    }

    private fun analyzeUrl(rawUrl: String): Triple<String, Int, List<String>> {
        val url = rawUrl.trim()
        if (url.isEmpty()) return Triple("?", Color.parseColor("#6B7280"), listOf("Адрес пустой"))
        val uri = try { Uri.parse(url) } catch (_: Exception) { null }
        val scheme = uri?.scheme?.lowercase() ?: ""
        val host = uri?.host?.lowercase() ?: ""
        val notes = mutableListOf<String>()
        var risk = 0

        if (scheme == "https") {
            notes.add("Шифрование: HTTPS (защищено)")
        } else {
            notes.add("Шифрование: HTTP (незащищено)")
            risk += 1
        }

        if (host.isEmpty()) {
            notes.add("Домен не распознан")
            risk += 1
        } else {
            notes.add("Домен: $host")
            if (host.contains("xn--")) {
                notes.add("Внимание: обнаружен punycode (возможна подмена символов)")
                risk += 2
            }
            if (host.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$"))) {
                notes.add("Внимание: переход по голому IP-адресу")
                risk += 2
            }
            if (host.split(".").size >= 5) {
                notes.add("Внимание: слишком много поддоменов")
                risk += 1
            }
        }

        if (url.contains("@")) {
            notes.add("Риск: символ @ в ссылке может скрывать настоящий сайт")
            risk += 2
        }

        val shorteners = listOf("bit.ly", "tinyurl.com", "clck.ru", "t.co", "goo.gl", "cutt.ly")
        if (shorteners.any { host == it || host.endsWith(".$it") }) {
            notes.add("Внимание: сокращённая ссылка, конечный адрес скрыт")
            risk += 1
        }

        return when {
            risk >= 2 -> Triple("!", Color.parseColor("#DC2626"), notes)
            risk == 1 -> Triple("~", Color.parseColor("#D97706"), notes)
            else -> Triple("OK", Color.parseColor("#059669"), notes)
        }
    }

    private fun updateLinkBadge(url: String) {
        val (label, color, _) = analyzeUrl(url)
        btnLinkCheck.text = label
        btnLinkCheck.setTextColor(Color.WHITE)
        btnLinkCheck.background = makeRounded(color, dp(12), color, dp(1))
    }

    private fun showLinkCheckSheet(url: String) {
        val p = palettes[currentThemeIndex]
        val (badge, color, notes) = analyzeUrl(url)
        prepareSheet("Проверка ссылки")

        val statusBox = TextView(this).apply {
            text = when (badge) {
                "OK" -> "Статус: ссылка выглядит безопасной"
                "~" -> "Статус: есть предупреждения"
                "!" -> "Статус: подозрительная ссылка"
                else -> "Статус: нет данных"
            }
            textSize = 14f
            setTextColor(Color.WHITE)
            paint.isFakeBoldText = true
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = makeRounded(color, dp(14), color, dp(1))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        sheetItemsContainer.addView(statusBox)

        notes.forEach { note ->
            val tv = TextView(this).apply {
                text = "• $note"
                textSize = 13f
                setTextColor(p.text)
                setPadding(dp(10), dp(6), dp(10), dp(6))
            }
            sheetItemsContainer.addView(tv)
        }
        animateSheetIn()
    }

    private fun showAvatarSheet() {
        val p = palettes[currentThemeIndex]
        prepareSheet("Аватарка и иконка браузера")

        avatars.forEachIndexed { index, avatar ->
            val selected = index == currentAvatarIndex
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(12), dp(8))
                background = makeRounded(
                    if (selected) p.surfaceActive else Color.TRANSPARENT,
                    dp(14),
                    if (selected) p.border else Color.TRANSPARENT,
                    if (selected) dp(1) else 0
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                setOnClickListener {
                    animateTap(it)
                    hideSheet()
                    currentAvatarIndex = index
                    savePrefs()
                    applyAvatarVisual()
                    applyLauncherIcon(index)
                    updateChips()
                }
            }

            val img = ImageView(this).apply {
                setImageResource(avatar.drawableRes)
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(12)
                }
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setOval(0, 0, view.width, view.height)
                    }
                }
                clipToOutline = true
            }

            val tv = TextView(this).apply {
                text = avatar.name
                textSize = 15f
                setTextColor(p.text)
                paint.isFakeBoldText = true
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            row.addView(img)
            row.addView(tv)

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

        animateSheetIn()
    }

    private fun applyAvatarVisual() {
        topCatLogo.setImageResource(avatars[currentAvatarIndex].drawableRes)
    }

    private fun applyLauncherIcon(selectedIndex: Int) {
        avatars.forEachIndexed { idx, avatar ->
            val state = if (idx == selectedIndex) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            packageManager.setComponentEnabledSetting(
                ComponentName(this, avatar.aliasName),
                state,
                PackageManager.DONT_KILL_APP
            )
        }
        Toast.makeText(this, "Иконка обновлена (может смениться через несколько секунд)", Toast.LENGTH_SHORT).show()
    }

    private fun showProxySheet() {
        val p = palettes[currentThemeIndex]
        prepareSheet("Настройки прокси (SOCKS5 / HTTP)")

        var tempType = currentProxyType
        val addrInput = EditText(this).apply {
            hint = "host:port (например 127.0.0.1:1080)"
            setText(currentProxyAddress)
            setTextColor(p.text)
            setHintTextColor(p.textMuted)
            textSize = 14f
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = makeRounded(p.surface, dp(14), p.border, dp(1))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        sheetItemsContainer.addView(addrInput)

        val rows = mutableListOf<LinearLayout>()
        proxyLabels.forEachIndexed { idx, label ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                setOnClickListener {
                    tempType = idx
                    rows.forEachIndexed { rIdx, r ->
                        val active = rIdx == tempType
                        r.background = makeRounded(
                            if (active) p.surfaceActive else Color.TRANSPARENT,
                            dp(14),
                            if (active) p.border else Color.TRANSPARENT,
                            if (active) dp(1) else 0
                        )
                    }
                }
            }
            val active = idx == tempType
            row.background = makeRounded(
                if (active) p.surfaceActive else Color.TRANSPARENT,
                dp(14),
                if (active) p.border else Color.TRANSPARENT,
                if (active) dp(1) else 0
            )
            val tv = TextView(this).apply {
                text = label
                textSize = 15f
                setTextColor(p.text)
                paint.isFakeBoldText = true
            }
            row.addView(tv)
            rows.add(row)
            sheetItemsContainer.addView(row)
        }

        val applyBtn = TextView(this).apply {
            text = "Применить прокси"
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            paint.isFakeBoldText = true
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = makeRounded(Color.parseColor("#2563EB"), dp(14), Color.parseColor("#3B82F6"), dp(1))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
            setOnClickListener {
                currentProxyType = tempType
                currentProxyAddress = addrInput.text.toString().trim()
                savePrefs()
                applyProxyIfNeeded(showToast = true)
                updateChips()
                hideSheet()
            }
        }
        sheetItemsContainer.addView(applyBtn)

        animateSheetIn()
    }

    private fun applyProxyIfNeeded(showToast: Boolean) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            if (showToast) Toast.makeText(this, "Это устройство не поддерживает WebView прокси", Toast.LENGTH_SHORT).show()
            return
        }
        val executor = Executors.newSingleThreadExecutor()
        val controller = ProxyController.getInstance()
        if (currentProxyType == 0 || currentProxyAddress.isEmpty()) {
            controller.clearProxyOverride(executor) {
                if (showToast) runOnUiThread {
                    Toast.makeText(this, "Прокси выключен", Toast.LENGTH_SHORT).show()
                }
            }
            return
        }
        val scheme = proxySchemes[currentProxyType]
        val rule = "$scheme://$currentProxyAddress"
        val config = ProxyConfig.Builder()
            .addProxyRule(rule)
            .addDirect()
            .build()
        try {
            controller.setProxyOverride(config, executor) {
                if (showToast) runOnUiThread {
                    Toast.makeText(this, "Прокси активен: $rule", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            if (showToast) Toast.makeText(this, "Ошибка адреса прокси", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showSheet(
        title: String,
        items: List<Pair<String, String>>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit
    ) {
        val p = palettes[currentThemeIndex]
        prepareSheet(title)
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
                ).apply { bottomMargin = dp(6) }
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
            textCol.addView(TextView(this).apply {
                text = label
                textSize = 15f
                setTextColor(p.text)
                paint.isFakeBoldText = true
            })
            textCol.addView(TextView(this).apply {
                text = subtitle
                textSize = 12f
                setTextColor(p.textMuted)
            })
            row.addView(textCol)

            if (selected) {
                row.addView(TextView(this).apply {
                    text = "Выбрано"
                    textSize = 11f
                    setTextColor(p.text)
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                    background = makeRounded(p.surface, dp(10), p.border, dp(1))
                })
            }
            sheetItemsContainer.addView(row)
        }
        animateSheetIn()
    }

    private fun prepareSheet(title: String) {
        val p = palettes[currentThemeIndex]
        sheetTitle.text = title
        sheetTitle.setTextColor(p.textMuted)
        sheetCard.background = makeRounded(p.bar, dp(20), p.border, dp(1))
        sheetCard.elevation = dp(18).toFloat()
        sheetItemsContainer.removeAllViews()
    }

    private fun animateSheetIn() {
        isSheetOpen = true
        sheetOverlay.visibility = View.VISIBLE
        sheetOverlay.alpha = 0f
        sheetCard.alpha = 0f
        sheetCard.translationY = -dp(18).toFloat()
        sheetCard.scaleX = 0.94f
        sheetCard.scaleY = 0.94f
        sheetOverlay.animate().alpha(1f).setDuration(180).setInterpolator(DecelerateInterpolator()).start()
        sheetCard.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(DecelerateInterpolator(1.6f)).start()
    }

    private fun hideSheet() {
        if (!isSheetOpen) return
        isSheetOpen = false
        sheetCard.animate().alpha(0f).translationY(-dp(12).toFloat()).scaleX(0.96f).scaleY(0.96f).setDuration(150).start()
        sheetOverlay.animate().alpha(0f).setDuration(160).withEndAction { sheetOverlay.visibility = View.GONE }.start()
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
        btnProxy.text = if (currentProxyType == 0 || currentProxyAddress.isEmpty()) {
            "Прокси: ВЫКЛ"
        } else {
            "Прокси: ${proxyLabels[currentProxyType]}"
        }
        btnAvatar.text = "Ава: ${avatars[currentAvatarIndex].name}"
        btnGeo.text = "Гео: ${geoPresets[currentGeoIndex].name}  v"
        btnTheme.text = "Тема: ${palettes[currentThemeIndex].name}  v"
        btnMute.text = if (isMuted) "Звук: ВЫКЛ" else "Звук: ВКЛ"

        listOf(btnEngine, btnProxy, btnAvatar, btnGeo, btnTheme, btnWipe).forEach {
            it.background = makeRounded(p.surface, dp(17), p.border, dp(1))
            it.setTextColor(p.text)
        }
        if (currentProxyType != 0 && currentProxyAddress.isNotEmpty()) {
            btnProxy.background = makeRounded(Color.parseColor("#1D4ED8"), dp(17), Color.parseColor("#3B82F6"), dp(1))
            btnProxy.setTextColor(Color.WHITE)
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
        view.animate().scaleX(1f).scaleY(1f).setDuration(140).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun makeRounded(fillColor: Int, radiusPx: Int, strokeColor: Int, strokePx: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx.toFloat()
            setColor(fillColor)
            if (strokePx > 0) setStroke(strokePx, strokeColor)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(urlInput.windowToken, 0)
    }

    private fun savePrefs() {
        getSharedPreferences("serost_prefs", Context.MODE_PRIVATE).edit()
            .putInt("engine", currentEngineIndex)
            .putInt("geo", currentGeoIndex)
            .putInt("theme", currentThemeIndex)
            .putInt("avatar", currentAvatarIndex)
            .putInt("proxy_type", currentProxyType)
            .putString("proxy_addr", currentProxyAddress)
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
