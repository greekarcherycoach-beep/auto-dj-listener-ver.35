package com.djape1.player

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowInsetsControllerCompat
import java.util.concurrent.Executors

/**
 * Οθόνη «Request zone»: ο ακροατής διαλέγει κομμάτια από τη βιβλιοθήκη.
 * Δύο καρτέλες: «Genres» (κάρτες ειδών με αναζήτηση και ταξινόμηση) και «Songs» (λίστα κομματιών με αναζήτηση
 * τίτλου/καλλιτέχνη, προαιρετικό φίλτρο είδους και αυτόματη φόρτωση περισσότερων).
 */
class RequestActivity : AppCompatActivity() {

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var p: Palette
    private lateinit var inv: Invite

    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var search: EditText
    private lateinit var clearBtn: TextView
    private lateinit var tabGenres: TextView
    private lateinit var tabSongs: TextView
    private lateinit var sub: TextView

    private var tab = 0                       // 0 = Genres, 1 = Songs
    private var genre = ""                    // επιλεγμένο είδος (καρτέλα Songs)
    private var genres: List<Pair<String, Int>> = emptyList()
    private var genresReady = false
    private var byCount = true
    private var shownGenres = 60
    private var offset = 0
    private var total = 0
    private var gen = 0
    private var loading = false
    private var left = 0
    private var perUser = 0
    private var until: String? = null
    private var ignoreText = false
    private var timer: Runnable? = null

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
        val i = Prefs.invite(this)
        if (i == null) { finish(); return }
        inv = i
        val dark = Prefs.dark(this)
        p = Mood.palette(intent.getStringExtra("mood") ?: "ape1", dark)
        until = intent.getStringExtra("until")
        left = intent.getIntExtra("left", 0)
        perUser = intent.getIntExtra("perUser", 0)
        window.statusBarColor = p.page
        window.navigationBarColor = p.page

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.page)
            fitsSystemWindows = true
        }
        try { WindowInsetsControllerCompat(window, root).isAppearanceLightStatusBars = !dark } catch (e: Exception) { /* αισθητικό μόνο */ }

        // --- επικεφαλίδα ---
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dpi(8f), dpi(8f), dpi(16f), 0) }
        val back = tv("←", 24f, p.fg, true).apply {
            gravity = Gravity.CENTER; setPadding(dpi(12f), dpi(4f), dpi(12f), dpi(4f)); contentDescription = "Back"
            setOnClickListener { finish() }
        }
        head.addView(back)
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.addView(tv("Request a song", 20f, p.fg, true))
        sub = tv("", 13f, p.accent, true)
        titles.addView(sub)
        head.addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(head)

        // --- αναζήτηση ---
        val srow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = shape(p.field, 14f, p.line); setPadding(dpi(14f), 0, dpi(6f), 0)
        }
        search = EditText(this).apply {
            setTextColor(p.fg); setHintTextColor(p.sub); background = null
            setPadding(0, dpi(12f), 0, dpi(12f)); textSize = 16f
            inputType = InputType.TYPE_CLASS_TEXT; maxLines = 1; imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, _, _ -> clearFocusKeyboard(); true }
        }
        clearBtn = tv("✕", 16f, p.sub, true).apply {
            gravity = Gravity.CENTER; setPadding(dpi(12f), dpi(8f), dpi(12f), dpi(8f)); visibility = View.GONE
            setOnClickListener { search.setText("") }
        }
        srow.addView(search, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        srow.addView(clearBtn)
        root.addView(srow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dpi(16f), dpi(12f), dpi(16f), 0)
        })

        // --- καρτέλες ---
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; background = shape(p.field, 999f, p.line); setPadding(dpi(3f), dpi(3f), dpi(3f), dpi(3f)) }
        tabGenres = tv("Genres", 15f, p.fg, true).apply { gravity = Gravity.CENTER; setPadding(0, dpi(9f), 0, dpi(9f)); setOnClickListener { selectTab(0) } }
        tabSongs = tv("Songs", 15f, p.fg, true).apply { gravity = Gravity.CENTER; setPadding(0, dpi(9f), 0, dpi(9f)); setOnClickListener { selectTab(1) } }
        tabs.addView(tabGenres, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        tabs.addView(tabSongs, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(tabs, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dpi(16f), dpi(10f), dpi(16f), dpi(4f))
        })

        // --- περιεχόμενο ---
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(16f), dpi(6f), dpi(16f), dpi(24f)) }
        scroll = ScrollView(this).apply {
            isFillViewport = false
            addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            setOnScrollChangeListener { v, _, y, _, _ ->
                val sv = v as ScrollView
                val child = sv.getChildAt(0) ?: return@setOnScrollChangeListener
                if (tab == 1 && !loading && offset < total && y + sv.height >= child.height - dpi(400f)) loadSongs(false)
            }
        }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                clearBtn.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                if (ignoreText) return
                if (tab == 0) { shownGenres = 60; renderGenres() }
                else {
                    timer?.let { main.removeCallbacks(it) }
                    val r = Runnable { loadSongs(true) }
                    timer = r
                    main.postDelayed(r, 350)
                }
            }
        })
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (tab == 1 && (genre.isNotEmpty() || search.text.isNotEmpty())) { genre = ""; setSearch(""); selectTab(0) }
                else finish()
            }
        })
        updateSub()
        selectTab(0)
        loadGenres()
    }

    override fun onDestroy() {
        super.onDestroy()
        timer?.let { main.removeCallbacks(it) }
        io.shutdownNow()
    }

    private fun clearFocusKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.hideSoftInputFromWindow(search.windowToken, 0)
        search.clearFocus()
    }

    private fun setSearch(text: String) {
        ignoreText = true
        search.setText(text)
        ignoreText = false
        clearBtn.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun updateSub() {
        val u = if (!until.isNullOrBlank()) "★ Request zone is open until $until" else "★ Request zone is open"
        val l = if (perUser > 0) " · you can queue $left more song" + (if (left == 1) "" else "s") else ""
        sub.text = u + l
    }

    private fun selectTab(t: Int) {
        tab = t
        fun style(v: TextView, on: Boolean) {
            v.background = if (on) shape(p.accent, 999f) else null
            v.setTextColor(if (on) p.accentFg else p.fg)
        }
        style(tabGenres, t == 0); style(tabSongs, t == 1)
        search.hint = if (t == 0) "Filter genres…" else "Search title or artist…"
        if (t == 0) { genre = ""; setSearch(""); shownGenres = 60; renderGenres() }
        else loadSongs(true)
        scroll.scrollTo(0, 0)
    }

    /* ---------------- Genres ---------------- */

    private fun goodGenre(n: String) = n.isNotBlank() && n.none { it.isISOControl() || it == '�' } && !n.contains("ýý")

    private fun loadGenres() {
        io.execute {
            val page = try { Api.browse(inv, "", "", 0) } catch (e: Exception) { null }
            main.post {
                if (isFinishing) return@post
                if (page == null) { showMsg("The request zone is closed or the station is not reachable right now."); return@post }
                genres = page.genres.filter { goodGenre(it.first) }
                genresReady = true
                if (tab == 0) renderGenres()
            }
        }
    }

    private fun showMsg(t: String) {
        content.removeAllViews()
        content.addView(tv(t, 15f, p.sub).apply { setPadding(0, dpi(24f), 0, 0) })
    }

    private fun renderGenres() {
        content.removeAllViews()
        if (!genresReady) { content.addView(tv("Loading the library…", 15f, p.sub).apply { setPadding(0, dpi(24f), 0, 0) }); return }
        val q = search.text.toString().trim().lowercase()
        var list = if (q.isEmpty()) genres else genres.filter { it.first.lowercase().contains(q) }
        list = if (byCount) list.sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase() }) else list.sortedBy { it.first.lowercase() }

        // γραμμή: «Όλα τα τραγούδια» + ταξινόμηση
        val all = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = shape(p.accent, 14f); setPadding(dpi(16f), dpi(14f), dpi(16f), dpi(14f))
            setOnClickListener { genre = ""; setSearch(""); selectTab(1) }
        }
        all.addView(tv("All songs", 16f, p.accentFg, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        all.addView(tv("Browse the whole library ›", 13f, p.accentFg))
        content.addView(all, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dpi(8f) })

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bar.addView(tv(if (list.isEmpty()) "No genres match." else "${list.size} genre" + (if (list.size == 1) "" else "s") + " · tap one to see its songs", 13f, p.sub),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sortBtn = tv(if (byCount) "Most songs ▾" else "A–Z ▾", 13f, p.accent, true).apply {
            setPadding(dpi(10f), dpi(6f), dpi(4f), dpi(6f))
            setOnClickListener { byCount = !byCount; shownGenres = 60; renderGenres() }
        }
        bar.addView(sortBtn)
        content.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dpi(14f) })

        // πλέγμα 2 στηλών
        val shown = list.take(shownGenres)
        var i = 0
        while (i < shown.size) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (k in 0..1) {
                val g = shown.getOrNull(i + k)
                if (g == null) { row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)); continue }
                row.addView(genreCard(g.first, g.second), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (k == 0) marginEnd = dpi(5f) else marginStart = dpi(5f)
                })
            }
            content.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dpi(10f) })
            i += 2
        }
        if (list.size > shown.size) {
            content.addView(tv("Show more genres (${list.size - shown.size} left)", 15f, p.accent, true).apply {
                gravity = Gravity.CENTER; setPadding(0, dpi(16f), 0, dpi(16f))
                setOnClickListener { shownGenres += 60; renderGenres() }
            })
        }
    }

    private fun genreCard(name: String, count: Int): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(p.card, 14f, p.line); setPadding(dpi(14f), dpi(14f), dpi(14f), dpi(14f))
            setOnClickListener { genre = name; setSearch(""); selectTab(1) }
        }
        box.addView(tv(name, 16f, p.fg, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
        box.addView(tv("$count song" + (if (count == 1) "" else "s"), 13f, p.sub).apply { setPadding(0, dpi(4f), 0, 0) })
        return box
    }

    /* ---------------- Songs ---------------- */

    private fun loadSongs(reset: Boolean) {
        if (reset) {
            offset = 0; total = 0; content.removeAllViews()
            if (genre.isNotEmpty()) {
                val chip = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = shape(p.accent, 999f); setPadding(dpi(14f), dpi(8f), dpi(10f), dpi(8f))
                    setOnClickListener { genre = ""; loadSongs(true) }
                }
                chip.addView(tv(genre, 14f, p.accentFg, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END; maxWidth = dpi(240f) })
                chip.addView(tv("  ✕", 14f, p.accentFg, true))
                content.addView(chip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dpi(8f) })
            }
            content.addView(tv("Loading…", 14f, p.sub).apply { tag = "status"; setPadding(0, dpi(10f), 0, dpi(4f)) })
        }
        val my = ++gen
        loading = true
        val q = search.text.toString().trim()
        val g = genre
        val off = offset
        io.execute {
            val page = try { Api.browse(inv, g, q, off) } catch (e: Exception) { null }
            main.post {
                if (isFinishing || my != gen) return@post
                loading = false
                val st = content.findViewWithTag<TextView>("status")
                val more = content.findViewWithTag<View>("more")
                if (more != null) content.removeView(more)
                if (page == null) { st?.text = "The request zone is closed or the station is not reachable right now."; return@post }
                total = page.total
                st?.text = if (page.total == 0) "No songs found." else "${page.total} song" + (if (page.total == 1) "" else "s") + " · tap Request to add one to the queue"
                page.items.forEach { t -> content.addView(songRow(t), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dpi(8f) }) }
                offset += page.items.size
                if (offset < total) content.addView(tv("Loading more…", 13f, p.sub).apply { tag = "more"; gravity = Gravity.CENTER; setPadding(0, dpi(14f), 0, dpi(14f)) })
            }
        }
    }

    private fun songRow(t: BrowseItem): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = shape(p.card, 14f, p.line); setPadding(dpi(14f), dpi(10f), dpi(10f), dpi(10f))
        }
        val txt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        txt.addView(tv(t.title, 16f, p.fg, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
        val line = listOfNotNull(t.artist, t.genre).filter { it.isNotBlank() }.joinToString(" · ")
        if (line.isNotEmpty()) txt.addView(tv(line, 13f, p.sub).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dpi(2f), 0, 0) })
        row.addView(txt, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val btn = tv(if (t.queued) "✓ Queued" else "+ Request", 14f, if (t.queued) p.sub else p.accentFg, true).apply {
            gravity = Gravity.CENTER; setPadding(dpi(14f), dpi(9f), dpi(14f), dpi(9f))
            background = if (t.queued) shape(p.field, 999f, p.line) else shape(p.accent, 999f)
        }
        row.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dpi(10f) })
        var done = t.queued
        val click = View.OnClickListener {
            if (done) return@OnClickListener
            done = true; btn.text = "Sending…"
            io.execute {
                val r = try { Api.sendRequest(inv, t.id) } catch (e: Exception) { SendResult("Could not reach the station.", 0) }
                main.post {
                    if (isFinishing) return@post
                    if (r.error != null) {
                        done = false; btn.text = "+ Request"
                        Toast.makeText(this, r.error, Toast.LENGTH_LONG).show()
                    } else {
                        btn.text = "✓ Queued"; btn.setTextColor(p.sub); btn.background = shape(p.field, 999f, p.line)
                        if (perUser > 0 && left > 0) { left--; updateSub() }
                        Toast.makeText(this, if (r.pos > 0) "Added to the queue (position ${r.pos}): ${t.title}" else "Request sent: ${t.title}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        btn.setOnClickListener(click)
        row.setOnClickListener(click)
        return row
    }
}
