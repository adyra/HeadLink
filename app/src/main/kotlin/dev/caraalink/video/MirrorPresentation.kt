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
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import dev.caraalink.R

/**
 * Car-side view while the phone screen is mirrored: a narrow rail with "Android Auto" (leave
 * mirroring) and Back (the phone's Back), and the phone screen fitted to its own shape. Touches on
 * the phone area are reported as 0..1 fractions so they can be replayed on the real screen.
 * Based on CarAALink's MirrorPresentation.
 */
class MirrorPresentation(
    context: Context,
    display: Display,
    private val phoneWidth: Int,
    private val phoneHeight: Int,
    private val onExit: () -> Unit,
    private val onPhoneBack: () -> Unit,
    private val onSurface: (Surface?) -> Unit,
    private val onPhoneStroke: (x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long) -> Unit,
) : Presentation(context, display) {

    private var surface: Surface? = null
    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(BACKGROUND)
        }

        val rail = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(16), dp(12), dp(16))
            addView(railButton("‹", R.string.mirror_car_exit, ACCENT, onExit))
            addView(railButton("↶", R.string.mirror_car_back, Color.WHITE, onPhoneBack), LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(20) })
        }
        root.addView(rail, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val area = FrameLayout(context)
        val texture = TextureView(context)
        texture.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                st.setDefaultBufferSize(phoneWidth, phoneHeight)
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
        texture.setOnTouchListener { v, ev ->
            val nx = (ev.x / v.width).coerceIn(0f, 1f)
            val ny = (ev.y / v.height).coerceIn(0f, 1f)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = nx; downY = ny; downAt = ev.eventTime }
                MotionEvent.ACTION_UP -> onPhoneStroke(downX, downY, nx, ny, (ev.eventTime - downAt).coerceIn(30, 1500))
            }
            true
        }
        area.addView(texture, FrameLayout.LayoutParams(0, 0, Gravity.CENTER))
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
        area.addView(notice, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(16) })
        notice.postDelayed({ notice.animate().alpha(0f).setDuration(800).withEndAction { notice.visibility = android.view.View.GONE } }, NOTICE_MS)
        // Fit the phone's shape inside whatever space the rail leaves.
        area.addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
            val aw = r - l
            val ah = b - t
            if (aw <= 0 || ah <= 0) return@addOnLayoutChangeListener
            val scale = minOf(aw.toFloat() / phoneWidth, ah.toFloat() / phoneHeight)
            val w = (phoneWidth * scale).toInt()
            val h = (phoneHeight * scale).toInt()
            val lp = texture.layoutParams as FrameLayout.LayoutParams
            if (lp.width != w || lp.height != h) {
                lp.width = w
                lp.height = h
                texture.post { texture.layoutParams = lp }
            }
        }
        root.addView(area, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        val frame = FrameLayout(context).apply { addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)) }
        dev.caraalink.diagnostics.PerfStats.attachHud(context, frame)
        setContentView(frame)
    }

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
        const val NOTICE_MS = 6_000L
    }
}
