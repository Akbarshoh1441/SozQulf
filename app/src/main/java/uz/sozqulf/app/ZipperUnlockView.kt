package uz.sozqulf.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator

class ZipperUnlockView(context: Context) : View(context) {

    var labelText: String = "SHOSHILINCH"
    var subLabelText: String = "Pastga torting"
    var openingText: String = "Ochilmoqda..."
    var exhaustedText: String = "LIMIT TUGADI"
    var remaining: Int = 5
    var dailyLimit: Int = 5
    var onUnlocked: (() -> Unit)? = null
    var onExhaustedTap: (() -> Unit)? = null

    private var progress = 0f // 0f = top (closed), 1f = bottom (fully unzipped)
    private var isDragging = false
    private var dragOffsetY = 0f
    private var unlockedTriggered = false
    private var snapAnimator: ValueAnimator? = null

    private val trackBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val fabricTapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stitchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val toothPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val toothHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val openedGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sliderBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sliderStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    fun updateState(
        label: String,
        subLabel: String,
        opening: String,
        exhausted: String,
        rem: Int,
        limit: Int
    ) {
        labelText = label
        subLabelText = subLabel
        openingText = opening
        exhaustedText = exhausted
        remaining = rem
        dailyLimit = limit
        progress = 0f
        unlockedTriggered = false
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight = dp(164f).toInt()
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = resolveSize(desiredHeight, heightMeasureSpec)
        setMeasuredDimension(width, height)
    }

