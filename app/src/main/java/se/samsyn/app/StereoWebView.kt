package se.samsyn.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.view.Surface
import android.webkit.WebView

/**
 * En vanlig webbvy som i VR-läge ritar sig själv till en Surface i stället för till skärmen.
 * Surfacen hör till en SurfaceTexture som GL-ritningen sedan visar två gånger, en per öga.
 */
@SuppressLint("ViewConstructor")
class StereoWebView(context: Context) : WebView(context) {

    @Volatile
    var target: Surface? = null
        set(value) {
            field = value
            postInvalidateOnAnimation()
        }

    override fun draw(canvas: Canvas) {
        val s = target
        if (s == null || !s.isValid) {
            super.draw(canvas)
            return
        }
        try {
            val c = s.lockHardwareCanvas()
            try {
                c.drawColor(Color.BLACK)
                // Föräldern brukar flytta canvasen med scrollpositionen; det måste vi göra själva här.
                c.translate(-scrollX.toFloat(), -scrollY.toFloat())
                super.draw(c)
            } finally {
                s.unlockCanvasAndPost(c)
            }
        } catch (e: Exception) {
            super.draw(canvas)
        }
        // Rita om varje bildruta så att video och rörelser följer med.
        postInvalidateOnAnimation()
    }
}
