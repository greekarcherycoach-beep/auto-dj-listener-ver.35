package com.djape1.player

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * Οθόνη «Party zone»: η παρέα φτιάχνει μαζί μια playlist από τη βιβλιοθήκη. Όσο η ζώνη του σταθμού είναι ανοιχτή
 * και κάποιο μέλος είναι online, η playlist παίζει αυτόματα. Ο οργανωτής ταξινομεί τη λίστα με βάση τον τροχό Camelot,
 * το BPM και την ενέργεια (στυλ μίξης), και όλοι βλέπουν πόσο καλά δένει κάθε μετάβαση.
 */
class PartyActivity : AppCompatActivity() {

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var p: Palette
    private lateinit var inv: Invite

    private lateinit var status: TextView
    private lateinit var noneBox: LinearLayout
    private lateinit var mineBox: LinearLayout
    private lateinit var headBlock: LinearLayout
    private lateinit var toolsBlock: LinearLayout
    private lateinit var listBlock: LinearLayout
    private lateinit var resBlock: LinearLayout
    private lateinit var search: EditText
    private lateinit var scroll: ScrollView
    private lateinit var tabG: TextView
    private lateinit var tabS: TextView
    private lateinit var genresBox: LinearLayout
    private lateinit var songsBox: LinearLayout
    private lateinit var genreSearch: EditText
    private lateinit var genreGrid: FlowLayout
    private lateinit var chipV: TextView
    private lateinit var moreBtn: TextView
    private lateinit var sortBtn: TextView
    private var addTab = 0
    private var genre = ""
    private var genreList: List<Pair<String, Int>> = emptyList()
    private var byCount = true
    private var off = 0
    private var bgen = 0

    private var view: JSONObject? = null
    private var styleId = ""
    private var lockFirst = true
    private var alive = true
    private var poller: Runnable? = null
    private var searchT: Runnable? = null
    private var previewNote = ""

