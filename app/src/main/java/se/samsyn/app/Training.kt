package se.samsyn.app

import android.content.Context
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Åt vilket håll ögonen tränas. */
enum class Direction(val key: String, val label: String) {
    IN("in", "Inåt (konvergens)"),
    OUT("out", "Utåt (divergens)"),
    BOTH("both", "Båda");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: IN
    }
}

/** Användarens inställningar. Längder är i dp så att de blir ungefär lika på olika mobiler. */
data class Settings(
    var direction: Direction = Direction.IN,
    var ampDp: Int = 16,
    var periodSec: Int = 16,
    var minutes: Int = 15,
    var ipdDp: Int = 0,
    var videoOnly: Boolean = true,
) {
    fun save(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("dir", direction.key)
            .putInt("amp", ampDp)
            .putInt("period", periodSec)
            .putInt("minutes", minutes)
            .putInt("ipd", ipdDp)
            .putBoolean("videoOnly", videoOnly)
            .apply()
    }

    companion object {
        const val PREFS = "samsyn"

        fun load(ctx: Context): Settings {
            val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return Settings(
                direction = Direction.of(p.getString("dir", null)),
                ampDp = p.getInt("amp", 16),
                periodSec = p.getInt("period", 16),
                minutes = p.getInt("minutes", 15),
                ipdDp = p.getInt("ipd", 0),
                videoOnly = p.getBoolean("videoOnly", true),
            )
        }
    }
}

/**
 * Ett träningspass. Håller reda på nivå, tryck på "dubbelt" och hur stor förskjutningen ska vara just nu.
 * Anropas både från GL-tråden och huvudtråden, därför är metoderna synkroniserade.
 */
class Session(private val s: Settings, val calibration: Boolean) {
    val startedAt: Long = SystemClock.uptimeMillis()
    private var level = 0.5f
    var maxLevel = 0.5f
        private set
    var taps = 0
        private set
    private var lastTap = Long.MIN_VALUE / 2
    private var lastRaise = startedAt
    private var flash = ""
    private var flashUntil = 0L

    /** Höj nivån 10 % efter 45 sekunder utan "dubbelt". */
    @Synchronized
    fun tick(now: Long) {
        if (calibration) return
        if (now - lastRaise > RAISE_MS && now - lastTap > RAISE_MS && level < 1f) {
            level = min(1f, level + 0.1f)
            maxLevel = max(maxLevel, level)
            lastRaise = now
            show("Nivån höjs", now)
        }
    }

    /** Användaren ser dubbelt: bilderna går ihop och nivån sänks med 30 %. */
    @Synchronized
    fun seesDouble(now: Long) {
        taps++
        level = max(0.1f, level * 0.7f)
        lastTap = now
        lastRaise = now
        show("Bilden går ihop", now)
    }

    private fun show(text: String, now: Long) {
        flash = text
        flashUntil = now + 2000
    }

    @Synchronized
    fun flashText(now: Long): String = if (now < flashUntil) flash else ""

    @Synchronized
    fun levelPercent(): Int = (level * 100).roundToInt()

    fun remainingSec(now: Long): Float = s.minutes * 60f - (now - startedAt) / 1000f

    fun elapsedMinutes(now: Long): Float = (now - startedAt) / 60000f

    /** Förskjutning mellan ögonen i dp. Positiv = korsad (ögonen vrids inåt). */
    @Synchronized
    fun disparityDp(now: Long): Float {
        if (calibration) return 0f
        // Efter ett tryck: 2 s helt ihop, sedan mjuk upptrappning under 4 s.
        val ramp = ((now - lastTap - 2000f) / 4000f).coerceIn(0f, 1f)
        val t = (now - startedAt) / 1000.0
        val ph = 2 * PI * t / s.periodSec
        val a = s.ampDp * level * ramp
        val half = (0.5 - 0.5 * cos(ph)).toFloat()
        return when (s.direction) {
            Direction.IN -> a * half
            // Ögonen klarar mindre utåt, därför halv styrka åt det hållet.
            Direction.OUT -> -0.5f * a * half
            Direction.BOTH -> {
                val v = sin(ph).toFloat()
                if (v >= 0) a * v else 0.5f * a * v
            }
        }
    }

    companion object {
        const val RAISE_MS = 45_000L
    }
}

/** Var de två ögonens rutor ligger på skärmen. Delas av GL-ritningen och överlägget så att de alltid stämmer. */
class EyeLayout(val width: Int, val height: Int, ipdPx: Float) {
    val boxW: Int = (width / 2f * 0.84f).toInt().coerceAtLeast(1)
    val boxH: Int = (height * 0.74f).toInt().coerceAtLeast(1)
    val centerY: Float = height * 0.45f
    val top: Float = centerY - boxH / 2f
    val centerX = floatArrayOf(width * 0.25f - ipdPx, width * 0.75f + ipdPx)
    fun left(eye: Int): Float = centerX[eye] - boxW / 2f
}

/** Sparade pass. Ligger bara på mobilen. */
object TrainingLog {
    private const val KEY = "log"

    fun add(ctx: Context, entry: JSONObject) {
        val p = ctx.getSharedPreferences(Settings.PREFS, Context.MODE_PRIVATE)
        val old = runCatching { JSONArray(p.getString(KEY, "[]")) }.getOrDefault(JSONArray())
        val out = JSONArray().put(entry)
        for (i in 0 until min(old.length(), 299)) out.put(old.get(i))
        p.edit().putString(KEY, out.toString()).apply()
    }

    fun all(ctx: Context): List<JSONObject> {
        val p = ctx.getSharedPreferences(Settings.PREFS, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(p.getString(KEY, "[]")) }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }
}