    private fun getTrackBounds(): Pair<Float, Float> {
        val topPad = dp(16f)
        val pullHeight = dp(56f)
        val minY = topPad + pullHeight / 2f
        val maxY = (height - dp(16f) - pullHeight / 2f).coerceAtLeast(minY + 1f)
        return minY to maxY
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val enabled = remaining > 0
        val centerX = w / 2f
        val (minY, maxY) = getTrackBounds()
        val sliderY = minY + progress * (maxY - minY)

        // 1. Outer sleek container (dark clothing fabric frame)
        val outerRect = RectF(dp(2f), dp(2f), w - dp(2f), h - dp(2f))
        trackBgPaint.color = if (enabled) Color.parseColor("#111827") else Color.parseColor("#0D1320")
        canvas.drawRoundRect(outerRect, dp(18f), dp(18f), trackBgPaint)

        trackBorderPaint.strokeWidth = dp(1.2f)
        trackBorderPaint.color = if (enabled) {
            if (isDragging) Color.parseColor("#F59E0B") else Color.parseColor("#334155")
        } else {
            Color.parseColor("#1E293B")
        }
        canvas.drawRoundRect(outerRect, dp(18f), dp(18f), trackBorderPaint)

        // 2. Unzipped V-opening reveal area behind the teeth (above sliderY)
        if (progress > 0.02f && enabled) {
            val openPath = Path().apply {
                val maxSpread = (w * 0.28f) * progress
                moveTo(centerX - maxSpread, dp(12f))
                lineTo(centerX + maxSpread, dp(12f))
                lineTo(centerX, sliderY)
                close()
            }
            openedGlowPaint.shader = LinearGradient(
                centerX, dp(12f), centerX, sliderY,
                Color.parseColor("#3310B981"),
                Color.parseColor("#116366F1"),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(openPath, openedGlowPaint)
        }

        // 3. Fabric zipper tapes on left & right of center seam
        val tapeHalfWidth = dp(18f)
        fabricTapePaint.color = if (enabled) Color.parseColor("#1A2234") else Color.parseColor("#141B29")
        val tapeTop = dp(12f)
        val tapeBottom = h - dp(12f)
        canvas.drawRoundRect(
            RectF(centerX - tapeHalfWidth, tapeTop, centerX + tapeHalfWidth, tapeBottom),
            dp(8f), dp(8f),
            fabricTapePaint
        )

        // Subtle stitch lines on fabric tape
        stitchPaint.color = if (enabled) Color.parseColor("#2E3B52") else Color.parseColor("#1E293B")
        stitchPaint.strokeWidth = dp(1f)
        var sy = tapeTop + dp(6f)
        while (sy < tapeBottom - dp(6f)) {
            canvas.drawLine(centerX - tapeHalfWidth + dp(3f), sy, centerX - tapeHalfWidth + dp(3f), sy + dp(4f), stitchPaint)
            canvas.drawLine(centerX + tapeHalfWidth - dp(3f), sy, centerX + tapeHalfWidth - dp(3f), sy + dp(4f), stitchPaint)
            sy += dp(8f)
        }

        // 4. Interlocking Metallic Zipper Teeth
        val toothW = dp(8.5f)
        val toothH = dp(4.2f)
        val toothStep = dp(7.2f)
        toothPaint.color = if (enabled) Color.parseColor("#CBD5E1") else Color.parseColor("#475569")
        toothHighlightPaint.color = if (enabled) Color.parseColor("#F8FAFC") else Color.parseColor("#64748B")

        var y = tapeTop + dp(5f)
        var index = 0
        while (y < tapeBottom - dp(6f)) {
            val isAboveSlider = y < sliderY - dp(16f)
            val spread = if (isAboveSlider && progress > 0.01f) {
                val distRatio = ((sliderY - dp(16f) - y) / (maxY - minY).coerceAtLeast(1f)).coerceIn(0f, 1f)
                distRatio * (w * 0.22f)
            } else {
                0f
            }

            val stagger = if (index % 2 == 0) 0f else toothStep * 0.45f
            val leftX = centerX - toothW - dp(0.6f) - spread
            val rightX = centerX + dp(0.6f) + spread

            // Left tooth
            val leftRect = RectF(leftX, y, leftX + toothW, y + toothH)
            canvas.drawRoundRect(leftRect, dp(1.8f), dp(1.8f), toothPaint)
            canvas.drawRect(leftX + dp(1f), y + dp(0.6f), leftX + toothW - dp(1f), y + dp(1.5f), toothHighlightPaint)

            // Right tooth (slightly staggered like real zipper)
            val ry = y + stagger
            if (ry + toothH < tapeBottom - dp(4f)) {
                val rightRect = RectF(rightX, ry, rightX + toothW, ry + toothH)
                canvas.drawRoundRect(rightRect, dp(1.8f), dp(1.8f), toothPaint)
                canvas.drawRect(rightX + dp(1f), ry + dp(0.6f), rightX + toothW - dp(1f), ry + dp(1.5f), toothHighlightPaint)
            }

            y += toothStep
            index++
        }

        // 5. Bottom hint text (when slider is near top)
        if (progress < 0.45f) {
            hintPaint.textSize = dp(11.5f)
            hintPaint.color = if (enabled) Color.parseColor("#94A3B8") else Color.parseColor("#475569")
            val bottomLabel = if (enabled) "▼  $subLabelText  ▼" else exhaustedText
            canvas.drawText(bottomLabel, centerX, h - dp(18f), hintPaint)
        } else if (enabled) {
            hintPaint.textSize = dp(12f)
            hintPaint.color = Color.parseColor("#34D399")
            canvas.drawText(openingText, centerX, dp(26f), hintPaint)
        }

        // 6. Zipper Slider Head & Pull Tab (Zamok ushlagichi)
        val tabW = dp(178f).coerceAtMost(w - dp(32f))
        val tabH = dp(52f)
        val tabRect = RectF(
            centerX - tabW / 2f,
            sliderY - tabH / 2f,
            centerX + tabW / 2f,
            sliderY + tabH / 2f
        )

        // Small metal connector bridge at top of pull tab
        val headRect = RectF(centerX - dp(12f), tabRect.top - dp(7f), centerX + dp(12f), tabRect.top + dp(5f))
        toothHighlightPaint.color = if (enabled) Color.parseColor("#F59E0B") else Color.parseColor("#475569")
        canvas.drawRoundRect(headRect, dp(4f), dp(4f), toothHighlightPaint)

        // Pull tab body with metallic dark-amber/crimson premium gradient
        if (enabled) {
            sliderBodyPaint.shader = LinearGradient(
                tabRect.left, tabRect.top, tabRect.right, tabRect.bottom,
                if (progress > 0.75f) Color.parseColor("#059669") else Color.parseColor("#991B1B"),
                if (progress > 0.75f) Color.parseColor("#10B981") else Color.parseColor("#DC2626"),
                Shader.TileMode.CLAMP
            )
        } else {
            sliderBodyPaint.shader = null
            sliderBodyPaint.color = Color.parseColor("#1E293B")
        }
        canvas.drawRoundRect(tabRect, dp(14f), dp(14f), sliderBodyPaint)

        sliderStrokePaint.strokeWidth = dp(1.5f)
        sliderStrokePaint.color = when {
            !enabled -> Color.parseColor("#334155")
            progress > 0.75f -> Color.parseColor("#6EE7B7")
            else -> Color.parseColor("#FCA5A5")
        }
        canvas.drawRoundRect(tabRect, dp(14f), dp(14f), sliderStrokePaint)

        // Grip cutout hole at bottom of zipper pull tab
        ringPaint.strokeWidth = dp(1.5f)
        ringPaint.color = if (enabled) Color.parseColor("#66FFFFFF") else Color.parseColor("#3364748B")
        canvas.drawRoundRect(
            RectF(centerX - dp(14f), tabRect.bottom - dp(9f), centerX + dp(14f), tabRect.bottom - dp(4f)),
            dp(2.5f), dp(2.5f),
            ringPaint
        )

        // Text directly on the zipper pull tab: "SHOSHILINCH • 5/5"
        titlePaint.textSize = dp(12.5f)
        titlePaint.color = if (enabled) Color.WHITE else Color.parseColor("#64748B")
        val mainText = if (enabled) "$labelText  •  $remaining/$dailyLimit" else "$exhaustedText  (0/$dailyLimit)"
        canvas.drawText(mainText, centerX, tabRect.top + dp(21f), titlePaint)

        countPaint.textSize = dp(10.5f)
        countPaint.color = if (enabled) Color.parseColor("#FDE68A") else Color.parseColor("#475569")
        val sub = if (enabled) {
            if (progress > 0.75f) openingText else "↓  $subLabelText  ↓"
        } else {
            "0 / $dailyLimit"
        }
        canvas.drawText(sub, centerX, tabRect.top + dp(36f), countPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val (minY, maxY) = getTrackBounds()
        val sliderY = minY + progress * (maxY - minY)

        if (remaining <= 0) {
            if (event.action == MotionEvent.ACTION_UP) {
                onExhaustedTap?.invoke()
            }
            return true
        }

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (kotlin.math.abs(event.y - sliderY) <= dp(42f)) {
                    snapAnimator?.cancel()
                    isDragging = true
                    dragOffsetY = event.y - sliderY
                    parent?.requestDisallowInterceptTouchEvent(true)
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging) {
                    val newY = (event.y - dragOffsetY).coerceIn(minY, maxY)
                    val newProg = (newY - minY) / (maxY - minY)
                    if (newProg >= 0.85f && progress < 0.85f) {
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    }
                    progress = newProg
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isDragging) {
                    isDragging = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (progress >= 0.85f && !unlockedTriggered) {
                        unlockedTriggered = true
                        animateProgress(progress, 1f) {
                            onUnlocked?.invoke()
                        }
                    } else {
                        animateProgress(progress, 0f, null)
                    }
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }

    private fun animateProgress(from: Float, to: Float, onEnd: (() -> Unit)?) {
        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofFloat(from, to).apply {
            duration = 200L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            if (onEnd != null) {
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        onEnd()
                    }
                })
            }
            start()
        }
    }
}
