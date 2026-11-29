package se.samsyn.app

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var ui: LinearLayout
    private lateinit var toolbar: LinearLayout
    private lateinit var urlField: EditText
    private lateinit var web: StereoWebView
    private lateinit var settings: Settings

    private var session: Session? = null
    private var glView: GLSurfaceView? = null
    private var renderer: StereoRenderer? = null
    private var overlay: OverlayView? = null

    private val accent = Color.rgb(0x3F, 0xB6, 0xBD)
    private val bg = Color.rgb(0x0E, 0x14, 0x18)
    private val surfaceColor = Color.rgb(0x16, 0x1F, 0x25)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = Settings.load(this)

        root = FrameLayout(this).apply { setBackgroundColor(bg) }
        ui = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ui, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(surfaceColor)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        ui.addView(toolbar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // Rad 1: adressfält
        val urlRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        urlField = EditText(this).apply {
            setSingleLine()
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            hint = "Skriv en adress eller sök"
            textSize = 15f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(0x96, 0xA5, 0xAE))
            setOnEditorActionListener { _, id, _ ->
                if (id == EditorInfo.IME_ACTION_GO) { go(text.toString()); true } else false
            }
        }
        urlRow.addView(urlField, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        urlRow.addView(button("Gå") { go(urlField.text.toString()) })
        toolbar.addView(urlRow)

        // Rad 2: snabbknappar
        val buttons = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        buttons.addView(button("VR-läge", primary = true) { startVr(calibration = false) })
        buttons.addView(button("SVT Play") { web.loadUrl(SVT) })
        buttons.addView(button("YouTube") { web.loadUrl(YOUTUBE) })
        buttons.addView(button("Kalibrera") { startVr(calibration = true) })
        buttons.addView(button("Inställningar") { showSettings() })
        buttons.addView(button("Mina pass") { showLog() })
        buttons.addView(button("Om") { showAbout() })
        toolbar.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(buttons)
        })

        web = StereoWebView(this)
        web.setBackgroundColor(Color.BLACK)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
        }
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // Stanna i appen: öppna bara vanliga webbadresser, inte länkar till andra appar.
                val scheme = request.url.scheme ?: return true
                return scheme != "http" && scheme != "https"
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (!urlField.hasFocus()) urlField.setText(url)
                getSharedPreferences(Settings.PREFS, MODE_PRIVATE).edit().putString("lastUrl", url).apply()
                if (session?.calibration == false && settings.videoOnly) setVideoOnly(true)
            }
        }
        val webBox = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        webBox.addView(web, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        ui.addView(webBox, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        root.setOnApplyWindowInsetsListener { _, insets ->
            if (session == null) {
                val (top, bottom) = systemBarInsets(insets)
                ui.setPadding(0, top, 0, bottom)
            } else {
                ui.setPadding(0, 0, 0, 0)
            }
            insets
        }
        setContentView(root)

        val last = getSharedPreferences(Settings.PREFS, MODE_PRIVATE).getString("lastUrl", null)
        web.loadUrl(last ?: SVT)
    }

    @Suppress("DEPRECATION")
    private fun systemBarInsets(insets: WindowInsets): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
            i.top to i.bottom
        } else {
            insets.systemWindowInsetTop to insets.systemWindowInsetBottom
        }

    private fun button(text: String, primary: Boolean = false, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = 14f
        setTextColor(if (primary) bg else Color.WHITE)
        background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(if (primary) accent else Color.rgb(0x2A, 0x36, 0x3E))
        }
        minHeight = dp(40); minimumHeight = dp(40)
        minWidth = 0; minimumWidth = 0
        setPadding(dp(14), 0, dp(14), 0)
        layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, dp(40)).apply { marginEnd = dp(6) }
        setOnClickListener { onClick() }
    }

    private fun go(input: String) {
        val t = input.trim()
        if (t.isEmpty()) return
        val url = when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            t.contains('.') && !t.contains(' ') -> "https://$t"
            else -> "https://duckduckgo.com/?q=" + Uri.encode(t)
        }
        web.loadUrl(url)
        urlField.clearFocus()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(urlField.windowToken, 0)
    }

    // ---------------- VR-läge ----------------

    private fun startVr(calibration: Boolean) {
        if (session != null) return
        val ses = Session(settings.copy(), calibration)
        session = ses

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        setSystemBarsHidden(true)
        toolbar.visibility = View.GONE
        ui.setPadding(0, 0, 0, 0)

        val density = resources.displayMetrics.density
        val r = StereoRenderer(density, settings.ipdDp, { ses.disparityDp(SystemClock.uptimeMillis()) }) { surface, w, h ->
            runOnUiThread {
                if (session !== ses || ses.calibration) return@runOnUiThread
                // Webbvyn får samma storlek som en ögonruta, så att bilden blir skarp.
                web.layoutParams = FrameLayout.LayoutParams(w, h)
                web.target = surface
                if (settings.videoOnly) setVideoOnly(true)
            }
        }
        val gl = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(r)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        val ov = OverlayView(
            this, ses, settings.ipdDp,
            onDouble = { if (ses.calibration) stopVr() else ses.seesDouble(SystemClock.uptimeMillis()) },
            onExit = { stopVr() },
            onTick = {
                val now = SystemClock.uptimeMillis()
                ses.tick(now)
                if (!ses.calibration && ses.remainingSec(now) <= 0f) root.post { stopVr(completed = true) }
            },
        )
        root.addView(gl, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        root.addView(ov, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        glView = gl
        renderer = r
        overlay = ov
    }

    private fun stopVr(completed: Boolean = false) {
        val ses = session ?: return
        session = null

        web.target = null
        web.layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        if (!ses.calibration) setVideoOnly(false)

        overlay?.let { root.removeView(it) }
        glView?.let { root.removeView(it) } // stoppar GL-tråden
        renderer?.release()
        overlay = null; glView = null; renderer = null

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setSystemBarsHidden(false)
        toolbar.visibility = View.VISIBLE
        root.requestApplyInsets()

        if (!ses.calibration) {
            val now = SystemClock.uptimeMillis()
            val mins = ses.elapsedMinutes(now)
            if (mins >= 0.5f) {
                TrainingLog.add(this, JSONObject().apply {
                    put("at", System.currentTimeMillis())
                    put("mins", (mins * 10).roundToInt() / 10.0)
                    put("taps", ses.taps)
                    put("maxDp", (ses.maxLevel * settings.ampDp).roundToInt())
                    put("dir", settings.direction.key)
                    put("done", completed)
                })
            }
            val msg = if (completed) "Passet är klart. Bra jobbat!" else "Passet avslutat."
            Toast.makeText(this, "$msg ${formatMinutes(mins)} min, ${ses.taps} gånger dubbelt.", Toast.LENGTH_LONG).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun setSystemBarsHidden(hidden: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let {
                if (hidden) {
                    it.hide(WindowInsets.Type.systemBars())
                    it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                } else {
                    it.show(WindowInsets.Type.systemBars())
                }
            }
        } else {
            window.decorView.systemUiVisibility = if (hidden) {
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            } else 0
        }
    }

    /** "Bara videon": lägger sidans video över hela webbvyn så att den fyller ögonrutan. */
    private fun setVideoOnly(on: Boolean) {
        val js = """
            (function(){
              var id='samsyn-video';
              var s=document.getElementById(id);
              if(!$on){ if(s) s.remove(); return; }
              if(!s){ s=document.createElement('style'); s.id=id; (document.head||document.documentElement).appendChild(s); }
              s.textContent='video{position:fixed!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;object-fit:contain!important;z-index:2147483647!important;background:#000!important;transform:none!important}';
              var v=document.querySelector('video'); if(v && v.paused) { try { v.play(); } catch(e){} }
            })();
        """.trimIndent()
        web.evaluateJavascript(js, null)
    }

    // ---------------- Dialoger ----------------

    private fun showSettings() {
        val s = settings.copy()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        box.addView(label("Riktning"))
        val group = RadioGroup(this)
        Direction.entries.forEachIndexed { i, d ->
            group.addView(RadioButton(this).apply {
                id = 100 + i
                text = d.label
                isChecked = s.direction == d
            })
        }
        group.setOnCheckedChangeListener { _, id -> s.direction = Direction.entries[id - 100] }
        box.addView(group)
        box.addView(hint("Utåt körs med halva styrkan, eftersom ögonen klarar mindre åt det hållet."))

        box.addView(slider("Max förskjutning", 4, 60, s.ampDp, { "$it dp" }) { s.ampDp = it })
        box.addView(hint("Börja lågt. Appen sänker själv när du trycker \"dubbelt\" och höjer sakta när det går bra."))
        box.addView(slider("Takt (ett svep)", 6, 40, s.periodSec, { "$it s" }) { s.periodSec = it })
        box.addView(slider("Passets längd", 1, 30, s.minutes, { "$it min" }) { s.minutes = it })
        box.addView(slider("Bildavstånd", -60, 60, s.ipdDp, { (if (it > 0) "+" else "") + "$it dp" }) { s.ipdDp = it })
        box.addView(hint("Flyttar bilderna isär eller ihop så att de hamnar mitt i linserna. Använd Kalibrera för att hitta rätt."))

        box.addView(CheckBox(this).apply {
            text = "Bara videon i VR-läge"
            isChecked = s.videoOnly
            setOnCheckedChangeListener { _, c -> s.videoOnly = c }
        })
        box.addView(hint("Gör att videon på sidan fyller hela bilden. Stäng av om du vill se hela webbsidan."))

        AlertDialog.Builder(this)
            .setTitle("Inställningar")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Spara") { _, _ -> settings = s; s.save(this) }
            .setNegativeButton("Avbryt", null)
            .show()
    }

    private fun slider(title: String, min: Int, max: Int, value: Int, fmt: (Int) -> String, onChange: (Int) -> Unit): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, 0) }
        val head = TextView(this).apply { textSize = 15f; text = "$title: ${fmt(value)}" }
        val bar = SeekBar(this).apply {
            this.max = max - min
            progress = value - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar, p: Int, fromUser: Boolean) {
                    val v = p + min
                    head.text = "$title: ${fmt(v)}"
                    onChange(v)
                }
                override fun onStartTrackingTouch(sb: SeekBar) {}
                override fun onStopTrackingTouch(sb: SeekBar) {}
            })
        }
        col.addView(head)
        col.addView(bar)
        return col
    }

    private fun label(t: String) = TextView(this).apply { text = t; textSize = 15f; setPadding(0, dp(8), 0, dp(2)) }
    private fun hint(t: String) = TextView(this).apply { text = t; textSize = 13f; alpha = 0.7f }

    private fun showLog() {
        val log = TrainingLog.all(this)
        val text = if (log.isEmpty()) {
            "Inga pass än. När du har tränat minst en halv minut sparas passet här."
        } else {
            val df = SimpleDateFormat("d MMM HH:mm", Locale.forLanguageTag("sv-SE"))
            log.take(50).joinToString("\n") { e ->
                val dir = Direction.of(e.optString("dir")).label.substringBefore(" (")
                val done = if (e.optBoolean("done")) " ✓" else ""
                "${df.format(Date(e.optLong("at")))}  ·  $dir  ·  ${formatMinutes(e.optDouble("mins").toFloat())} min  ·  " +
                    "${e.optInt("taps")} dubbelt  ·  högst ${e.optInt("maxDp")} dp$done"
            }
        }
        AlertDialog.Builder(this)
            .setTitle("Mina pass")
            .setMessage(text + "\n\nSparas bara på den här mobilen.")
            .setPositiveButton("Stäng", null)
            .show()
    }

    private fun showAbout() {
        AlertDialog.Builder(this)
            .setTitle("Om Samsyn")
            .setMessage(
                "Privat träning för ögonens samarbete.\n\n" +
                    "I VR-läget ser varje öga en egen bild som glider isär och ihop. " +
                    "Kort tryck betyder \"jag ser dubbelt\": bilderna går ihop och styrkan sänks. " +
                    "Håll inne en sekund för att avsluta.\n\n" +
                    "Det här är ett eget experiment, inte en behandling. Gå till en optiker om du har dubbelseende, " +
                    "skelning eller ofta får huvudvärk när du läser. Sluta direkt om du får ont, blir yr eller illamående. " +
                    "Använd inte appen om du har epilepsi som utlöses av rörliga bilder."
            )
            .setPositiveButton("Stäng", null)
            .show()
    }

    private fun formatMinutes(m: Float) = String.format(Locale.forLanguageTag("sv-SE"), "%.1f", m)

    // ---------------- Livscykel ----------------

    @Deprecated("Används för bakåtknappen på äldre Android")
    override fun onBackPressed() {
        when {
            session != null -> stopVr()
            web.canGoBack() -> web.goBack()
            else -> @Suppress("DEPRECATION") super.onBackPressed()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Volymknapparna fungerar som "dubbelt" i VR-läge, praktiskt om hållaren saknar knapp.
        val ses = session
        if (ses != null && !ses.calibration && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
            ses.seesDouble(SystemClock.uptimeMillis())
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onPause() {
        if (session != null) stopVr()
        web.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    companion object {
        const val SVT = "https://www.svtplay.se/"
        const val YOUTUBE = "https://m.youtube.com/"
    }
}