    private fun dp(v: Float): Float = v * resources.displayMetrics.density
    private fun dpi(v: Float): Int = dp(v).toInt()
    private fun shape(fill: Int, r: Float, stroke: Int = 0): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE; setColor(fill); cornerRadius = dp(r); if (stroke != 0) setStroke(dpi(1f), stroke)
    }
    private fun tv(text: String, size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun lp(w: Int = ViewGroup.LayoutParams.MATCH_PARENT, h: Int = ViewGroup.LayoutParams.WRAP_CONTENT) = LinearLayout.LayoutParams(w, h)
    private fun lpw(weight: Float = 1f) = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight)
    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; background = shape(p.card, 16f, p.line); setPadding(dpi(14f), dpi(12f), dpi(14f), dpi(12f))
    }
    private fun btn(text: String, primary: Boolean = false, fn: () -> Unit): TextView = tv(text, 14f, if (primary) p.accentFg else p.fg, true).apply {
        gravity = Gravity.CENTER; setPadding(dpi(12f), dpi(10f), dpi(12f), dpi(10f))
        background = if (primary) shape(p.accent, 12f) else shape(p.field, 12f, p.line)
        setOnClickListener { fn() }
    }
    private fun small(text: String, fn: () -> Unit): TextView = tv(text, 14f, p.fg, true).apply {
        gravity = Gravity.CENTER; setPadding(dpi(10f), dpi(6f), dpi(10f), dpi(6f)); background = shape(p.field, 10f, p.line); setOnClickListener { fn() }
    }
    private fun row(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun gap(v: Float) = View(this).apply { layoutParams = lp(1, dpi(v)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = Prefs.invite(this)
        if (i == null) { finish(); return }
        inv = i
        val dark = Prefs.dark(this)
        p = Mood.palette(intent.getStringExtra("mood") ?: "ape1", dark)
        window.statusBarColor = p.page
        window.navigationBarColor = p.page
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(p.page); fitsSystemWindows = true }
        try { WindowInsetsControllerCompat(window, root).isAppearanceLightStatusBars = !dark } catch (e: Exception) { /* αισθητικό */ }

        val head = row().apply { setPadding(dpi(8f), dpi(8f), dpi(16f), dpi(4f)) }
        head.addView(tv("←", 24f, p.fg, true).apply {
            gravity = Gravity.CENTER; setPadding(dpi(12f), dpi(4f), dpi(12f), dpi(4f)); contentDescription = "Back"; setOnClickListener { finish() }
        })
        head.addView(tv("Party zone", 20f, p.fg, true), lpw())
        root.addView(head)

        scroll = ScrollView(this).apply { isFillViewport = false }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(16f), dpi(4f), dpi(16f), dpi(24f)) }
        status = tv("", 13.5f, p.fg).apply { background = shape(p.field, 12f, 0xFFC026D3.toInt()); setPadding(dpi(12f), dpi(10f), dpi(12f), dpi(10f)) }
        col.addView(status, lp())
        col.addView(gap(12f))

        // --- χωρίς party: δημιουργία / συμμετοχή ---
        noneBox = card()
        noneBox.addView(tv("Start a party", 17f, p.fg, true))
        noneBox.addView(tv("Create a shared playlist with your friends. It plays on the station while the Party zone is open.", 13f, p.sub))
        val nameIn = input("Party name (optional)", InputType.TYPE_CLASS_TEXT)
        noneBox.addView(nameIn, lp().apply { topMargin = dpi(8f) })
        noneBox.addView(btn("Create party", true) { act("create", JSONObject().put("name", nameIn.text.toString())) }, lp().apply { topMargin = dpi(8f) })
        noneBox.addView(gap(14f))
        noneBox.addView(tv("Join your friends", 17f, p.fg, true))
        val codeIn = input("Code, e.g. K7M2QX", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS)
        noneBox.addView(codeIn, lp().apply { topMargin = dpi(8f) })
        noneBox.addView(btn("Join") { act("join", JSONObject().put("code", codeIn.text.toString())) }, lp().apply { topMargin = dpi(8f) })
        col.addView(noneBox, lp())

        // --- μέσα σε party ---
        mineBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        headBlock = card(); toolsBlock = card(); listBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        mineBox.addView(headBlock, lp()); mineBox.addView(gap(10f))
        mineBox.addView(toolsBlock, lp()); mineBox.addView(gap(10f))
        mineBox.addView(listBlock, lp()); mineBox.addView(gap(10f))
        val add = card()
        add.addView(tv("Add songs", 17f, p.fg, true))
        val tabs = row().apply { background = shape(p.field, 999f, p.line); setPadding(dpi(3f), dpi(3f), dpi(3f), dpi(3f)) }
        tabG = tv("Genres", 15f, p.fg, true).apply { gravity = Gravity.CENTER; setPadding(0, dpi(9f), 0, dpi(9f)); setOnClickListener { selectAddTab(0) } }
        tabS = tv("Songs", 15f, p.fg, true).apply { gravity = Gravity.CENTER; setPadding(0, dpi(9f), 0, dpi(9f)); setOnClickListener { selectAddTab(1) } }
        tabs.addView(tabG, lpw()); tabs.addView(tabS, lpw())
        add.addView(tabs, lp().apply { topMargin = dpi(8f) })

        // καρτέλα Genres: αναζήτηση ειδών, ταξινόμηση, «All songs» και κάρτες ειδών
        genresBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        genreSearch = input("Search genres", InputType.TYPE_CLASS_TEXT)
        genresBox.addView(genreSearch, lp().apply { topMargin = dpi(8f) })
        val gr = row().apply { setPadding(0, dpi(8f), 0, 0) }
        sortBtn = btn("Most songs") { byCount = !byCount; sortBtn.text = if (byCount) "Most songs" else "A–Z"; drawGenres() }
        gr.addView(sortBtn, lpw().apply { marginEnd = dpi(6f) })
        gr.addView(btn("All songs", true) { genre = ""; selectAddTab(1) }, lpw())
        genresBox.addView(gr, lp())
        genreGrid = FlowLayout(this)
        genresBox.addView(genreGrid, lp().apply { topMargin = dpi(6f) })
        add.addView(genresBox, lp())

        // καρτέλα Songs: αναζήτηση, chip είδους, λίστα με «Show more»
        songsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        search = input("Search title or artist", InputType.TYPE_CLASS_TEXT)
        songsBox.addView(search, lp().apply { topMargin = dpi(8f) })
        chipV = tv("", 13.5f, p.accent, true).apply {
            background = shape(p.field, 999f, p.accent); setPadding(dpi(12f), dpi(5f), dpi(12f), dpi(5f)); visibility = View.GONE
            setOnClickListener { genre = ""; loadSongs(true) }
        }
        songsBox.addView(chipV, lp(ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dpi(8f) })
        songsBox.addView(btn("Suggest what mixes next") { suggest() }, lp().apply { topMargin = dpi(8f) })
        resBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        songsBox.addView(resBlock, lp().apply { topMargin = dpi(6f) })
        moreBtn = btn("Show more") { loadSongs(false) }.apply { visibility = View.GONE }
        songsBox.addView(moreBtn, lp().apply { topMargin = dpi(6f) })
        add.addView(songsBox, lp())
        genreSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { drawGenres() }
        })
        mineBox.addView(add, lp())
        col.addView(mineBox, lp())
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                searchT?.let { main.removeCallbacks(it) }
                val r = Runnable { loadSongs(true) }; searchT = r; main.postDelayed(r, 350)
            }
        })
        scroll.addView(col)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        noneBox.visibility = View.GONE; mineBox.visibility = View.GONE
        selectAddTab(0)
    }

    private fun input(hint: String, type: Int) = EditText(this).apply {
        this.hint = hint; setHintTextColor(p.sub); setTextColor(p.fg); textSize = 16f; inputType = type; maxLines = 1
        background = shape(p.field, 12f, p.line); setPadding(dpi(12f), dpi(10f), dpi(12f), dpi(10f))
    }

    override fun onResume() {
        super.onResume(); alive = true; refresh()
        val r = object : Runnable { override fun run() { if (alive) { if (!search.hasFocus()) refresh(); main.postDelayed(this, 6000) } } }
        poller = r; main.postDelayed(r, 6000)
    }
    override fun onPause() { super.onPause(); alive = false; poller?.let { main.removeCallbacks(it) } }
    override fun onDestroy() { super.onDestroy(); alive = false; io.shutdownNow() }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun refresh() {
        io.execute {
            try { val v = PartyApi.state(inv); main.post { if (alive) { view = v; render() } } }
            catch (e: Exception) { main.post { if (alive && view == null) status.text = "Could not load the Party zone (" + (e.message ?: "error") + ")." } }
        }
    }

    /** Ενέργεια προς τον σταθμό· η απάντηση περιέχει την ενημερωμένη κατάσταση. */
    private fun act(a: String, body: JSONObject = JSONObject(), then: ((JSONObject) -> Unit)? = null) {
        io.execute {
            try {
                val j = PartyApi.act(inv, a, body)
                main.post { if (alive) { j.optJSONObject("view")?.let { view = it; render() }; then?.invoke(j) } }
            } catch (e: Exception) { main.post { toast(e.message ?: "Error") } }
        }
    }

    private fun keyColor(hue: Double): Int = Color.HSVToColor(floatArrayOf(((hue % 360) + 360).toFloat() % 360f, 0.7f, 0.78f))

    private fun render() {
        val v = view ?: return
        val open = v.optBoolean("open"); val until = v.optString("untilText"); val next = v.optString("nextText")
        status.text = when {
            !v.optBoolean("enabled") -> "Party zone is turned off."
            open -> "★ Party zone is open" + (if (until.isNotEmpty()) " until $until" else "") + ". Playlists play automatically while a member is online."
            next.isNotEmpty() -> "Party zone opens at $next. You can prepare your playlist now."
            else -> "You can prepare a playlist now. It plays when the station opens the Party zone."
        }
        val mine = v.optJSONObject("mine")
        if (v.optBoolean("banned")) { status.text = "Party is not available for you."; noneBox.visibility = View.GONE; mineBox.visibility = View.GONE; return }
        noneBox.visibility = if (mine == null && v.optBoolean("enabled")) View.VISIBLE else View.GONE
        mineBox.visibility = if (mine != null) View.VISIBLE else View.GONE
        if (mine == null) return
        if (styleId.isEmpty()) styleId = mine.optString("style", "harmonic")
        drawHead(v, mine); drawTools(v, mine); drawList(mine)
    }

    private fun drawHead(v: JSONObject, m: JSONObject) {
        headBlock.removeAllViews()
        val isOwner = m.optBoolean("isOwner")
        val r = row()
        r.addView(tv(m.optString("name"), 18f, p.fg, true), lpw())
        if (isOwner) r.addView(small("Rename") {
            val e = input("Party name", InputType.TYPE_CLASS_TEXT).apply { setText(m.optString("name")) }
            AlertDialog.Builder(this).setTitle("Rename party").setView(e).setPositiveButton("Save") { _, _ -> act("rename", JSONObject().put("name", e.text.toString())) }.setNegativeButton("Cancel", null).show()
        })
        headBlock.addView(r)
        val code = m.optString("code")
        val cr = row().apply { setPadding(0, dpi(8f), 0, dpi(4f)) }
        cr.addView(tv(code, 22f, p.accent, true).apply { typeface = Typeface.MONOSPACE; letterSpacing = 0.15f }, lpw())
        cr.addView(small("Copy") {
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Party code", code)); toast("Code copied")
        })
        cr.addView(View(this), LinearLayout.LayoutParams(dpi(6f), 1))
        cr.addView(small("Share") {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Join my party \"" + m.optString("name") + "\" on the radio! Open Party zone in the app and enter the code: $code"), "Share the code"))
        })
        headBlock.addView(cr)
        val len = m.optInt("len") / 60
        headBlock.addView(tv((if (m.optBoolean("paused")) "Paused by the organizer · " else if (m.optInt("playingPos", -1) >= 0) "Playing now · " else if (m.optBoolean("turn")) "Your turn is on · " else "") +
            m.optJSONArray("items")!!.length() + "/" + v.optJSONObject("limits")!!.optInt("maxTracks") + " songs · $len min", 13f, p.sub))
        // μέλη
        val mem = m.optJSONArray("members") ?: JSONArray()
        val fl = FlowLayout(this)
        for (k in 0 until mem.length()) {
            val x = mem.getJSONObject(k)
            val label = (if (x.optBoolean("online")) "● " else "") + x.optString("name") + (if (x.optBoolean("owner")) " ★" else "") + (if (x.optBoolean("me")) " (you)" else "")
            val chip = tv(label, 13f, p.fg).apply {
                background = shape(p.field, 999f, if (x.optBoolean("online")) 0xFF2EA043.toInt() else p.line); setPadding(dpi(10f), dpi(4f), dpi(10f), dpi(4f))
                if (isOwner && !x.optBoolean("me")) setOnLongClickListener {
                    AlertDialog.Builder(this@PartyActivity).setMessage("Remove " + x.optString("name") + " from the party?").setPositiveButton("Remove") { _, _ -> act("kick", JSONObject().put("id", x.optString("id"))) }.setNegativeButton("Cancel", null).show(); true
                }
            }
            fl.addView(chip, ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, dpi(6f), dpi(6f), 0) })
        }
        headBlock.addView(fl, lp())
        if (isOwner) headBlock.addView(tv("Tip: long-press a member to remove them.", 11.5f, p.sub))
        val br = row().apply { setPadding(0, dpi(10f), 0, 0) }
        if (isOwner) {
            br.addView(btn(if (m.optBoolean("paused")) "Resume" else "Pause") { act("pause") }, lpw().apply { marginEnd = dpi(6f) })
            br.addView(btn("Delete") {
                AlertDialog.Builder(this).setMessage("Delete this party and its playlist?").setPositiveButton("Delete") { _, _ -> act("delete") }.setNegativeButton("Cancel", null).show()
            }, lpw().apply { marginEnd = dpi(6f) })
        }
        br.addView(btn("Leave") {
            AlertDialog.Builder(this).setMessage("Leave this party?").setPositiveButton("Leave") { _, _ -> act("leave") }.setNegativeButton("Cancel", null).show()
        }, lpw())
        headBlock.addView(br, lp())
    }

    private fun drawTools(v: JSONObject, m: JSONObject) {
        toolsBlock.removeAllViews()
        val c = m.optJSONObject("counts")
        val n = m.optJSONArray("items")!!.length()
        toolsBlock.addView(tv("Mix quality", 17f, p.fg, true))
        toolsBlock.addView(tv(if (n > 1) "${c?.optInt("good") ?: 0} smooth · ${c?.optInt("ok") ?: 0} ok · ${c?.optInt("bad") ?: 0} clash" +
            (if (m.optInt("noKey") + m.optInt("noBpm") > 0) "\n${m.optInt("noKey")} songs without key, ${m.optInt("noBpm")} without BPM" else "") else "Add a few songs to see how well they mix.", 13.5f, p.sub))
        if (previewNote.isNotEmpty()) toolsBlock.addView(tv(previewNote, 13f, p.accent, true))
        if (!m.optBoolean("isOwner")) { toolsBlock.addView(tv("The organizer can sort the playlist.", 12.5f, p.sub)); return }
        val styles = v.optJSONArray("styles") ?: JSONArray()
        var label = styleId
        for (k in 0 until styles.length()) if (styles.getJSONObject(k).optString("id") == styleId) label = styles.getJSONObject(k).optString("label")
        toolsBlock.addView(gap(8f))
        toolsBlock.addView(small("Style: $label  ▾") {
            val names = Array(styles.length()) { styles.getJSONObject(it).optString("label") }
            AlertDialog.Builder(this).setTitle("Mixing style").setItems(names) { _, w -> styleId = styles.getJSONObject(w).optString("id"); previewNote = ""; render() }.show()
        }, lp())
        val cb = CheckBox(this).apply { text = "Keep the first song in place"; setTextColor(p.fg); isChecked = lockFirst; setOnCheckedChangeListener { _, b -> lockFirst = b } }
        toolsBlock.addView(cb)
        val r = row()
        r.addView(btn("Preview") {
            io.execute {
                try {
                    val j = PartyApi.act(inv, "preview", JSONObject().put("style", styleId).put("lockFirst", lockFirst))
                    val b = j.getJSONObject("before").getJSONObject("counts"); val a = j.getJSONObject("after").getJSONObject("counts")
                    main.post { previewNote = "Preview: smooth ${b.optInt("good")} → ${a.optInt("good")}, clashes ${b.optInt("bad")} → ${a.optInt("bad")}. Tap Auto-sort to apply."; render() }
                } catch (e: Exception) { main.post { toast(e.message ?: "Error") } }
            }
        }, lpw().apply { marginEnd = dpi(6f) })
        r.addView(btn("Auto-sort", true) { previewNote = ""; act("sort", JSONObject().put("style", styleId).put("lockFirst", lockFirst)) { toast("Playlist sorted") } }, lpw())
        toolsBlock.addView(r, lp())
    }

    private val relText = mapOf("same" to "same key", "adjacent" to "neighbour key", "relative" to "relative key", "plus2" to "energy jump (±2)", "diag" to "borderline key", "clash" to "key clash")

    private fun trackRow(t: JSONObject, index: Int, mine: JSONObject?, add: Boolean): View {
        val r = row().apply { background = shape(p.field, 12f, if (index >= 0 && index == (mine?.optInt("playingPos", -1) ?: -2)) p.accent else p.line); setPadding(dpi(10f), dpi(8f), dpi(8f), dpi(8f)) }
        if (index >= 0) r.addView(tv("${index + 1}", 13f, p.sub).apply { minWidth = dpi(22f) })
        val key = t.optString("key")
        r.addView(tv(if (key.isEmpty()) "—" else key, 12f, Color.WHITE, true).apply {
            typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER; minWidth = dpi(36f)
            setPadding(dpi(5f), dpi(3f), dpi(5f), dpi(3f)); background = shape(if (key.isEmpty()) p.line else keyColor(t.optDouble("keyHue", 0.0)), 7f)
        })
        val d = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(10f), 0, dpi(6f), 0) }
        d.addView(tv(if (t.optBoolean("missing")) "Song no longer in the library" else t.optString("title"), 14.5f, p.fg, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        val bpm = t.optInt("bpm"); val len = t.optInt("len")
        val by = t.optString("by")
        d.addView(tv(listOf(t.optString("artist"), if (bpm > 0) "$bpm BPM" else "", if (len > 0) "${len / 60}:${(len % 60).toString().padStart(2, '0')}" else "", if (index >= 0 && by.isNotEmpty()) (if (t.optBoolean("mine")) "you" else by) else "").filter { it.isNotEmpty() }.joinToString(" · "), 12f, p.sub).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        r.addView(d, lpw())
        return r
    }

    private fun drawList(m: JSONObject) {
        listBlock.removeAllViews()
        val items = m.optJSONArray("items") ?: JSONArray()
        val owner = m.optBoolean("isOwner")
        listBlock.addView(tv("Playlist", 17f, p.fg, true).apply { setPadding(dpi(4f), 0, 0, dpi(6f)) })
        if (items.length() == 0) listBlock.addView(tv("The playlist is empty. Search below and add songs.", 13.5f, p.sub).apply { setPadding(dpi(4f), 0, 0, 0) })
        for (i in 0 until items.length()) {
            val t = items.getJSONObject(i)
            val row = trackRow(t, i, m, false) as LinearLayout
            val id = t.optString("id")
            if (owner && i > 0) row.addView(small("▲") { act("move", JSONObject().put("id", id).put("to", i - 1)) })
            if (owner && i < items.length() - 1) row.addView(small("▼") { act("move", JSONObject().put("id", id).put("to", i + 1)) })
            if (owner || t.optBoolean("mine")) row.addView(small("✕") { act("remove", JSONObject().put("id", id)) })
            listBlock.addView(row, lp().apply { topMargin = dpi(4f) })
            val lk = t.optJSONObject("link")
            if (lk != null) {
                val lv = lk.optString("level")
                val sym = when (lv) { "good" -> "●"; "ok" -> "◐"; "bad" -> "✖"; else -> "○" }
                val col = when (lv) { "good" -> 0xFF2EA043.toInt(); "ok" -> 0xFFD99A1C.toInt(); "bad" -> p.warn; else -> p.sub }
                val bp = if (lk.isNull("bpmPct")) "" else " · BPM Δ" + lk.optDouble("bpmPct") + "%"
                listBlock.addView(tv("$sym  " + (relText[lk.optString("key")] ?: "") + bp, 11.5f, col).apply { setPadding(dpi(46f), dpi(2f), 0, 0) })
            }
        }
    }

    private fun showResults(arr: JSONArray, title: String?) {
        resBlock.removeAllViews(); moreBtn.visibility = View.GONE; bgen++
        if (!title.isNullOrEmpty()) resBlock.addView(tv(title, 12.5f, p.sub).apply { setPadding(0, dpi(4f), 0, dpi(4f)) })
        appendResults(arr)
    }

    private fun appendResults(arr: JSONArray) {
        for (i in 0 until arr.length()) {
            val t = arr.getJSONObject(i)
            val row = trackRow(t, -1, null, true) as LinearLayout
            val inParty = t.optBoolean("inParty")
            val b = small(if (inParty) "Added" else "Add") {}
            if (!inParty) b.setOnClickListener {
                b.text = "…"; b.isEnabled = false
                act("add", JSONObject().put("ids", JSONArray().put(t.optString("id")))) { b.text = "Added" }
            } else b.alpha = 0.5f
            row.addView(b)
            resBlock.addView(row, lp().apply { topMargin = dpi(4f) })
        }
    }

    private fun selectAddTab(t: Int) {
        addTab = t
        fun style(v: TextView, on: Boolean) { v.setTextColor(if (on) p.accentFg else p.fg); v.background = if (on) shape(p.accent, 999f) else null }
        style(tabG, t == 0); style(tabS, t == 1)
        genresBox.visibility = if (t == 0) View.VISIBLE else View.GONE
        songsBox.visibility = if (t == 1) View.VISIBLE else View.GONE
        if (t == 0) { if (genreList.isEmpty()) loadSongs(true, true) else drawGenres() } else loadSongs(true)
    }

    private fun drawGenres() {
        genreGrid.removeAllViews()
        val q = genreSearch.text.toString().trim().lowercase()
        var l = genreList.filter { q.isEmpty() || it.first.lowercase().contains(q) }
        l = if (byCount) l.sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first }) else l.sortedBy { it.first.lowercase() }
        if (l.isEmpty()) { genreGrid.addView(tv("No genres found.", 13.5f, p.sub)); return }
        val w = (resources.displayMetrics.widthPixels - dpi(32f + 28f)) / 2 - dpi(6f)
        for (g in l.take(200)) {
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = shape(p.field, 12f, p.line); setPadding(dpi(10f), dpi(8f), dpi(10f), dpi(8f))
                setOnClickListener { genre = g.first; selectAddTab(1) }
            }
            c.addView(tv(g.first, 14f, p.fg, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
            c.addView(tv("${g.second} songs", 12f, p.sub))
            genreGrid.addView(c, ViewGroup.MarginLayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, dpi(6f), dpi(6f), 0) })
        }
    }

    /** Φορτώνει κομμάτια (ή μόνο τη λίστα ειδών αν genresOnly). reset=true ξεκινά από την αρχή. */
    private fun loadSongs(reset: Boolean, genresOnly: Boolean = false) {
        if (reset) { off = 0; if (!genresOnly) resBlock.removeAllViews() }
        val my = ++bgen
        val q = search.text.toString().trim(); val gn = genre; val o = off
        chipV.text = if (gn.isEmpty()) "" else "$gn  ✕"; chipV.visibility = if (gn.isEmpty()) View.GONE else View.VISIBLE
        io.execute {
            try {
                val j = PartyApi.browse(inv, gn, q, o)
                main.post {
                    if (!alive || my != bgen) return@post
                    val ga = j.optJSONArray("genres")
                    if (ga != null && ga.length() > 0 && gn.isEmpty()) genreList = (0 until ga.length()).mapNotNull { ga.optJSONObject(it)?.let { x -> x.optString("name") to x.optInt("count") } }
                    if (genresOnly) { drawGenres(); return@post }
                    val items = j.optJSONArray("items") ?: JSONArray()
                    if (items.length() == 0 && o == 0) resBlock.addView(tv("No songs found.", 13.5f, p.sub))
                    appendResults(items)
                    off = o + items.length()
                    moreBtn.visibility = if (off < j.optInt("total")) View.VISIBLE else View.GONE
                }
            } catch (e: Exception) { main.post { toast(e.message ?: "Error") } }
        }
    }

    private fun suggest() {
        io.execute {
            try {
                val j = PartyApi.act(inv, "suggest", JSONObject().put("style", styleId))
                val a = j.optJSONArray("items") ?: JSONArray()
                main.post { showResults(a, if (a.length() > 0) "Songs that mix well after the last one:" else "No suggestions (the last song needs a known key or BPM).") }
            } catch (e: Exception) { main.post { toast(e.message ?: "Error") } }
        }
    }
}
