package com.vipminibrowser

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import android.text.InputType
import org.json.JSONArray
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
    private val dbUrl = "" // Add your Firebase Realtime Database REST URL here later.
    private val adminPin = "" // Configure a secure admin sign-in before public release.
    data class Bookmark(val name: String, val url: String, val code: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        configureWebView()
        if (dbUrl.isNotBlank()) loadSharedBookmarks()
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 16, 32))
            setPadding(12, 12, 12, 8)
        }
        val title = TextView(this).apply {
            text = "VIP MINI BROWSER"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(4, 8, 4, 12)
        }
        title.setOnLongClickListener {
            showAdminLogin()
            true
        }
        page.addView(title)
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        address = EditText(this).apply {
            hint = "Enter website link"
            setSingleLine(true)
            textSize = 14f
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.WHITE)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            setPadding(12, 4, 12, 4)
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO) { openAddress(); true } else false
            }
        }
        bar.addView(address, LinearLayout.LayoutParams(0, 48, 1f))
        val go = Button(this).apply { text = "GO"; setOnClickListener { openAddress() } }
        bar.addView(go)
        page.addView(bar)
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun control(label: String, action: () -> Unit) {
            controls.addView(Button(this).apply { text = label; textSize = 11f; setOnClickListener { action() } },
                LinearLayout.LayoutParams(0, 48, 1f))
        }
        control("BACK") { if (web.canGoBack()) web.goBack() }
        control("FORWARD") { if (web.canGoForward()) web.goForward() }
        control("RELOAD") { web.reload() }
        control("BOOKMARKS") { showBookmarks() }
        page.addView(controls)
        bookmarkButton = Button(this).apply {
            text = "★  CONTINUE BOOKMARK"
            textSize = 14f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(29, 78, 216))
            setOnClickListener { chooseBookmarkAction() }
        }
        page.addView(bookmarkButton, LinearLayout.LayoutParams(-1, 52))
        web = WebView(this)
        page.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        status = TextView(this).apply {
            text = "Shared bookmarks will appear here when database is configured."
            textSize = 10f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }
        page.addView(status)
        setContentView(page)
        page.setOnApplyWindowInsetsListener { view, insets ->
            val topInset = insets.systemWindowInsetTop
            val bottomInset = insets.systemWindowInsetBottom
            view.setPadding(12, 8 + topInset, 12, 8 + bottomInset)
            insets
        }
        page.requestApplyInsets()
    }

    private fun configureWebView() {
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        web.overScrollMode = View.OVER_SCROLL_NEVER
        web.scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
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
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val u = request?.url ?: return false
                return u.scheme != "http" && u.scheme != "https"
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
        if (!value.contains("://")) value = if (value.contains(" ")) "https://www.google.com/search?q=" + value.replace(" ", "+") else "https://$value"
        val parsed = android.net.Uri.parse(value)
        if (parsed.scheme != "http" && parsed.scheme != "https") {
            Toast.makeText(this, "Only HTTP/HTTPS links are supported", Toast.LENGTH_SHORT).show()
            return
        }
        web.loadUrl(value)
    }

    private fun showBookmarks() {
        if (bookmarks.isEmpty()) {
            AlertDialog.Builder(this).setMessage("No shared bookmarks yet. Ask the admin to add bookmarks.")
                .setPositiveButton("OK", null).show()
            return
        }
        AlertDialog.Builder(this).setTitle("Shared Bookmarks")
            .setItems(bookmarks.map { it.name }.toTypedArray()) { _, which ->
                val item = bookmarks[which]
                if (item.url.isNotBlank()) web.loadUrl(item.url)
            }.setNegativeButton("Close", null).show()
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
        AlertDialog.Builder(this).setTitle("Continue Bookmark")
            .setItems(bookmarks.map { it.name }.toTypedArray()) { _, which ->
                val code = bookmarks[which].code.trim()
                if (code.isEmpty()) {
                    Toast.makeText(this, "This bookmark has no code", Toast.LENGTH_SHORT).show()
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("Run bookmark code?")
                        .setMessage("This code can read or change the currently open webpage. Only continue if you trust the administrator and the code.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Run") { _, _ ->
                            val safe = code.removePrefix("javascript:").trim()
                            web.evaluateJavascript("(function(){ $safe })();", null)
                        }.show()
                }
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showAdminLogin() {
        val input = EditText(this).apply { hint = "Admin PIN"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        AlertDialog.Builder(this).setTitle("Admin Login").setView(input)
            .setPositiveButton("Continue") { _, _ ->
                if (adminPin.isBlank()) {
                    Toast.makeText(this, "Admin/database setup is not configured yet.", Toast.LENGTH_LONG).show()
                } else if (input.text.toString() == adminPin) showAdminPanel()
                else Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showAdminPanel() {
        val name = EditText(this).apply { hint = "Bookmark name" }
        val url = EditText(this).apply { hint = "Bookmark URL (optional)" }
        val code = EditText(this).apply { hint = "Bookmarklet / JavaScript code (optional)"; minLines = 3 }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 8, 20, 8); addView(name); addView(url); addView(code) }
        AlertDialog.Builder(this).setTitle("Add Shared Bookmark").setView(box)
            .setPositiveButton("Add") { _, _ ->
                if (name.text.isNotBlank()) {
                    bookmarks.add(Bookmark(name.text.toString(), url.text.toString(), code.text.toString()))
                    status.text = "Saved locally. Configure shared database for all users."
                    Toast.makeText(this, "Added on this device only until database is configured.", Toast.LENGTH_LONG).show()
                }
            }.setNegativeButton("Cancel", null).show()
        // Production shared admin CRUD is intentionally disabled until secure server-side authentication is configured.
    }

    private fun loadSharedBookmarks() {
        thread {
            try {
                val conn = URL(dbUrl.trimEnd('/') + "/bookmarks.json").openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val parsed = JSONObject(raw)
                val loaded = mutableListOf<Bookmark>()
                val keys = parsed.keys()
                while (keys.hasNext()) {
                    val obj = parsed.getJSONObject(keys.next())
                    loaded.add(Bookmark(obj.optString("name"), obj.optString("url"), obj.optString("code")))
                }
                runOnUiThread { bookmarks.clear(); bookmarks.addAll(loaded); status.text = "Shared bookmarks: ${bookmarks.size}" }
                conn.disconnect()
            } catch (_: Exception) {
                runOnUiThread { status.text = "Could not sync shared bookmarks" }
            }
        }
    }

    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}
