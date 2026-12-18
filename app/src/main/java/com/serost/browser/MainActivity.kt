package com.serost.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var rootLayout: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var controlScroll: HorizontalScrollView
    private lateinit var statusText: TextView
    private lateinit var urlInput: EditText
    private lateinit var webView: WebView
    private lateinit var searchSpinner: Spinner
    private lateinit var geoSpinner: Spinner
    private lateinit var themeSpinner: Spinner
    private lateinit var btnBack: Button
    private lateinit var btnReload: Button
    private lateinit var btnGo: Button
    private lateinit var btnMute: Button
    private lateinit var btnFps: Button
    private lateinit var btnExitClean: Button

    private val searchEngines = linkedMapOf(
        "DuckDuckGo" to "https://duckduckgo.com/?q=",
        "Google" to "https://www.google.com/search?q=",
        "Яндекс" to "https://yandex.ru/search/?text="
    )

    private val locations = linkedMapOf(
        "Луганск" to Pair(48.5671, 39.3171),
        "Крым" to Pair(44.9521, 34.1024),
        "Москва" to Pair(55.7558, 37.6173),
        "Брест" to Pair(52.0976, 23.7341),
        "Краков" to Pair(50.0647, 19.9450)
    )

    private val themes = listOf("Серая", "Чёрная", "Белая", "Красная")

    private var currentLocation = "Луганск"
    private var targetFps = 90
    private var isMuted = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupSpinners()
        setupWebView()
        setupButtons()
        applyFps(90)
        applyTheme("Серая")
        updateStatus()

        webView.loadUrl("https://duckduckgo.com")
    }

    private fun bindViews() {
        rootLayout = findViewById(R.id.rootLayout)
        topBar = findViewById(R.id.topBar)
        controlScroll = findViewById(R.id.controlScroll)
        statusText = findViewById(R.id.statusText)
        urlInput = findViewById(R.id.urlInput)
        webView = findViewById(R.id.webView)
        searchSpinner = findViewById(R.id.searchSpinner)
        geoSpinner = findViewById(R.id.geoSpinner)
        themeSpinner = findViewById(R.id.themeSpinner)
        btnBack = findViewById(R.id.btnBack)
        btnReload = findViewById(R.id.btnReload)
        btnGo = findViewById(R.id.btnGo)
        btnMute = findViewById(R.id.btnMute)
        btnFps = findViewById(R.id.btnFps)
        btnExitClean = findViewById(R.id.btnExitClean)
    }

    private fun setupSpinners() {
        val searchAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, searchEngines.keys.toList())
        searchAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        searchSpinner.adapter = searchAdapter

        val geoKeys = locations.keys.toList()
        val geoAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, geoKeys)
        geoAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        geoSpinner.adapter = geoAdapter
        geoSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selected = geoKeys[position]
                if (selected != currentLocation) {
                    currentLocation = selected
                    injectGeoAndAudioScripts()
                    webView.reload()
                    updateStatus()
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val themeAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, themes)
        themeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        themeSpinner.adapter = themeAdapter
        themeSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                applyTheme(themes[position])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val s = webView.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.setGeolocationEnabled(true)
        s.mediaPlaybackRequiresUserGesture = true
        s.cacheMode = WebSettings.LOAD_DEFAULT

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            s.safeBrowsingEnabled = false
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                callback?.invoke(origin, true, false)
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                url?.let {
                    urlInput.setText(it)
                    checkYandexGeoRule(it)
                }
                injectGeoAndAudioScripts()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                injectGeoAndAudioScripts()
            }
        }
    }

    private fun setupButtons() {
        btnBack.setOnClickListener {
            if (webView.canGoBack()) webView.goBack()
        }
        btnReload.setOnClickListener { webView.reload() }
        btnGo.setOnClickListener { navigateFromInput() }

        urlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                navigateFromInput()
                true
            } else {
                false
            }
        }

        btnMute.setOnClickListener {
            isMuted = !isMuted
            btnMute.text = if (isMuted) "Звук: ВЫКЛ" else "Звук: ВКЛ"
            btnMute.setBackgroundColor(if (isMuted) Color.parseColor("#7A2424") else Color.parseColor("#383A40"))
            injectAudioMuteScript()
            updateStatus()
        }

        btnFps.setOnClickListener {
            val next = if (targetFps == 90) 60 else 90
            applyFps(next)
            updateStatus()
        }

        btnExitClean.setOnClickListener {
            clearAllBrowserData()
            finishAffinity()
        }
    }

    private fun navigateFromInput() {
        val raw = urlInput.text.toString().trim()
        if (raw.isEmpty()) return

        val url = if (raw.contains(".") && !raw.contains(" ")) {
            if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
        } else {
            val engineName = searchSpinner.selectedItem?.toString() ?: "DuckDuckGo"
            val base = searchEngines[engineName] ?: "https://duckduckgo.com/?q="
            base + Uri.encode(raw)
        }
        checkYandexGeoRule(url)
        webView.loadUrl(url)
    }

    private fun checkYandexGeoRule(url: String) {
        val lower = url.lowercase()
        if (lower.contains("yandex.ru") || lower.contains("yandex.com") || lower.contains("ya.ru")) {
            val rfLocations = listOf("Москва", "Луганск", "Крым")
            if (currentLocation !in rfLocations) {
                currentLocation = "Москва"
                val idx = locations.keys.toList().indexOf("Москва")
                if (idx >= 0) geoSpinner.setSelection(idx)
                Toast.makeText(this, "Яндекс: автоподмена гео на РФ (Москва)", Toast.LENGTH_SHORT).show()
                updateStatus()
            }
        }
    }

    private fun injectGeoAndAudioScripts() {
        val (lat, lng) = locations[currentLocation] ?: Pair(48.5671, 39.3171)
        val geoJs = """
            (function() {
                const mockPos = {
                    coords: {
                        latitude: $lat,
                        longitude: $lng,
                        accuracy: 45,
                        altitude: null,
                        altitudeAccuracy: null,
                        heading: null,
                        speed: null
                    },
                    timestamp: Date.now()
                };
                if (navigator.geolocation) {
                    navigator.geolocation.getCurrentPosition = function(ok) {
                        if (typeof ok === 'function') setTimeout(() => ok(mockPos), 20);
                    };
                    navigator.geolocation.watchPosition = function(ok) {
                        if (typeof ok === 'function') setTimeout(() => ok(mockPos), 20);
                        return 1;
                    };
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(geoJs, null)
        injectAudioMuteScript()
    }

    private fun injectAudioMuteScript() {
        val muteVal = if (isMuted) "true" else "false"
        val audioJs = """
            (function() {
                window.__serostMuted = $muteVal;
                function applyMute() {
                    document.querySelectorAll('audio, video').forEach(function(el) {
                        el.muted = window.__serostMuted;
                        if (window.__serostMuted) el.volume = 0;
                    });
                }
                applyMute();
                if (!window.__serostMuteObserver) {
                    window.__serostMuteObserver = new MutationObserver(applyMute);
                    window.__serostMuteObserver.observe(document.documentElement, { childList: true, subtree: true });
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(audioJs, null)
    }

    private fun applyFps(fps: Int) {
        targetFps = fps
        btnFps.text = "$fps FPS"
        val params = window.attributes
        params.preferredRefreshRate = fps.toFloat()
        window.attributes = params
    }

    private fun applyTheme(theme: String) {
        val colors = when (theme) {
            "Белая" -> arrayOf("#F5F6F8", "#FFFFFF", "#EAECEF", "#1F2328", "#E1E4E8", "#E8EAED")
            "Чёрная" -> arrayOf("#0A0A0A", "#121212", "#1C1C1C", "#E0E0E0", "#222222", "#0E0E0E")
            "Красная" -> arrayOf("#261616", "#1E1010", "#2F1919", "#F5E6E6", "#401F1F", "#1A0D0D")
            else -> arrayOf("#242528", "#1E1F22", "#2B2D31", "#E0E0E0", "#383A40", "#1A1B1E")
        }
        val bg = colors[0]
        val bar = colors[1]
        val inputBg = colors[2]
        val textColor = colors[3]
        val btnBg = colors[4]
        val statusBg = colors[5]

        rootLayout.setBackgroundColor(Color.parseColor(bg))
        topBar.setBackgroundColor(Color.parseColor(bar))
        controlScroll.setBackgroundColor(Color.parseColor(bar))
        statusText.setBackgroundColor(Color.parseColor(statusBg))
        statusText.setTextColor(Color.parseColor(textColor))
        urlInput.setBackgroundColor(Color.parseColor(inputBg))
        urlInput.setTextColor(Color.parseColor(textColor))

        val buttons = listOf(btnBack, btnReload, btnGo, btnFps)
        for (b in buttons) {
            b.setBackgroundColor(Color.parseColor(btnBg))
            b.setTextColor(Color.parseColor(textColor))
        }
        if (!isMuted) {
            btnMute.setBackgroundColor(Color.parseColor(btnBg))
            btnMute.setTextColor(Color.parseColor(textColor))
        }

        window.statusBarColor = Color.parseColor(bar)
        window.navigationBarColor = Color.parseColor(bar)
    }

    private fun updateStatus() {
        val audioState = if (isMuted) "Звук: ВЫКЛ" else "Звук: ВКЛ"
        statusText.text = "Серость браузер | Гео: $currentLocation | $audioState | Телеметрия: 0% | $targetFps FPS"
    }

    private fun clearAllBrowserData() {
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
            WebStorage.getInstance().deleteAllData()
            webView.clearCache(true)
            webView.clearHistory()
            webView.clearFormData()
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        clearAllBrowserData()
        webView.destroy()
        super.onDestroy()
    }
}

