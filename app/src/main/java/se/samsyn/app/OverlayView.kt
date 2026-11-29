package se.samsyn.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import java.util.Locale

/**
 * Ritar det som ska stå still över GL-bilden: ramar, de färgade prickarna, tid och meddelanden.
 * Tar också emot tryck: kort tryck = "jag ser dubbelt", håll inne = avsluta.
 */
@SuppressLint("ViewConstructor")
class OverlayView(
    context: Context,
    private val session: Session,
    private val ipdDp: Int,
    private val onDouble: () -> Unit,
    private val onExit: () -> Unit,
    private val onTick: () -> Unit,
) : View(context) {

    private val density = resources.displayMetrics.density
    private var layout: EyeLayout? = null

    private val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.argb(90, 255, 255, 255); strokeWidth = 1.5f * density
    }
    private val leftDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0xF0, 0x76, 0x5F) }
    private val rightDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x46, 0xC3, 0xCB) }
    private val status = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 255, 255, 255); textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val flash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 255, 255, 255); textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.WHITE; strokeWidth = 3f * density
    }
    private val crossText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(210, 255, 255, 255); textAlign = Paint.Align.CENTER
    }

    private val ticker = object : Runnable {
        override fun run() {
            onTick()
            invalidate()
            postDelayed(this, 250)
        }
    }

    private var longFired = false
    private val longPress = Runnable { longFired = true; onExit() }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(ticker)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        removeCallbacks(longPress)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        layout = EyeLayout(w, h, ipdDp * density)
        status.textSize = h * 0.04f
        flash.textSize = h * 0.045f
        crossText.textSize = h * 0.04f
    }

    override fun onDraw(canvas: Canvas) {
        val l = layout ?: return
        val now = SystemClock.uptimeMillis()
        val r = (l.boxH * 0.022f).coerceAtLeast(3f * density)
        val statusText = if (session.calibration) {
            "Tryck för att gå tillbaka"
        } else {
            val left = session.remainingSec(now).coerceAtLeast(0f).toInt()
            String.format(Locale.ROOT, "%d:%02d kvar · nivå %d %%", left / 60, left % 60, session.levelPercent())
        }
        val flashText = session.flashText(now)

        for (eye in 0..1) {
            val x0 = l.left(eye)
            val cx = l.centerX[eye]
            canvas.drawRect(x0, l.top, x0 + l.boxW, l.top + l.boxH, frame)
            // Röd prick bara för vänster öga, blågrön bara för höger. Ser man båda används båda ögonen.
            if (eye == 0) canvas.drawCircle(x0 + r * 2.4f, l.top + r * 2.4f, r, leftDot)
            else canvas.drawCircle(x0 + l.boxW - r * 2.4f, l.top + r * 2.4f, r, rightDot)

            if (session.calibration) {
                val len = l.boxH * 0.3f
                canvas.drawLine(cx - len, l.centerY, cx + len, l.centerY, cross)
                canvas.drawLine(cx, l.centerY - len, cx, l.centerY + len, cross)
                canvas.drawCircle(cx, l.centerY, len * 0.5f, cross)
                canvas.drawText("Ett kors = rätt avstånd", cx, l.centerY + len + crossText.textSize * 1.6f, crossText)
            }
            canvas.drawText(statusText, cx, l.top + l.boxH + height * 0.08f, status)
            if (flashText.isNotEmpty()) {
                val y = if (l.top > flash.textSize * 1.6f) l.top - flash.textSize * 0.6f else l.top + flash.textSize * 1.4f
                canvas.drawText(flashText, cx, y, flash)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                longFired = false
                postDelayed(longPress, 900)
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPress)
                if (!longFired) onDouble()
            }
            MotionEvent.ACTION_CANCEL -> removeCallbacks(longPress)
        }
        return true
    }
}
