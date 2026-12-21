package com.dailyledger.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

/**
 * The Daily Ledger — WebView shell.
 *
 * The server address is entered manually in the app and remembered:
 *  - First launch (no saved address) -> server setup screen
 *  - Saved address loads automatically on later launches
 *  - Offline screen includes "Change server address" for a new PC IP address
 *  - No connection / page load error  -> branded offline screen + Retry
 *  - Pull-to-refresh                   -> reloads (or shows offline screen)
 *  - Loading                           -> thin progress bar at the top
 *  - Links to other apps/domains       -> opened externally (WhatsApp, etc.)
 *  - File inputs (post images, avatar) -> native file picker, incl. multiple
 *  - Android back button               -> WebView history first, then exit
 */
class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var offlineLayout: View
    private lateinit var offlineMessage: TextView
    private lateinit var setupLayout: View
    private lateinit var serverUrlInput: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var swipeRefresh: SwipeRefreshLayout

    private var serverUrl: String = ""

    private val preferences by lazy {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    /** Delivers the file(s) picked for <input type="file"> elements (uploads, gallery, avatar). */
    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = filePathCallback
            filePathCallback = null
            if (callback == null) return@registerForActivityResult

            if (result.resultCode != RESULT_OK) {
                callback.onReceiveValue(null)
                return@registerForActivityResult
            }

            val uris = mutableListOf<Uri>()
            val data = result.data
            data?.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i).uri?.let { uris.add(it) }
                }
            }
            if (uris.isEmpty()) {
                data?.data?.let { uris.add(it) }
            }
            callback.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        offlineLayout = findViewById(R.id.offlineLayout)
        offlineMessage = findViewById(R.id.offlineMessage)
        setupLayout = findViewById(R.id.setupLayout)
        serverUrlInput = findViewById(R.id.serverUrlInput)
        progressBar = findViewById(R.id.loadProgress)
        swipeRefresh = findViewById(R.id.swipeRefresh)

        serverUrl = preferences.getString(KEY_SERVER_URL, "")
            ?.trim()
            .orEmpty()

        findViewById<Button>(R.id.retryButton).setOnClickListener {
            loadStartPage()
        }

        findViewById<Button>(R.id.changeServerButton).setOnClickListener {
            showServerSetup()
        }

        findViewById<Button>(R.id.saveServerButton).setOnClickListener {
            saveServerUrlFromInput()
        }

        swipeRefresh.setOnRefreshListener {
            if (serverUrl.isBlank()) {
                showServerSetup()
            } else if (isOnline()) {
                webView.reload()
            } else {
                showOffline(getString(R.string.offline_message))
            }
        }

        setupWebView()
        setupBackNavigation()
        loadStartPage()
    }

    /* ------------------------------------------------------------------ */

    private fun setupWebView() {
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            cacheMode = WebSettings.LOAD_DEFAULT
            builtInZoomControls = true
            displayZoomControls = false
            // Our videos have their own play buttons; let players start when tapped/clicked.
            mediaPlaybackRequiresUserGesture = false
        }

        webView.webViewClient = object : WebViewClient() {

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                progressBar.visibility = View.GONE
                swipeRefresh.isRefreshing = false
                if (!url.isNullOrBlank() && url != "about:blank") {
                    showWebView()
                }
            }

            /** Main-frame failures only (no connection, DNS, server unreachable) -> our offline screen. */
            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    showOffline(error?.description?.toString() ?: getString(R.string.offline_message))
                }
            }

            /** Links to other domains/apps (WhatsApp, YouTube app, tel:, mailto:) open externally. */
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url ?: return false
                val ownHost = Uri.parse(serverUrl).host
                return if (url.host != null && ownHost != null && url.host != ownHost) {
                    openExternal(url)
                    true
                } else {
                    false
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                // Cancel any previous picker request first.
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback

                val intent = fileChooserParams?.createIntent()
                if (intent == null) {
                    this@MainActivity.filePathCallback = null
                    filePathCallback?.onReceiveValue(null)
                    return false
                }

                return try {
                    fileChooserLauncher.launch(intent)
                    true
                } catch (e: ActivityNotFoundException) {
                    this@MainActivity.filePathCallback = null
                    filePathCallback?.onReceiveValue(null)
                    false
                }
            }
        }

        // Downloads (e.g. PDFs) open in the browser / download app.
        webView.setDownloadListener { url, _, _, _, _ ->
            openExternal(Uri.parse(url))
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (setupLayout.visibility == View.VISIBLE) {
                    when {
                        serverUrl.isBlank() -> {
                            isEnabled = false
                            onBackPressedDispatcher.onBackPressed()
                        }
                        webView.canGoBack() -> {
                            showWebView()
                            webView.goBack()
                        }
                        else -> showOffline(getString(R.string.offline_message))
                    }
                    return
                }

                if (webView.canGoBack()) {
                    showWebView()
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    /* ------------------------------------------------------------------ */

    private fun loadStartPage() {
        serverUrl = preferences.getString(KEY_SERVER_URL, "")
            ?.trim()
            .orEmpty()

        if (serverUrl.isBlank()) {
            showServerSetup()
            return
        }

        if (isOnline()) {
            showWebView()
            val current = webView.url
            if (current.isNullOrBlank() || current == "about:blank" || current == serverUrl) {
                webView.loadUrl(serverUrl)
            } else {
                webView.reload()
            }
        } else {
            showOffline(getString(R.string.offline_message))
        }
    }

    private fun showServerSetup() {
        swipeRefresh.isRefreshing = false
        progressBar.visibility = View.GONE
        webView.visibility = View.GONE
        offlineLayout.visibility = View.GONE
        setupLayout.visibility = View.VISIBLE

        serverUrlInput.setText(serverUrl)
        serverUrlInput.setSelection(serverUrlInput.text.length)
        serverUrlInput.requestFocus()
    }

    private fun saveServerUrlFromInput() {
        val normalized = normalizeServerUrl(serverUrlInput.text.toString())

        if (normalized == null) {
            Toast.makeText(
                this,
                getString(R.string.invalid_server_url),
                Toast.LENGTH_LONG
            ).show()
            return
        }

        serverUrl = normalized
        preferences.edit()
            .putString(KEY_SERVER_URL, serverUrl)
            .apply()

        serverUrlInput.clearFocus()

        if (isOnline()) {
            showWebView()
            webView.loadUrl(serverUrl)
        } else {
            showOffline(getString(R.string.offline_message))
        }
    }

    private fun normalizeServerUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val hasScheme = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)

        if (hasScheme) {
            val parsed = Uri.parse(trimmed)
            if (parsed.host.isNullOrBlank()) return null
            return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        }

        val firstSegment = trimmed.substringBefore("/")
        val looksLocal = firstSegment.equals("localhost", ignoreCase = true) ||
            firstSegment.startsWith("127.") ||
            firstSegment.startsWith("10.") ||
            firstSegment.startsWith("172.") ||
            firstSegment.startsWith("192.168.") ||
            firstSegment.contains(":")

        val withScheme = if (looksLocal) {
            "http://$trimmed"
        } else {
            "https://$trimmed"
        }

        val parsed = Uri.parse(withScheme)
        if (parsed.host.isNullOrBlank()) return null

        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    private fun showWebView() {
        webView.visibility = View.VISIBLE
        offlineLayout.visibility = View.GONE
        setupLayout.visibility = View.GONE
    }

    private fun showOffline(message: String) {
        swipeRefresh.isRefreshing = false
        progressBar.visibility = View.GONE
        webView.visibility = View.GONE
        setupLayout.visibility = View.GONE
        offlineLayout.visibility = View.VISIBLE
        offlineMessage.text = message
    }

    private fun openExternal(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: ActivityNotFoundException) {
            showOffline(getString(R.string.offline_message))
        }
    }

    private fun isOnline(): Boolean {
        val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false

        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /* ------------------------------------------------------------------ */

    override fun onPause() {
        super.onPause()
        webView.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onDestroy() {
        webView.loadUrl("about:blank")
        webView.removeAllViews()
        webView.destroy()
        super.onDestroy()
    }

    private companion object {
        const val PREFS_NAME = "daily_ledger_settings"
        const val KEY_SERVER_URL = "server_url"
    }
}
