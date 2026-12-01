package dev.caraalink.video

import android.app.Presentation
import android.content.Context
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import dev.caraalink.diagnostics.DiagnosticLogger
import dev.caraalink.mirror.PhoneTouchService
import android.view.MotionEvent
import android.view.Surface
import android.view.WindowManager

/**
 * Owns what the car sees. One private virtual display (never seen by DeX)
 * renders into the encoder's surface and shows Android Auto, the mirrored phone screen or a
 * status screen. All work happens on the main thread.
 */
class CarDisplay(
    private val context: Context,
    private val onOpenAa: () -> Unit,
    /** "Show phone screen" on the car's Closed screen. */
    private val onOpenMirror: () -> Unit = {},
    /** Mirroring ended: the driver tapped Android Auto on the car, or Android stopped the capture. */
    private val onLeaveMirror: () -> Unit = {},
) {
    enum class Mode { STATUS, AA, MIRROR }

    private val main = Handler(Looper.getMainLooper())
    private val logger = DiagnosticLogger(context, "car-display")
    private var carDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    @Volatile var mode = Mode.STATUS
        private set
    /** Last status screen shown; stays put while Android Auto is on screen. */
    @Volatile var screen = CarScreen.STARTING
        private set
    private var touchDownAt = 0L

    // --- phone-screen mirroring (from CarAALink) ---
    private var projection: MediaProjection? = null
    private var mirrorDisplay: VirtualDisplay? = null
    private var lastMirrorPortrait: Boolean? = null

    /** Rebuilds the mirror when the phone turns, so a landscape video fills the car screen. */
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY || mode != Mode.MIRROR) return
            val phone = phoneSize()
            val portrait = phone.y >= phone.x
            // Fires for brightness and refresh-rate changes too; only rebuild on a real turn.
            if (lastMirrorPortrait == portrait) return
            lastMirrorPortrait = portrait
            showCurrent()
        }
    }

    init {
        context.getSystemService(DisplayManager::class.java).registerDisplayListener(displayListener, main)
    }

    val isMirroring get() = mode == Mode.MIRROR

    /** Shows the phone screen on the car using a fresh screen-capture grant. */
    fun showMirror(p: MediaProjection) = main.post {
        stopProjection()
        projection = p
        // Android 14 requires the callback before createVirtualDisplay.
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                main.post {
                    if (projection !== p) return@post
                    logger.log("screen capture stopped by Android")
                    projection = null
                    mirrorDisplay?.release()
                    mirrorDisplay = null
                    if (mode == Mode.MIRROR) onLeaveMirror()
                }
            }
        }, main)
        mode = Mode.MIRROR
        showCurrent()
    }

    /** Stops capturing; the caller shows something else next. */
    fun endMirror() = main.post { stopProjection() }

    private fun stopProjection() {
        mirrorDisplay?.release()
        mirrorDisplay = null
        val p = projection
        projection = null
        runCatching { p?.stop() }
    }

    /** Point the car display at a (new) encoder surface of [w]x[h]. */
    fun attach(surface: Surface, w: Int, h: Int) = main.post {
        val dpi = (minOf(w, h) / 720f * 213).toInt().coerceIn(120, 320)
        val existing = carDisplay
        if (existing == null) {
            val dm = context.getSystemService(DisplayManager::class.java)
            carDisplay = dm.createVirtualDisplay("CarAALink", w, h, dpi, surface, 0)
            if (carDisplay == null) logger.log("createVirtualDisplay returned null -- the car gets no picture")
        } else {
            existing.resize(w, h, dpi)
            existing.surface = surface
        }
        showCurrent()
    }

    fun showStatus(screen: CarScreen) = main.post {
        if (mode == Mode.MIRROR) stopProjection()
        this.screen = screen
        mode = Mode.STATUS
        showCurrent()
    }

    /**
     * Shows a live Android Auto session at [videoWidth]x[videoHeight] (the
     * resolution actually negotiated with the phone -- see
     * AaServiceDiscovery.configFromSettings()). [onSurface]/[onTouch] wire
     * the decoder and touch forwarding; the caller (CarSession) owns the
     * actual AaSessionProbe/AaVideoDecoder/AaAudioPlayer.
     */
    fun showAa(
        videoWidth: Int,
        videoHeight: Int,
        widthMargin: Int = 0,
        heightMargin: Int = 0,
        onSurface: (Surface?) -> Unit,
        onTouch: (pointers: List<Triple<Int, Int, Int>>, actionIndex: Int, action: Int) -> Unit,
    ) = main.post {
        aaVideoSize = videoWidth to videoHeight
        aaMargin = widthMargin to heightMargin
        aaOnSurface = onSurface
        aaOnTouch = onTouch
        mode = Mode.AA
        showCurrent()
    }

    private var aaVideoSize: Pair<Int, Int>? = null
    private var aaMargin: Pair<Int, Int> = 0 to 0
    private var aaOnSurface: ((Surface?) -> Unit)? = null
    private var aaOnTouch: ((pointers: List<Triple<Int, Int, Int>>, actionIndex: Int, action: Int) -> Unit)? = null

    private fun showCurrent() {
        val display = carDisplay?.display ?: return
        presentation?.dismiss()
        presentation = try {
            when {
                mode == Mode.MIRROR && projection != null -> mirrorPresentation(display)
                mode == Mode.AA && aaVideoSize != null -> aaPresentation(display)
                else -> {
                    mode = Mode.STATUS
                    mirrorDisplay?.surface = null
                    CarStatusPresentation(context, display, screen, onOpenAa, onOpenMirror)
                }
            }.also { it.show() }
        } catch (e: WindowManager.InvalidDisplayException) {
            logger.log("presentation failed: $e")
            null
        }
    }

    private fun aaPresentation(display: Display): Presentation {
        val (w, h) = aaVideoSize!!
        val (wm, hm) = aaMargin
        return AaCarPresentation(
            context, display, w, h, wm, hm,
            onSurface = { s -> aaOnSurface?.invoke(s) },
            onTouch = { pointers, actionIndex, action -> aaOnTouch?.invoke(pointers, actionIndex, action) },
        )
    }

    private fun mirrorPresentation(display: Display): Presentation {
        val phone = phoneSize()
        lastMirrorPortrait = phone.y >= phone.x
        // Half resolution is plenty for a 720p car screen and halves the encoder's work.
        val mw = phone.x / 2
        val mh = phone.y / 2
        return MirrorPresentation(
            context, display, mw, mh,
            onExit = onLeaveMirror,
            onPhoneBack = { PhoneTouchService.instance?.back() ?: logger.log("phone back ignored: touch control is off") },
            onSurface = { s -> attachMirror(s, mw, mh) },
            onPhoneStroke = { x1, y1, x2, y2, ms -> replayOnPhone(x1, y1, x2, y2, ms) },
        )
    }

    private fun attachMirror(surface: Surface?, w: Int, h: Int) {
        val p = projection ?: return
        val dpi = context.resources.displayMetrics.densityDpi / 2
        val existing = mirrorDisplay
        if (existing != null) {
            // A turn rebuilds the view at the new size; resize the live capture to match.
            existing.resize(w, h, dpi)
            existing.surface = surface
            return
        }
        if (surface == null) return
        // Only one createVirtualDisplay per grant on Android 14+, so keep it and swap surfaces.
        // AUTO_MIRROR copies the phone screen instead of making a second display.
        mirrorDisplay = try {
            p.createVirtualDisplay("DriveCast-mirror", w, h, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface, null, null)
        } catch (e: Exception) {
            logger.log("mirror capture failed: $e")
            null
        }
        logger.log("mirroring phone screen at ${w}x$h")
    }

    private fun replayOnPhone(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long) {
        val touch = PhoneTouchService.instance ?: run {
            logger.log("car tap ignored: touch control is off")
            return
        }
        val phone = phoneSize()
        touch.stroke(x1 * phone.x, y1 * phone.y, x2 * phone.x, y2 * phone.y, ms)
    }

    @Suppress("DEPRECATION")
    private fun phoneSize(): Point {
        val d = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        return Point().also { d.getRealSize(it) }
    }

    /** Car touch in car-display pixels, delivered to whatever is on screen. */
    fun touch(action: Int, x: Float, y: Float) = main.post {
        val view = presentation?.window?.decorView ?: return@post
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) touchDownAt = now
        val ev = MotionEvent.obtain(touchDownAt, now, action, x, y, 0)
        view.dispatchTouchEvent(ev)
        ev.recycle()
    }

    /** Draws the current screen again, so a still picture still gives the encoder a fresh frame. */
    fun redraw() = main.post { presentation?.window?.decorView?.invalidate() }

    fun release() = main.post {
        context.getSystemService(DisplayManager::class.java).unregisterDisplayListener(displayListener)
        stopProjection()
        presentation?.dismiss()
        presentation = null
        carDisplay?.release()
        carDisplay = null
    }
}
