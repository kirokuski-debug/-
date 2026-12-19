package com.serost.browser

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import java.util.concurrent.Executors
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : AppCompatActivity() {

    private lateinit var rootLayout: FrameLayout
    private lateinit var topBar: LinearLayout
    private lateinit var catAvatarTop: ImageView
    private lateinit var searchBarContainer: LinearLayout
    private lateinit var btnSearchEngine: ImageView
    private lateinit var urlInput: EditText
    private lateinit var btnGo: TextView
    private lateinit var btnMute: ImageView
    private lateinit var btnSettings: ImageView
    private lateinit var btnLinkCheck: LinearLayout
    private lateinit var linkCheckDot: View
    private lateinit var linkCheckText: TextView
    private lateinit var httpWarningBanner: TextView
    private lateinit var sandboxBanner: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var webView: WebView
    private lateinit var sandboxWebView: WebView
    private lateinit var sheetOverlay: View
    private lateinit var bottomSheet: ScrollView
    private lateinit var sheetContent: LinearLayout

    private val prefs by lazy { getSharedPreferences("serost_prefs", Context.MODE_PRIVATE) }
    private val smoothInterpolator = DecelerateInterpolator(2.0f)

    private var isMuted = false
    private var inSandbox = false
    private var currentUrl = ""
    private val approvedHttpHosts = mutableSetOf<String>()

    private val catDrawables = listOf(
        "cat_gray" to R.drawable.cat_gray,
        "cat_tuxedo" to R.drawable.cat_tuxedo,
        "cat_white" to R.drawable.cat_white,
        "cat_tabby" to R.drawable.cat_tabby,
        "cat_ginger" to R.drawable.cat_ginger,
        "cat_blue_eyes" to R.drawable.cat_blue_eyes,
        "cat_green" to R.drawable.cat_green,
        "cat_calico" to R.drawable.cat_calico,
        "cat_siamese" to R.drawable.cat_siamese,
        "cat_spotted" to R.drawable.cat_spotted
    )

    private val yandexDomains = listOf(
        "yandex.", "ya.ru", "dzen.ru", "kinopoisk.ru", "yastatic.net"
    )

    data class ThemePalette(
        val bg: Int,
        val surface: Int,
        val inputBg: Int,
        val text: Int,
        val subText: Int,
        val accent: Int
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupWebViews()
        setupListeners()
        updateTopCatAvatar()
        applyTheme(prefs.getString("theme", "gray") ?: "gray")
        applySavedProxy()

        val startUrl = getSearchHomeUrl()
        loadTargetUrl(startUrl)
    }

    private fun bindViews() {
        rootLayout = findViewById(R.id.rootLayout)
        topBar = findViewById(R.id.topBar)
        catAvatarTop = findViewById(R.id.catAvatarTop)
        searchBarContainer = findViewById(R.id.searchBarContainer)
        btnSearchEngine = findViewById(R.id.btnSearchEngine)
        urlInput = findViewById(R.id.urlInput)
        btnGo = findViewById(R.id.btnGo)
        btnMute = findViewById(R.id.btnMute)
        btnSettings = findViewById(R.id.btnSettings)
        btnLinkCheck = findViewById(R.id.btnLinkCheck)
        linkCheckDot = findViewById(R.id.linkCheckDot)
        linkCheckText = findViewById(R.id.linkCheckText)
        httpWarningBanner = findViewById(R.id.httpWarningBanner)
        sandboxBanner = findViewById(R.id.sandboxBanner)
        progressBar = findViewById(R.id.progressBar)
        webView = findViewById(R.id.webView)
        sandboxWebView = findViewById(R.id.sandboxWebView)
        sheetOverlay = findViewById(R.id.sheetOverlay)
        bottomSheet = findViewById(R.id.bottomSheet)
        sheetContent = findViewById(R.id.sheetContent)
    }

    private fun updateTopCatAvatar() {
        val selectedId = prefs.getString("selected_icon", "cat_gray") ?: "cat_gray"
        val resId = catDrawables.find { it.first == selectedId }?.second ?: R.drawable.cat_gray
        catAvatarTop.setImageResource(resId)
        catAvatarTop.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(getCurrentPalette().inputBg)
        }
        catAvatarTop.clipToOutline = true
    }

    private fun updateSearchEngineIcon() {
        val engine = prefs.getString("search_engine", "ddg") ?: "ddg"
        val p = getCurrentPalette()
        btnSearchEngine.setImageDrawable(SearchEngineIconDrawable(engine))
        btnSearchEngine.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(p.surface)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebViews() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = false
            setGeolocationEnabled(true)
            builtInZoomControls = true
            displayZoomControls = false
            loadWithOverviewMode = true
            useWideViewPort = true
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
        webView.webViewClient = createWebClient(isSandboxClient = false)
        webView.webChromeClient = createChromeClient(isSandboxClient = false)

        sandboxWebView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = false
            databaseEnabled = false
            saveFormData = false
            setGeolocationEnabled(false)
            cacheMode = WebSettings.LOAD_NO_CACHE
            builtInZoomControls = true
            displayZoomControls = false
            loadWithOverviewMode = true
            useWideViewPort = true
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(sandboxWebView, false)
        sandboxWebView.webViewClient = createWebClient(isSandboxClient = true)
        sandboxWebView.webChromeClient = createChromeClient(isSandboxClient = true)
    }

    private fun createWebClient(isSandboxClient: Boolean) = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val target = request?.url?.toString() ?: return false

            if (isInsecureHttpUrl(target)) {
                val host = Uri.parse(target).host?.lowercase().orEmpty()
                if (!approvedHttpHosts.contains(host)) {
                    showInsecureHttpWarning(target)
                    return true
                }
            }

            val shouldSandbox = isYandexUrl(target)
            if (shouldSandbox && !isSandboxClient) {
                enterSandboxAndLoad(target)
                return true
            }
            if (!shouldSandbox && isSandboxClient && (target.startsWith("http://") || target.startsWith("https://"))) {
                exitSandboxAndLoad(target)
                return true
            }
            return false
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            val loaded = url ?: return
            currentUrl = loaded
            urlInput.setText(loaded)
            updateLinkCheckBar(loaded)
            httpWarningBanner.visibility = if (isInsecureHttpUrl(loaded)) View.VISIBLE else View.GONE
            progressBar.visibility = View.GONE
            if (isMuted) {
                injectMuteScript(view)
            }
        }
    }

    private fun createChromeClient(isSandboxClient: Boolean) = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            progressBar.progress = newProgress
        }

        override fun onGeolocationPermissionsShowPrompt(
            origin: String?,
            callback: GeolocationPermissions.Callback?
        ) {
            if (isSandboxClient) {
                callback?.invoke(origin, false, false)
            } else {
                val geoMode = prefs.getString("geo_mode", "off") ?: "off"
                callback?.invoke(origin, geoMode != "off", false)
            }
        }
    }

    private fun setupListeners() {
        catAvatarTop.setOnClickListener { showIconPickerSheet() }
        btnSearchEngine.setOnClickListener { showSearchEngineSheet() }
        btnGo.setOnClickListener { handleUrlInput() }
        urlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                handleUrlInput()
                true
            } else false
        }

        btnMute.setOnClickListener {
            isMuted = !isMuted
            updateToolbarIcons()
            val active = if (inSandbox) sandboxWebView else webView
            if (isMuted) {
                injectMuteScript(active)
                Toast.makeText(this, "Звук на странице выключен", Toast.LENGTH_SHORT).show()
            } else {
                active.reload()
            }
        }

        btnLinkCheck.setOnClickListener { showLinkCheckSheet() }
        btnSettings.setOnClickListener { showSettingsSheet() }
        sheetOverlay.setOnClickListener { hideSheet() }
    }

    private fun updateToolbarIcons() {
        val p = getCurrentPalette()
        btnMute.setImageDrawable(SpeakerIconDrawable(p.text, isMuted))
        btnMute.background = roundedRect(p.inputBg, 10f)
        btnSettings.setImageDrawable(GearIconDrawable(p.text))
        btnSettings.background = roundedRect(p.inputBg, 10f)
        updateSearchEngineIcon()
    }

    private fun handleUrlInput() {
        val raw = urlInput.text.toString().trim()
        if (raw.isEmpty()) return
        val target = when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.contains(".") && !raw.contains(" ") -> "https://$raw"
            else -> buildSearchUrl(raw)
        }
        loadTargetUrl(target)
    }

    private fun loadTargetUrl(url: String, bypassHttpWarning: Boolean = false) {
        if (!bypassHttpWarning && isInsecureHttpUrl(url)) {
            val host = Uri.parse(url).host?.lowercase().orEmpty()
            if (!approvedHttpHosts.contains(host)) {
                showInsecureHttpWarning(url)
                return
            }
        }

        updateLinkCheckBar(url)
        httpWarningBanner.visibility = if (isInsecureHttpUrl(url)) View.VISIBLE else View.GONE

        if (isYandexUrl(url)) {
            enterSandboxAndLoad(url)
        } else {
            if (inSandbox) {
                exitSandboxAndLoad(url)
            } else {
                webView.loadUrl(url)
            }
        }
    }

    private fun isInsecureHttpUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("http://")
    }

    private fun showInsecureHttpWarning(targetUrl: String) {
        val host = Uri.parse(targetUrl).host?.lowercase().orEmpty()
        httpWarningBanner.visibility = View.VISIBLE
        showSheet { container, palette ->
            container.addView(makeTitle("Незащищённое соединение", palette))
            container.addView(makeBody(
                "Серость не рекомендует этот сайт, советуем включить VPN перед заходом.",
                palette
            ))
            container.addView(makeBody(targetUrl, palette, isSub = true))
            container.addView(makeButton("Вернуться назад", palette) {
                httpWarningBanner.visibility = if (isInsecureHttpUrl(currentUrl)) View.VISIBLE else View.GONE
                hideSheet()
            })
            container.addView(makeButton("Всё равно открыть", palette) {
                if (host.isNotEmpty()) approvedHttpHosts.add(host)
                hideSheet()
                loadTargetUrl(targetUrl, bypassHttpWarning = true)
            })
        }
    }

    private fun isYandexUrl(url: String): Boolean {
        val host = Uri.parse(url).host?.lowercase() ?: return false
        return yandexDomains.any { host.contains(it) }
    }

    private fun enterSandboxAndLoad(url: String) {
        inSandbox = true
        webView.visibility = View.GONE
        sandboxWebView.visibility = View.VISIBLE
        sandboxBanner.visibility = View.VISIBLE
        sandboxWebView.loadUrl(url)
    }

    private fun exitSandboxAndLoad(url: String) {
        inSandbox = false
        clearSandboxData()
        sandboxWebView.visibility = View.GONE
        sandboxBanner.visibility = View.GONE
        webView.visibility = View.VISIBLE
        webView.loadUrl(url)
    }

    private fun clearSandboxData() {
        sandboxWebView.stopLoading()
        sandboxWebView.loadUrl("about:blank")
        sandboxWebView.clearCache(true)
        sandboxWebView.clearHistory()
        sandboxWebView.clearFormData()
    }

    private fun injectMuteScript(view: WebView?) {
        val js = """
            (function() {
                document.querySelectorAll('video, audio').forEach(function(el) {
                    el.muted = true;
                    el.volume = 0;
                });
            })();
        """.trimIndent()
        view?.evaluateJavascript(js, null)
    }

    private fun analyzeUrl(url: String): Pair<Int, String> {
        if (url.isBlank()) return Color.parseColor("#6C6C78") to "Проверка ссылки: страница ещё не открыта"
        val lower = url.lowercase()
        val isHttps = lower.startsWith("https://")
        val hasSuspicious = listOf("xn--", "free-robux", "login-verify", "bit.ly").any { lower.contains(it) }
        return when {
            hasSuspicious -> Color.parseColor("#C94A4A") to "Подозрительная ссылка: проверьте адрес вручную"
            isYandexUrl(url) -> Color.parseColor("#D49B35") to "Изолированный режим (песочница): Яндекс"
            isHttps -> Color.parseColor("#47A863") to "Защищённое соединение HTTPS"
            else -> Color.parseColor("#C94A4A") to "Незащищённое соединение HTTP — советуем включить VPN"
        }
    }

    private fun updateLinkCheckBar(url: String) {
        val p = getCurrentPalette()
        val (dotColor, message) = analyzeUrl(url)
        btnLinkCheck.background = roundedRect(p.inputBg, 10f)
        linkCheckDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(dotColor)
        }
        linkCheckText.text = message
        linkCheckText.setTextColor(p.subText)
    }

    private fun getSearchHomeUrl(): String = when (prefs.getString("search_engine", "ddg")) {
        "google" -> "https://www.google.com"
        "yandex" -> "https://ya.ru"
        else -> "https://duckduckgo.com"
    }

    private fun buildSearchUrl(query: String): String {
        val encoded = Uri.encode(query)
        return when (prefs.getString("search_engine", "ddg")) {
            "google" -> "https://www.google.com/search?q=$encoded"
            "yandex" -> "https://yandex.ru/search/?text=$encoded"
            else -> "https://duckduckgo.com/?q=$encoded"
        }
    }

    private fun showSheet(buildContent: (LinearLayout, ThemePalette) -> Unit) {
        val palette = getCurrentPalette()
        sheetContent.removeAllViews()
        sheetContent.background = roundedTopRect(palette.surface, 22f)
        buildContent(sheetContent, palette)

        sheetOverlay.visibility = View.VISIBLE
        bottomSheet.visibility = View.VISIBLE

        sheetOverlay.animate().cancel()
        bottomSheet.animate().cancel()

        sheetOverlay.alpha = 0f
        sheetOverlay.animate().alpha(1f).setDuration(220).setInterpolator(smoothInterpolator).start()

        bottomSheet.translationY = 180f
        bottomSheet.alpha = 0f
        bottomSheet.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(280)
            .setInterpolator(smoothInterpolator)
            .start()
    }

    private fun hideSheet() {
        sheetOverlay.animate().alpha(0f).setDuration(180).setInterpolator(smoothInterpolator)
            .withEndAction { sheetOverlay.visibility = View.GONE }.start()

        bottomSheet.animate().translationY(140f).alpha(0f).setDuration(200)
            .setInterpolator(smoothInterpolator)
            .withEndAction { bottomSheet.visibility = View.GONE }.start()
    }

    private fun showLinkCheckSheet() {
        showSheet { container, palette ->
            val (_, message) = analyzeUrl(currentUrl)
            container.addView(makeTitle("Проверка ссылки", palette))
            container.addView(makeBody(currentUrl.ifBlank { "Страница ещё не открыта" }, palette, isSub = true))
            container.addView(makeBody(message, palette))
            container.addView(makeButton("Закрыть", palette) { hideSheet() })
        }
    }

    private fun showSettingsSheet() {
        showSheet { container, palette ->
            container.addView(makeTitle("Настройки", palette))
            container.addView(makeButton("Поисковая система", palette) { showSearchEngineSheet() })
            container.addView(makeButton("Иконка приложения", palette) { showIconPickerSheet() })
            container.addView(makeButton("Тема оформления", palette) { showThemeSheet() })
            container.addView(makeButton("Геолокация", palette) { showGeoSheet() })
            container.addView(makeButton("Прокси-сервер", palette) { showProxySheet() })
            container.addView(makeButton("Очистить данные сейчас", palette) {
                clearAllData()
                Toast.makeText(this, "Данные и кэш очищены", Toast.LENGTH_SHORT).show()
                hideSheet()
            })
        }
    }

    // Меню выбора поисковой системы с иконками и названиями (как в Firefox)
    private fun showSearchEngineSheet() {
        showSheet { container, palette ->
            val currentEngine = prefs.getString("search_engine", "ddg") ?: "ddg"
            container.addView(makeTitle("Поисковая система", palette))

            val engines = listOf(
                Triple("DuckDuckGo", "Приватный поиск без отслеживания", "ddg"),
                Triple("Google", "Классический поиск Google", "google"),
                Triple("Яндекс", "Откроется в изолированной песочнице", "yandex")
            )

            engines.forEach { (title, subtitle, key) ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = roundedRect(if (key == currentEngine) palette.accent else palette.inputBg, 14f)
                    setPadding(dp(12), dp(10), dp(14), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        prefs.edit().putString("search_engine", key).apply()
                        updateSearchEngineIcon()
                        loadTargetUrl(getSearchHomeUrl())
                        hideSheet()
                    }
                }

                val icon = ImageView(this).apply {
                    setImageDrawable(SearchEngineIconDrawable(key))
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                        marginEnd = dp(12)
                    }
                }

                val textCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val titleView = TextView(this).apply {
                    text = title
                    setTextColor(palette.text)
                    textSize = 15f
                    setTypeface(typeface, Typeface.BOLD)
                }

                val subView = TextView(this).apply {
                    text = subtitle
                    setTextColor(palette.subText)
                    textSize = 12f
                }

                textCol.addView(titleView)
                textCol.addView(subView)
                row.addView(icon)
                row.addView(textCol)
                container.addView(row)
            }
        }
    }

    private fun showIconPickerSheet() {
        showSheet { container, palette ->
            container.addView(makeTitle("Иконка приложения", palette))

            val columns = 5
            var rowLayout: LinearLayout? = null
            catDrawables.forEachIndexed { index, (catId, resId) ->
                if (index % columns == 0) {
                    rowLayout = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(10) }
                    }
                    container.addView(rowLayout)
                }

                val iconView = ImageView(this).apply {
                    setImageResource(resId)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    val size = dp(56)
                    layoutParams = LinearLayout.LayoutParams(size, size).apply {
                        marginStart = dp(4)
                        marginEnd = dp(4)
                    }
                    background = roundedRect(palette.inputBg, 14f)
                    clipToOutline = true
                    setOnClickListener {
                        prefs.edit().putString("selected_icon", catId).apply()
                        updateTopCatAvatar()
                        switchLauncherIcon(catId)
                        Toast.makeText(this@MainActivity, "Иконка обновлена", Toast.LENGTH_SHORT).show()
                        hideSheet()
                    }
                }
                rowLayout?.addView(iconView)
            }

            container.addView(makeButton("Назад", palette) { showSettingsSheet() })
        }
    }

    private fun switchLauncherIcon(selectedCatId: String) {
        val pm = packageManager
        catDrawables.forEach { (catId, _) ->
            val aliasName = "$packageName.${catId.split("_").joinToString("") { it.replaceFirstChar(Char::uppercase) }}"
            try {
                pm.setComponentEnabledSetting(
                    ComponentName(this, aliasName),
                    if (catId == selectedCatId) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            } catch (_: Exception) {
                // Имя псевдонима должно совпадать с AndroidManifest.xml
            }
        }
    }

    private fun showThemeSheet() {
        showSheet { container, palette ->
            container.addView(makeTitle("Тема оформления", palette))
            listOf(
                "Серая" to "gray",
                "Чёрная" to "black",
                "Белая" to "white",
                "Красная" to "red"
            ).forEach { (label, key) ->
                container.addView(makeButton(label, palette) {
                    prefs.edit().putString("theme", key).apply()
                    applyTheme(key)
                    hideSheet()
                })
            }
            container.addView(makeButton("Назад", palette) { showSettingsSheet() })
        }
    }

    private fun showGeoSheet() {
        showSheet { container, palette ->
            container.addView(makeTitle("Геолокация", palette))
            val presets = listOf(
                "Отключена" to "off",
                "Берлин" to "berlin",
                "Варшава" to "warsaw",
                "Токио" to "tokyo",
                "Нью-Йорк" to "ny"
            )
            presets.forEach { (label, key) ->
                container.addView(makeButton(label, palette) {
                    prefs.edit().putString("geo_mode", key).apply()
                    Toast.makeText(this, "Геолокация: $label", Toast.LENGTH_SHORT).show()
                    hideSheet()
                })
            }
            container.addView(makeButton("Назад", palette) { showSettingsSheet() })
        }
    }

    private fun showProxySheet() {
        showSheet { container, palette ->
            container.addView(makeTitle("Прокси-сервер", palette))
            val proxyInput = makeInput(
                "Например: socks5://127.0.0.1:9050",
                prefs.getString("proxy_rule", "") ?: "",
                palette
            )
            container.addView(proxyInput)

            container.addView(makeButton("Применить", palette) {
                val rule = proxyInput.text.toString().trim()
                prefs.edit().putString("proxy_rule", rule).apply()
                applySavedProxy()
                hideSheet()
            })
            container.addView(makeButton("Отключить прокси-сервер", palette) {
                prefs.edit().remove("proxy_rule").apply()
                clearProxy()
                hideSheet()
            })
            container.addView(makeButton("Назад", palette) { showSettingsSheet() })
        }
    }

    private fun applySavedProxy() {
        val rule = prefs.getString("proxy_rule", "")?.trim().orEmpty()
        if (rule.isEmpty()) return
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            Toast.makeText(this, "Системный WebView не поддерживает прокси-сервер", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val config = ProxyConfig.Builder().addProxyRule(rule).build()
            ProxyController.getInstance().setProxyOverride(config, Executors.newSingleThreadExecutor()) {}
            Toast.makeText(this, "Прокси-сервер подключён", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка адреса прокси-сервера", Toast.LENGTH_SHORT).show()
        }
    }

    private fun clearProxy() {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            ProxyController.getInstance().clearProxyOverride(Executors.newSingleThreadExecutor()) {}
        }
        Toast.makeText(this, "Прокси-сервер отключён", Toast.LENGTH_SHORT).show()
    }

    private fun getCurrentPalette(): ThemePalette = when (prefs.getString("theme", "gray")) {
        "black" -> ThemePalette(
            bg = Color.parseColor("#0A0A0C"),
            surface = Color.parseColor("#16161A"),
            inputBg = Color.parseColor("#24242A"),
            text = Color.WHITE,
            subText = Color.parseColor("#9C9CA8"),
            accent = Color.parseColor("#3B3B45")
        )
        "white" -> ThemePalette(
            bg = Color.parseColor("#F4F4F6"),
            surface = Color.parseColor("#FFFFFF"),
            inputBg = Color.parseColor("#E6E6EC"),
            text = Color.parseColor("#1A1A1F"),
            subText = Color.parseColor("#666672"),
            accent = Color.parseColor("#D6D6E0")
        )
        "red" -> ThemePalette(
            bg = Color.parseColor("#210D10"),
            surface = Color.parseColor("#2E1318"),
            inputBg = Color.parseColor("#421C23"),
            text = Color.parseColor("#FFF2F2"),
            subText = Color.parseColor("#C99CA2"),
            accent = Color.parseColor("#7A2330")
        )
        else -> ThemePalette(
            bg = Color.parseColor("#1E1E22"),
            surface = Color.parseColor("#2A2A30"),
            inputBg = Color.parseColor("#3A3A44"),
            text = Color.WHITE,
            subText = Color.parseColor("#B0B0BC"),
            accent = Color.parseColor("#4B4B57")
        )
    }

    private fun applyTheme(themeKey: String) {
        val p = getCurrentPalette()
        rootLayout.setBackgroundColor(p.bg)
        topBar.setBackgroundColor(p.surface)
        searchBarContainer.background = roundedRect(p.inputBg, 14f)
        urlInput.setTextColor(p.text)
        urlInput.setHintTextColor(p.subText)
        btnGo.background = roundedRect(p.accent, 14f)
        btnGo.setTextColor(p.text)
        updateToolbarIcons()
        updateTopCatAvatar()
        updateLinkCheckBar(currentUrl)
    }

    private fun clearAllData() {
        webView.clearCache(true)
        webView.clearHistory()
        webView.clearFormData()
        clearSandboxData()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
    }

    override fun onDestroy() {
        clearAllData()
        super.onDestroy()
    }

    override fun onBackPressed() {
        val active = if (inSandbox) sandboxWebView else webView
        when {
            bottomSheet.visibility == View.VISIBLE -> hideSheet()
            active.canGoBack() -> active.goBack()
            else -> super.onBackPressed()
        }
    }

    private fun makeTitle(text: String, p: ThemePalette) = TextView(this).apply {
        this.text = text
        setTextColor(p.text)
        textSize = 18f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, 0, 0, dp(12))
    }

    private fun makeBody(text: String, p: ThemePalette, isSub: Boolean = false) = TextView(this).apply {
        this.text = text
        setTextColor(if (isSub) p.subText else p.text)
        textSize = if (isSub) 12.5f else 14f
        setPadding(0, 0, 0, dp(12))
    }

    private fun makeButton(text: String, p: ThemePalette, onClick: () -> Unit) = TextView(this).apply {
        this.text = text
        setTextColor(p.text)
        textSize = 15f
        gravity = Gravity.CENTER_VERTICAL
        background = roundedRect(p.inputBg, 14f)
        setPadding(dp(16), dp(13), dp(16), dp(13))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
        setOnClickListener { onClick() }
    }

    private fun makeInput(hint: String, value: String, p: ThemePalette, type: Int = InputType.TYPE_CLASS_TEXT) =
        EditText(this).apply {
            this.hint = hint
            setText(value)
            inputType = type
            setTextColor(p.text)
            setHintTextColor(p.subText)
            background = roundedRect(p.inputBg, 12f)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

    private fun roundedRect(color: Int, radiusDp: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dpF(radiusDp)
    }

    private fun roundedTopRect(color: Int, radiusDp: Float) = GradientDrawable().apply {
        setColor(color)
        val r = dpF(radiusDp)
        cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun dpF(v: Float): Float = v * resources.displayMetrics.density

    // Векторная иконка поисковой системы (без эмодзи)
    private class SearchEngineIconDrawable(private val engine: String) : Drawable() {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) / 2f

            val (bgColor, letter) = when (engine) {
                "google" -> Color.parseColor("#4285F4") to "G"
                "yandex" -> Color.parseColor("#FC3F1D") to "Я"
                else -> Color.parseColor("#DE5833") to "D"
            }

            bgPaint.color = bgColor
            canvas.drawCircle(cx, cy, r, bgPaint)

            textPaint.textSize = r * 1.15f
            val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(letter, cx, textY, textPaint)
        }

        override fun setAlpha(alpha: Int) {
            bgPaint.alpha = alpha
            textPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            bgPaint.colorFilter = colorFilter
            textPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // Векторная иконка динамика (без эмодзи)
    private class SpeakerIconDrawable(color: Int, private val muted: Boolean) : Drawable() {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
            strokeCap = Paint.Cap.ROUND
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            strokePaint.strokeWidth = (minOf(w, h) * 0.09f).coerceAtLeast(2f)

            val path = Path().apply {
                moveTo(w * 0.14f, h * 0.36f)
                lineTo(w * 0.34f, h * 0.36f)
                lineTo(w * 0.54f, h * 0.18f)
                lineTo(w * 0.54f, h * 0.82f)
                lineTo(w * 0.34f, h * 0.64f)
                lineTo(w * 0.14f, h * 0.64f)
                close()
            }
            canvas.drawPath(path, fillPaint)

            if (muted) {
                canvas.drawLine(w * 0.66f, h * 0.34f, w * 0.90f, h * 0.66f, strokePaint)
                canvas.drawLine(w * 0.90f, h * 0.34f, w * 0.66f, h * 0.66f, strokePaint)
            } else {
                canvas.drawArc(
                    w * 0.44f, h * 0.30f, w * 0.74f, h * 0.70f,
                    -50f, 100f, false, strokePaint
                )
                canvas.drawArc(
                    w * 0.34f, h * 0.16f, w * 0.90f, h * 0.84f,
                    -50f, 100f, false, strokePaint
                )
            }
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha
            strokePaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            strokePaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // Векторная иконка шестерёнки настроек (без эмодзи)
    private class GearIconDrawable(color: Int) : Drawable() {
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val size = minOf(w, h)
            val outerR = size * 0.44f
            val innerR = size * 0.28f
            val holeR = size * 0.15f

            strokePaint.strokeWidth = (size * 0.11f).coerceAtLeast(2f)
            canvas.drawCircle(cx, cy, innerR, strokePaint)

            strokePaint.strokeWidth = (size * 0.12f).coerceAtLeast(2f)
            for (i in 0 until 8) {
                val angle = Math.toRadians((i * 45).toDouble())
                val x1 = cx + (innerR * 1.05f * cos(angle)).toFloat()
                val y1 = cy + (innerR * 1.05f * sin(angle)).toFloat()
                val x2 = cx + (outerR * cos(angle)).toFloat()
                val y2 = cy + (outerR * sin(angle)).toFloat()
                canvas.drawLine(x1, y1, x2, y2, strokePaint)
            }
            canvas.drawCircle(cx, cy, holeR, strokePaint)
        }

        override fun setAlpha(alpha: Int) {
            strokePaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            strokePaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
