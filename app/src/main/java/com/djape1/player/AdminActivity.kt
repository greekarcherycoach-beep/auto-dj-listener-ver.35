package com.djape1.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowInsetsControllerCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Master: πλήρης έλεγχος του σταθμού από το κινητό. Φορτώνει την ίδια σελίδα διαχείρισης που έχει ο υπολογιστής
 * (μέσω του ιδιωτικού συνδέσμου Master του σταθμού), άρα κάθε λειτουργία του PC υπάρχει και εδώ.
 * Την πρώτη φορά ζητά τον σύνδεσμο (σκανάρισμα QR από Ρυθμίσεις → Master εφαρμογή ή επικόλληση).
 */
class AdminActivity : AppCompatActivity() {

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var frame: FrameLayout
    private lateinit var p: Palette
    private var web: WebView? = null
    private var pendingChooser: ValueCallback<Array<Uri>>? = null

    private val chooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val cb = pendingChooser
        pendingChooser = null
        cb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data))
    }

    private val scanner = registerForActivityResult(ScanContract()) { result ->
        val text = result?.contents
        if (text != null) saveLink(text)
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density
    private fun dpi(v: Float): Int = dp(v).toInt()

    private fun shape(fill: Int, radiusDp: Float, stroke: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fill)
            cornerRadius = dp(radiusDp)
            if (stroke != 0) setStroke(dpi(1f), stroke)
        }

    private fun tv(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = Prefs.dark(this)
        p = Mood.palette("ape1", dark)
        window.statusBarColor = p.page
        window.navigationBarColor = p.page
        frame = FrameLayout(this).apply { setBackgroundColor(p.page); fitsSystemWindows = true }
        setContentView(frame)
        try { WindowInsetsControllerCompat(window, frame).isAppearanceLightStatusBars = !dark } catch (e: Exception) { /* αισθητικό */ }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val w = web
                if (w != null && w.canGoBack()) w.goBack() else finish()
            }
        })

        val incoming = intent.getStringExtra("link")
        val master = Prefs.master(this)
        when {
            incoming != null -> saveLink(incoming)
            master != null && !intent.getBooleanExtra("setup", false) -> showWeb(master)
            else -> showSetup(null)
        }
    }

    override fun onPause() { super.onPause(); web?.onPause() }
    override fun onResume() { super.onResume(); web?.onResume() }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdownNow()
        web?.let { frame.removeView(it); it.destroy() }
        web = null
    }

    /* ---------------- σύνδεση ---------------- */

    private fun saveLink(text: String) {
        val inv = MasterLink.parse(text)
        if (inv == null) {
            Toast.makeText(this, "This is not a Master link. Copy it from the station: Settings → Master app.\nRead: " + text.take(70), Toast.LENGTH_LONG).show()
            if (web == null) showSetup(null)
            return
        }
        Prefs.saveMaster(this, inv)
        ensureListenerInvite(inv)
        showWeb(inv)
    }

    /** Για να ακούς και τον σταθμό από την ίδια εφαρμογή, φτιάχνεται αυτόματα μια πρόσκληση ακροατή (μία φορά). */
    private fun ensureListenerInvite(m: Invite) {
        if (Prefs.invite(this) != null) return
        val ctx = applicationContext
        Thread {
            try {
                val c = URL(MasterLink.url(m) + "api/invites").openConnection() as HttpURLConnection
                try {
                    c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 15000
                    c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("X-AutoDJ", "1")
                    c.outputStream.use { it.write(JSONObject().put("name", "Master phone").put("days", 0).put("maxConcurrent", 2).toString().toByteArray(Charsets.UTF_8)) }
                    if (c.responseCode == 200) {
                        val j = JSONObject(c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                        val inv = LinkParser.parse(j.optString("link"))
                        if (inv != null) {
                            Prefs.saveInvite(ctx, inv)
                            main.post { Toast.makeText(ctx, "Listening is set up on this phone too", Toast.LENGTH_LONG).show() }
                        }
                    }
                } finally { c.disconnect() }
            } catch (e: Exception) { /* δεν είναι κρίσιμο: μπορείς να σκανάρεις πρόσκληση κανονικά */ }
        }.start()
    }

    private fun showSetup(error: String?) {
        web?.let { frame.removeView(it); it.destroy() }
        web = null
        frame.removeAllViews()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(20f), dpi(24f), dpi(20f), dpi(24f)) }
        col.addView(tv("Station control", 24f, p.fg, true))
        col.addView(tv("Master access gives full control of the station, the same as the PC.", 14f, p.sub).apply { setPadding(0, dpi(6f), 0, dpi(18f)) })
        if (error != null) col.addView(tv(error, 14f, p.warn, true).apply { setPadding(0, 0, 0, dpi(14f)) })

        col.addView(tv("1. On the PC open Settings → Master app, turn it on and show the QR code.", 14f, p.fg).apply { setPadding(0, 0, 0, dpi(10f)) })
        val scan = tv("Scan the Master QR code", 16f, p.accentFg, true).apply {
            gravity = Gravity.CENTER; background = shape(p.accent, 14f); setPadding(dpi(16f), dpi(14f), dpi(16f), dpi(14f))
            setOnClickListener {
                try {
                    scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Point the camera at the Master QR code").setBeepEnabled(false).setOrientationLocked(false))
                } catch (e: Exception) { Toast.makeText(this@AdminActivity, "Could not open the camera. Allow camera access and try again.", Toast.LENGTH_LONG).show() }
            }
        }
        col.addView(scan, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        col.addView(tv("or paste the link", 13f, p.sub).apply { setPadding(0, dpi(18f), 0, dpi(6f)) })
        val input = EditText(this).apply {
            hint = "https://your-station.duckdns.org/master/…"
            setTextColor(p.fg); setHintTextColor(p.sub); background = shape(p.field, 12f, p.line)
            setPadding(dpi(14f), dpi(12f), dpi(14f), dpi(12f)); textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI; maxLines = 3
        }
        col.addView(input, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val save = tv("Connect", 16f, p.fg, true).apply {
            gravity = Gravity.CENTER; background = shape(p.card, 14f, p.line); setPadding(dpi(16f), dpi(14f), dpi(16f), dpi(14f))
            setOnClickListener { saveLink(input.text.toString()) }
        }
        col.addView(save, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dpi(10f) })

        val saved = Prefs.master(this)
        if (saved != null) {
            col.addView(tv("Saved station: ${saved.base}", 13f, p.sub).apply { setPadding(0, dpi(22f), 0, dpi(8f)) })
            val retry = tv("Try again", 15f, p.accent, true).apply {
                gravity = Gravity.CENTER; setPadding(dpi(16f), dpi(12f), dpi(16f), dpi(12f))
                setOnClickListener { showWeb(saved) }
            }
            col.addView(retry)
            val forget = tv("Forget this link", 14f, p.warn, true).apply {
                gravity = Gravity.CENTER; setPadding(dpi(16f), dpi(12f), dpi(16f), dpi(12f))
                setOnClickListener { Prefs.saveMaster(this@AdminActivity, null); showSetup(null) }
            }
            col.addView(forget)
        }
        val sv = ScrollView(this).apply { addView(col) }
        frame.addView(sv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    /* ---------------- σελίδα διαχείρισης ---------------- */

    private fun showWeb(inv: Invite) {
        web?.let { frame.removeView(it); it.destroy() }
        frame.removeAllViews()
        val w = WebView(this)
        w.setBackgroundColor(p.page)
        w.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportZoom(false)
            builtInZoomControls = false
            cacheMode = WebSettings.LOAD_NO_CACHE
        }
        w.addJavascriptInterface(Bridge(), "AndroidBridge")
        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url.toString()
                if (u.startsWith(inv.base + "/master/")) return false
                try { startActivity(Intent(Intent.ACTION_VIEW, request.url)) } catch (e: Exception) { /* καμία εφαρμογή */ }
                return true
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) main.post { showSetup("Could not reach the station. Check the connection, or that the PC is on.") }
            }
            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
                if (request.isForMainFrame) main.post { showSetup("The link is not valid, or Master access is turned off on the PC (Settings → Master app).") }
            }
        }
        w.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(view: WebView, cb: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                pendingChooser?.onReceiveValue(null)
                pendingChooser = cb
                return try { chooser.launch(params.createIntent()); true } catch (e: Exception) { pendingChooser = null; false }
            }
        }
        web = w
        frame.addView(w, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        w.loadUrl(MasterLink.url(inv))
    }

    /** Γέφυρα για τη σελίδα: αποθήκευση του αντιγράφου ασφαλείας στις Λήψεις (τα blob links δεν κατεβαίνουν μέσα στο WebView). */
    private inner class Bridge {
        @JavascriptInterface
        fun save(name: String, text: String) {
            val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifEmpty { "autodj-backup.json" }
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    val v = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safe)
                        put(MediaStore.Downloads.MIME_TYPE, "application/json")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: throw Exception("no uri")
                    contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                } else {
                    val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                    java.io.File(dir, safe).writeText(text, Charsets.UTF_8)
                }
            } catch (e: Exception) {
                main.post { Toast.makeText(this@AdminActivity, "Could not save the backup file.", Toast.LENGTH_LONG).show() }
            }
        }
    }
}
