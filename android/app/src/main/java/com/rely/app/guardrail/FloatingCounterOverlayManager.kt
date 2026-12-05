package com.rely.app.guardrail

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.rely.app.MainActivity
import com.rely.app.data.ThemePreferences
import kotlin.math.abs

/**
 * Manages the movable Rely Shorts & Reels counter chip shown ONLY while
 * YouTube Shorts or Instagram Reels is in the foreground and Banking mode is OFF.
 * Never displays over banking, UPI, wallet, password-manager, or government apps.
 */
class FloatingCounterOverlayManager(private val context: Context) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var pillView: View? = null
    private var pillTextView: TextView? = null
    private var dismissedForPackage: String? = null

    fun showOrUpdateCounterChip(
        foregroundPackage: String,
        label: String
    ) {
        if (!Settings.canDrawOverlays(context)) {
            removeAll()
            return
        }
        if (dismissedForPackage == foregroundPackage) {
            return
        }
        if (dismissedForPackage != null && dismissedForPackage != foregroundPackage) {
            dismissedForPackage = null
        }

        if (pillView == null) {
            createAndAttachChip(foregroundPackage, label)
        } else {
            pillTextView?.text = label
        }
    }

    fun removeAll() {
        dismissedForPackage = null
        pillView?.let { v ->
            runCatching { windowManager.removeViewImmediate(v) }
                .onFailure { runCatching { windowManager.removeView(v) } }
        }
        pillView = null
        pillTextView = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createAndAttachChip(
        foregroundPackage: String,
        label: String
    ) {
        val dp = context.resources.displayMetrics.density
        val tones = ThemePreferences(context).loadColorPalette().tones
        val bgHex = tones[0].toInt()
        val borderHex = ((tones[3] and 0x00FFFFFFL) or 0x80000000L).toInt()
        val textHex = tones[5].toInt()
        val closeHex = tones[4].toInt()
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor((bgHex and 0x00FFFFFF) or 0xEB000000.toInt())
                cornerRadius = 999 * dp
                setStroke((1 * dp).toInt(), borderHex)
            }
            setPadding((10 * dp).toInt(), (6 * dp).toInt(), (8 * dp).toInt(), (6 * dp).toInt())
        }

        val rocketView = SmallRocketView(context, textHex, tones[3].toInt()).apply {
            layoutParams = LinearLayout.LayoutParams((16 * dp).toInt(), (16 * dp).toInt()).apply {
                marginEnd = (6 * dp).toInt()
            }
        }
        val textView = TextView(context).apply {
            text = label
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(textHex)
        }
        val closeView = TextView(context).apply {
            text = "✕"
            textSize = 12f
            setTextColor(closeHex)
            setPadding((8 * dp).toInt(), (2 * dp).toInt(), (4 * dp).toInt(), (2 * dp).toInt())
            contentDescription = "Hide floating counter"
            setOnClickListener {
                dismissedForPackage = foregroundPackage
                pillView?.let { v -> runCatching { windowManager.removeView(v) } }
                pillView = null
                pillTextView = null
            }
        }

        container.addView(rocketView)
        container.addView(textView)
        container.addView(closeView)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (16 * dp).toInt()
            y = (120 * dp).toInt()
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (touchX - event.rawX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { windowManager.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val openIntent = Intent(context, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            putExtra(MainActivity.EXTRA_START_TAB, "limits")
                        }
                        runCatching { context.startActivity(openIntent) }
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(container, params)
            pillView = container
            pillTextView = textView
        }.onFailure {
            pillView = null
            pillTextView = null
        }
    }

    private class SmallRocketView(
        context: Context,
        strokeColor: Int,
        foldColor: Int
    ) : View(context) {
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val foldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = foldColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val outer = Path()
        private val inner = Path()

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            outer.reset()
            outer.moveTo(w * 0.12f, h * 0.54f)
            outer.lineTo(w * 0.88f, h * 0.16f)
            outer.lineTo(w * 0.64f, h * 0.86f)
            outer.lineTo(w * 0.44f, h * 0.63f)
            outer.close()

            inner.reset()
            inner.moveTo(w * 0.88f, h * 0.16f)
            inner.lineTo(w * 0.44f, h * 0.63f)
            inner.lineTo(w * 0.36f, h * 0.78f)
            inner.lineTo(w * 0.38f, h * 0.59f)
            inner.close()

            canvas.drawPath(outer, strokePaint)
            canvas.drawPath(inner, foldPaint)
        }
    }
}
