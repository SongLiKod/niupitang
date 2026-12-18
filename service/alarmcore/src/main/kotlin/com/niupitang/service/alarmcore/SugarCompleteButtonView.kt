package com.niupitang.service.alarmcore

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.min

/**
 * 悬浮窗兜底提醒使用的圆形完成按钮。
 * 绘制和交互与 Compose 的 HoldToComplete / TapToComplete 对齐：
 * 132dp 圆形、同样的浅色底与圆环，按住时圆环逐渐走满。
 */
class SugarCompleteButtonView(
    context: Context,
    private val hint: String,
    private val holdToComplete: Boolean,
    private val onComplete: () -> Unit,
) : View(context) {

    private val density = resources.displayMetrics.density
    private val strokeWidth = 5f * density
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(26, 200, 122, 51)
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@SugarCompleteButtonView.strokeWidth
        color = Color.argb(46, 200, 122, 51)
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@SugarCompleteButtonView.strokeWidth
        color = CARAMEL
        strokeCap = Paint.Cap.ROUND
    }
    private val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = INK
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        textSize = sp(34f)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = INK2
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textSize = sp(11f)
    }
    private val arcRect = RectF()

    private var progress = 0f
    private var active = false
    private var finished = false
    private var animator: ValueAnimator? = null

    init {
        contentDescription = if (holdToComplete) "长按 $hint" else "完成"
        isClickable = true
        isFocusable = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                active = true
                finished = false
                parent?.requestDisallowInterceptTouchEvent(true)
                startProgress()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (active && !finished && !isInside(event.x, event.y)) {
                    cancelProgress()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val inside = isInside(event.x, event.y)
                if (active && !finished) {
                    if (holdToComplete) {
                        cancelProgress()
                    } else if (inside) {
                        completeNow()
                        resetVisual()
                    } else {
                        cancelProgress()
                    }
                } else {
                    resetVisual()
                }
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                cancelProgress()
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        stopAnimator()
        super.onDetachedFromWindow()
    }

    private fun startProgress() {
        stopAnimator()
        progress = 0f
        invalidate()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = HOLD_MILLIS
            interpolator = LinearInterpolator()
            addUpdateListener { animation ->
                progress = animation.animatedValue as Float
                invalidate()
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (active && !finished) {
                            completeNow()
                        }
                    }
                },
            )
            start()
        }
    }

    private fun completeNow() {
        if (finished) return
        finished = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onComplete()
    }

    private fun cancelProgress() {
        active = false
        finished = false
        stopAnimator()
        progress = 0f
        invalidate()
    }

    private fun resetVisual() {
        active = false
        finished = false
        stopAnimator()
        progress = 0f
        invalidate()
    }

    private fun stopAnimator() {
        animator?.removeAllListeners()
        animator?.removeAllUpdateListeners()
        animator?.cancel()
        animator = null
    }

    private fun isInside(x: Float, y: Float): Boolean =
        x >= 0f && y >= 0f && x <= width.toFloat() && y <= height.toFloat()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val side = min(width, height).toFloat()
        if (side <= 0f) return
        val cx = width / 2f
        val cy = height / 2f
        val radius = (side - strokeWidth) / 2f

        canvas.drawCircle(cx, cy, side / 2f, bgPaint)
        canvas.drawCircle(cx, cy, radius, ringPaint)
        if (progress > 0.001f) {
            arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.drawArc(arcRect, -90f, 360f * progress.coerceIn(0f, 1f), false, progressPaint)
        }

        val mainMetrics = mainPaint.fontMetrics
        val hintMetrics = hintPaint.fontMetrics
        val mainLineHeight = sp(38f)
        val hintLineHeight = sp(15f)
        val totalHeight = mainLineHeight + hintLineHeight
        val top = cy - totalHeight / 2f
        val mainBaseline = top +
            (mainLineHeight - (mainMetrics.descent - mainMetrics.ascent)) / 2f -
            mainMetrics.ascent
        val hintBaseline = top + mainLineHeight +
            (hintLineHeight - (hintMetrics.descent - hintMetrics.ascent)) / 2f -
            hintMetrics.ascent

        val maxTextWidth = side - dp(18f)
        val measuredHint = hintPaint.measureText(hint)
        if (measuredHint > maxTextWidth && measuredHint > 0f) {
            hintPaint.textSize = hintPaint.textSize * (maxTextWidth / measuredHint)
        }
        canvas.drawText("完成", cx, mainBaseline, mainPaint)
        canvas.drawText(hint, cx, hintBaseline, hintPaint)
    }

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    private fun dp(value: Float): Float = value * density

    companion object {
        private const val HOLD_MILLIS = 600L
        private const val INK = 0xFF241D18.toInt()
        private const val INK2 = 0xFF6B5D51.toInt()
        private const val CARAMEL = 0xFFC87A33.toInt()
    }
}
