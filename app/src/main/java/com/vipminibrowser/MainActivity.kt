package com.vipminibrowser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var address: EditText
    private lateinit var status: TextView
    private lateinit var bookmarkButton: Button
    private val bookmarks = mutableListOf<Bookmark>()
    private val dbUrl = "" // Configure Firebase Realtime Database URL to enable cross-device sync.
    private val adminPin = "8710"

    data class Bookmark(val name: String, val url: String, val code: String)

    // Helper function to convert dp to pixels accurately on all screens
    private fun Int.dp(): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, this.toFloat(), resources.displayMetrics
    ).toInt()

    // Helper to create rounded rectangles programmatically
    private fun roundedBg(
        fillColor: Int,
        radiusDp: Float,
        strokeColor: Int = Color.TRANSPARENT,
        strokeWidthDp: Int = 0
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fillColor)
            cornerRadius = radiusDp * resources.displayMetrics.density
            if (strokeWidthDp > 0) {
                setStroke(strokeWidthDp.dp(), strokeColor)
            }
        }
    }

    // Helper for top-only rounded corners (White main card)
    private fun topRoundedBg(fillColor: Int, radiusDp: Float): GradientDrawable {
        val r = radiusDp * resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fillColor)
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(10, 16, 32)
        window.navigationBarColor = Color.rgb(10, 16, 32)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        buildUi()
        configureWebView()
        if (dbUrl.isNotBlank()) loadSharedBookmarks()
    }

    private fun buildUi() {
        val darkNavy = Color.rgb(10, 16, 32)
        val primaryBlue = Color.rgb(37, 99, 235)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(darkNavy)
        }

        // Handle status bar & navigation bar insets safely
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            root.setOnApplyWindowInsetsListener { v, insets ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val sysBars = insets.getInsets(WindowInsets.Type.systemBars())
                    v.setPadding(sysBars.left, sysBars.top, sysBars.right, sysBars.bottom)
                } else {
                    @Suppress("DEPRECATION")
                    v.setPadding(
                        insets.systemWindowInsetLeft,
                        insets.systemWindowInsetTop,
                        insets.systemWindowInsetRight,
                        insets.systemWindowInsetBottom
                    )
                }
                insets
            }
        }

        // 1. TOP HEADER BAR (← | VIP MINI BROWSER | ADMIN)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12.dp(), 6.dp(), 12.dp(), 6.dp())
        }

        val backButton = TextView(this).apply {
            text = "←"
            textSize = 24f
            contentDescription = "Back"
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setOnClickListener {
                if (::web.isInitialized && web.canGoBack()) {
                    web.goBack()
                } else {
                    finish()
                }
            }
        }
        topBar.addView(backButton, LinearLayout.LayoutParams(40.dp(), 40.dp()))

        val title = TextView(this).apply {
            text = "VIP MINI BROWSER"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.04f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            maxLines = 1
        }
        topBar.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val adminButton = TextView(this).apply {
            text = "ADMIN"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8.dp(), 6.dp(), 8.dp(), 6.dp())
            setOnClickListener { showAdminLogin() }
        }
        topBar.addView(adminButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, 40.dp()))
        root.addView(topBar, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))

        // 2. PILL SEARCH BAR WITH EMBEDDED BLUE 'GO' BUTTON
        val searchContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(Color.WHITE, 26f)
            setPadding(16.dp(), 4.dp(), 5.dp(), 4.dp())
        }

        address = EditText(this).apply {
            hint = "Enter website link"
            setSingleLine(true)
            textSize = 14f
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
            background = null
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO) {
                    openAddress()
                    true
                } else false
            }
        }
        searchContainer.addView(address, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val go = Button(this).apply {
            text = "GO"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = roundedBg(primaryBlue, 20f)
            stateListAnimator = null
            setOnClickListener { openAddress() }
        }
        searchContainer.addView(go, LinearLayout.LayoutParams(68.dp(), 36.dp()))

        val searchParams = LinearLayout.LayoutParams(-1, 46.dp()).apply {
            setMargins(16.dp(), 6.dp(), 16.dp(), 10.dp())
        }
        root.addView(searchContainer, searchParams)

        // 3. 4 SLEEK PILL CONTROL BARS (BACK, FORWARD, RELOAD, BOOKMARKS)
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(16.dp(), 0, 16.dp(), 12.dp())
        }

        fun addSleekControl(isActive: Boolean, description: String, action: () -> Unit) {
            val pill = View(this).apply {
                contentDescription = description
                background = roundedBg(
                    if (isActive) Color.WHITE else Color.rgb(175, 180, 190),
                    4f
                )
                setOnClickListener {
                    action()
                    Toast.makeText(this@MainActivity, description, Toast.LENGTH_SHORT).show()
                }
            }
            val lp = LinearLayout.LayoutParams(0, 5.dp(), 1f).apply {
                setMargins(4.dp(), 0, 4.dp(), 0)
            }
            controls.addView(pill, lp)
        }

        addSleekControl(true, "Back") { if (web.canGoBack()) web.goBack() }
        addSleekControl(false, "Forward") { if (web.canGoForward()) web.goForward() }
        addSleekControl(false, "Reload") { web.reload() }
        addSleekControl(false, "Bookmarks") { showBookmarks() }
        root.addView(controls, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))

        // 4. OVERLAPPING FLOATING BUTTON + WHITE ROUNDED CONTAINER
        val contentWrapper = FrameLayout(this)

        // White rounded sheet background starting slightly below the top of the floating button
        val whiteSheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = topRoundedBg(Color.WHITE, 24f)
            setPadding(14.dp(), 28.dp(), 14.dp(), 14.dp())
        }

        // Inner elevated WebView card
        val webCard = FrameLayout(this).apply {
            background = roundedBg(Color.WHITE, 16f, Color.rgb(235, 238, 245), 1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                elevation = 4.dp().toFloat()
                clipToOutline = true
            }
        }

        web = WebView(this).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            overScrollMode = View.OVER_SCROLL_NEVER
            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
        }
        webCard.addView(web, FrameLayout.LayoutParams(-1, -1))
        whiteSheet.addView(webCard, LinearLayout.LayoutParams(-1, -1))

        val sheetParams = FrameLayout.LayoutParams(-1, -1).apply {
            topMargin = 20.dp() // Leaves space at top for floating button overlap
        }
        contentWrapper.addView(whiteSheet, sheetParams)

        // Floating Pill Button ("CONTINUE BOOKMARK")
        bookmarkButton = Button(this).apply {
            text = "CONTINUE BOOKMARK  🔖"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = roundedBg(primaryBlue, 22f)
            setPadding(22.dp(), 0, 22.dp(), 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                elevation = 8.dp().toFloat()
            }
            setOnClickListener { chooseBookmarkAction() }
        }
        val btnParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            42.dp(),
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        )
        contentWrapper.addView(bookmarkButton, btnParams)

        root.addView(contentWrapper, LinearLayout.LayoutParams(-1, 0, 1f))

        // 5. BOTTOM STATUS BAR
        status = TextView(this).apply {
            text = "Shared bookmarks will appear here when database is configured."
            textSize = 10f
            setTextColor(Color.rgb(180, 190, 210))
            setBackgroundColor(darkNavy)
            gravity = Gravity.CENTER
            setPadding(8.dp(), 6.dp(), 8.dp(), 6.dp())
        }
        root.addView(status, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))

        setContentView(root)
    }

    private fun configureWebView() {
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.loadsImagesAutomatically = true
        web.settings.cacheMode = WebSettings.LOAD_DEFAULT
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = true
        web.settings.allowFileAccess = false
        web.settings.allowContentAccess = false
        web.settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        web.settings.javaScriptCanOpenWindowsAutomatically = false

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                return uri.scheme != "http" && uri.scheme != "https"
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                address.setText(url ?: "")
                status.text = "Page loaded"
            }
        }
        web.webChromeClient = WebChromeClient()
    }

    private fun openAddress() {
        var value = address.text.toString().trim()
        if (value.isEmpty()) return
        if (!value.contains("://")) {
            value = if (value.contains(" ")) {
                "https://www.google.com/search?q=" + value.replace(" ", "+")
            } else {
                "https://$value"
            }
        }
        val parsed = android.net.Uri.parse(value)
        if (parsed.scheme != "http" && parsed.scheme != "https") {
            Toast.makeText(this, "Only HTTP/HTTPS links are supported", Toast.LENGTH_SHORT).show()
            return
        }
        web.loadUrl(value)
    }

    private fun showBookmarks() {
        if (bookmarks.isEmpty()) {
            AlertDialog.Builder(this)
                .setMessage("No shared bookmarks yet. Ask the admin to add bookmarks.")
                .setPositiveButton("OK", null)
                .show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Shared Bookmarks")
            .setItems(bookmarks.map { it.name }.toTypedArray()) { _, which ->
                val item = bookmarks[which]
                if (item.url.isNotBlank()) web.loadUrl(item.url)
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun chooseBookmarkAction() {
        if (web.url.isNullOrBlank()) {
            Toast.makeText(this, "Open a website first", Toast.LENGTH_SHORT).show()
            return
        }
        if (bookmarks.isEmpty()) {
            Toast.makeText(this, "No active bookmarks configured", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Continue Bookmark")
            .setItems(bookmarks.map { it.name }.toTypedArray()) { _, which ->
                val code = bookmarks[which].code.trim()
                if (code.isEmpty()) {
                    Toast.makeText(this, "This bookmark has no code", Toast.LENGTH_SHORT).show()
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("Run bookmark code?")
                        .setMessage(
                            "This code can read or change the currently open webpage. " +
                                "Only continue if you trust the administrator and the code."
                        )
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Run") { _, _ ->
                            val safe = code.removePrefix("javascript:").trim()
                            web.evaluateJavascript("(function(){ $safe })();", null)
                        }
                        .show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAdminLogin() {
        val input = EditText(this).apply {
            hint = "Admin PIN"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Admin Login")
            .setView(input)
            .setPositiveButton("Continue") { _, _ ->
                if (input.text.toString() == adminPin) {
                    showAdminPanel()
                } else {
                    Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAdminPanel() {
        val name = EditText(this).apply { hint = "Bookmark name" }
        val url = EditText(this).apply { hint = "Bookmark URL (optional)" }
        val code = EditText(this).apply {
            hint = "Bookmarklet / JavaScript code (optional)"
            minLines = 3
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 8, 20, 8)
            addView(name)
            addView(url)
            addView(code)
        }
        AlertDialog.Builder(this)
            .setTitle("Add Bookmark")
            .setView(box)
            .setPositiveButton("Add") { _, _ ->
                if (name.text.isNotBlank()) {
                    bookmarks.add(
                        Bookmark(
                            name.text.toString(),
                            url.text.toString(),
                            code.text.toString()
                        )
                    )
                    status.text = "Saved locally. Shared database is not configured."
                    Toast.makeText(
                        this,
                        "Added on this device only until database is configured.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun loadSharedBookmarks() {
        thread {
            try {
                val connection = URL(dbUrl.trimEnd('/') + "/bookmarks.json")
                    .openConnection() as HttpURLConnection
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                val raw = connection.inputStream.bufferedReader().use { it.readText() }
                val parsed = JSONObject(raw)
                val loaded = mutableListOf<Bookmark>()
                val keys = parsed.keys()
                while (keys.hasNext()) {
                    val obj = parsed.getJSONObject(keys.next())
                    loaded.add(
                        Bookmark(
                            obj.optString("name"),
                            obj.optString("url"),
                            obj.optString("code")
                        )
                    )
                }
                connection.disconnect()
                runOnUiThread {
                    bookmarks.clear()
                    bookmarks.addAll(loaded)
                    status.text = "Shared bookmarks: ${bookmarks.size}"
                }
            } catch (_: Exception) {
                runOnUiThread { status.text = "Could not sync shared bookmarks" }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) {
            web.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
