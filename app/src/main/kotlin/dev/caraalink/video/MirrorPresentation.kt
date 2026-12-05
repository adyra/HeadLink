package dev.caraalink.video

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import dev.caraalink.R

/**
 * Car-side view while the phone screen is mirrored: the phone screen as large as it fits, with a
 * rail floating on the left -- "Android Auto" (leave mirroring), Back (the phone's Back) and, when
 * the phone is sideways, Fit/Fill. The rail hides after a few seconds; a tab on the edge brings it back. Touches on
 * the phone area are reported as 0..1 fractions so they can be replayed on the real screen.
 * Based on CarAALink's MirrorPresentation.
 */
class MirrorPresentation(
    context: Context,
    display: Display,
    private val phoneWidth: Int,
    private val phoneHeight: Int,
    /** The capture is this size square, with the phone screen centred inside it. */
    private val captureSide: Int,
    private val onExit: () -> Unit,
    private val onPhoneBack: () -> Unit,
    private val onSurface: (Surface?) -> Unit,
    private val onPhoneStroke: (x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long) -> Unit,
    initialFill: Boolean = false,
    private val onFillChanged: (Boolean) -> Unit = {},
) : Presentation(context, display) {

    private var surface: Surface? = null
    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L
    private var fill = initialFill
    private lateinit var area: FrameLayout
    private lateinit var texture: TextureView
    private lateinit var rail: LinearLayout
    private lateinit var handle: TextView
    private val hideRail = Runnable { setRailShown(false) }
    private val landscape get() = phoneWidth > phoneHeight

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(context).apply { setBackgroundColor(BACKGROUND) }

        // The phone screen gets the whole car screen; the rail floats over it and hides itself.
        area = FrameLayout(context)
        texture = TextureView(context)
        texture.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                st.setDefaultBufferSize(captureSide, captureSide)
                surface = Surface(st).also(onSurface)
            }
            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                onSurface(null)
                surface?.release()
                surface = null
                return true
            }
            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }
        // The view shows the whole square capture; turn the touch into a fraction of the phone
        // screen in its middle, so it stays right when the view is cropped (Fill) or larger than the car.
        texture.setOnTouchListener { v, ev ->
            val cw = v.width * phoneWidth.toFloat() / captureSide
            val ch = v.height * phoneHeight.toFloat() / captureSide
            val nx = ((ev.x - (v.width - cw) / 2) / cw).coerceIn(0f, 1f)
            val ny = ((ev.y - (v.height - ch) / 2) / ch).coerceIn(0f, 1f)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = nx; downY = ny; downAt = ev.eventTime; if (rail.visibility == View.VISIBLE) setRailShown(false) }
                MotionEvent.ACTION_UP -> onPhoneStroke(downX, downY, nx, ny, (ev.eventTime - downAt).coerceIn(30, 1500))
            }
            true
        }
        area.addView(texture, FrameLayout.LayoutParams(0, 0, Gravity.CENTER))
        area.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fitTexture() }
        root.addView(area, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // A reminder that fades after a few seconds so it doesn't cover the phone screen for long.
        val notice = TextView(context).apply {
            setText(R.string.mirror_car_notice)
            setTextColor(NOTICE_TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(12), dp(22), dp(12))
            background = GradientDrawable().apply { setColor(NOTICE_BG); cornerRadius = dp(28).toFloat() }
        }
        root.addView(notice, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(16) })
        notice.postDelayed({ notice.animate().alpha(0f).setDuration(800).withEndAction { notice.visibility = View.GONE } }, NOTICE_MS)

        // Small tab on the left edge that brings the rail back.
        handle = TextView(context).apply {
            text = "›"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(RAIL_BG)
                val r = dp(18).toFloat()
                cornerRadii = floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
            }
            setOnClickListener { setRailShown(true) }
        }
        root.addView(handle, FrameLayout.LayoutParams(dp(34), dp(84), Gravity.START or Gravity.CENTER_VERTICAL))

        rail = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(16), dp(12), dp(16))
            setBackgroundColor(RAIL_BG)
            isClickable = true // keeps taps on the rail's background off the phone picture
            addView(railButton("‹", R.string.mirror_car_exit, ACCENT, onExit))
            addView(railButton("↶", R.string.mirror_car_back, Color.WHITE) { onPhoneBack(); setRailShown(true) }, gap())
            // Fill only makes sense sideways: cropping an upright phone would hide most of it.
            if (landscape) addView(fillButton(), gap())
        }
        root.addView(rail, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START))

        setRailShown(true)
        val frame = FrameLayout(context).apply { addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)) }
        dev.caraalink.diagnostics.PerfStats.attachHud(context, frame)
        setContentView(frame)
    }

    override fun onStop() {
        rail.removeCallbacks(hideRail)
        super.onStop()
    }

    /** Fit shows the whole phone screen; Fill (sideways only) covers the car screen and crops the sides. */
    private fun fitTexture() {
        val aw = area.width
        val ah = area.height
        if (aw <= 0 || ah <= 0) return
        val sx = aw.toFloat() / phoneWidth
        val sy = ah.toFloat() / phoneHeight
        // Upright the phone screen fills the car's height, sideways its width (Fill: both, cropping).
        val scale = if (fill && landscape) maxOf(sx, sy) else minOf(sx, sy)
        // The view holds the whole square; the empty parts above/beside the phone screen fall
        // outside the car screen or stay black.
        val w = (captureSide * scale).toInt()
        val h = w
        val lp = texture.layoutParams as FrameLayout.LayoutParams
        if (lp.width != w || lp.height != h) {
            lp.width = w
            lp.height = h
            texture.post { texture.layoutParams = lp }
        }
    }

    /** Shows the rail for a few seconds; hiding it leaves only the small tab on the edge. */
    private fun setRailShown(shown: Boolean) {
        rail.removeCallbacks(hideRail)
        rail.visibility = if (shown) View.VISIBLE else View.GONE
        handle.visibility = if (shown) View.GONE else View.VISIBLE
        if (shown) rail.postDelayed(hideRail, RAIL_MS)
    }

    private fun fillButton(): View {
        lateinit var button: LinearLayout
        fun label() = if (fill) R.string.mirror_car_fit else R.string.mirror_car_fill
        fun icon() = if (fill) "⤡" else "⤢"
        button = railButton(icon(), label(), Color.WHITE) {
            fill = !fill
            onFillChanged(fill)
            (button.getChildAt(0) as TextView).text = icon()
            (button.getChildAt(1) as TextView).setText(label())
            fitTexture()
            setRailShown(true)
        }
        return button
    }

    private fun gap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(20) }

    /** A round icon with its label underneath, big enough to hit while parked. */
    private fun railButton(icon: String, label: Int, tint: Int, onClick: () -> Unit) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        isClickable = true
        setOnClickListener { onClick() }
        addView(TextView(context).apply {
            text = icon
            gravity = Gravity.CENTER
            setTextColor(tint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(SURFACE) }
        }, LinearLayout.LayoutParams(dp(60), dp(60)))
        addView(TextView(context).apply {
            setText(label)
            gravity = Gravity.CENTER
            setTextColor(MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 1
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
    }

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics,
    ).toInt()

    private companion object {
        // DriveCast's palette (ui/theme/Theme.kt DC).
        val BACKGROUND = Color.parseColor("#0B0D10")
        val SURFACE = Color.parseColor("#1C2027")
        val ACCENT = Color.parseColor("#6EA8FE")
        val MUTED = Color.parseColor("#8B93A1")
        // DC.Warn on a dark amber surface, like the phone's warning cards.
        val NOTICE_BG = Color.parseColor("#E62A2010")
        val NOTICE_TEXT = Color.parseColor("#FFB547")
        val RAIL_BG = Color.parseColor("#D90B0D10")
        const val NOTICE_MS = 6_000L
        const val RAIL_MS = 4_000L
    }
}
